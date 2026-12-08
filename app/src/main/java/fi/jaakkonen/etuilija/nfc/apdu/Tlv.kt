package fi.jaakkonen.etuilija.nfc.apdu

/** Minimal BER-TLV, enough for the short templates loyalty cards use. */
object Tlv {

    /** Depth-first search for [tagHex] in [data]; returns its value, or null. Never throws. */
    fun find(data: ByteArray, tagHex: String): ByteArray? {
        var i = 0
        while (i < data.size) {
            val first = data[i].toInt() and 0xFF
            // Padding between objects.
            if (first == 0x00 || first == 0xFF) { i++; continue }
            val tagLen = if ((first and 0x1F) == 0x1F) 2 else 1
            if (i + tagLen >= data.size) return null
            var len = data[i + tagLen].toInt() and 0xFF
            var start = i + tagLen + 1
            if (len == 0x81) {
                if (start >= data.size) return null
                len = data[start].toInt() and 0xFF
                start++
            } else if (len > 0x81) return null
            if (start + len > data.size) return null
            val value = data.copyOfRange(start, start + len)
            if (data.copyOfRange(i, i + tagLen).toHex() == tagHex.uppercase()) return value
            if ((first and 0x20) != 0) find(value, tagHex)?.let { return it }
            i = start + len
        }
        return null
    }

    /** Encodes one object with a single-byte length, so [value] must be shorter than 128 bytes. */
    fun encode(tagHex: String, value: ByteArray): ByteArray {
        require(value.size < 0x80) { "TLV value too long: ${value.size}" }
        return tagHex.hexToBytes() + value.size.toByte() + value
    }
}
