package fi.jaakkonen.etuilija.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardNumbers
import fi.jaakkonen.etuilija.card.CardOrder
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.terminalReadMessage
import fi.jaakkonen.etuilija.nfc.NfcStatus
import fi.jaakkonen.etuilija.nfc.PhysicalCard
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture
import fi.jaakkonen.etuilija.scan.ImageScanner
import fi.jaakkonen.etuilija.scan.ScanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WalletViewModel(
    private val savedState: SavedStateHandle,
    private val repository: LoyaltyCardRepository,
    private val scanner: ImageScanner,
) : ViewModel() {

    private val _state = MutableStateFlow(WalletUiState(cards = emptyList()))
    val state: StateFlow<WalletUiState> = _state.asStateFlow()

    private var nextMessageId = 0L

    /** The last removed card, kept for undo with anything read from it. */
    private var lastRemoved: RemovedCard? = null

    private class RemovedCard(val provider: CardProvider, val number: String, val capture: SBonusCapture?)

    init {
        reloadCards()
    }

    // --- Editor --------------------------------------------------------------------------------

    fun startEditing(provider: CardProvider) {
        val saved = _state.value.card(provider).number
        _state.update { it.copy(editor = CardEditor(provider, savedNumber = saved, draft = saved)) }
    }

    fun updateDraft(input: String) =
        updateEditor { it.copy(draft = CardNumbers.sanitize(input).take(CardNumbers.MAX_INPUT_DIGITS)) }

    fun cancelEditing() = _state.update { it.copy(editor = null) }

    fun save() {
        val editor = _state.value.editor ?: return
        if (!CardNumbers.isValid(editor.provider, editor.draft)) {
            showMessage(R.string.msg_invalid_number, kind = MessageKind.ERROR)
            return
        }
        repository.saveCardNumber(editor.provider, editor.draft)
        closeEditorAndReload()
        showMessage(R.string.msg_card_saved, listOf(editor.provider.displayName), MessageKind.SUCCESS)
    }

    // --- Reading the physical card over NFC ----------------------------------------------------

    fun requestCardRead() = updateEditor { if (it.provider.usesNfc) it.copy(isReadingCard = true) else it }

    fun cancelCardRead() = updateEditor { it.copy(isReadingCard = false) }

    /** Called with what was read from a tapped card, or null if it could not be read. */
    fun onCardTapped(card: PhysicalCard?) {
        val provider = _state.value.cardReadRequest ?: return
        when {
            card?.provider != provider -> showCardReadFailed(provider)
            card is PhysicalCard.Plussa -> onPlussaCardRead(card.number)
            card is PhysicalCard.SBonus -> onSBonusCardRead(card.capture)
        }
    }

    private fun onPlussaCardRead(number: String) {
        if (!CardNumbers.isValid(CardProvider.K_PLUSSA, number)) return showCardReadFailed(CardProvider.K_PLUSSA)
        repository.saveCardNumber(CardProvider.K_PLUSSA, number)
        closeEditorAndReload()
        showMessage(R.string.msg_k_card_read, kind = MessageKind.SUCCESS)
    }

    private fun onSBonusCardRead(capture: SBonusCapture) {
        repository.saveSBonusCapture(capture)
        val number = capture.cardNumber?.takeIf { CardNumbers.isValid(CardProvider.S_BONUS, it) }
        if (number != null) {
            // The card itself is the best source for the number: store it right away.
            repository.saveCardNumber(CardProvider.S_BONUS, number)
            closeEditorAndReload()
            showMessage(R.string.msg_s_card_read, kind = MessageKind.SUCCESS)
        } else {
            cancelCardRead()
            reloadCards()
            showMessage(R.string.msg_s_card_read_no_number, kind = MessageKind.SUCCESS)
        }
    }

    /** The request stays open, so the user can try again. */
    private fun showCardReadFailed(provider: CardProvider) = showMessage(
        if (provider == CardProvider.S_BONUS) R.string.msg_s_card_read_failed else R.string.msg_k_card_read_failed,
        kind = MessageKind.ERROR,
    )

    // --- Removing ------------------------------------------------------------------------------

    fun delete(provider: CardProvider) {
        val number = _state.value.card(provider).number
        if (number.isEmpty()) return
        lastRemoved = RemovedCard(provider, number, repository.sBonusCapture().takeIf { provider == CardProvider.S_BONUS })
        repository.removeCard(provider)
        _state.update {
            it.copy(
                editor = it.editor?.takeUnless { editor -> editor.provider == provider },
                showLidlQr = it.showLidlQr && provider != CardProvider.LIDL_PLUS,
            )
        }
        reloadCards()
        showMessage(R.string.msg_card_deleted, listOf(provider.displayName), action = MessageAction.UNDO_DELETE)
    }

    fun undoDelete() {
        val removed = lastRemoved ?: return
        lastRemoved = null
        removed.capture?.let(repository::saveSBonusCapture)
        repository.saveCardNumber(removed.provider, removed.number)
        reloadCards()
    }

    // --- Ordering ------------------------------------------------------------------------------

    /** Moves [provider] among the configured (visible) cards; unconfigured ones keep trailing. */
    fun move(provider: CardProvider, offset: Int) {
        val cards = _state.value.cards
        val visible = cards.filter { it.isConfigured }.map { it.provider }
        val moved = CardOrder.move(visible, provider, offset)
        if (moved == visible) return
        repository.saveCardOrder(moved + cards.map { it.provider }.filterNot { it in visible })
        reloadCards()
    }

    // --- Lidl QR -------------------------------------------------------------------------------

    fun requestLidlQr() {
        if (_state.value.card(CardProvider.LIDL_PLUS).isConfigured) {
            _state.update { it.copy(showLidlQr = true) }
        } else {
            startEditing(CardProvider.LIDL_PLUS)
            showMessage(R.string.msg_lidl_not_set)
        }
    }

    fun dismissLidlQr() = _state.update { it.copy(showLidlQr = false) }

    // --- Scanning an image ---------------------------------------------------------------------

    /** Remembers the edited card across process death while the camera / picker is open. */
    fun beginScan() {
        val editor = _state.value.editor ?: return
        savedState[KEY_PENDING_SCAN] = editor.provider.name
        scanner.prepare()
    }

    fun scanLaunchFailed(source: ScanSource) {
        consumePendingScan()
        showMessage(
            if (source == ScanSource.CAMERA) R.string.msg_no_camera_app else R.string.msg_no_image_picker,
            kind = MessageKind.ERROR,
        )
    }

    /** Called with the captured / picked image, or null if the user cancelled. */
    fun onImageAvailable(uri: Uri?) {
        val provider = consumePendingScan() ?: return
        if (uri == null) return
        updateEditor(provider) { it.copy(isScanning = true) }
        viewModelScope.launch {
            val result = scanner.read(uri)
            updateEditor(provider) { it.copy(isScanning = false) }
            onScanResult(provider, result)
        }
    }

    fun onScanResult(provider: CardProvider, result: ScanResult) {
        when (result) {
            ScanResult.ImageError -> showMessage(R.string.msg_image_error, kind = MessageKind.ERROR)
            ScanResult.NoBarcode -> showMessage(R.string.msg_no_barcode, kind = MessageKind.ERROR)
            ScanResult.OcrDownloading -> showMessage(R.string.msg_ocr_downloading)
            is ScanResult.TextRecognized -> {
                // Unlike barcodes, OCR text is full of unrelated digits: only accept a valid number.
                val number = CardNumbers.fromText(provider, result.text)
                if (number == null) {
                    showMessage(R.string.msg_no_number, kind = MessageKind.ERROR)
                } else {
                    showDraft(provider, number)
                    showMessage(R.string.msg_ocr_review, kind = MessageKind.SUCCESS)
                }
            }
            is ScanResult.Decoded -> {
                val number = CardNumbers.fromBarcode(provider, result.text)
                if (number == null) {
                    showMessage(R.string.msg_barcode_no_digits, kind = MessageKind.ERROR)
                    return
                }
                // Never save a scanned number blindly: put it in the editor for confirmation.
                showDraft(provider, number)
                if (CardNumbers.isValid(provider, number)) {
                    showMessage(R.string.msg_scan_review, kind = MessageKind.SUCCESS)
                } else {
                    showMessage(R.string.msg_scan_invalid, kind = MessageKind.ERROR)
                }
            }
        }
    }

    /** Opens the editor on [number], also when it was closed meanwhile (e.g. by process death). */
    private fun showDraft(provider: CardProvider, number: String) = _state.update { s ->
        val editor = s.editor?.takeIf { it.provider == provider }
            ?: CardEditor(provider, savedNumber = s.card(provider).number, draft = number)
        s.copy(editor = editor.copy(draft = number))
    }

    private fun consumePendingScan(): CardProvider? {
        val name = savedState.remove<String>(KEY_PENDING_SCAN) ?: return null
        return CardProvider.entries.firstOrNull { it.name == name }
    }

    // --- Outside events ------------------------------------------------------------------------

    /** A checkout terminal read a card while the app was on screen. */
    fun onTerminalRead(provider: CardProvider) {
        provider.terminalReadMessage?.let { showMessage(it, kind = MessageKind.SUCCESS) }
    }

    fun setNfcStatus(status: NfcStatus) = _state.update { it.copy(nfcStatus = status) }

    fun messageShown(id: Long) = _state.update { if (it.message?.id == id) it.copy(message = null) else it }

    // --- Helpers -------------------------------------------------------------------------------

    /** Takes the stored cards as they are now; the repository may have changed more than was asked. */
    private fun reloadCards() = _state.update { s ->
        s.copy(
            cards = repository.cardOrder().map { SavedCard(it, repository.cardNumber(it)) },
            hasSBonusCapture = repository.sBonusCapture() != null,
        )
    }

    private fun closeEditorAndReload() {
        _state.update { it.copy(editor = null) }
        reloadCards()
    }

    private fun showMessage(
        @StringRes text: Int,
        args: List<Any> = emptyList(),
        kind: MessageKind = MessageKind.INFO,
        action: MessageAction? = null,
    ) = _state.update { it.copy(message = UserMessage(nextMessageId++, text, args, kind, action)) }

    /** Updates the open editor, if it is for [provider] (any card when null). */
    private inline fun updateEditor(provider: CardProvider? = null, crossinline transform: (CardEditor) -> CardEditor) =
        _state.update { s ->
            val editor = s.editor?.takeIf { provider == null || it.provider == provider } ?: return@update s
            s.copy(editor = transform(editor))
        }

    private companion object {
        const val KEY_PENDING_SCAN = "pending_scan_provider"
    }
}
