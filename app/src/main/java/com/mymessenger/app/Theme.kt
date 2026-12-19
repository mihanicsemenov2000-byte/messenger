package com.mymessenger.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF6C5CE7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E2FF),
    onPrimaryContainer = Color(0xFF1F1A5C),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF14151A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14151A),
    surfaceVariant = Color(0xFFE9E9F2),
    onSurfaceVariant = Color(0xFF4A4B57)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9D92FF),
    onPrimary = Color(0xFF1A1450),
    primaryContainer = Color(0xFF3A3480),
    onPrimaryContainer = Color(0xFFE6E2FF),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE8E8EE),
    surface = Color(0xFF171A20),
    onSurface = Color(0xFFE8E8EE),
    surfaceVariant = Color(0xFF262A33),
    onSurfaceVariant = Color(0xFFC3C5D0)
)

@Composable
fun MessengerTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
