package fi.jaakkonen.etuilija.nfc.apdu

/** ISO 7816-4 status words, as the two trailing bytes of a response. */
object StatusWord {
    val SUCCESS = sw(0x90, 0x00)
    val FUNCTION_NOT_SUPPORTED = sw(0x6A, 0x81)
    val FILE_NOT_FOUND = sw(0x6A, 0x82)
    val RECORD_NOT_FOUND = sw(0x6A, 0x83)
    val INS_NOT_SUPPORTED = sw(0x6D, 0x00)
    /** "No precise diagnosis": the command could not be processed. */
    val UNKNOWN_ERROR = sw(0x6F, 0x00)

    /** True if [response] ends in 9000. */
    fun isSuccess(response: ByteArray): Boolean =
        response.size >= 2 && response[response.size - 2] == 0x90.toByte() && response[response.size - 1] == 0x00.toByte()

    private fun sw(sw1: Int, sw2: Int) = byteArrayOf(sw1.toByte(), sw2.toByte())
}

/** The response without its status word. */
fun ByteArray.responseData(): ByteArray = copyOf((size - 2).coerceAtLeast(0))
