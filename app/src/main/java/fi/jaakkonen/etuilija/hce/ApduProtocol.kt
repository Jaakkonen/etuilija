package fi.jaakkonen.etuilija.hce

object ApduProtocol {
    // Standard ISO 7816-4 Status Words
    val SW_SUCCESS = byteArrayOf(0x90.toByte(), 0x00.toByte())
    val SW_APP_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())
    val SW_RECORD_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x83.toByte())
    val SW_FUNC_NOT_SUPPORTED = byteArrayOf(0x6A.toByte(), 0x81.toByte())
    val SW_CLA_NOT_SUPPORTED = byteArrayOf(0x6E.toByte(), 0x00.toByte())
    val SW_UNKNOWN_COMMAND = byteArrayOf(0x6D.toByte(), 0x00.toByte())

    // Application Identifiers (AIDs)
    const val AID_S_BONUS = "A0000003790000"
    const val AID_K_PLUSSA_FULL = "A0000007090100"
    const val AID_K_PLUSSA_SHORT = "A00000070901"
    const val AID_PPSE = "325041592E5359532E4444463031" // 2PAY.SYS.DDF01
    const val AID_PSE = "315041592E5359532E4444463031"  // 1PAY.SYS.DDF01

    // FCI SELECT responses:
    // PPSE Directory response advertising S-Bonus
    const val PPSE_RESPONSE_HEX = "6F31840E325041592E5359532E4444463031A51F5F2D046669656EBF0C1561134F07A00000037900005005424F4E55538701039000"
    // PSE (legacy contact/contactless directory)
    const val PSE_RESPONSE_HEX = "6F37840E315041592E5359532E4444463031A5258801015F2D0266699F110101BF0C16DF02020246DF4703800101DF4A089000"
    // S-Bonus Application FCI response:
    const val S_BONUS_FCI_RESPONSE_HEX = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"
    // K-Plussa Application FCI response:
    const val K_PLUSSA_FCI_RESPONSE_HEX = "6F188406A00000070901A50EBF0C0BDF4A089000"

    // SFI record responses:
    // SFI 1 (00 B2 01 0C 00): Expiration and metadata
    const val SFI1_RESPONSE_HEX = "700ADF700100DF71039912319000"

    fun isSelectAidCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xA4.toByte() &&
                apdu[2] == 0x04.toByte() &&
                apdu[3] == 0x00.toByte()
    }

    fun isSelectFileCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xA4.toByte() &&
                apdu[2] == 0x00.toByte() &&
                apdu[3] == 0x00.toByte()
    }

    fun isReadRecordCommand(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0xB2.toByte()
    }

    fun isGetProcessingOptions(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x80.toByte() &&
                apdu[1] == 0xA8.toByte()
    }

    fun isGetChallenge(apdu: ByteArray): Boolean {
        return apdu.size >= 4 &&
                apdu[0] == 0x00.toByte() &&
                apdu[1] == 0x84.toByte()
    }

    fun extractAidHex(apdu: ByteArray): String {
        if (apdu.size < 5) return ""
        val lc = apdu[4].toInt() and 0xFF
        if (apdu.size < 5 + lc) return ""
        return apdu.copyOfRange(5, 5 + lc).toHex()
    }

    fun buildSfi2CardRecord(cardNumber: String): ByteArray {
        val cleanNumber = cardNumber.filter { it.isDigit() }
        // Format to 18 digits with right-padding or leading prefix if needed
        val paddedNumber = cleanNumber.padEnd(18, 'F')
        val bcdBytes = hexToBytes(paddedNumber.take(18))

        // EMV record tag 70, length 0C, DF66 length 09 + 9 BCD bytes
        val header = hexToBytes("700CDF6609")
        return header + bcdBytes + SW_SUCCESS
    }

    fun buildRawPlussaResponse(cardNumber: String): ByteArray {
        val cleanNumber = cardNumber.filter { it.isDigit() }
        // K-Plussa response: return ASCII track or TLV response
        val padded = cleanNumber.padEnd(16, '0')
        val bcdBytes = hexToBytes(padded)
        val header = hexToBytes("7017DF7414")
        val payload = byteArrayOf(0x01) + bcdBytes + ByteArray(10) { 0x00 }
        return header + payload.take(20).toByteArray() + SW_SUCCESS
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "").uppercase()
        val len = clean.length
        val result = ByteArray(len / 2)
        for (i in 0 until len step 2) {
            result[i / 2] = ((Character.digit(clean[i], 16) shl 4) +
                    Character.digit(clean[i + 1], 16)).toByte()
        }
        return result
    }

    fun ByteArray.toHex(): String {
        return joinToString("") { "%02X".format(it) }
    }
}
