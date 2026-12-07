package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.hce.LoyaltyCardEmulator
import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlussaCardReaderTest {

    /** A phone answering like the official Plussa app (and like Etuilija itself). */
    private fun plussaPhone(number: String): CardChannel {
        val emulator = LoyaltyCardEmulator(cardNumber = { if (it == CardProvider.K_PLUSSA) number else "" })
        return CardChannel { emulator.process(it) }
    }

    @Test
    fun readsTheNumberAnotherPhoneEmulates() {
        for (number in listOf("7032401234567890", "6006123456789012")) {
            assertEquals(number, PlussaCardReader.read(plussaPhone(number)))
        }
    }

    @Test
    fun findsTheNumberInADirectoryRecordAndHandlesWrongLength() {
        val commands = mutableListOf<String>()
        val card = CardChannel { apdu ->
            val hex = apdu.toHex().also { commands += it }
            when {
                hex.startsWith("00A404000E3150") -> "6F10840E315041592E5359532E44444630319000"
                hex == "00B2010C00" -> "6C0D"
                hex == "00B2010C0D" -> "700BDF4A0870324012345678909000"
                else -> "6A82"
            }.hexToBytes()
        }
        assertEquals("7032401234567890", PlussaCardReader.read(card))
        // Only directories are selected, never a payment application.
        assertTrue(commands.filter { it.startsWith("00A4") }.all { it.contains("5041592E5359532E4444463031") })
    }

    @Test
    fun ordinaryPaymentCardWithoutPlussaGivesNothing() {
        val card = CardChannel { apdu ->
            val hex = apdu.toHex()
            when {
                hex.startsWith("00A404000E3250") ->
                    "6F23840E325041592E5359532E4444463031A511BF0C0E610C4F07A00000000410108701019000"
                else -> "6A82"
            }.hexToBytes()
        }
        assertNull(PlussaCardReader.read(card))
    }

    @Test
    fun cardThatAnswersNothingGivesNothing() {
        assertNull(PlussaCardReader.read { "6A82".hexToBytes() })
    }
}
