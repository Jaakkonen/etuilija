package fi.jaakkonen.etuilija.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardProvider

/** Visual identity of a loyalty card face. */
class CardBranding(
    @StringRes val placeholder: Int,
    /** Diagonal, from top-left to bottom-right. */
    val gradient: List<Color>,
    val accent: Color,
    val icon: ImageVector,
)

fun CardProvider.branding(): CardBranding = when (this) {
    // Deep emerald S-Group green.
    CardProvider.S_BONUS -> CardBranding(
        placeholder = R.string.s_bonus_placeholder,
        gradient = listOf(Color(0xFF00472A), Color(0xFF00874A)),
        accent = Color(0xFF8EE3A8),
        icon = Icons.Filled.Contactless,
    )
    // Midnight K-blue with K-orange.
    CardProvider.K_PLUSSA -> CardBranding(
        placeholder = R.string.k_plussa_placeholder,
        gradient = listOf(Color(0xFF0A1A3F), Color(0xFF1E3F7A)),
        accent = Color(0xFFFF7E1F),
        icon = Icons.Filled.Contactless,
    )
    // Lidl navy with Lidl yellow.
    CardProvider.LIDL_PLUS -> CardBranding(
        placeholder = R.string.lidl_number_placeholder,
        gradient = listOf(Color(0xFF00408C), Color(0xFF0A62C4)),
        accent = Color(0xFFFFE000),
        icon = Icons.Filled.QrCode2,
    )
}
