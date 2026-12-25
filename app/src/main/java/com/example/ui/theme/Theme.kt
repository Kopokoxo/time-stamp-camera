package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OpticalDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = ObsidianBg,
    primaryContainer = AmberGoldDark,
    onPrimaryContainer = AmberGold,
    secondary = SkyCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = SkyCyanDark,
    onSecondaryContainer = SkyCyan,
    tertiary = EmeraldGps,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = CharcoalSurface,
    onSurface = CrispWhite,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SoftGray,
    outline = SlateOutline,
    error = CoralAlert,
    onError = ObsidianBg
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GeoStampTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OpticalDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
