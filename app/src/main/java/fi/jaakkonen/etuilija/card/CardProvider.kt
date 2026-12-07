package fi.jaakkonen.etuilija.card

/**
 * Supported loyalty programmes and the shape of their card numbers.
 *
 * @property acceptedPrefixes number prefixes a valid number starts with; empty means "any".
 * @property lengthRange accepted number of digits. For the NFC programmes the upper bound is what
 *   the emulated record can carry, so a longer number would be cut short at the terminal.
 * @property usesNfc presented over NFC (card emulation), as opposed to a QR code on screen.
 */
enum class CardProvider(
    val displayName: String,
    val acceptedPrefixes: List<String>,
    val lengthRange: IntRange,
    val usesNfc: Boolean,
) {
    S_BONUS("S-Etukortti", listOf("600"), 10..18, usesNfc = true),
    // Physical cards start with 60, Plussa-mobiilikortti numbers with 70 (e.g. 7032 40…).
    K_PLUSSA("K-Plussa", listOf("60", "70"), 10..16, usesNfc = true),
    LIDL_PLUS("Lidl Plus", emptyList(), 16..20, usesNfc = false);
}
