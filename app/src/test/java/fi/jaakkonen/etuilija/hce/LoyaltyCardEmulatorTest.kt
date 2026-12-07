package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.Assert.*
import org.junit.Test

class LoyaltyCardEmulatorTest {

    private val cards = mutableMapOf(
        CardProvider.S_BONUS to "600407123456789012",
        CardProvider.K_PLUSSA to "6006123456789012",
    )
    private val emulator = LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() })

    private fun send(hex: String) = emulator.process(hex.hexToBytes()).toHex()

    @Test
    fun sBonusSessionReturnsCardRecord() {
        assertEquals("6A82", send("00A404000E325041592E5359532E444446303100"))
        assertEquals(SBonusApplication.FCI, send("00A4040007A000000379000000"))
        assertEquals(CardProvider.S_BONUS, emulator.selectedApplication)
        assertEquals("700CDF6609600407123456789012" + "9000", send("00B2010C00"))
        assertEquals(SBonusApplication.VALIDITY_RECORD, send("00B2011400"))
    }

    @Test
    fun plussaSessionReturnsPlussaRecordForOtherSfi() {
        assertEquals(PlussaApplication.FCI, send("00A4040007A000000709010000"))
        assertEquals(CardProvider.K_PLUSSA, emulator.selectedApplication)
        assertEquals(PlussaApplication.record("6006123456789012").toHex(), send("00B2011C00"))
    }

    @Test
    fun cardReadNamesTheCardWhoseNumberWasSent() {
        assertNull(emulator.terminalRead)
        send("00A4040007A000000379000000")
        assertNull(emulator.terminalRead)
        send("00B2010C00")
        assertEquals(CardProvider.S_BONUS, emulator.terminalRead)
        emulator.endSession()
        assertNull(emulator.terminalRead)
        send("00A404000E315041592E5359532E444446303100")
        assertEquals(CardProvider.K_PLUSSA, emulator.terminalRead)
    }

    @Test
    fun cardReadStaysEmptyWhenNoNumberIsSaved() {
        cards.clear()
        send("00A404000E315041592E5359532E444446303100")
        send("00A4040007A000000379000000")
        send("00B2010C00")
        assertNull(emulator.terminalRead)
    }

    @Test
    fun pseSelectReturnsPlussaNumberLikeTheOfficialApp() {
        cards[CardProvider.K_PLUSSA] = "7032401234567890"
        val expected = "6F37840E315041592E5359532E4444463031A5258801015F2D0266699F110101" +
            "BF0C16DF02020246DF4703800101DF4A087032401234567890" + "9000"
        // Terminals send the SELECT both with and without the trailing Le byte.
        assertEquals(expected, send("00A404000E315041592E5359532E444446303100"))
        assertEquals(expected, send("00A404000E315041592E5359532E4444463031"))
    }

    @Test
    fun pseSelectWithoutAnyNfcCardIsNotFound() {
        cards.clear()
        assertEquals("6A82", send("00A404000E315041592E5359532E444446303100"))
    }

    @Test
    fun missingCardsReturnRecordNotFound() {
        cards.clear()
        send("00A4040007A000000709010000")
        assertEquals("6A83", send("00B2011C00"))
        assertEquals("6A83", send("00B2011400"))
    }

    @Test
    fun withoutPlussaSelectionRecordsAreTheBonusApplications() {
        assertEquals(SBonusApplication.SFI3_RECORD, send("00B2011C00"))
        assertEquals("6A83", send("00B2012400"))
    }

    @Test
    fun unknownAidIsNotFound() {
        assertEquals("6A82", send("00A4040005A00000000100"))
        assertNull(emulator.selectedApplication)
    }

    @Test
    fun resetClearsSelection() {
        send("00A4040007A000000709010000")
        emulator.endSession()
        assertNull(emulator.selectedApplication)
        assertEquals(SBonusApplication.SFI3_RECORD, send("00B2011C00"))
    }

    @Test
    fun shortOrNullCommandsAreRejected() {
        assertArrayEquals(StatusWord.INS_NOT_SUPPORTED, emulator.process(null))
        assertArrayEquals(StatusWord.INS_NOT_SUPPORTED, emulator.process(byteArrayOf(0x00, 0xA4.toByte())))
    }

    @Test
    fun getChallengeReturnsEightBytesAndSuccess() {
        val response = emulator.process("0084000008".hexToBytes())
        assertEquals(10, response.size)
        assertTrue(response.toHex().endsWith("9000"))
    }

    @Property(tries = 2000)
    fun neverThrowsAndAlwaysEndsWithStatusWord(@ForAll apdu: ByteArray) {
        val response = emulator.process(apdu)
        assertTrue(response.size >= 2)
    }

    @Property
    fun malformedStoredNumbersNeverBreakResponses(@ForAll stored: String) {
        cards[CardProvider.S_BONUS] = stored
        cards[CardProvider.K_PLUSSA] = stored
        send("00A4040007A000000709010000")
        assertTrue(send("00B2011400").endsWith("9000") || send("00B2011400") == "6A83")
        assertTrue(send("00B2011C00").endsWith("9000") || send("00B2011C00") == "6A83")
    }

    @Test
    fun terminalReadIsReportedOncePerCardAndSession() {
        val reads = mutableListOf<CardProvider>()
        val emulator = LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() }, onTerminalRead = { reads += it })
        fun send(hex: String) = emulator.process(hex.hexToBytes())

        send("00A404000E315041592E5359532E4444463031")
        send("00A404000E315041592E5359532E4444463031")
        send("00A4040007A000000379000000")
        send("00B2010C00")
        send("00B2010C00")
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.S_BONUS), reads)

        emulator.endSession()
        send("00A4040007A000000379000000")
        send("00B2010C00")
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.S_BONUS, CardProvider.S_BONUS), reads)
    }

    @Test
    fun failedSelectKeepsTheSelectedApplication() {
        send("00A4040007A000000709010000")
        assertEquals("6A82", send("00A4040005A00000000100"))
        assertEquals(CardProvider.K_PLUSSA, emulator.selectedApplication)
    }

    @Test
    fun editsApplyFromTheNextCommand() {
        send("00A4040007A000000379000000")
        cards[CardProvider.S_BONUS] = "600499999999999999"
        assertEquals("700CDF6609600499999999999999" + "9000", send("00B2010C00"))
    }
}
