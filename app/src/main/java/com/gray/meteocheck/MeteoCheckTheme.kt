package com.gray.meteocheck

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MeteoColors = darkColorScheme(
    primary = Color(0xFF8CCBFF),
    onPrimary = Color(0xFF06233A),
    secondary = Color(0xFF9EC8D8),
    background = Color(0xFF0A1724),
    onBackground = Color(0xFFEAF2F8),
    surface = Color(0xFF122536),
    onSurface = Color(0xFFEAF2F8),
    surfaceVariant = Color(0xFF1B3448),
    onSurfaceVariant = Color(0xFFB8CAD8),
    outline = Color(0xFF486275)
)

@Composable
fun MeteoCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MeteoColors, content = content)
}
