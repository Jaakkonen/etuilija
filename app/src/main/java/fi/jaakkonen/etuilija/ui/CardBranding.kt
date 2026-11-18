package fi.jaakkonen.etuilija.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.ui.theme.CardBrandColors
import fi.jaakkonen.etuilija.ui.theme.CardBrands

/** Visual identity of a loyalty card; colours come from the [CardBrands] palette. */
data class CardBranding(
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    @StringRes val placeholder: Int,
    val colors: CardBrandColors,
    val icon: ImageVector,
) {
    val gradient: List<Color> get() = listOf(colors.gradientStart, colors.gradientEnd)
    val accent: Color get() = colors.accent
    val onAccent: Color get() = colors.onAccent
}

fun CardProvider.branding(): CardBranding = when (this) {
    CardProvider.S_BONUS -> CardBranding(
        title = R.string.s_bonus_title,
        subtitle = R.string.s_bonus_subtitle,
        placeholder = R.string.s_bonus_placeholder,
        colors = CardBrands.SBonus,
        icon = Icons.Filled.Contactless,
    )
    CardProvider.K_PLUSSA -> CardBranding(
        title = R.string.k_plussa_title,
        subtitle = R.string.k_plussa_subtitle,
        placeholder = R.string.k_plussa_placeholder,
        colors = CardBrands.KPlussa,
        icon = Icons.Filled.Contactless,
    )
    CardProvider.LIDL_PLUS -> CardBranding(
        title = R.string.lidl_title,
        subtitle = R.string.lidl_subtitle,
        placeholder = R.string.lidl_number_placeholder,
        colors = CardBrands.LidlPlus,
        icon = Icons.Filled.QrCode2,
    )
}
