package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.RecordAddress
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture

/** A response for the terminal; [reveals] names the card whose number it hands over, if any. */
internal class Reply(val bytes: ByteArray, val reveals: CardProvider? = null)

/** One loyalty application the phone answers for, as selected by its AID. */
internal interface EmulatedApplication {
    fun select(): ByteArray
    fun processingOptions(): ByteArray
    fun readRecord(sfi: Int, record: Int): Reply
}

/** The S-Etukortti bonus application, reconstructed from the card number alone. */
internal class SBonusEmulation(private val number: String) : EmulatedApplication {
    override fun select() = SBonusApplication.FCI.hexToBytes()

    override fun processingOptions() = SBonusApplication.PROCESSING_OPTIONS.hexToBytes()

    /**
     * An S-Group terminal reads SFI 1 from record 1 upwards until "record not found", then does
     * the same for SFI 3, so records that do not exist must say so.
     */
    override fun readRecord(sfi: Int, record: Int): Reply {
        if (record != 1 || number.isEmpty()) return Reply(StatusWord.RECORD_NOT_FOUND)
        return when (sfi) {
            1 -> Reply(SBonusApplication.cardNumberRecord(number), reveals = CardProvider.S_BONUS)
            2 -> Reply(SBonusApplication.VALIDITY_RECORD.hexToBytes())
            3 -> Reply(SBonusApplication.SFI3_RECORD.hexToBytes())
            else -> Reply(StatusWord.RECORD_NOT_FOUND)
        }
    }
}

/** The bonus application replayed exactly as the user's own card answered it. */
internal class SBonusReplay(private val capture: SBonusCapture) : EmulatedApplication {
    override fun select() = capture.select

    // The real card refused it: do the same.
    override fun processingOptions() = capture.processingOptions ?: StatusWord.FUNCTION_NOT_SUPPORTED

    override fun readRecord(sfi: Int, record: Int): Reply =
        capture.records[RecordAddress(sfi, record)]?.let { Reply(it, reveals = CardProvider.S_BONUS) }
            ?: Reply(StatusWord.RECORD_NOT_FOUND)
}

/** The K-Plussa application, for terminals that select it by name. Every record is the number. */
internal class PlussaEmulation(private val number: String) : EmulatedApplication {
    override fun select() = PlussaApplication.FCI.hexToBytes()

    override fun processingOptions() = StatusWord.SUCCESS

    override fun readRecord(sfi: Int, record: Int): Reply =
        if (number.isEmpty()) Reply(StatusWord.RECORD_NOT_FOUND)
        else Reply(PlussaApplication.record(number), reveals = CardProvider.K_PLUSSA)
}
