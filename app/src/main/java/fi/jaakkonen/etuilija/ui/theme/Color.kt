package fi.jaakkonen.etuilija.ui.theme

import androidx.compose.ui.graphics.Color

// App (Material 3) seed tones
val EtuilijaGreen = Color(0xFF006C3B)
val EtuilijaGreenLight = Color(0xFF80D499)

/**
 * Brand palette for a single loyalty card face.
 * Gradients run diagonally from [gradientStart] (top-left) to [gradientEnd] (bottom-right).
 */
data class CardBrandColors(
    val gradientStart: Color,
    val gradientEnd: Color,
    val accent: Color,
    /** Text/icon colour used on top of [accent] (e.g. filled buttons). */
    val onAccent: Color,
)

object CardBrands {
    /** S-Etukortti: deep emerald S-Group green. */
    val SBonus = CardBrandColors(
        gradientStart = Color(0xFF00472A),
        gradientEnd = Color(0xFF00874A),
        accent = Color(0xFF8EE3A8),
        onAccent = Color(0xFF00210F),
    )

    /** K-Plussa: midnight K-blue with signature K-orange. */
    val KPlussa = CardBrandColors(
        gradientStart = Color(0xFF0A1A3F),
        gradientEnd = Color(0xFF1E3F7A),
        accent = Color(0xFFFF7E1F),
        onAccent = Color(0xFF2B1200),
    )

    /** Lidl Plus: brighter Lidl navy with Lidl yellow. */
    val LidlPlus = CardBrandColors(
        gradientStart = Color(0xFF00408C),
        gradientEnd = Color(0xFF0A62C4),
        accent = Color(0xFFFFE000),
        onAccent = Color(0xFF00264F),
    )

    val ChipGold = Color(0xFFDEB841)
    val ChipGoldEdge = Color(0xFFB38A1E)
    val DeleteTint = Color(0xFFFFB4AB)
    val ValidTint = Color(0xFF69F0AE)
    val WarningTint = Color(0xFFFFD54F)
}
