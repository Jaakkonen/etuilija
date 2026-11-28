package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.Assert.*
import org.junit.Test

class ApduCommandProcessorTest {

    private val cards = mutableMapOf(
        CardProvider.S_BONUS to "600407123456789012",
        CardProvider.K_PLUSSA to "6006123456789012",
    )
    private val processor = ApduCommandProcessor { cards[it].orEmpty() }

    private fun send(hex: String) = processor.process(ApduProtocol.hexToBytes(hex)).toHex()

    @Test
    fun sBonusSessionReturnsCardRecord() {
        assertEquals("6A82", send("00A404000E325041592E5359532E444446303100"))
        assertEquals(ApduProtocol.S_BONUS_FCI_RESPONSE_HEX, send("00A4040007A000000379000000"))
        assertEquals(CardProvider.S_BONUS, processor.selectedApp)
        assertEquals("700CDF6609600407123456789012" + "9000", send("00B2010C00"))
        assertEquals(ApduProtocol.S_BONUS_VALIDITY_RECORD_HEX, send("00B2011400"))
    }

    @Test
    fun plussaSessionReturnsPlussaRecordForOtherSfi() {
        assertEquals(ApduProtocol.K_PLUSSA_FCI_RESPONSE_HEX, send("00A4040007A000000709010000"))
        assertEquals(CardProvider.K_PLUSSA, processor.selectedApp)
        assertEquals(ApduProtocol.buildRawPlussaResponse("6006123456789012").toHex(), send("00B2011C00"))
    }

    @Test
    fun cardReadNamesTheCardWhoseNumberWasSent() {
        assertNull(processor.cardRead)
        send("00A4040007A000000379000000")
        assertNull(processor.cardRead)
        send("00B2010C00")
        assertEquals(CardProvider.S_BONUS, processor.cardRead)
        processor.reset()
        assertNull(processor.cardRead)
        send("00A404000E315041592E5359532E444446303100")
        assertEquals(CardProvider.K_PLUSSA, processor.cardRead)
    }

    @Test
    fun cardReadStaysEmptyWhenNoNumberIsSaved() {
        cards.clear()
        send("00A404000E315041592E5359532E444446303100")
        send("00A4040007A000000379000000")
        send("00B2010C00")
        assertNull(processor.cardRead)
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
        assertEquals(ApduProtocol.S_BONUS_SFI3_RECORD_HEX, send("00B2011C00"))
        assertEquals("6A83", send("00B2012400"))
    }

    @Test
    fun unknownAidIsNotFound() {
        assertEquals("6A82", send("00A4040005A00000000100"))
        assertNull(processor.selectedApp)
    }

    @Test
    fun resetClearsSelection() {
        send("00A4040007A000000709010000")
        processor.reset()
        assertNull(processor.selectedApp)
        assertEquals(ApduProtocol.S_BONUS_SFI3_RECORD_HEX, send("00B2011C00"))
    }

    @Test
    fun shortOrNullCommandsAreRejected() {
        assertArrayEquals(ApduProtocol.SW_UNKNOWN_COMMAND, processor.process(null))
        assertArrayEquals(ApduProtocol.SW_UNKNOWN_COMMAND, processor.process(byteArrayOf(0x00, 0xA4.toByte())))
    }

    @Test
    fun getChallengeReturnsEightBytesAndSuccess() {
        val response = processor.process(ApduProtocol.hexToBytes("0084000008"))
        assertEquals(10, response.size)
        assertTrue(response.toHex().endsWith("9000"))
    }

    @Property(tries = 2000)
    fun neverThrowsAndAlwaysEndsWithStatusWord(@ForAll apdu: ByteArray) {
        val response = processor.process(apdu)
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
}
