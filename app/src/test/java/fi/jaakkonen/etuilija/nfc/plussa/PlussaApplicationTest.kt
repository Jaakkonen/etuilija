package fi.jaakkonen.etuilija.nfc.plussa

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import org.junit.Assert.assertEquals
import org.junit.Test

class PlussaApplicationTest {

    @Test
    fun recordMatchesItsDeclaredLengths() {
        val record = PlussaApplication.record("6006123456789012")
        // 70 <len> DF74 <len> <value> 90 00
        assertEquals(0x70, record[0].toInt() and 0xFF)
        val outerLength = record[1].toInt() and 0xFF
        val innerLength = record[4].toInt() and 0xFF
        assertEquals(record.size - 2 - 2, outerLength)
        assertEquals(outerLength - 3, innerLength)
        assertEquals("6006123456789012", record.copyOfRange(6, 14).toHex())
        assertEquals("9000", record.takeLast(2).toByteArray().toHex())
    }

    @Test
    fun recordHasTheSameSizeForAnyInput() {
        val expected = PlussaApplication.record("6006123456789012").size
        for (number in listOf("60061234567890123", "600", "")) {
            assertEquals(expected, PlussaApplication.record(number).size)
        }
    }

    @Test
    fun pseResponseLeftPadsAnOddDigitCount() {
        // 11 digits -> 6 BCD bytes, left-padded with a zero nibble.
        assertEquals(
            "6F35840E315041592E5359532E4444463031A5238801015F2D0266699F110101" +
                "BF0C14DF02020246DF4703800101DF4A06060061234567" + "9000",
            PlussaApplication.pseResponse("60061234567").toHex(),
        )
    }

    /** Validation must not accept a number the record cannot carry. */
    @Test
    fun recordCarriesEveryValidNumber() {
        assertEquals(PlussaApplication.NUMBER_DIGITS, CardProvider.K_PLUSSA.lengthRange.last)
    }
}
