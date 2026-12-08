package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AexperienceDarkColorScheme = darkColorScheme(
    primary = GlacialCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = SapphirePulse.copy(alpha = 0.25f),
    onPrimaryContainer = TextPrimary,
    secondary = ElectricViolet,
    onSecondary = TextPrimary,
    secondaryContainer = GlassSurfaceFill,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldLive,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = GlassTintDark,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderBright,
    outlineVariant = GlassBorderSoft,
    error = CrimsonMute,
    onError = ObsidianVoid,
)

private val AexperienceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
)

@Composable
fun AexperienceTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AexperienceDarkColorScheme,
        typography = AexperienceTypography,
        shapes = AexperienceShapes,
        content = content,
    )
}
