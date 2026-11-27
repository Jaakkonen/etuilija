package fi.jaakkonen.etuilija.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.SBonusCardReader
import fi.jaakkonen.etuilija.model.CardOrder
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.model.CardValidation
import fi.jaakkonen.etuilija.scan.BarcodeImageReader
import fi.jaakkonen.etuilija.scan.ScanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CardUiState(
    val provider: CardProvider,
    val savedNumber: String,
    /** Number being edited; null when the card is not in edit mode. */
    val draft: String? = null,
    val isScanning: Boolean = false,
) {
    val isConfigured: Boolean get() = savedNumber.isNotEmpty()
    val isEditing: Boolean get() = draft != null
    val draftValidation: CardValidation get() = CardProvider.check(provider, draft.orEmpty())
}

enum class MessageKind { SUCCESS, INFO, ERROR }
enum class MessageAction { UNDO_DELETE }

data class UserMessage(
    val id: Long,
    @StringRes val text: Int,
    val args: List<Any> = emptyList(),
    val kind: MessageKind = MessageKind.INFO,
    val action: MessageAction? = null,
)

data class WalletUiState(
    val cards: List<CardUiState>,
    val nfcStatus: NfcStatus = NfcStatus.READY,
    val showLidlQr: Boolean = false,
    val message: UserMessage? = null,
    /** False once the terminal has read the S-Etukortti, until the app is next brought to the front. */
    val sBonusTapArmed: Boolean = true,
    /** The phone's NFC settings do not let an open app answer in place of the payment app. */
    val sBonusTapBlocked: Boolean = false,
    /** Waiting for the user to hold their physical S-Etukortti against the phone. */
    val sBonusCardReadRequested: Boolean = false,
    /** Waiting for the user to hold a card carrying their K-Plussa number against the phone. */
    val plussaCardReadRequested: Boolean = false,
    /** The emulation replays replies read from the user's own card. */
    val hasSBonusCapture: Boolean = false,
) {
    fun card(provider: CardProvider): CardUiState = cards.first { it.provider == provider }
    /** Cards shown as full card faces, in the user's order. */
    val configuredCards: List<CardUiState> get() = cards.filter { it.isConfigured }
    /** Cards not set up yet, offered as compact "add" tiles. */
    val unconfiguredCards: List<CardUiState> get() = cards.filterNot { it.isConfigured }
    /**
     * Whether Etuilija should answer the payment directory right now: only with an S-Etukortti,
     * and only until it has been read, so the next tap goes to the payment app.
     */
    val answersPaymentDirectory: Boolean
        get() = sBonusTapArmed && card(CardProvider.S_BONUS).isConfigured
    /** Which card the phone should be reading right now, if any. */
    val cardReadRequest: CardProvider?
        get() = when {
            sBonusCardReadRequested -> CardProvider.S_BONUS
            plussaCardReadRequested -> CardProvider.K_PLUSSA
            else -> null
        }
    val hasNfcCard: Boolean get() = cards.any { it.provider.usesNfc && it.isConfigured }
}

enum class ScanSource { CAMERA, GALLERY }

class MainViewModel(
    private val savedState: SavedStateHandle,
    private val repository: LoyaltyCardRepository,
    private val barcodeReader: BarcodeImageReader,
) : ViewModel() {

    private val _state = MutableStateFlow(
        WalletUiState(
            cards = repository.getCardOrder().map { CardUiState(it, repository.getCardNumber(it)) },
            hasSBonusCapture = repository.getSBonusCapture().isNotEmpty(),
        )
    )
    val state: StateFlow<WalletUiState> = _state.asStateFlow()

    private var nextMessageId = 0L
    private var lastDeleted: Pair<CardProvider, String>? = null

    // --- Editing -------------------------------------------------------------------------

    fun startEditing(provider: CardProvider) = updateCard(provider) { it.copy(draft = it.savedNumber) }

    fun updateDraft(provider: CardProvider, input: String) = updateCard(provider) {
        it.copy(draft = CardProvider.sanitize(input).take(CardProvider.MAX_INPUT_DIGITS))
    }

    fun cancelEditing(provider: CardProvider) {
        cancelCardRead(provider)
        updateCard(provider) { it.copy(draft = null) }
    }

    // --- Reading the physical S-Etukortti ----------------------------------------------------

    fun requestSBonusCardRead() = _state.update { it.copy(sBonusCardReadRequested = true) }

    fun cancelSBonusCardRead() = _state.update { it.copy(sBonusCardReadRequested = false) }

    /** Called with what [SBonusCardReader] got from the card, or null if it was not an S-Etukortti. */
    fun onSBonusCardRead(capture: Map<String, String>?) {
        if (!_state.value.sBonusCardReadRequested) return
        if (capture.isNullOrEmpty()) {
            showMessage(R.string.msg_s_card_read_failed, kind = MessageKind.ERROR)
            return
        }
        repository.saveSBonusCapture(capture)
        _state.update { it.copy(sBonusCardReadRequested = false, hasSBonusCapture = true) }
        val number = SBonusCardReader.cardNumber(capture)
            ?.takeIf { CardProvider.validate(CardProvider.S_BONUS, it) }
        if (number != null) {
            // The card itself is the best source for the number: store it right away.
            repository.saveCardNumber(CardProvider.S_BONUS, number)
            updateCard(CardProvider.S_BONUS) { it.copy(savedNumber = number, draft = null) }
            showMessage(R.string.msg_s_card_read, kind = MessageKind.SUCCESS)
        } else {
            showMessage(R.string.msg_s_card_read_no_number, kind = MessageKind.SUCCESS)
        }
    }

    // --- Reading the K-Plussa number from a card -----------------------------------------------

    fun requestPlussaCardRead() = _state.update { it.copy(plussaCardReadRequested = true) }

    fun cancelPlussaCardRead() = _state.update { it.copy(plussaCardReadRequested = false) }

    /** Called with the number [fi.jaakkonen.etuilija.hce.PlussaCardReader] found, or null. */
    fun onPlussaCardRead(number: String?) {
        if (!_state.value.plussaCardReadRequested) return
        if (number == null || !CardProvider.validate(CardProvider.K_PLUSSA, number)) {
            showMessage(R.string.msg_k_card_read_failed, kind = MessageKind.ERROR)
            return
        }
        repository.saveCardNumber(CardProvider.K_PLUSSA, number)
        _state.update { it.copy(plussaCardReadRequested = false) }
        updateCard(CardProvider.K_PLUSSA) { it.copy(savedNumber = number, draft = null) }
        showMessage(R.string.msg_k_card_read, kind = MessageKind.SUCCESS)
    }

    private fun cancelCardRead(provider: CardProvider) {
        when (provider) {
            CardProvider.S_BONUS -> cancelSBonusCardRead()
            CardProvider.K_PLUSSA -> cancelPlussaCardRead()
            else -> Unit
        }
    }

    fun save(provider: CardProvider) {
        val card = _state.value.card(provider)
        val draft = card.draft ?: return
        if (card.draftValidation != CardValidation.VALID) {
            showMessage(R.string.msg_invalid_number, kind = MessageKind.ERROR)
            return
        }
        repository.saveCardNumber(provider, draft)
        cancelCardRead(provider)
        if (provider == CardProvider.S_BONUS) {
            // A capture replays the number of the card it was read from; a different number
            // typed by hand must not be silently overridden by it.
            val captured = SBonusCardReader.cardNumber(repository.getSBonusCapture())
            if (captured != null && captured != draft) clearSBonusCapture()
        }
        updateCard(provider) { it.copy(savedNumber = draft, draft = null) }
        showMessage(R.string.msg_card_saved, listOf(provider.displayName), MessageKind.SUCCESS)
    }

    fun delete(provider: CardProvider) {
        val previous = _state.value.card(provider).savedNumber
        if (previous.isEmpty()) return
        lastDeleted = provider to previous
        repository.clearCardNumber(provider)
        if (provider == CardProvider.S_BONUS) clearSBonusCapture()
        updateCard(provider) { it.copy(savedNumber = "", draft = null) }
        if (provider == CardProvider.LIDL_PLUS) _state.update { it.copy(showLidlQr = false) }
        showMessage(R.string.msg_card_deleted, listOf(provider.displayName), action = MessageAction.UNDO_DELETE)
    }

    fun undoDelete() {
        val (provider, number) = lastDeleted ?: return
        lastDeleted = null
        repository.saveCardNumber(provider, number)
        updateCard(provider) { it.copy(savedNumber = number, draft = null) }
    }

    // --- Ordering ------------------------------------------------------------------------

    /** Moves [provider] among the configured (visible) cards; unconfigured ones keep trailing. */
    fun move(provider: CardProvider, offset: Int) {
        val cards = _state.value.cards
        val order = cards.map { it.provider }
        val visible = cards.filter { it.isConfigured }.map { it.provider }
        val moved = CardOrder.move(visible, provider, offset)
        if (moved == visible) return
        val newOrder = moved + order.filterNot { it in visible }
        repository.saveCardOrder(newOrder)
        _state.update { s -> s.copy(cards = newOrder.map { s.card(it) }) }
    }

    // --- Lidl QR -------------------------------------------------------------------------

    fun requestLidlQr() {
        if (_state.value.card(CardProvider.LIDL_PLUS).isConfigured) {
            _state.update { it.copy(showLidlQr = true) }
        } else {
            startEditing(CardProvider.LIDL_PLUS)
            showMessage(R.string.msg_lidl_not_set)
        }
    }

    fun dismissLidlQr() = _state.update { it.copy(showLidlQr = false) }

    // --- Scanning ------------------------------------------------------------------------

    /** Remembers the target card across process death while the camera / picker is open. */
    fun beginScan(provider: CardProvider) {
        savedState[KEY_PENDING_SCAN] = provider.name
        barcodeReader.prepare()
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
        updateCard(provider) { it.copy(isScanning = true) }
        viewModelScope.launch {
            val result = barcodeReader.read(uri)
            updateCard(provider) { it.copy(isScanning = false) }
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
                val number = CardProvider.extractCardNumberFromText(provider, result.text)
                if (number == null) {
                    showMessage(R.string.msg_no_number, kind = MessageKind.ERROR)
                } else {
                    updateCard(provider) { it.copy(draft = number) }
                    showMessage(R.string.msg_ocr_review, kind = MessageKind.SUCCESS)
                }
            }
            is ScanResult.Decoded -> {
                val number = CardProvider.extractCardNumber(provider, result.text)
                if (number == null) {
                    showMessage(R.string.msg_barcode_no_digits, kind = MessageKind.ERROR)
                    return
                }
                // Never save a scanned number blindly: put it in the editor for confirmation.
                updateCard(provider) { it.copy(draft = number) }
                if (CardProvider.validate(provider, number)) {
                    showMessage(R.string.msg_scan_review, kind = MessageKind.SUCCESS)
                } else {
                    showMessage(R.string.msg_scan_invalid, kind = MessageKind.ERROR)
                }
            }
        }
    }

    private fun consumePendingScan(): CardProvider? {
        val name = savedState.remove<String>(KEY_PENDING_SCAN) ?: return null
        return CardProvider.entries.firstOrNull { it.name == name }
    }

    // --- Misc ----------------------------------------------------------------------------

    /** The app came to the front: the next tap at an S-Group terminal is for the Bonus again. */
    fun armSBonusTap() = _state.update { it.copy(sBonusTapArmed = true) }

    /** A terminal read the S-Etukortti: hand payment taps back to the payment app. */
    fun onSBonusRead() {
        if (!_state.value.sBonusTapArmed) return
        _state.update { it.copy(sBonusTapArmed = false) }
        showMessage(R.string.msg_s_bonus_read, kind = MessageKind.SUCCESS)
    }

    private fun clearSBonusCapture() {
        repository.saveSBonusCapture(emptyMap())
        _state.update { it.copy(hasSBonusCapture = false) }
    }

    fun setSBonusTapBlocked(blocked: Boolean) = _state.update { it.copy(sBonusTapBlocked = blocked) }

    fun setNfcStatus(status: NfcStatus) = _state.update { it.copy(nfcStatus = status) }

    fun messageShown(id: Long) = _state.update { if (it.message?.id == id) it.copy(message = null) else it }

    private fun showMessage(
        @StringRes text: Int,
        args: List<Any> = emptyList(),
        kind: MessageKind = MessageKind.INFO,
        action: MessageAction? = null,
    ) = _state.update { it.copy(message = UserMessage(nextMessageId++, text, args, kind, action)) }

    private inline fun updateCard(provider: CardProvider, crossinline transform: (CardUiState) -> CardUiState) =
        _state.update { s -> s.copy(cards = s.cards.map { if (it.provider == provider) transform(it) else it }) }

    private companion object {
        const val KEY_PENDING_SCAN = "pending_scan_provider"
    }
}
