package fi.jaakkonen.etuilija.ui

import androidx.annotation.StringRes
import fi.jaakkonen.etuilija.card.CardNumbers
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.card.CardValidation
import fi.jaakkonen.etuilija.nfc.NfcStatus

/** A card as stored; [number] is "" when it is not set up. */
data class SavedCard(val provider: CardProvider, val number: String) {
    val isConfigured: Boolean get() = number.isNotEmpty()
}

/** The card being added or edited in the editor sheet. */
data class CardEditor(
    val provider: CardProvider,
    val savedNumber: String,
    val draft: String,
    val isScanning: Boolean = false,
    /** Waiting for the user to hold the physical card against the phone. */
    val isReadingCard: Boolean = false,
) {
    val validation: CardValidation get() = CardNumbers.check(provider, draft)
    val canSave: Boolean get() = validation == CardValidation.VALID && draft != savedNumber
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
    /** Every provider, in the user's order. */
    val cards: List<SavedCard>,
    val editor: CardEditor? = null,
    /** The emulation replays replies read from the user's own S-Etukortti. */
    val hasSBonusCapture: Boolean = false,
    val nfcStatus: NfcStatus = NfcStatus.READY,
    val showLidlQr: Boolean = false,
    val message: UserMessage? = null,
) {
    fun card(provider: CardProvider): SavedCard = cards.first { it.provider == provider }
    /** Cards shown as full card faces, in the user's order. */
    val configuredCards: List<SavedCard> get() = cards.filter { it.isConfigured }
    /** Cards not set up yet, offered as compact "add" tiles. */
    val unconfiguredCards: List<SavedCard> get() = cards.filterNot { it.isConfigured }
    val hasNfcCard: Boolean get() = cards.any { it.provider.usesNfc && it.isConfigured }
    /** Which physical card the phone should be reading right now, if any. */
    val cardReadRequest: CardProvider? get() = editor?.takeIf { it.isReadingCard }?.provider
}

enum class ScanSource { CAMERA, GALLERY }
