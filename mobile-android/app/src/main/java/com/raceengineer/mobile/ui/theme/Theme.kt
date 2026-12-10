package com.raceengineer.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object F1Colors {
    val Bg = Color(0xFF0C0D10)
    val Panel = Color(0xFF13151A)
    val PanelAlt = Color(0xFF191C23)
    val Border = Color(0xFF262A34)
    val Red = Color(0xFFE10600)
    val RedDark = Color(0xFF9E0400)
    val Text = Color(0xFFF3F4F6)
    val Muted = Color(0xFF8E95A5)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
}

private val F1DarkColorScheme = darkColorScheme(
    primary = F1Colors.Red,
    onPrimary = Color.White,
    secondary = F1Colors.Emerald,
    background = F1Colors.Bg,
    surface = F1Colors.Panel,
    surfaceVariant = F1Colors.PanelAlt,
    onBackground = F1Colors.Text,
    onSurface = F1Colors.Text,
    outline = F1Colors.Border
)

@Composable
fun RaceEngineerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = F1DarkColorScheme,
        content = content
    )
}
