package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.Assert.*
import org.junit.Test

class LoyaltyCardEmulatorTest {

    private val cards = mutableMapOf(
        CardProvider.S_BONUS to "600407123456789012",
        CardProvider.K_PLUSSA to "6006123456789012",
    )
    private val reads = mutableListOf<CardProvider>()
    private val emulator = LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() }, onTerminalRead = { reads += it })

    private fun send(hex: String) = emulator.process(hex.hexToBytes()).toHex()

    private val selectBonus = "00A4040007A000000379000000"
    private val selectPse = "00A404000E315041592E5359532E444446303100"

    @Test
    fun recordsNeedTheBonusApplicationSelected() {
        assertEquals("6A83", send("00B2010C00"))
        send(selectBonus)
        assertTrue(send("00B2010C00").endsWith("9000"))
        emulator.endSession()
        assertEquals("6A83", send("00B2010C00"))
    }

    @Test
    fun failedSelectKeepsTheSelectedApplication() {
        send(selectBonus)
        assertEquals("6A82", send("00A4040005A00000000100"))
        assertTrue(send("00B2010C00").endsWith("9000"))
    }

    @Test
    fun terminalReadIsReportedOncePerCardAndSession() {
        send(selectPse)
        send(selectPse)
        send(selectBonus)
        send("00B2010C00")
        send("00B2010C00")
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.S_BONUS), reads)

        emulator.endSession()
        send(selectBonus)
        send("00B2010C00")
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.S_BONUS, CardProvider.S_BONUS), reads)
    }

    @Test
    fun nothingIsReportedWithoutSavedCards() {
        cards.clear()
        assertEquals("6A82", send(selectPse))
        assertEquals("6A82", send(selectBonus))
        assertEquals("6A83", send("00B2010C00"))
        assertEquals(emptyList<CardProvider>(), reads)
    }

    @Test
    fun unknownAndMalformedCommandsAreRejected() {
        assertArrayEquals(StatusWord.INS_NOT_SUPPORTED, emulator.process(null))
        assertArrayEquals(StatusWord.INS_NOT_SUPPORTED, emulator.process(byteArrayOf(0x00, 0xA4.toByte())))
        assertArrayEquals(StatusWord.INS_NOT_SUPPORTED, emulator.process("0084000008".hexToBytes()))
    }

    @Test
    fun editsApplyFromTheNextCommand() {
        send(selectBonus)
        cards[CardProvider.S_BONUS] = "600499999999999999"
        assertEquals("700CDF6609600499999999999999" + "9000", send("00B2010C00"))
    }

    @Property(tries = 2000)
    fun neverThrowsAndAlwaysEndsWithStatusWord(@ForAll apdu: ByteArray) {
        assertTrue(emulator.process(apdu).size >= 2)
    }

    @Property
    fun malformedStoredNumbersNeverBreakResponses(@ForAll stored: String) {
        cards[CardProvider.S_BONUS] = stored
        cards[CardProvider.K_PLUSSA] = stored
        send(selectPse)
        send(selectBonus)
        val record = send("00B2010C00")
        assertTrue(record.endsWith("9000") || record == "6A83")
    }
}
