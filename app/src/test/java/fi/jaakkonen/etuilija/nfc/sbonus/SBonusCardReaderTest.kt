package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SBonusCardReaderTest {

    @Test
    fun readsCardNumberFromBonusApplication() {
        val card = FakeSEtukortti()
        assertEquals(FakeSEtukortti.NUMBER, SBonusCardReader.read(card))
        // The PDOL asked for the terminal country code: Finland is sent.
        assertTrue(card.commands.contains("80A80000048302024600"))
        // Only the bonus application is selected, never a payment application.
        assertEquals(listOf("00A4040007A000000379000000"), card.commands.filter { it.startsWith("00A4") })
    }

    @Test
    fun cardThatRefusesProcessingOptionsIsStillRead() {
        assertEquals(FakeSEtukortti.NUMBER, SBonusCardReader.read(FakeSEtukortti(processingOptions = null)))
    }

    @Test
    fun otherCardsEmptyCardsAndNonDigitNumbersAreRejected() {
        assertNull(SBonusCardReader.read { "6A82".hexToBytes() })
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = emptyMap())))
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = mapOf((1 to 1) to "7003DF66009000"))))
        assertNull(SBonusCardReader.read(FakeSEtukortti(records = mapOf((1 to 1) to "7004DF6602AB129000"))))
    }

    @Test
    fun wrongLengthAndMoreDataStatusWordsAreFollowedUp() {
        var first = true
        val card = CardChannel { apdu ->
            val hex = apdu.toHex()
            when {
                hex.startsWith("00A4") && first -> { first = false; "6C1A" }
                hex == "00A4040007A00000037900001A" -> "6F188407A0000003790000A50D5005424F4E55539F38039F1A029000"
                hex.startsWith("00B20114") -> "6110"
                hex == "00C0000010" -> "700EDF6609600407123456789012DF7201059000"
                else -> "6A83"
            }.hexToBytes()
        }
        assertEquals(FakeSEtukortti.NUMBER, SBonusCardReader.read(card))
    }
}
