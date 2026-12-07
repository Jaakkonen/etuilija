package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.responseData

/**
 * Reads the bonus application of the user's own physical S-Etukortti, so the card emulation can
 * answer a terminal with exactly what the real card answers.
 *
 * Only the bonus application is touched; payment applications on a combined card are not selected.
 */
object SBonusCardReader {
    private const val MAX_SFI = 10
    private const val MAX_RECORD = 8

    /** What a Finnish terminal puts in the PDOL: country Finland, currency euro. */
    private val TERMINAL_DATA = mapOf("9F1A" to "0246".hexToBytes(), "5F2A" to "0978".hexToBytes())

    /** Returns the card's replies, or null if this is not an S-Etukortti with readable records. */
    fun read(card: CardChannel): SBonusCapture? {
        val select = card.exchange(CommandApdu.selectByName(SBonusApplication.AID)) ?: return null

        // The application may only release its records after GET PROCESSING OPTIONS.
        val pdol = Tlv.find(select.responseData(), "9F38")
        val pdolData = pdol?.let { Tlv.fillDol(it, TERMINAL_DATA) } ?: ByteArray(0)
        val processingOptions = card.exchange(CommandApdu.getProcessingOptions(pdolData))

        val records = LinkedHashMap<RecordAddress, ByteArray>()
        for (sfi in 1..MAX_SFI) {
            for (record in 1..MAX_RECORD) {
                records[RecordAddress(sfi, record)] = card.exchange(CommandApdu.readRecord(sfi, record)) ?: break
            }
        }
        if (records.isEmpty()) return null
        return SBonusCapture(select, processingOptions, records)
    }
}
