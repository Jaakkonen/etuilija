package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.responseData
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/** A record of a card file: READ RECORD [record] of short file [sfi]. */
data class RecordAddress(val sfi: Int, val record: Int)

/**
 * What the user's own S-Etukortti answered for its bonus application, so the emulation can
 * replay it instead of a reconstruction. Every response includes its status word.
 */
class SBonusCapture(
    val select: ByteArray,
    /** Null when the card refused GET PROCESSING OPTIONS. */
    val processingOptions: ByteArray?,
    val records: Map<RecordAddress, ByteArray>,
) {
    init {
        require(records.isNotEmpty()) { "A capture without records cannot be replayed" }
    }

    /** The card number found in the records, or null. */
    val cardNumber: String?
        get() = records.values.firstNotNullOfOrNull { response ->
            Tlv.find(response.responseData(), SBonusApplication.NUMBER_TAG)?.toHex()
                ?.trimEnd('F')?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        }

    /** Storage format, unchanged since the capture was introduced: `SELECT=…;GPO=…;R<sfi>.<record>=…`. */
    fun encode(): String = buildList {
        add("$KEY_SELECT=${select.toHex()}")
        processingOptions?.let { add("$KEY_GPO=${it.toHex()}") }
        records.forEach { (address, response) -> add("R${address.sfi}.${address.record}=${response.toHex()}") }
    }.joinToString(";")

    override fun equals(other: Any?) = other is SBonusCapture && encode() == other.encode()
    override fun hashCode() = encode().hashCode()
    override fun toString() = "SBonusCapture(${records.size} records)"

    companion object {
        private const val KEY_SELECT = "SELECT"
        private const val KEY_GPO = "GPO"
        private val RECORD_KEY = Regex("""R(\d{1,2})\.(\d{1,3})""")

        /** Reads [encode]'s format; malformed entries are skipped, and null means nothing replayable. */
        fun decode(stored: String?): SBonusCapture? {
            var select: ByteArray? = null
            var processingOptions: ByteArray? = null
            val records = LinkedHashMap<RecordAddress, ByteArray>()
            for (entry in stored.orEmpty().split(';')) {
                val (key, hex) = entry.split('=', limit = 2).takeIf { it.size == 2 } ?: continue
                if (hex.length < 4 || hex.length % 2 != 0 || !hex.all { Character.digit(it, 16) >= 0 }) continue
                val response = hex.hexToBytes()
                when (key) {
                    KEY_SELECT -> select = response
                    KEY_GPO -> processingOptions = response
                    else -> RECORD_KEY.matchEntire(key)?.destructured?.let { (sfi, record) ->
                        records[RecordAddress(sfi.toInt(), record.toInt())] = response
                    }
                }
            }
            if (select == null || records.isEmpty()) return null
            return SBonusCapture(select, processingOptions, records)
        }
    }
}
