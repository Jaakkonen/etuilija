package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes

/**
 * The bonus application of an S-Etukortti, byte for byte as a real card and S-mobiili answer
 * (seen at an S-market terminal). Responses are hex including the status word.
 */
object SBonusApplication {
    const val AID = "A0000003790000"

    /** FCI of the application: name "BONUS", and a PDOL asking for the terminal country code. */
    const val FCI = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"

    /**
     * GET PROCESSING OPTIONS: format 1 (tag 80), AIP 0000, AFL = SFI 1 record 1 and SFI 2 record 1.
     * S-Group terminals have not been seen sending it.
     */
    const val PROCESSING_OPTIONS = "800A000008010100100101009000"

    /** Tag of the card number in SFI 1 record 1: BCD, padded with F nibbles. */
    const val NUMBER_TAG = "DF66"

    /** Digits the card number record can carry (9 BCD bytes). */
    const val NUMBER_DIGITS = 18

    // Each file has exactly one record; the terminal reads record 2 to find the end.
    // SFI 1 record 1 is the card number, see [cardNumberRecord].
    const val VALIDITY_RECORD = "700ADF700100DF71039912319000"  // SFI 2
    const val SFI3_RECORD = "7017DF741401010000000000000000000000000000000000009000"

    /**
     * PSE FCI of a real S-Etukortti (contact interface): directory in SFI 1, languages "fien",
     * Finnish proprietary data DF02 = 0246 (Finland) and DF47.
     */
    const val PSE_FCI = "6F2A840E315041592E5359532E4444463031A5188801015F2D046669656EBF0C0BDF02020246DF47037502229000"

    /** Directory record of a real card, reduced to the bonus application: 70 { 61 { 4F <AID>, 50 "BONUS" } }. */
    const val DIRECTORY_RECORD = "701261104F07A00000037900005005424F4E55539000"

    /**
     * SFI 1 record 1: `70 0C DF66 09 <9 BCD bytes>` + 9000. The number is right-padded with F
     * nibbles; digits beyond [NUMBER_DIGITS] cannot be represented.
     */
    fun cardNumberRecord(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }.take(NUMBER_DIGITS).padEnd(NUMBER_DIGITS, 'F')
        return "700CDF6609".hexToBytes() + digits.hexToBytes() + StatusWord.SUCCESS
    }
}
