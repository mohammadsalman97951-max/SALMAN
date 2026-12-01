package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val YesminDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimary,
    primaryContainer = DeepViolet,
    onPrimaryContainer = TextPrimary,
    secondary = LuminousCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = DeepCyan,
    onSecondaryContainer = TextPrimary,
    tertiary = CompanionRose,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = NebulaSurface,
    onSurface = TextPrimary,
    surfaceVariant = NebulaElevated,
    onSurfaceVariant = TextSecondary,
    outline = NebulaBorder,
    error = CoralError,
    onError = TextPrimary
)

val YesminShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun YesminAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = YesminDarkColorScheme,
        typography = YesminTypography,
        shapes = YesminShapes,
        content = content
    )
}
