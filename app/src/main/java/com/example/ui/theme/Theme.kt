package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBorderFill = androidx.compose.ui.graphics.Color(0xFF1D2C4A)

private val KabeeshDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OnNeonDark,
    primaryContainer = CyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = NeonPurple,
    onSecondary = TextPrimary,
    secondaryContainer = PurpleContainer,
    onSecondaryContainer = NeonPurple,
    tertiary = NeonBlue,
    onTertiary = TextPrimary,
    tertiaryContainer = BlueContainer,
    onTertiaryContainer = NeonBlueSoft,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = GlassSurface,
    surfaceContainerHigh = GlassSurfaceHigh,
    surfaceContainerHighest = ColorBorderFill,
    outline = GlassBorder,
    outlineVariant = GlassBorder.copy(alpha = 0.5f),
    error = NeonRose,
    onError = TextPrimary,
    errorContainer = RoseContainer,
    onErrorContainer = NeonRose,
)

val KabeeshShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KabeeshTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KabeeshDarkColorScheme,
        typography = KabeeshTypography,
        shapes = KabeeshShapes,
        content = content,
    )
}
