package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes

/**
 * K-Plussa over NFC. K-Group terminals read the number straight from the payment directory
 * (`SELECT 1PAY.SYS.DDF01`, see [pseResponse]); the Plussa application itself is kept for
 * terminals that select it by name.
 */
object PlussaApplication {
    /** Both forms are registered for card emulation; terminals select by this prefix. */
    const val AID = "A0000007090100"
    const val AID_PREFIX = "A00000070901"

    const val FCI = "6F188406A00000070901A50EBF0C0BDF4A089000"

    /** Tag of the card number in the directory: BCD. */
    const val NUMBER_TAG = "DF4A"

    /** Digits the record can carry (8 BCD bytes). */
    const val NUMBER_DIGITS = 16

    /** Declared length of the DF74 value in [record]. */
    private const val RECORD_PAYLOAD_LENGTH = 0x14

    /**
     * The reply to `SELECT 1PAY.SYS.DDF01`, which is the only command a K-Group terminal sends for
     * Plussa. Same bytes as the official Plussa-mobiilikortti app:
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

    /**
     * Record of the Plussa application: `70 17 DF74 14 01 <8 BCD bytes> <zero padding>` + 9000.
     * The DF74 value is always exactly 20 bytes so it matches the declared lengths.
     */
    fun record(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }.take(NUMBER_DIGITS).padEnd(NUMBER_DIGITS, '0')
        val payload = (byteArrayOf(0x01) + digits.hexToBytes()).copyOf(RECORD_PAYLOAD_LENGTH)
        return "7017DF7414".hexToBytes() + payload + StatusWord.SUCCESS
    }
}
