package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes

/** K-Plussa over NFC: K-Group terminals read the number straight from `SELECT 1PAY.SYS.DDF01`. */
object PlussaApplication {
    /** Tag of the card number in the directory: BCD. */
    const val NUMBER_TAG = "DF4A"

    /** Digits the reply can carry (8 BCD bytes). */
    const val NUMBER_DIGITS = 16

    /**
     * The reply to `SELECT 1PAY.SYS.DDF01`, the same bytes as the official Plussa-mobiilikortti app:
     * `6F { 84 <PSE name>, A5 { 88 01 01, 5F2D "fi", 9F11 01 01, BF0C { DF02 0246, DF47 800101,
     * DF4A <card number, BCD> } } }` + 9000. An odd digit count is left-padded with a zero nibble.
     */
    fun pseResponse(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }.take(NUMBER_DIGITS)
        val number = digits.padStart(digits.length + digits.length % 2, '0').hexToBytes()
        val discretionary = Tlv.encode("BF0C", "DF02020246DF4703800101".hexToBytes() + Tlv.encode(NUMBER_TAG, number))
        val proprietary = Tlv.encode("A5", "8801015F2D0266699F110101".hexToBytes() + discretionary)
        return Tlv.encode("6F", Tlv.encode("84", PaymentDirectory.PSE.hexToBytes()) + proprietary) + StatusWord.SUCCESS
    }
}
