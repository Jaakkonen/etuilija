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
        val clean = number.filter { it.isDigit() }
        if (clean.isEmpty()) return ""
        return clean.chunked(chunkSize).joinToString(" ")
    }

    fun maskCardNumber(number: String): String {
        val clean = number.filter { it.isDigit() }
        if (clean.length < 8) return clean
        val prefix = clean.take(6)
        val suffix = clean.takeLast(4)
        val middleMaskCount = clean.length - 10
        val mask = "•".repeat(middleMaskCount.coerceAtLeast(4))
        return formatDisplay("$prefix$mask$suffix")
    }
}
