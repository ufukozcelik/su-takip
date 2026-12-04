package com.sutakip.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF1E88E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FB),
    onPrimaryContainer = Color(0xFF0B3A66),
    secondary = Color(0xFF26A69A),
    secondaryContainer = Color(0xFFCDEFEA),
    background = Color(0xFFF6FAFE),
    surface = Color(0xFFF6FAFE),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7CC4FF),
    onPrimary = Color(0xFF00324F),
    primaryContainer = Color(0xFF16405F),
    onPrimaryContainer = Color(0xFFD6E9FB),
    secondary = Color(0xFF7FD8CC),
    secondaryContainer = Color(0xFF1C4B45),
)

@Composable
fun SuTakipTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
