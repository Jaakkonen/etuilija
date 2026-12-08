package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.responseData
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/**
 * Reads the K-Plussa number from a phone running Plussa-mobiilikortti (or Etuilija) the way a
 * K-Group terminal does: one `SELECT 1PAY.SYS.DDF01`. Plastic Plussa cards have no chip.
 */
object PlussaCardReader {
    /** Returns the Plussa number as digits, or null if the phone does not offer one. */
    fun read(card: CardChannel): String? {
        val fci = card.exchange(CommandApdu.selectByName(PaymentDirectory.PSE)) ?: return null
        return Tlv.find(fci.responseData(), PlussaApplication.NUMBER_TAG)?.toHex()
            ?.trimStart('0')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    }
}
