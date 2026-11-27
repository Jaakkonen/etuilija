package fi.jaakkonen.etuilija.hce

object ApduProtocol {
    // Standard ISO 7816-4 Status Words
    val SW_SUCCESS = byteArrayOf(0x90.toByte(), 0x00.toByte())
    val SW_APP_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())
    val SW_RECORD_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x83.toByte())
    val SW_FUNC_NOT_SUPPORTED = byteArrayOf(0x6A.toByte(), 0x81.toByte())
    val SW_CLA_NOT_SUPPORTED = byteArrayOf(0x6E.toByte(), 0x00.toByte())
    val SW_UNKNOWN_COMMAND = byteArrayOf(0x6D.toByte(), 0x00.toByte())
    /** "No precise diagnosis" – returned if processing fails unexpectedly. */
    val SW_INTERNAL_ERROR = byteArrayOf(0x6F.toByte(), 0x00.toByte())

    // Application Identifiers (AIDs)
    const val AID_S_BONUS = "A0000003790000"
    const val AID_K_PLUSSA_FULL = "A0000007090100"
    const val AID_K_PLUSSA_SHORT = "A00000070901"
    const val AID_PPSE = "325041592E5359532E4444463031" // 2PAY.SYS.DDF01
    const val AID_PSE = "315041592E5359532E4444463031"  // 1PAY.SYS.DDF01

    // FCI SELECT responses:
    // S-Bonus Application FCI response (same bytes as a real card and as S-mobiili):
    const val S_BONUS_FCI_RESPONSE_HEX = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"
    // K-Plussa Application FCI response:
    const val K_PLUSSA_FCI_RESPONSE_HEX = "6F188406A00000070901A50EBF0C0BDF4A089000"

    // PSE FCI of a real S-Etukortti (contact interface): directory in SFI 1, languages "fien",
    // Finnish proprietary data DF02 = 0246 (Finland) and DF47.
    const val S_BONUS_PSE_FCI_RESPONSE_HEX = "6F2A840E315041592E5359532E4444463031A5188801015F2D046669656EBF0C0BDF02020246DF47037502229000"
    // Directory record of a real S-Etukortti, reduced to its bonus application entry:
    // 70 { 61 { 4F A0000003790000, 50 "BONUS" } }
    const val S_BONUS_DIRECTORY_RECORD_HEX = "701261104F07A00000037900005005424F4E55539000"
    // GET PROCESSING OPTIONS for the bonus application: format 1 (tag 80), AIP 0000,
    // AFL = SFI 1 record 1 and SFI 2 record 1. S-Group terminals have not been seen sending it.
    const val S_BONUS_GPO_RESPONSE_HEX = "800A000008010100100101009000"

    // Records of the bonus application, laid out as on a real S-Etukortti and in S-mobiili
    // (seen at an S-market terminal): SFI 1 record 1 is the card number (see
    // [buildSBonusCardRecord]), SFI 2 record 1 the validity, SFI 3 record 1 a fixed block.
    // Every file has exactly one record; the terminal reads record 2 to find the end.
    const val S_BONUS_VALIDITY_RECORD_HEX = "700ADF700100DF71039912319000"
    const val S_BONUS_SFI3_RECORD_HEX = "7017DF741401010000000000000000000000000000000000009000"

    /** Number of BCD digits carried by the S-Bonus card number record (9 bytes). */
    const val S_BONUS_RECORD_DIGITS = 18
    /** Number of BCD digits carried by the K-Plussa record (8 bytes). */
    const val K_PLUSSA_RECORD_DIGITS = 16
    /** Declared length of the K-Plussa DF74 value (0x14). */
    private const val K_PLUSSA_PAYLOAD_LENGTH = 0x14

    fun isSelectAidCommand(apdu: ByteArray): Boolean = apdu.matches(0x00, 0xA4, 0x04, 0x00)

    fun isSelectFileCommand(apdu: ByteArray): Boolean = apdu.matches(0x00, 0xA4, 0x00, 0x00)

    fun isReadRecordCommand(apdu: ByteArray): Boolean = apdu.matches(0x00, 0xB2)

    fun isGetProcessingOptions(apdu: ByteArray): Boolean = apdu.matches(0x80, 0xA8)

    fun isGetChallenge(apdu: ByteArray): Boolean = apdu.matches(0x00, 0x84)

    private fun ByteArray.matches(vararg header: Int): Boolean =
        size >= 4 && header.indices.all { this[it] == header[it].toByte() }

    /** Returns the AID carried in a SELECT command, or "" if the command is truncated. */
    fun extractAidHex(apdu: ByteArray): String {
        if (apdu.size < 5) return ""
        val lc = apdu[4].toInt() and 0xFF
        if (lc == 0 || apdu.size < 5 + lc) return ""
        return apdu.copyOfRange(5, 5 + lc).toHex()
    }

    /**
     * S-Bonus card number record (SFI 1, record 1): `70 0C DF66 09 <9 BCD bytes>` + 9000.
     * The number is right-padded with 0xF nibbles; digits beyond 18 cannot be represented.
     */
    fun buildSBonusCardRecord(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }
            .take(S_BONUS_RECORD_DIGITS)
            .padEnd(S_BONUS_RECORD_DIGITS, 'F')
        return "700CDF6609".hexToBytes() + digits.hexToBytes() + SW_SUCCESS
    }

    /**
     * K-Plussa record: `70 17 DF74 14 01 <8 BCD bytes> <zero padding>` + 9000.
     * The DF74 value is always exactly 20 bytes so it matches the declared TLV lengths.
     */
    fun buildRawPlussaResponse(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }
            .take(K_PLUSSA_RECORD_DIGITS)
            .padEnd(K_PLUSSA_RECORD_DIGITS, '0')
        val payload = (byteArrayOf(0x01) + digits.hexToBytes()).copyOf(K_PLUSSA_PAYLOAD_LENGTH)
        return "7017DF7414".hexToBytes() + payload + SW_SUCCESS
    }

    /**
     * K-Plussa PSE directory: the reply to `SELECT 1PAY.SYS.DDF01`, which is the only command a
     * K-Group terminal sends for Plussa. Same bytes as the official Plussa-mobiilikortti app:
     * `6F { 84 <PSE name>, A5 { 88 01 01, 5F2D "fi", 9F11 01 01, BF0C { DF02 0246, DF47 800101,
     * DF4A <card number, BCD> } } }` + 9000. An odd digit count is left-padded with a zero nibble.
     */
    fun buildPlussaPseResponse(cardNumber: String): ByteArray {
        val digits = cardNumber.filter { it in '0'..'9' }.take(K_PLUSSA_RECORD_DIGITS)
        val number = digits.padStart(digits.length + digits.length % 2, '0').hexToBytes()
        val discretionary = tlv("BF0C", "DF02020246DF4703800101".hexToBytes() + tlv("DF4A", number))
        val proprietary = tlv("A5", "8801015F2D0266699F110101".hexToBytes() + discretionary)
        return tlv("6F", tlv("84", AID_PSE.hexToBytes()) + proprietary) + SW_SUCCESS
    }

    /** BER-TLV with a single-byte length, enough for the short templates used here. */
    private fun tlv(tagHex: String, value: ByteArray): ByteArray {
        require(value.size < 0x80) { "TLV value too long: ${value.size}" }
        return tagHex.hexToBytes() + value.size.toByte() + value
    }

    fun hexToBytes(hex: String): ByteArray = hex.hexToBytes()
}
