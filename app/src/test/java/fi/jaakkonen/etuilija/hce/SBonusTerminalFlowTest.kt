package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Plays an S-Group terminal against the HCE command emulator. The commands and the expected
 * replies are the ones recorded at an S-market terminal reading S-mobiili (NFC snoop log,
 * 2026-11-27), with a test card number in place of the real one.
 */
class SBonusTerminalFlowTest {

    private val cards = mutableMapOf(CardProvider.S_BONUS to "60040712345678901")
    private val reads = mutableListOf<CardProvider>()
    private val emulator = LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() }, onTerminalRead = { reads += it })

    private fun send(hex: String): String = emulator.process(hex.hexToBytes()).toHex()

    private val selectBonus = "00A4040007A000000379000000"
    private val fci = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"

    @Test
    fun answersTheTerminalLikeSMobiili() {
        // The terminal first probes applications Etuilija does not have.
        assertEquals("6A82", send("00A4040010A000000077010800070000FE0000010000"))

        // It selects the bonus application by name.
        assertEquals(fci, send(selectBonus))
        assertEquals(emptyList<CardProvider>(), reads)

        // SFI 1: the card number, then "record not found" ends the file.
        assertEquals("700CDF660960040712345678901F9000", send("00B2010C00"))
        assertEquals(listOf(CardProvider.S_BONUS), reads)
        assertEquals("6A83", send("00B2020C00"))

        // It selects again and reads SFI 3 the same way.
        assertEquals(fci, send(selectBonus))
        assertEquals(SBonusApplication.SFI3_RECORD, send("00B2011C00"))
        assertEquals("6A83", send("00B2021C00"))
        assertEquals(listOf(CardProvider.S_BONUS), reads)
    }

    @Test
    fun eighteenDigitNumberFillsTheRecord() {
        cards[CardProvider.S_BONUS] = "600407123456789012"
        send(selectBonus)
        assertEquals("700CDF66096004071234567890129000", send("00B2010C00"))
    }

    @Test
    fun withoutAnSEtukorttiTheApplicationIsNotFound() {
        cards.clear()
        assertEquals("6A82", send(selectBonus))
        assertEquals("6A83", send("00B2010C00"))
        assertEquals(emptyList<CardProvider>(), reads)
    }

    /** Android only routes a terminal's SELECT to the service if its AID is declared here. */
    @Test
    fun bonusAidIsRegisteredForCardEmulation() {
        val xml = File("src/main/res/xml/apduservice.xml").readText()
        assertTrue(xml.contains("""android:name="${SBonusApplication.AID}""""))
    }
}
