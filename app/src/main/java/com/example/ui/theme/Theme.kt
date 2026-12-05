package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerBlue = androidx.compose.ui.graphics.Color(0xFF0A2438)
private val ColorContainerPurple = androidx.compose.ui.graphics.Color(0xFF231338)
private val ColorContainerCrimson = androidx.compose.ui.graphics.Color(0xFF330F1A)

private val NexvoroDarkColorScheme = darkColorScheme(
    primary = NexvoroElectricBlue,
    onPrimary = NexvoroVoidBlack,
    primaryContainer = ColorContainerBlue,
    onPrimaryContainer = NexvoroElectricBlue,
    secondary = NexvoroCyberPurple,
    onSecondary = NexvoroTextPrimary,
    secondaryContainer = ColorContainerPurple,
    onSecondaryContainer = NexvoroNeonViolet,
    tertiary = NexvoroEmerald,
    onTertiary = NexvoroVoidBlack,
    background = NexvoroVoidBlack,
    onBackground = NexvoroTextPrimary,
    surface = NexvoroObsidian,
    onSurface = NexvoroTextPrimary,
    surfaceVariant = NexvoroSurface,
    onSurfaceVariant = NexvoroTextSecondary,
    surfaceContainerLowest = NexvoroVoidBlack,
    surfaceContainerLow = NexvoroObsidian,
    surfaceContainer = NexvoroSurface,
    surfaceContainerHigh = NexvoroSurfaceElevated,
    outline = NexvoroBorder,
    outlineVariant = NexvoroBorder,
    error = NexvoroCrimson,
    onError = NexvoroTextPrimary,
    errorContainer = ColorContainerCrimson,
    onErrorContainer = NexvoroCrimson
)

val NexvoroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexvoroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexvoroDarkColorScheme,
        typography = NexvoroTypography,
        shapes = NexvoroShapes,
        content = content
    )
}
