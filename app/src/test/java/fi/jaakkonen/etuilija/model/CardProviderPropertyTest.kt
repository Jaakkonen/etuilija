package fi.jaakkonen.etuilija.model

import net.jqwik.api.*
import net.jqwik.api.constraints.NumericChars
import org.junit.Assert.*

class CardProviderPropertyTest {

    @Property
    fun sanitizeAlwaysProducesDigitsOnly(@ForAll digitsAndLetters: String) {
        val sanitized = CardProvider.sanitize(digitsAndLetters)
        assertTrue(sanitized.all { it.isDigit() })
    }

    @Property
    fun validSBONUSCardNumbersAreAccepted(
        @ForAll @NumericChars rest: String
    ) {
        if (rest.length >= 10) {
            val numStr = "600407$rest"
            assertTrue(CardProvider.validate(CardProvider.S_BONUS, numStr))
        }
    }

    @Property
    fun validPlussaCardNumbersAreAccepted(
        @ForAll @NumericChars rest: String
    ) {
        if (rest.length >= 10) {
            val numStr = "6006$rest"
            assertTrue(CardProvider.validate(CardProvider.K_PLUSSA, numStr))
        }
    }

    @Property
    fun validLidlPlusNumbersAreAccepted(
        @ForAll @NumericChars digits: String
    ) {
        if (digits.length in 16..20) {
            assertTrue(CardProvider.validate(CardProvider.LIDL_PLUS, digits))
        }
    }
}
