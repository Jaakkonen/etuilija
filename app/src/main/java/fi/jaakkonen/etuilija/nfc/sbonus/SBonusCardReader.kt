package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.responseData
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/**
 * Reads the S-Etukortti number from the bonus application of a physical card.
 *
 * Only the bonus application is touched; payment applications on a combined card are not selected.
 */
object SBonusCardReader {
    private const val MAX_SFI = 10
    private const val MAX_RECORD = 8

    /** What a Finnish terminal puts in the PDOL: country Finland, currency euro. */
    private val TERMINAL_DATA = mapOf("9F1A" to "0246".hexToBytes(), "5F2A" to "0978".hexToBytes())

    /** Returns the S-Etukortti number as digits, or null if the card does not carry one. */
    fun read(card: CardChannel): String? {
        val select = card.exchange(CommandApdu.selectByName(SBonusApplication.AID)) ?: return null

        // The application may only release its records after GET PROCESSING OPTIONS.
        val pdol = Tlv.find(select.responseData(), "9F38")
        val pdolData = pdol?.let { Tlv.fillDol(it, TERMINAL_DATA) } ?: ByteArray(0)
        card.exchange(CommandApdu.getProcessingOptions(pdolData))

        for (sfi in 1..MAX_SFI) {
            for (record in 1..MAX_RECORD) {
                val response = card.exchange(CommandApdu.readRecord(sfi, record)) ?: break
                number(response)?.let { return it }
            }
        }
        return null
    }

    private fun number(response: ByteArray): String? =
        Tlv.find(response.responseData(), SBonusApplication.NUMBER_TAG)?.toHex()
            ?.trimEnd('F')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
}
