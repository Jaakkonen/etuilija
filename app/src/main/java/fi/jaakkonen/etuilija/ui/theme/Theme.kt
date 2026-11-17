package fi.jaakkonen.etuilija.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF80D499),
    secondary = Color(0xFFFFB59D),
    tertiary = Color(0xFF82D3E0),
    surface = Color(0xFF191C1A),
    background = Color(0xFF111412)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006C3B),
    secondary = Color(0xFFA04000),
    tertiary = Color(0xFF006877),
    surface = Color(0xFFFBFDF8),
    background = Color(0xFFFBFDF8)
)

@Composable
fun EtuilijaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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
