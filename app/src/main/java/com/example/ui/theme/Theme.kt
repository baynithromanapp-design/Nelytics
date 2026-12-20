package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NelyticsDarkColorScheme = darkColorScheme(
    primary = NelyticsEmerald,
    onPrimary = OnEmerald,
    primaryContainer = NelyticsEmeraldContainer,
    onPrimaryContainer = NelyticsEmeraldBright,
    secondary = NelyticsGold,
    onSecondary = OnGold,
    secondaryContainer = NelyticsGoldContainer,
    onSecondaryContainer = NelyticsGold,
    tertiary = CyanTelemetry,
    onTertiary = ObsidianVoid,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = CyanTelemetry,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianBase,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderStrong,
    error = CoralAlert,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = CoralAlert,
)

val NelyticsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun NelyticsTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NelyticsDarkColorScheme,
        typography = NelyticsTypography,
        shapes = NelyticsShapes,
        content = content,
    )
}
