package fi.jaakkonen.etuilija.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.model.CardProvider

/** Visual identity of a loyalty card. Colours are tuned for >= 4.5:1 contrast with white text. */
data class CardBranding(
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    @StringRes val placeholder: Int,
    val gradient: List<Color>,
    val accent: Color,
    val onAccent: Color,
    val icon: ImageVector,
)

fun CardProvider.branding(): CardBranding = when (this) {
    CardProvider.S_BONUS -> CardBranding(
        title = R.string.s_bonus_title,
        subtitle = R.string.s_bonus_subtitle,
        placeholder = R.string.s_bonus_placeholder,
        gradient = listOf(Color(0xFF095A31), Color(0xFF137A43)),
        accent = Color(0xFF80D499),
        onAccent = Color(0xFF00210E),
        icon = Icons.Filled.Contactless,
    )
    CardProvider.K_PLUSSA -> CardBranding(
        title = R.string.k_plussa_title,
        subtitle = R.string.k_plussa_subtitle,
        placeholder = R.string.k_plussa_placeholder,
        gradient = listOf(Color(0xFF002F6C), Color(0xFF0052B0)),
        accent = Color(0xFFFF8A1F),
        onAccent = Color(0xFF2B1300),
        icon = Icons.Filled.Contactless,
    )
    CardProvider.LIDL_PLUS -> CardBranding(
        title = R.string.lidl_title,
        subtitle = R.string.lidl_subtitle,
        placeholder = R.string.lidl_number_placeholder,
        gradient = listOf(Color(0xFF003D7A), Color(0xFF0056A3)),
        accent = Color(0xFFFFD500),
        onAccent = Color(0xFF002855),
        icon = Icons.Filled.QrCode2,
    )
}
