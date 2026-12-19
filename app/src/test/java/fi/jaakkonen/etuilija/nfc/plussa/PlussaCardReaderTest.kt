package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.hce.LoyaltyCardEmulator
import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlussaCardReaderTest {

    /** A phone answering like the official Plussa app (and like Etuilija itself). */
    private fun plussaPhone(number: String): CardChannel {
        val emulator = LoyaltyCardEmulator(cardNumber = { if (it == CardProvider.K_PLUSSA) number else "" })
        return CardChannel { emulator.process(it) }
    }

    @Test
    fun readsTheNumberAnotherPhoneEmulates() {
        for (number in listOf("7032401234567896", "6006123456789016")) {
            assertEquals(number, PlussaCardReader.read(plussaPhone(number)))
        }
    }



    @Test
    fun cardThatAnswersNothingGivesNothing() {
        assertNull(PlussaCardReader.read { "6A82".hexToBytes() })
    }
}
