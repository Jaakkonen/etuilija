package fi.jaakkonen.etuilija.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * VisualTransformation that formats digit strings into 4-digit spaced chunks:
 * e.g. "600407123456789011" -> "6004 0712 3456 7890 11"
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
     * Masks the middle of a card number as "first 4 •••• last 4", whatever its length, so every
     * card face lines up the same way. Numbers of 10 digits or fewer are shown as is.
     */
    fun maskCardNumber(number: String): String {
        val clean = number.filter { it in '0'..'9' }
        if (clean.length <= 10) return formatDisplay(clean)
        // Always three even groups ("7712 •••• 3450"): masking digit-for-digit left odd-length
        // groups like "••34 50" whose bullets and digits never lined up.
        return listOf(clean.take(4), MASK_CHAR.toString().repeat(4), clean.takeLast(4)).joinToString(" ")
    }
}
