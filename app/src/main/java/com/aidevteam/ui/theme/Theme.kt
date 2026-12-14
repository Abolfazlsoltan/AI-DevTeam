package com.aidevteam.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DevTeamColors = darkColorScheme(
    primary = Color(0xFFB9A5FF),
    onPrimary = Color(0xFF211643),
    primaryContainer = Color(0xFF382A60),
    onPrimaryContainer = Color(0xFFE9E1FF),
    secondary = Color(0xFF80E4D9),
    onSecondary = Color(0xFF062F2B),
    secondaryContainer = Color(0xFF174A46),
    onSecondaryContainer = Color(0xFFB9FFF5),
    tertiary = Color(0xFFFFC58A),
    background = Color(0xFF0D1020),
    onBackground = Color(0xFFF0F0FA),
    surface = Color(0xFF151A2C),
    onSurface = Color(0xFFF0F0FA),
    surfaceVariant = Color(0xFF232A40),
    onSurfaceVariant = Color(0xFFBEC5DC),
    outline = Color(0xFF3B4561),
    error = Color(0xFFFF8B9A)
)

@Composable
fun AIDevTeamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DevTeamColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
