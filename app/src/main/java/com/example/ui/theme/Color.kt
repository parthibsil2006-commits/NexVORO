package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// NEXVORO AI Cyberpunk Obsidian & Electric RGB Palette
val VoidBlack = Color(0xFF05070E)
val DeepObsidian = Color(0xFF0A0E1A)
val CyberSurface = Color(0xFF101628)
val CyberSurfaceElevated = Color(0xFF17203A)
val CyberGlassBorder = Color(0xFF283A63)

val ElectricCyan = Color(0xFF00E5FF)
val ElectricBlue = Color(0xFF2979FF)
val NeonViolet = Color(0xFF9D4EDD)
val HyperPurple = Color(0xFFC77DFF)
val CyberMagenta = Color(0xFFFF2E93)

val NeonEmerald = Color(0xFF00E676)
val CyberAmber = Color(0xFFFFB74D)
val AlertCrimson = Color(0xFFFF4D6D)

val TextPrimary = Color(0xFFF3F6FF)
val TextSecondary = Color(0xFFA0AEC8)
val TextMuted = Color(0xFF6B7A99)

val NexvoroRgbGradient = Brush.horizontalGradient(
    colors = listOf(ElectricCyan, ElectricBlue, NeonViolet)
)

val NexvoroVerticalGlow = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF0D1530),
        VoidBlack
    )
)

val NexvoroCardBorderBrush = Brush.linearGradient(
    colors = listOf(
        ElectricCyan.copy(alpha = 0.55f),
        NeonViolet.copy(alpha = 0.55f)
    )
)
