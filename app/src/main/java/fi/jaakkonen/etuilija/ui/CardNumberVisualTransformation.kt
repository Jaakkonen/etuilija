package fi.jaakkonen.etuilija.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * VisualTransformation that formats digit strings into 4-digit spaced chunks:
 * e.g. "600407123456789012" -> "6004 0712 3456 7890 12"
 */
class CardNumberVisualTransformation(private val chunkSize: Int = 4) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val trimmed = text.text
        val out = StringBuilder()
        for (i in trimmed.indices) {
            out.append(trimmed[i])
            if ((i + 1) % chunkSize == 0 && i + 1 < trimmed.length) {
                out.append(" ")
            }
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                val spacesBefore = (offset - 1) / chunkSize
                return (offset + spacesBefore).coerceAtMost(out.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                val spaces = offset / (chunkSize + 1)
                return (offset - spaces).coerceAtMost(trimmed.length)
            }
        }

        return TransformedText(AnnotatedString(out.toString()), offsetMapping)
    }
}

object CardFormatter {
    fun formatDisplay(number: String, chunkSize: Int = 4): String {
        val clean = number.filter { it in '0'..'9' }
        return clean.chunked(chunkSize).joinToString(" ")
    }

    const val MASK_CHAR = '•'

    /**
     * Masks the middle of a card number, keeping the 6-digit issuer prefix and the last 4 digits.
     * The result always has exactly one character per input digit (grouped like [formatDisplay]);
     * numbers of 10 digits or fewer have nothing to hide beyond prefix + suffix and are shown as is.
     */
    fun maskCardNumber(number: String): String {
        val clean = number.filter { it in '0'..'9' }
        if (clean.length <= 10) return formatDisplay(clean)
        val masked = clean.take(6) + MASK_CHAR.toString().repeat(clean.length - 10) + clean.takeLast(4)
        return masked.chunked(4).joinToString(" ")
    }
}
