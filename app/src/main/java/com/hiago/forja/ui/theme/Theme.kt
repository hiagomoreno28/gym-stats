package com.hiago.forja.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Laranja = Color(0xFFFF7A1A)
val Verde = Color(0xFF3DDC84)

private val scheme = darkColorScheme(
    primary = Laranja,
    onPrimary = Color(0xFF1A0E00),
    primaryContainer = Color(0xFF4A2508),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFFFB37A),
    tertiary = Verde,
    background = Color(0xFF121214),
    onBackground = Color(0xFFE8E6E3),
    surface = Color(0xFF121214),
    onSurface = Color(0xFFE8E6E3),
    surfaceVariant = Color(0xFF2A2A2F),
    onSurfaceVariant = Color(0xFFB9B6B1),
    surfaceContainer = Color(0xFF1C1C20),
    surfaceContainerLow = Color(0xFF18181B),
    surfaceContainerHigh = Color(0xFF232327),
    surfaceContainerHighest = Color(0xFF2B2B30),
    outline = Color(0xFF55545A),
    outlineVariant = Color(0xFF34343A),
    error = Color(0xFFFF6B6B),
)

@Composable
fun ForjaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
