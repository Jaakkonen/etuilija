package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/** A physical S-Etukortti whose replies deliberately differ from Etuilija's reconstructed ones. */
class FakeSEtukortti(
    private val fci: String = "6F188407A0000003790000A50D5005424F4E55539F38039F1A029000",
    private val processingOptions: String? = "8006008010010200" + "9000",
    private val records: Map<Pair<Int, Int>, String> = mapOf(
        (2 to 1) to "700EDF6609600407123456789012DF7201059000",
        (2 to 2) to "7005DF73020102" + "9000",
    ),
) : CardChannel {
    val commands = mutableListOf<String>()

    override fun transceive(command: ByteArray): ByteArray {
        val hex = command.toHex()
        commands += hex
        return when {
            hex.startsWith("00A4040007A0000003790000") -> fci
            hex.startsWith("00A40400") -> "6A82"
            hex.startsWith("80A8") -> processingOptions ?: "6D00"
            hex.startsWith("00B2") -> {
                val record = command[2].toInt() and 0xFF
                val sfi = (command[3].toInt() and 0xFF) ushr 3
                records[sfi to record] ?: "6A83"
            }
            else -> "6D00"
        }.hexToBytes()
    }

    companion object {
        const val NUMBER = "600407123456789012"
    }
}
