package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SBonusCardReaderTest {

    @Test
    fun readsCardNumberLikeATerminal() {
        val card = FakeSEtukortti()
        assertEquals(FakeSEtukortti.NUMBER, SBonusCardReader.read(card))
        // Only the bonus application is selected, never a payment application.
        assertEquals(listOf("00A4040007A000000379000000", "00B2010C00"), card.commands)
    }

    @Test
    fun otherCardsEmptyCardsAndNonDigitNumbersAreRejected() {
        assertNull(SBonusCardReader.read { "6A82".hexToBytes() })
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = emptyMap())))
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = mapOf((1 to 1) to "7003DF66009000"))))
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = mapOf((1 to 1) to "7004DF6602AB129000"))))
    }
}
