package fi.jaakkonen.etuilija.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Neutral, faintly green-tinted surfaces so the colourful card faces carry the brand.
private val DarkColorScheme = darkColorScheme(
    primary = EtuilijaGreenLight,
    onPrimary = Color(0xFF00391C),
    primaryContainer = Color(0xFF00522B),
    onPrimaryContainer = Color(0xFF9CF2B4),
    secondary = Color(0xFFB5CCBA),
    secondaryContainer = Color(0xFF28332B),
    onSecondaryContainer = Color(0xFFD6E3D9),
    tertiary = Color(0xFF82D3E0),
    background = Color(0xFF0F1210),
    surface = Color(0xFF0F1210),
    onSurface = Color(0xFFE1E3DF),
    onSurfaceVariant = Color(0xFFC0C9BF),
    surfaceVariant = Color(0xFF404943),
    outline = Color(0xFF8A938B),
    outlineVariant = Color(0xFF404943),
    surfaceContainerLowest = Color(0xFF0A0D0B),
    surfaceContainerLow = Color(0xFF181C19),
    surfaceContainer = Color(0xFF1C201D),
    surfaceContainerHigh = Color(0xFF262B27),
    surfaceContainerHighest = Color(0xFF313632),
)

private val LightColorScheme = lightColorScheme(
    primary = EtuilijaGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F0D2),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4F6354),
    secondaryContainer = Color(0xFFE1EAE2),
    onSecondaryContainer = Color(0xFF152019),
    tertiary = Color(0xFF006877),
    background = Color(0xFFF7F9F6),
    surface = Color(0xFFF7F9F6),
    onSurface = Color(0xFF191C1A),
    onSurfaceVariant = Color(0xFF414942),
    surfaceVariant = Color(0xFFDDE5DB),
    outline = Color(0xFF717971),
    outlineVariant = Color(0xFFC1C9BF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F4F0),
    surfaceContainer = Color(0xFFEBEFEA),
    surfaceContainerHigh = Color(0xFFE5E9E4),
    surfaceContainerHighest = Color(0xFFDFE3DE),
)

@Composable
fun EtuilijaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Brand-first: the wallet keeps its own green identity instead of Material You
    // wallpaper colours, so the hero card and QR dialog match the card faces.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
