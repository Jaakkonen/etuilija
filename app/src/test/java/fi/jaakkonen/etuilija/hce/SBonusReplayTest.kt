package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.FakeSEtukortti
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCardReader
import org.junit.Assert.assertEquals
import org.junit.Test

/** Reads a simulated physical card and checks that a terminal then gets exactly the card's bytes. */
class SBonusReplayTest {

    private fun emulatorFor(card: FakeSEtukortti, cards: Map<CardProvider, String> = mapOf(CardProvider.S_BONUS to FakeSEtukortti.NUMBER)): LoyaltyCardEmulator {
        val capture = SBonusCardReader.read(card)!!
        return LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() }, sBonusCapture = { capture })
    }

    @Test
    fun emulationReplaysTheCardByteForByte() {
        val card = FakeSEtukortti()
        val emulator = emulatorFor(card)
        val commands = listOf("00A4040007A0000003790000", "80A80000048302024600", "00B2011400", "00B2021400", "00B2031400", "00B2010C00")
        for (command in commands) {
            assertEquals(command, card.transceive(command.hexToBytes()).toHex(), emulator.process(command.hexToBytes()).toHex())
        }
        assertEquals(CardProvider.S_BONUS, emulator.terminalRead)
    }

    @Test
    fun cardThatRefusesProcessingOptionsIsEmulatedRefusingThemToo() {
        val emulator = emulatorFor(FakeSEtukortti(processingOptions = null))
        emulator.process("00A4040007A0000003790000".hexToBytes())
        assertEquals("6A81", emulator.process("80A80000028300".hexToBytes()).toHex())
    }

    @Test
    fun captureDoesNotChangeTheDirectoryOrPlussa() {
        val emulator = emulatorFor(
            FakeSEtukortti(),
            mapOf(CardProvider.S_BONUS to FakeSEtukortti.NUMBER, CardProvider.K_PLUSSA to "7032401234567890"),
        )
        fun terminal(hex: String) = emulator.process(hex.hexToBytes()).toHex()
        assertEquals(PlussaApplication.pseResponse("7032401234567890").toHex(), terminal("00A404000E315041592E5359532E4444463031"))
        assertEquals(SBonusApplication.DIRECTORY_RECORD, terminal("00B2010C00"))
        terminal("00A4040007A000000709010000")
        assertEquals(PlussaApplication.record("7032401234567890").toHex(), terminal("00B2011C00"))
    }
}
