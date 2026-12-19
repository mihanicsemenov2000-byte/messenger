package com.mymessenger.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

@Composable
fun MessengerTheme(dark: Boolean, content: @Composable () -> Unit) {
    val accent = Color(AppAccent.color)
    val scheme = if (dark) {
        val soft = accent.copy(alpha = 0.35f).compositeOver(Color(0xFF1B1B22))
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = soft,
            onPrimaryContainer = Color.White,
            secondaryContainer = soft,
            onSecondaryContainer = Color.White,
            background = Color(0xFF121218),
            surface = Color(0xFF121218)
        )
    } else {
        val soft = accent.copy(alpha = 0.18f).compositeOver(Color.White)
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = soft,
            onPrimaryContainer = accent,
            secondaryContainer = soft,
            onSecondaryContainer = accent
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
