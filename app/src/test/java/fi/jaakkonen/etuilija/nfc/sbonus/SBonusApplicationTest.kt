package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import org.junit.Assert.assertEquals
import org.junit.Test

class SBonusApplicationTest {

    @Test
    fun cardNumberRecordIsBcdPaddedWithF() {
        assertEquals("700CDF6609" + "6004071236FFFFFFFF" + "9000", SBonusApplication.cardNumberRecord("6004071236").toHex())
        assertEquals("700CDF6609" + "600407123456789011" + "9000", SBonusApplication.cardNumberRecord("600407123456789011").toHex())
    }

    @Test
    fun fciTemplateLengthsAreConsistent() {
        val body = SBonusApplication.FCI.dropLast(4).hexToBytes()
        assertEquals(body.size - 2, body[1].toInt())
    }

    /** Validation must not accept a number the record cannot carry. */
    @Test
    fun recordCarriesEveryValidNumber() {
        assertEquals(SBonusApplication.NUMBER_DIGITS, CardProvider.S_BONUS.lengthRange.last)
    }
}
