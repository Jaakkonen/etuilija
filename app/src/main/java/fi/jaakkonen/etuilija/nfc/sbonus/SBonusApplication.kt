package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes

/**
 * The bonus application of an S-Etukortti, byte for byte as S-mobiili answers an S-market
 * terminal. Responses are hex including the status word.
 */
object SBonusApplication {
    const val AID = "A0000003790000"

    /** FCI of the application: name "BONUS", and a PDOL the terminal ignores. */
    const val FCI = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"

    /** Tag of the card number in SFI 1 record 1: BCD, padded with F nibbles. */
    const val NUMBER_TAG = "DF66"

    /** Digits the card number record can carry (9 BCD bytes). */
    const val NUMBER_DIGITS = 18

    /** SFI 3 record 1, a fixed block. */
    const val SFI3_RECORD = "7017DF741401010000000000000000000000000000000000009000"

    /**
     * SFI 1 record 1: `70 0C DF66 09 <9 BCD bytes>` + 9000. The number is right-padded with F
     * nibbles; digits beyond [NUMBER_DIGITS] cannot be represented.
     */
    fun cardNumberRecord(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }.take(NUMBER_DIGITS).padEnd(NUMBER_DIGITS, 'F')
        return "700CDF6609".hexToBytes() + digits.hexToBytes() + StatusWord.SUCCESS
    }
}
