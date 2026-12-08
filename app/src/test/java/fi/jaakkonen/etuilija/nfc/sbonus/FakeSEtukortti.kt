package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/** A physical S-Etukortti: the number in SFI 1 record 1, as on a real card. */
class FakeSEtukortti(
    private val fci: String = "6F188407A0000003790000A50D5005424F4E55539F38039F1A029000",
    private val records: Map<Pair<Int, Int>, String> = mapOf(
        (1 to 1) to "700CDF66096004071234567890129000",
        (3 to 1) to "7017DF741401010000000000000000000000000000000000009000",
    ),
) : CardChannel {
    val commands = mutableListOf<String>()

    override fun transceive(command: ByteArray): ByteArray {
        val hex = command.toHex()
        commands += hex
        return when {
            hex.startsWith("00A4040007A0000003790000") -> fci
            hex.startsWith("00A40400") -> "6A82"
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
