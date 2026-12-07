package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.RecordAddress
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture

/**
 * Answers a checkout terminal for the stored cards: routes each command to the selected
 * application and handles the payment directory (PSE) the applications share.
 *
 * Platform independent; [UnifiedLoyaltyHceService] feeds it. The stored cards are read for every
 * command, so a card edited in the app is used from the next tap on.
 *
 * @param cardNumber the stored number of a card, "" when it is not set up.
 * @param sBonusCapture replies read from the user's own S-Etukortti; when present they are
 *   replayed as they are, in place of the reconstructed bonus application.
 * @param onTerminalRead called when a terminal has been handed a card number, once per card and session.
 */
class LoyaltyCardEmulator(
    private val cardNumber: (CardProvider) -> String,
    private val sBonusCapture: () -> SBonusCapture? = { null },
    private val onTerminalRead: (CardProvider) -> Unit = {},
) {
    private enum class Selection { NONE, DIRECTORY, S_BONUS, K_PLUSSA }

    private var selection = Selection.NONE

    /** Application chosen by the most recent successful SELECT in this session. */
    val selectedApplication: CardProvider?
        get() = when (selection) {
            Selection.S_BONUS -> CardProvider.S_BONUS
            Selection.K_PLUSSA -> CardProvider.K_PLUSSA
            Selection.NONE, Selection.DIRECTORY -> null
        }

    /** The card whose number was last handed to the terminal in this session, if any. */
    var terminalRead: CardProvider? = null
        private set

    fun process(apdu: ByteArray?): ByteArray {
        val command = apdu?.let(CommandApdu::parse) ?: return StatusWord.INS_NOT_SUPPORTED
        return when {
            command.isSelectByName() -> select(command.data.toHex())
            command.isSelectFile() -> StatusWord.SUCCESS
            command.isReadRecord() -> readRecord(command.sfi, command.record)
            // The bonus application's FCI asks for the terminal country code (PDOL), so a terminal
            // may follow with GET PROCESSING OPTIONS to learn where the records are.
            command.isGetProcessingOptions() ->
                if (selection == Selection.S_BONUS) sBonusProcessingOptions() else StatusWord.SUCCESS
            command.isGetChallenge() -> DUMMY_CHALLENGE + StatusWord.SUCCESS
            else -> StatusWord.SUCCESS
        }
    }

    /** The terminal went away: the next command starts a new session. */
    fun endSession() {
        selection = Selection.NONE
        terminalRead = null
    }

    /** A failed SELECT leaves the current application selected, as on a real card. */
    private fun select(aid: String): ByteArray {
        if (selection == Selection.DIRECTORY) selection = Selection.NONE
        return when {
            aid.isEmpty() -> StatusWord.FILE_NOT_FOUND
            aid.startsWith(SBonusApplication.AID, ignoreCase = true) -> {
                selection = Selection.S_BONUS
                sBonusSelect()
            }
            aid.startsWith(PlussaApplication.AID_PREFIX, ignoreCase = true) -> {
                selection = Selection.K_PLUSSA
                PlussaApplication.FCI.hexToBytes()
            }
            aid.startsWith(PaymentDirectory.PSE, ignoreCase = true) -> selectDirectory()
            else -> StatusWord.FILE_NOT_FOUND
        }
    }

    /**
     * K-Group terminals read Plussa straight from the PSE, with no further commands. With only an
     * S-Etukortti, answer like a real S-Etukortti's PSE. Either way the directory file (SFI 1)
     * then lists the bonus application.
     */
    private fun selectDirectory(): ByteArray {
        val plussa = cardNumber(CardProvider.K_PLUSSA)
        val response = when {
            plussa.isNotEmpty() -> PlussaApplication.pseResponse(plussa).also { reveal(CardProvider.K_PLUSSA) }
            cardNumber(CardProvider.S_BONUS).isNotEmpty() -> SBonusApplication.PSE_FCI.hexToBytes()
            else -> return StatusWord.FILE_NOT_FOUND
        }
        selection = Selection.DIRECTORY
        return response
    }

    private fun readRecord(sfi: Int, record: Int): ByteArray = when (selection) {
        Selection.DIRECTORY -> directoryRecord(sfi, record)
        Selection.K_PLUSSA -> plussaRecord()
        // Without a selected application, records come from the bonus application.
        Selection.S_BONUS, Selection.NONE -> sBonusRecord(sfi, record)
    }

    /** The directory file: one record naming the bonus application, as on a real S-Etukortti. */
    private fun directoryRecord(sfi: Int, record: Int): ByteArray =
        if (sfi == 1 && record == 1 && cardNumber(CardProvider.S_BONUS).isNotEmpty()) {
            SBonusApplication.DIRECTORY_RECORD.hexToBytes()
        } else {
            StatusWord.RECORD_NOT_FOUND
        }

    /** Every record of the Plussa application is the number. */
    private fun plussaRecord(): ByteArray {
        val number = cardNumber(CardProvider.K_PLUSSA)
        if (number.isEmpty()) return StatusWord.RECORD_NOT_FOUND
        reveal(CardProvider.K_PLUSSA)
        return PlussaApplication.record(number)
    }

    /**
     * The bonus application: the user's own card replayed when it has been read, otherwise
     * reconstructed from the number. An S-Group terminal reads SFI 1 from record 1 upwards until
     * "record not found", then does the same for SFI 3, so records that do not exist must say so.
     */
    private fun sBonusRecord(sfi: Int, record: Int): ByteArray {
        val capture = sBonusCapture()
        if (capture != null) {
            val response = capture.records[RecordAddress(sfi, record)] ?: return StatusWord.RECORD_NOT_FOUND
            reveal(CardProvider.S_BONUS)
            return response
        }
        val number = cardNumber(CardProvider.S_BONUS)
        if (record != 1 || number.isEmpty()) return StatusWord.RECORD_NOT_FOUND
        return when (sfi) {
            1 -> SBonusApplication.cardNumberRecord(number).also { reveal(CardProvider.S_BONUS) }
            2 -> SBonusApplication.VALIDITY_RECORD.hexToBytes()
            3 -> SBonusApplication.SFI3_RECORD.hexToBytes()
            else -> StatusWord.RECORD_NOT_FOUND
        }
    }

    private fun sBonusSelect(): ByteArray = sBonusCapture()?.select ?: SBonusApplication.FCI.hexToBytes()

    // A card that refused it is replayed refusing it too.
    private fun sBonusProcessingOptions(): ByteArray {
        val capture = sBonusCapture() ?: return SBonusApplication.PROCESSING_OPTIONS.hexToBytes()
        return capture.processingOptions ?: StatusWord.FUNCTION_NOT_SUPPORTED
    }

    private fun reveal(provider: CardProvider) {
        if (terminalRead == provider) return
        terminalRead = provider
        onTerminalRead(provider)
    }

    private companion object {
        val DUMMY_CHALLENGE = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
    }
}
