package fi.jaakkonen.etuilija.nfc.apdu

/** A connection to a physical card: IsoDep on the device, a fake card in tests. */
fun interface CardChannel {
    fun transceive(command: ByteArray): ByteArray

    /**
     * Sends [command] and returns the full response (including 9000), or null if the card refused
     * it. Follows "wrong length, use xx" (6Cxx) and "xx bytes available" (61xx) as cards expect.
     */
    fun exchange(command: CommandApdu): ByteArray? {
        var response = transceive(command.toBytes())
        if (response.size == 2 && response[0] == 0x6C.toByte()) {
            response = transceive(command.withLe(response[1].toInt() and 0xFF).toBytes())
        } else if (response.size == 2 && response[0] == 0x61.toByte()) {
            response = transceive(CommandApdu.getResponse(response[1].toInt() and 0xFF).toBytes())
        }
        return response.takeIf(StatusWord::isSuccess)
    }
}
