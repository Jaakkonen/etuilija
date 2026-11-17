package fi.jaakkonen.etuilija.hce

object ByteArrayExt {
    fun ByteArray.toHex(): String {
        return joinToString("") { "%02X".format(it) }
    }
}
