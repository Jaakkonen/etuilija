package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import org.junit.Assert.assertEquals
import org.junit.Test

class PlussaApplicationTest {

    @Test
    fun pseResponseLeftPadsAnOddDigitCount() {
        // 11 digits -> 6 BCD bytes, left-padded with a zero nibble.
        assertEquals(
            "6F35840E315041592E5359532E4444463031A5238801015F2D0266699F110101" +
                "BF0C14DF02020246DF4703800101DF4A06060061234567" + "9000",
            PlussaApplication.pseResponse("60061234567").toHex(),
        )
    }

    /** Validation must not accept a number the reply cannot carry. */
    @Test
    fun recordCarriesEveryValidNumber() {
        assertEquals(PlussaApplication.NUMBER_DIGITS, CardProvider.K_PLUSSA.lengthRange.last)
    }
}
