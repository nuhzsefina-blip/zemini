package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZeminiDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = Color(0xFF090D16),
    primaryContainer = GoldSurface,
    onPrimaryContainer = GoldLight,
    secondary = CyanAccent,
    onSecondary = Color(0xFF06131A),
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanLight,
    tertiary = GoldLight,
    onTertiary = Color(0xFF090D16),
    background = BgDeep,
    onBackground = TextMain,
    surface = BgSurface,
    onSurface = TextMain,
    surfaceVariant = BgCard,
    onSurfaceVariant = TextMuted,
    surfaceContainerHigh = BgElevated,
    outline = BorderSubtle,
    outlineVariant = BorderGlow,
    error = DangerRose,
    onError = Color.White,
    errorContainer = DangerSurface,
    onErrorContainer = Color(0xFFFECDD3)
)

val ZeminiShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun ZeminiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZeminiDarkColorScheme,
        typography = ZeminiTypography,
        shapes = ZeminiShapes,
        content = content
    )
}
