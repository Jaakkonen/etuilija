package fi.jaakkonen.etuilija.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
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
) {
    fun card(provider: CardProvider): CardUiState = cards.first { it.provider == provider }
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
            cards = repository.getCardOrder().map { CardUiState(it, repository.getCardNumber(it)) }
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

    fun cancelEditing(provider: CardProvider) = updateCard(provider) { it.copy(draft = null) }

    fun save(provider: CardProvider) {
        val card = _state.value.card(provider)
        val draft = card.draft ?: return
        if (card.draftValidation != CardValidation.VALID) {
            showMessage(R.string.msg_invalid_number, kind = MessageKind.ERROR)
            return
        }
        repository.saveCardNumber(provider, draft)
        updateCard(provider) { it.copy(savedNumber = draft, draft = null) }
        showMessage(R.string.msg_card_saved, listOf(provider.displayName), MessageKind.SUCCESS)
    }

    fun delete(provider: CardProvider) {
        val previous = _state.value.card(provider).savedNumber
        if (previous.isEmpty()) return
        lastDeleted = provider to previous
        repository.clearCardNumber(provider)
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

    fun move(provider: CardProvider, offset: Int) {
        val order = _state.value.cards.map { it.provider }
        val newOrder = CardOrder.move(order, provider, offset)
        if (newOrder == order) return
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
