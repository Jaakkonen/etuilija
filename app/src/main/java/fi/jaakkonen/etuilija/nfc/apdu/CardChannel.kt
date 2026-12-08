package fi.jaakkonen.etuilija.nfc.apdu

/** A connection to a physical card: IsoDep on the device, a fake card in tests. */
fun interface CardChannel {
    fun transceive(command: ByteArray): ByteArray

    /** Sends [command] and returns the full response (including 9000), or null if the card refused it. */
    fun exchange(command: CommandApdu): ByteArray? = transceive(command.toBytes()).takeIf(StatusWord::isSuccess)
}
