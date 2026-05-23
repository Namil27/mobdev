package io.github.mobdev.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF2F5F8F),
    secondary = Color(0xFF596235),
    tertiary = Color(0xFF8A4B38),
    surface = Color(0xFFF8F9FA),
    surfaceVariant = Color(0xFFE1E5EA)
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFA8C8F0),
    secondary = Color(0xFFC5CD94),
    tertiary = Color(0xFFE2B19E),
    surface = Color(0xFF101418),
    surfaceVariant = Color(0xFF3F4851)
)

@Composable
fun MobdevTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
