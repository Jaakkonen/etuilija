package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.CommandApdu
import fi.jaakkonen.etuilija.nfc.apdu.Tlv
import fi.jaakkonen.etuilija.nfc.apdu.responseData
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/**
 * Reads the S-Etukortti number the way an S-Group terminal does: select the bonus application,
 * read SFI 1 record 1. Payment applications on a combined card are never selected.
 */
object SBonusCardReader {
    /** Returns the S-Etukortti number as digits, or null if the card does not carry one. */
    fun read(card: CardChannel): String? {
        card.exchange(CommandApdu.selectByName(SBonusApplication.AID)) ?: return null
        val record = card.exchange(CommandApdu.readRecord(sfi = 1, record = 1)) ?: return null
        return Tlv.find(record.responseData(), SBonusApplication.NUMBER_TAG)?.toHex()
            ?.trimEnd('F')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    }
}
