package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorTokenPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF082A3B)
private val ColorTokenSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF2B144A)

private val NexvoroDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidBlack,
    primaryContainer = ColorTokenPrimaryContainer,
    onPrimaryContainer = TextPrimary,
    secondary = NeonViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ColorTokenSecondaryContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = CyberMagenta,
    onTertiary = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepObsidian,
    onSurface = TextPrimary,
    surfaceVariant = CyberSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepObsidian,
    surfaceContainer = CyberSurface,
    surfaceContainerHigh = CyberSurfaceElevated,
    outline = CyberGlassBorder,
    outlineVariant = CyberGlassBorder.copy(alpha = 0.5f),
    error = AlertCrimson,
    onError = VoidBlack
)

val NexvoroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexvoroAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexvoroDarkColorScheme,
        typography = NexvoroTypography,
        shapes = NexvoroShapes,
        content = content
    )
}
