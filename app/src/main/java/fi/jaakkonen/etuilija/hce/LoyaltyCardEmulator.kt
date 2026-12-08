package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication

/**
 * Answers a checkout terminal for the stored cards. Platform independent; [UnifiedLoyaltyHceService]
 * feeds it. The stored cards are read for every command, so an edit applies from the next tap on.
 *
 * - K-Group terminals send only `SELECT 1PAY.SYS.DDF01` and take the Plussa number from the reply.
 * - S-Group terminals select the bonus application by name, then read SFI 1 and SFI 3 from
 *   record 1 until "record not found".
 *
 * @param cardNumber the stored number of a card, "" when it is not set up.
 * @param onTerminalRead called when a terminal has been handed a card number, once per card and session.
 */
class LoyaltyCardEmulator(
    private val cardNumber: (CardProvider) -> String,
    private val onTerminalRead: (CardProvider) -> Unit = {},
) {
    private var sBonusSelected = false
    private var terminalRead: CardProvider? = null

    fun process(apdu: ByteArray?): ByteArray {
        val command = apdu?.let(CommandApdu::parse) ?: return StatusWord.INS_NOT_SUPPORTED
        return when {
            command.isSelectByName() -> select(command.data.toHex())
            command.isReadRecord() && sBonusSelected -> sBonusRecord(command.sfi, command.record)
            command.isReadRecord() -> StatusWord.RECORD_NOT_FOUND
            else -> StatusWord.INS_NOT_SUPPORTED
        }
    }

    /** The terminal went away: the next command starts a new session. */
    fun endSession() {
        sBonusSelected = false
        terminalRead = null
    }

    private fun select(aid: String): ByteArray = when {
        aid.equals(SBonusApplication.AID, ignoreCase = true) && cardNumber(CardProvider.S_BONUS).isNotEmpty() -> {
            sBonusSelected = true
            SBonusApplication.FCI.hexToBytes()
        }
        aid.equals(PaymentDirectory.PSE, ignoreCase = true) && cardNumber(CardProvider.K_PLUSSA).isNotEmpty() -> {
            reveal(CardProvider.K_PLUSSA)
            PlussaApplication.pseResponse(cardNumber(CardProvider.K_PLUSSA))
        }
        else -> StatusWord.FILE_NOT_FOUND
    }

    /** The bonus application, reconstructed from the stored number: one record in SFI 1 and SFI 3. */
    private fun sBonusRecord(sfi: Int, record: Int): ByteArray {
        val number = cardNumber(CardProvider.S_BONUS)
        if (record != 1 || number.isEmpty()) return StatusWord.RECORD_NOT_FOUND
        return when (sfi) {
            1 -> SBonusApplication.cardNumberRecord(number).also { reveal(CardProvider.S_BONUS) }
            3 -> SBonusApplication.SFI3_RECORD.hexToBytes()
            else -> StatusWord.RECORD_NOT_FOUND
        }
    }

    private fun reveal(provider: CardProvider) {
        if (terminalRead == provider) return
        terminalRead = provider
        onTerminalRead(provider)
    }
}
