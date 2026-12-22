package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KsDarkColorScheme = darkColorScheme(
    primary = RadarCyan,
    onPrimary = ObsidianBg,
    primaryContainer = RadarCyanDark,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldShield,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldGlow,
    onSecondaryContainer = EmeraldShield,
    tertiary = AmberWarning,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberGlow,
    onTertiaryContainer = AmberWarning,
    error = CrimsonAlert,
    onError = TextPrimary,
    errorContainer = CrimsonGlow,
    onErrorContainer = CrimsonAlert,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassCardBase,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = GlassBorderSubtle
)

val KsShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun KsPhoneTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KsDarkColorScheme,
        typography = AppTypography,
        shapes = KsShapes,
        content = content
    )
}
