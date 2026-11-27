package fi.jaakkonen.etuilija.hce

/**
 * Reads the bonus application of the user's own physical S-Etukortti, so the card emulation can
 * answer a terminal with exactly what the real card answers instead of a reconstruction.
 *
 * Only the bonus application is touched; payment applications on a combined card are not selected.
 * Pure Kotlin: [transceive] is IsoDep on the device and a fake card in tests.
 */
object SBonusCardReader {
    const val KEY_SELECT = "SELECT"
    const val KEY_GPO = "GPO"
    fun recordKey(sfi: Int, record: Int) = "R$sfi.$record"

    private const val MAX_SFI = 10
    private const val MAX_RECORD = 8

    /**
     * Returns the card's replies keyed by command ([KEY_SELECT], [KEY_GPO], [recordKey]), each as
     * hex including the status word, or null if this is not an S-Etukortti with readable records.
     */
    fun read(transceive: (ByteArray) -> ByteArray): Map<String, String>? {
        val capture = LinkedHashMap<String, String>()

        val fci = send(transceive, "00A4040007${ApduProtocol.AID_S_BONUS}") ?: return null
        capture[KEY_SELECT] = fci.toHex()

        // The application may only release its records after GET PROCESSING OPTIONS.
        val pdolData = buildPdolData(Tlv.find(fci.copyOf(fci.size - 2), "9F38"))
        val gpoCommand = "80A80000" + "%02X".format(pdolData.size + 2) + "83" + "%02X".format(pdolData.size) +
            pdolData.toHex()
        send(transceive, gpoCommand)?.let { capture[KEY_GPO] = it.toHex() }

        for (sfi in 1..MAX_SFI) {
            for (record in 1..MAX_RECORD) {
                val reply = send(transceive, "00B2%02X%02X".format(record, (sfi shl 3) or 4)) ?: break
                capture[recordKey(sfi, record)] = reply.toHex()
            }
        }
        return capture.takeIf { it.keys.any { key -> key.startsWith("R") } }
    }

    /** The card number found in captured records (tag DF66, BCD, F-padded), or null. */
    fun cardNumber(capture: Map<String, String>): String? =
        capture.filterKeys { it.startsWith("R") }.values.firstNotNullOfOrNull { hex ->
            val body = hex.hexToBytes().let { it.copyOf(it.size - 2) }
            Tlv.find(body, "DF66")?.toHex()?.trimEnd('F')?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        }

    fun encode(capture: Map<String, String>): String =
        capture.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun decode(stored: String?): Map<String, String> =
        stored.orEmpty().split(';').mapNotNull { entry ->
            val (key, value) = entry.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            if (value.length >= 4 && value.length % 2 == 0 && value.all { Character.digit(it, 16) >= 0 }) key to value
            else null
        }.toMap()

    /** Sends a case 4 command; returns the reply only if it ends in 9000. Retries on 6Cxx / 61xx. */
    internal fun send(transceive: (ByteArray) -> ByteArray, commandHex: String): ByteArray? {
        var reply = transceive((commandHex + "00").hexToBytes())
        if (reply.size == 2 && reply[0] == 0x6C.toByte()) {
            reply = transceive((commandHex + "%02X".format(reply[1])).hexToBytes())
        } else if (reply.size == 2 && reply[0] == 0x61.toByte()) {
            reply = transceive(("00C00000" + "%02X".format(reply[1])).hexToBytes())
        }
        val ok = reply.size >= 2 && reply[reply.size - 2] == 0x90.toByte() && reply[reply.size - 1] == 0x00.toByte()
        return reply.takeIf { ok }
    }

    /** Fills a PDOL (tag + length list) with zeros, except the country and currency: Finland, euro. */
    private fun buildPdolData(pdol: ByteArray?): ByteArray {
        if (pdol == null) return ByteArray(0)
        var out = ByteArray(0)
        var i = 0
        while (i < pdol.size) {
            val tagLen = if ((pdol[i].toInt() and 0x1F) == 0x1F) 2 else 1
            if (i + tagLen >= pdol.size) break
            val tag = pdol.copyOfRange(i, i + tagLen).toHex()
            val len = pdol[i + tagLen].toInt() and 0xFF
            val value = when (tag) {
                "9F1A" -> "0246".hexToBytes()
                "5F2A" -> "0978".hexToBytes()
                else -> ByteArray(0)
            }
            out += value.copyOf(len)
            i += tagLen + 1
        }
        return out
    }
}

/** Minimal BER-TLV search for the short templates loyalty cards use. */
object Tlv {
    /** Depth-first search for [tagHex] in [data]; returns its value, or null. Never throws. */
    fun find(data: ByteArray, tagHex: String): ByteArray? {
        var i = 0
        while (i < data.size) {
            val first = data[i].toInt() and 0xFF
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
}
