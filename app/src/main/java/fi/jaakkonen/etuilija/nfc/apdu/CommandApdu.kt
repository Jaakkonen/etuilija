package fi.jaakkonen.etuilija.nfc.apdu

/**
 * An ISO 7816-4 command with short lengths. Used both ways: the card emulation parses what a
 * terminal sends, and the card readers build what they send to a physical card.
 */
class CommandApdu(
    val cla: Int,
    val ins: Int,
    val p1: Int,
    val p2: Int,
    val data: ByteArray = ByteArray(0),
    /** Expected response length; null for none, 0 for "up to 256 bytes". */
    val le: Int? = null,
) {
    fun withLe(le: Int) = CommandApdu(cla, ins, p1, p2, data, le)

    fun toBytes(): ByteArray {
        val header = byteArrayOf(cla.toByte(), ins.toByte(), p1.toByte(), p2.toByte())
        val body = if (data.isEmpty()) ByteArray(0) else byteArrayOf(data.size.toByte()) + data
        return header + body + (le?.let { byteArrayOf(it.toByte()) } ?: ByteArray(0))
    }

    fun isSelectByName() = cla == 0x00 && ins == 0xA4 && p1 == 0x04 && p2 == 0x00
    fun isSelectFile() = cla == 0x00 && ins == 0xA4 && p1 == 0x00 && p2 == 0x00
    fun isReadRecord() = cla == 0x00 && ins == 0xB2
    fun isGetProcessingOptions() = cla == 0x80 && ins == 0xA8
    fun isGetChallenge() = cla == 0x00 && ins == 0x84

    /** The record number of a READ RECORD. */
    val record: Int get() = p1

    /** The short file identifier of a READ RECORD. */
    val sfi: Int get() = p2 ushr 3

    companion object {
        /**
         * Parses a command; null when it is shorter than a header. A body that does not match its
         * declared length is read as no data, so a truncated SELECT selects nothing.
         */
        fun parse(bytes: ByteArray): CommandApdu? {
            if (bytes.size < 4) return null
            val lc = if (bytes.size > 4) bytes[4].toInt() and 0xFF else 0
            val data = if (lc > 0 && bytes.size >= 5 + lc) bytes.copyOfRange(5, 5 + lc) else ByteArray(0)
            return CommandApdu(
                cla = bytes[0].toInt() and 0xFF,
                ins = bytes[1].toInt() and 0xFF,
                p1 = bytes[2].toInt() and 0xFF,
                p2 = bytes[3].toInt() and 0xFF,
                data = data,
            )
        }

        fun selectByName(nameHex: String) = CommandApdu(0x00, 0xA4, 0x04, 0x00, nameHex.hexToBytes(), le = 0)

        fun readRecord(sfi: Int, record: Int) = CommandApdu(0x00, 0xB2, record, (sfi shl 3) or 0x04, le = 0)

        fun getProcessingOptions(pdolData: ByteArray) =
            CommandApdu(0x80, 0xA8, 0x00, 0x00, Tlv.encode("83", pdolData), le = 0)

        fun getResponse(length: Int) = CommandApdu(0x00, 0xC0, 0x00, 0x00, le = length)
    }
}
