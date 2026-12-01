package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StreamFlowDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = AzureBlue,
    onSecondary = TextPrimary,
    secondaryContainer = HighlightSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = CatchUpAmber,
    onTertiary = ObsidianBg,
    error = LiveCrimson,
    onError = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = DeepSlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = DeepSlateSurface,
    surfaceContainer = ElevatedCardSurface,
    surfaceContainerHigh = HighlightSurface,
    surfaceContainerHighest = SubtleBorder,
    outline = SubtleBorder,
    outlineVariant = ColorTokens.OutlineFaint
)

private object ColorTokens {
    val OutlineFaint = androidx.compose.ui.graphics.Color(0xFF1E293B)
}

val StreamFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun StreamFlowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StreamFlowDarkColorScheme,
        typography = StreamFlowTypography,
        shapes = StreamFlowShapes,
        content = content
    )
}
