package fi.jaakkonen.etuilija.model

import net.jqwik.api.*
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.NumericChars
import net.jqwik.api.constraints.StringLength
import org.junit.Assert.*

class CardProviderPropertyTest {

    @Property
    fun sanitizeAlwaysProducesAsciiDigitsOnly(@ForAll input: String) {
        val sanitized = CardProvider.sanitize(input)
        assertTrue(sanitized.all { it in '0'..'9' })
        assertEquals(input.count { it in '0'..'9' }, sanitized.length)
    }

    @Property
    fun validSBonusNumbersAreAccepted(@ForAll @NumericChars @StringLength(min = 4, max = 12) rest: String) {
        assertTrue(CardProvider.validate(CardProvider.S_BONUS, "600407$rest"))
    }

    @Property
    fun validPlussaNumbersAreAccepted(@ForAll @NumericChars @StringLength(min = 6, max = 12) rest: String) {
        assertTrue(CardProvider.validate(CardProvider.K_PLUSSA, "6006$rest"))
    }

    @Property
    fun plussaMobileCardNumbersAreAccepted(@ForAll @NumericChars @StringLength(min = 4, max = 10) rest: String) {
        // Plussa-mobiilikortti numbers look like "703240 9001234 56 7" and fit the 16-digit NFC record.
        assertTrue(CardProvider.validate(CardProvider.K_PLUSSA, "703240$rest"))
    }

    @Property
    fun validLidlPlusNumbersAreAccepted(@ForAll @NumericChars @StringLength(min = 16, max = 20) digits: String) {
        assertTrue(CardProvider.validate(CardProvider.LIDL_PLUS, digits))
    }

    @Property
    fun formattingCharactersDoNotAffectValidation(
        @ForAll provider: CardProvider,
        @ForAll @NumericChars @StringLength(max = 24) digits: String,
    ) {
        val formatted = digits.chunked(4).joinToString(" - ")
        assertEquals(CardProvider.check(provider, digits), CardProvider.check(provider, formatted))
    }

    @Property
    fun numbersLongerThanTheRecordAreRejected(
        @ForAll provider: CardProvider,
        @ForAll @IntRange(min = 1, max = 6) extra: Int,
    ) {
        val number = (provider.acceptedPrefixes.firstOrNull() ?: "").padEnd(provider.maxLength + extra, '1')
        assertEquals(CardValidation.TOO_LONG, CardProvider.check(provider, number))
    }

    @Property
    fun validNumbersFitIntoTheirRange(@ForAll provider: CardProvider, @ForAll input: String) {
        if (CardProvider.validate(provider, input)) {
            assertTrue(CardProvider.sanitize(input).length in provider.lengthRange)
        }
    }

    @Example
    fun checkReportsSpecificReasons() {
        assertEquals(CardValidation.EMPTY, CardProvider.check(CardProvider.S_BONUS, "abc"))
        assertEquals(CardValidation.INVALID_PREFIX, CardProvider.check(CardProvider.S_BONUS, "7"))
        assertEquals(CardValidation.INVALID_PREFIX, CardProvider.check(CardProvider.K_PLUSSA, "5006123456789012"))
        assertEquals(CardValidation.TOO_SHORT, CardProvider.check(CardProvider.S_BONUS, "6004"))
        assertEquals(CardValidation.TOO_SHORT, CardProvider.check(CardProvider.LIDL_PLUS, "77123"))
        // A partially typed prefix is not an error yet
        assertEquals(CardValidation.TOO_SHORT, CardProvider.check(CardProvider.S_BONUS, "60"))
        assertEquals(CardValidation.VALID, CardProvider.check(CardProvider.S_BONUS, "600407123456789012"))
        // S-Etukortti app barcodes carry 17 digits.
        assertEquals(CardValidation.VALID, CardProvider.check(CardProvider.S_BONUS, "60040712345678901"))
        assertEquals(CardValidation.VALID, CardProvider.check(CardProvider.K_PLUSSA, "703240 9001234 56 7"))
    }

    @Example
    fun extractsCardNumberFromNoisyBarcodeContent() {
        assertEquals("600407123456789012",
            CardProvider.extractCardNumber(CardProvider.S_BONUS, "6004 0712 3456 7890 12"))
        assertEquals("771234567890123456",
            CardProvider.extractCardNumber(CardProvider.LIDL_PLUS, "https://lidl.example/c?id=771234567890123456&v=2"))
        assertEquals("6006123456789012",
            CardProvider.extractCardNumber(CardProvider.K_PLUSSA, "ID:42;CARD:6006123456789012"))
        assertNull(CardProvider.extractCardNumber(CardProvider.LIDL_PLUS, "no digits here"))
        // Invalid content still yields the longest digit run for the user to correct.
        assertEquals("12345", CardProvider.extractCardNumber(CardProvider.LIDL_PLUS, "a1b12345c"))
    }

    @Example
    fun extractsGroupedNumberFromOcrText() {
        // Text as recognised from a Plussa-mobiilikortti screenshot.
        val ocr = "22:08\nPlussa-mobiilikorttisi\nMOBIILIKORTTISI NUMERO\n703240 9001234 56 7\nVersio 2.4.4"
        assertEquals("7032409001234567", CardProvider.extractCardNumberFromText(CardProvider.K_PLUSSA, ocr))
        // Unrelated digits are never glued into a number.
        assertNull(CardProvider.extractCardNumberFromText(CardProvider.K_PLUSSA, "22:08 LTE 6\nVersio 2.4.4"))
        assertNull(CardProvider.extractCardNumberFromText(CardProvider.S_BONUS, ocr))
    }

    @Property
    fun ocrExtractionOnlyReturnsValidNumbers(@ForAll provider: CardProvider, @ForAll text: String) {
        CardProvider.extractCardNumberFromText(provider, text)?.let { assertTrue(CardProvider.validate(provider, it)) }
    }

    @Property
    fun extractedNumberIsDigitsOnlyAndBounded(@ForAll provider: CardProvider, @ForAll raw: String) {
        val extracted = CardProvider.extractCardNumber(provider, raw)
        if (raw.none { it in '0'..'9' }) {
            assertNull(extracted)
        } else {
            assertNotNull(extracted)
            assertTrue(extracted!!.isNotEmpty() && extracted.all { it in '0'..'9' })
            assertTrue(extracted.length <= CardProvider.MAX_INPUT_DIGITS)
        }
    }
}
