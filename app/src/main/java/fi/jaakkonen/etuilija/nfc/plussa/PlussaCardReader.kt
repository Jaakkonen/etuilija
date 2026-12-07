package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.responseData
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/**
 * Reads the K-Plussa number from a contactless card (or from a phone running the official
 * Plussa-mobiilikortti app), so it does not have to be typed.
 *
 * The number sits in the payment directory, the same place the emulation puts it. Only the
 * directories are read; payment applications are never selected.
 */
object PlussaCardReader {
    private const val MAX_RECORD = 4

    /** Returns the Plussa number as digits, or null if the card does not carry one. */
    fun read(card: CardChannel): String? {
        for (directory in listOf(PaymentDirectory.PSE, PaymentDirectory.PPSE)) {
            val fci = card.exchange(CommandApdu.selectByName(directory)) ?: continue
            number(fci)?.let { return it }
            for (record in 1..MAX_RECORD) {
                val response = card.exchange(CommandApdu.readRecord(sfi = 1, record = record)) ?: break
                number(response)?.let { return it }
            }
        }
        return null
    }

    private fun number(response: ByteArray): String? =
        Tlv.find(response.responseData(), PlussaApplication.NUMBER_TAG)?.toHex()
            ?.trimEnd('F')?.trimStart('0')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
}
