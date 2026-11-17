package fi.jaakkonen.etuilija.model

enum class CardProvider(
    val displayName: String,
    val defaultPrefix: String,
    val expectedDigits: Int
) {
    S_BONUS("S-Etukortti", "600407", 18),
    K_PLUSSA("K-Plussa", "6006", 16),
    LIDL_PLUS("Lidl Plus", "77", 18);

    companion object {
        fun sanitize(input: String): String {
            return input.filter { it.isDigit() }
        }

        fun validate(provider: CardProvider, number: String): Boolean {
            val clean = sanitize(number)
            if (clean.length < 10) return false
            return when (provider) {
                S_BONUS -> clean.startsWith("600407") || clean.startsWith("600")
                K_PLUSSA -> clean.startsWith("6006") || clean.startsWith("60")
                LIDL_PLUS -> clean.length in 16..20
            }
        }
    }
}
