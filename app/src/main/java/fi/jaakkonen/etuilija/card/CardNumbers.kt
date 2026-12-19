package fi.jaakkonen.etuilija.card

enum class CardValidation { EMPTY, INVALID_PREFIX, TOO_SHORT, TOO_LONG, VALID }

/** Validating card numbers and finding them in scanned content. */
object CardNumbers {
    /** Upper bound for raw user input, so over-long numbers surface as an error instead of being cut. */
    const val MAX_INPUT_DIGITS = 24

    private val DIGIT_RUN = Regex("\\d+")

    fun sanitize(input: String): String = input.filter { it in '0'..'9' }

    /** Detailed validation of a (possibly partially typed) card number. */
    fun check(provider: CardProvider, number: String): CardValidation {
        val clean = sanitize(number)
        if (clean.isEmpty()) return CardValidation.EMPTY
        val prefixes = provider.acceptedPrefixes
        // Flag a wrong prefix as soon as the typed digits can no longer match any accepted prefix.
        if (prefixes.isNotEmpty() && prefixes.none { clean.startsWith(it) || it.startsWith(clean) }) {
            return CardValidation.INVALID_PREFIX
        }
        if (clean.length < provider.lengthRange.first) return CardValidation.TOO_SHORT
        if (clean.length > provider.lengthRange.last) return CardValidation.TOO_LONG
        return CardValidation.VALID
    }

    fun isValid(provider: CardProvider, number: String): Boolean = check(provider, number) == CardValidation.VALID

    /**
     * Extracts the most plausible card number from raw barcode content, which may contain spaces,
     * URLs or other text. Prefers a single digit run that validates for [provider] (so unrelated
     * numbers in e.g. a URL are not glued together), then all digits combined (for space-grouped
     * numbers); otherwise returns the longest digit run (so the user can still correct it), or null
     * if the content contains no digits at all.
     */
    fun fromBarcode(provider: CardProvider, raw: String): String? {
        val runs = DIGIT_RUN.findAll(raw).map { it.value }.toList()
        if (runs.isEmpty()) return null
        val candidates = runs.sortedByDescending { it.length } + sanitize(raw)
        return candidates.firstOrNull { isValid(provider, it) }
            ?: runs.maxBy { it.length }.take(MAX_INPUT_DIGITS)
    }

    /**
     * Finds a valid card number in OCR text, where the number is usually printed in groups
     * ("703240 1234567 89 6") next to unrelated digits such as the clock or an app version.
     * Each line is tried whole (digits joined) and then run by run; nothing is guessed, so this
     * returns null unless a candidate validates for [provider].
     */
    fun fromText(provider: CardProvider, text: String): String? =
        text.lineSequence()
            .flatMap { line -> sequenceOf(sanitize(line)) + DIGIT_RUN.findAll(line).map { it.value } }
            .firstOrNull { isValid(provider, it) }
}
