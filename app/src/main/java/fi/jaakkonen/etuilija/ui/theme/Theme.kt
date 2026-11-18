package fi.jaakkonen.etuilija.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = EtuilijaGreenLight,
    onPrimary = Color(0xFF00391C),
    primaryContainer = Color(0xFF00522B),
    onPrimaryContainer = Color(0xFF9CF2B4),
    surfaceVariant = Color(0xFF26302A),
    onSurfaceVariant = Color(0xFFC0C9BF),
    secondary = Color(0xFFFFB59D),
    tertiary = Color(0xFF82D3E0),
    surface = Color(0xFF191C1A),
    background = Color(0xFF111412)
)

private val LightColorScheme = lightColorScheme(
    primary = EtuilijaGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F0D2),
    onPrimaryContainer = Color(0xFF00210F),
    surfaceVariant = Color(0xFFE6F2E8),
    onSurfaceVariant = Color(0xFF2F4A38),
    secondary = Color(0xFFA04000),
    tertiary = Color(0xFF006877),
    surface = Color(0xFFFBFDF8),
    background = Color(0xFFFBFDF8)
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
