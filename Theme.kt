package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TetraDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidObsidian,
    primaryContainer = Color(0xFF0A3A4A),
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF42102C),
    onSecondaryContainer = NeonMagenta,
    tertiary = NeonGold,
    onTertiary = VoidObsidian,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepNavySurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = TextSecondary,
    outline = BorderSlate,
    error = NeonCrimson,
    onError = Color.White,
)

private val TetraShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun TetraRushTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TetraDarkColorScheme,
        typography = TetraTypography,
        shapes = TetraShapes,
        content = content,
    )
}
