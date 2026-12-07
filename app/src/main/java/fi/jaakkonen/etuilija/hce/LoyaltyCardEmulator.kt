package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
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
                if (selection == Selection.S_BONUS) sBonus().processingOptions() else StatusWord.SUCCESS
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
                sBonus().select()
            }
            aid.startsWith(PlussaApplication.AID_PREFIX, ignoreCase = true) -> {
                selection = Selection.K_PLUSSA
                plussa().select()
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

    private fun readRecord(sfi: Int, record: Int): ByteArray {
        val reply = when (selection) {
            Selection.DIRECTORY -> directoryRecord(sfi, record)
            Selection.K_PLUSSA -> plussa().readRecord(sfi, record)
            // Without a selected application, records come from the bonus application.
            Selection.S_BONUS, Selection.NONE -> sBonus().readRecord(sfi, record)
        }
        reply.reveals?.let(::reveal)
        return reply.bytes
    }

    /** The directory file: one record naming the bonus application, as on a real S-Etukortti. */
    private fun directoryRecord(sfi: Int, record: Int): Reply =
        if (sfi == 1 && record == 1 && cardNumber(CardProvider.S_BONUS).isNotEmpty()) {
            Reply(SBonusApplication.DIRECTORY_RECORD.hexToBytes())
        } else {
            Reply(StatusWord.RECORD_NOT_FOUND)
        }

    private fun sBonus(): EmulatedApplication =
        sBonusCapture()?.let(::SBonusReplay) ?: SBonusEmulation(cardNumber(CardProvider.S_BONUS))

    private fun plussa(): EmulatedApplication = PlussaEmulation(cardNumber(CardProvider.K_PLUSSA))

    private fun reveal(provider: CardProvider) {
        if (terminalRead == provider) return
        terminalRead = provider
        onTerminalRead(provider)
    }

    private companion object {
        val DUMMY_CHALLENGE = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
    }
}
