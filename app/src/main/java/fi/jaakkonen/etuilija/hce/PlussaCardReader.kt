package fi.jaakkonen.etuilija.hce

/**
 * Reads the K-Plussa number from a contactless card (or from a phone running the official
 * Plussa-mobiilikortti app), so it does not have to be typed.
 *
 * The number sits in tag DF4A of the payment directory, the same place the emulation puts it.
 * Only the directories are read; payment applications are never selected.
 */
object PlussaCardReader {
    private const val MAX_RECORD = 4

    /** Returns the Plussa number as digits, or null if the card does not carry one. */
    fun read(transceive: (ByteArray) -> ByteArray): String? {
        for (directory in listOf(ApduProtocol.AID_PSE, ApduProtocol.AID_PPSE)) {
            val fci = SBonusCardReader.send(transceive, "00A404000E$directory") ?: continue
            number(fci)?.let { return it }
            for (record in 1..MAX_RECORD) {
                val reply = SBonusCardReader.send(transceive, "00B2%02X0C".format(record)) ?: break
                number(reply)?.let { return it }
            }
        }
        return null
    }

    private fun number(reply: ByteArray): String? =
        Tlv.find(reply.copyOf(reply.size - 2), "DF4A")?.toHex()
            ?.trimEnd('F')?.trimStart('0')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
}
