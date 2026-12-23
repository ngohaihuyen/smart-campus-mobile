package com.example.smart_campus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Match the existing white cards and teal headers, including system Material controls.
private val campusColors = lightColorScheme(
    primary = TealAccent,
    secondary = NavyPrimary,
    primaryContainer = Color(0xFFE6F2F3),
    onPrimaryContainer = TealGradientStart,
    background = ScreenBgGray,
    surface = Color.White,
    onSurface = TextNavyDark,
    onSurfaceVariant = TextMuted,
    error = Color(0xFFB42318)
)

@Composable
fun SmartCampusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = campusColors, typography = Typography, content = content)
}
