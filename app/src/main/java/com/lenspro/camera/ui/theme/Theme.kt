package com.lenspro.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LensColors {
    val VoidBlack = Color(0xFF06070A)
    val SurfaceDark = Color(0xFF101218)
    val SurfaceElevated = Color(0xFF181B24)
    val GlassBar = Color(0xAA0A0C10)
    val BorderSubtle = Color(0x28FFFFFF)
    val Gold = Color(0xFFF4B942)
    val GoldDim = Color(0x40F4B942)
    val RecordRed = Color(0xFFFF3B4D)
    val LevelGreen = Color(0xFF34D399)
    val HdrBlue = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B8C5)
    val TextMuted = Color(0xFF70778A)
}

private val LensDarkScheme = darkColorScheme(
    primary = LensColors.Gold,
    onPrimary = Color(0xFF1A1405),
    secondary = LensColors.HdrBlue,
    onSecondary = Color(0xFF061522),
    background = LensColors.VoidBlack,
    onBackground = LensColors.TextPrimary,
    surface = LensColors.SurfaceDark,
    onSurface = LensColors.TextPrimary,
    surfaceVariant = LensColors.SurfaceElevated,
    onSurfaceVariant = LensColors.TextSecondary,
    error = LensColors.RecordRed,
    onError = Color.White,
    outline = LensColors.BorderSubtle
)

@Composable
fun LensProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LensDarkScheme,
        content = content
    )
}
