package fi.jaakkonen.etuilija.nfc.apdu

fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it) }

/**
 * Decodes a hex string (spaces ignored). Throws [IllegalArgumentException] on odd length or
 * non-hex characters instead of failing with an index error or silently producing garbage.
 */
fun String.hexToBytes(): ByteArray {
    val clean = replace(" ", "")
    require(clean.length % 2 == 0) { "Hex string must have an even length: ${clean.length}" }
    return ByteArray(clean.length / 2) { i ->
        val hi = Character.digit(clean[2 * i], 16)
        val lo = Character.digit(clean[2 * i + 1], 16)
        require(hi >= 0 && lo >= 0) { "Invalid hex character at ${2 * i}" }
        ((hi shl 4) or lo).toByte()
    }
}
