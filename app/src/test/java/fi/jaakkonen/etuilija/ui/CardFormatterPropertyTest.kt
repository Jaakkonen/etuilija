package fi.jaakkonen.etuilija.ui

import androidx.compose.ui.text.AnnotatedString
import net.jqwik.api.*
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.NumericChars
import net.jqwik.api.constraints.StringLength
import org.junit.Assert.*

class CardFormatterPropertyTest {

    @Property
    fun formatDisplayKeepsDigitsInOrder(@ForAll input: String) {
        val formatted = CardFormatter.formatDisplay(input)
        assertEquals(input.filter { it in '0'..'9' }, formatted.replace(" ", ""))
        assertTrue(formatted.split(" ").all { it.length in 1..4 } || formatted.isEmpty())
    }

    @Property
    fun maskHasOneCharacterPerDigitAndRevealsAtMostTen(
        @ForAll @NumericChars @StringLength(min = 11, max = 24) digits: String,
    ) {
        val masked = CardFormatter.maskCardNumber(digits).replace(" ", "")
        assertEquals(digits.length, masked.length)
        assertEquals(10, masked.count { it != CardFormatter.MASK_CHAR })
        assertTrue(masked.startsWith(digits.take(6)))
        assertTrue(masked.endsWith(digits.takeLast(4)))
    }

    @Property
    fun shortNumbersAreNotMasked(@ForAll @NumericChars @StringLength(max = 10) digits: String) {
        assertEquals(CardFormatter.formatDisplay(digits), CardFormatter.maskCardNumber(digits))
    }

    @Property
    fun visualTransformationOffsetsAreConsistent(
        @ForAll @NumericChars @StringLength(max = 24) digits: String,
        @ForAll @IntRange(min = 2, max = 6) chunk: Int,
    ) {
        val transformed = CardNumberVisualTransformation(chunk).filter(AnnotatedString(digits))
        val text = transformed.text.text
        assertEquals(digits, text.replace(" ", ""))
        val mapping = transformed.offsetMapping
        for (offset in 0..digits.length) {
            val t = mapping.originalToTransformed(offset)
            assertTrue(t in 0..text.length)
            assertEquals(offset, mapping.transformedToOriginal(t))
        }
        for (t in 0..text.length) {
            assertTrue(mapping.transformedToOriginal(t) in 0..digits.length)
        }
    }
}
