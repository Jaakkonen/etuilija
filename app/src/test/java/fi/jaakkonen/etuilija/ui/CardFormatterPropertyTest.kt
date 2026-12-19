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
    fun maskShowsThreeEvenGroups(
        @ForAll @NumericChars @StringLength(min = 11, max = 24) digits: String,
    ) {
        val bullets = CardFormatter.MASK_CHAR.toString().repeat(4)
        assertEquals("${digits.take(4)} $bullets ${digits.takeLast(4)}", CardFormatter.maskCardNumber(digits))
    }

    @Example
    fun masksRealWorldLengths() {
        assertEquals("7712 •••• 3450", CardFormatter.maskCardNumber("771234567890123450"))
        assertEquals("6004 •••• 8904", CardFormatter.maskCardNumber("60040712345678904"))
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
