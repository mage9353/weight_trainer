package com.weighttrainer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val YouTubeRed = Color(0xFFFF0033)
val SurfaceDark = Color(0xFF0F0F12)
val SurfaceCard = Color(0xFF1A1A20)
val SurfaceCardElevated = Color(0xFF23232B)
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFFA0A0AE)
val AccentAmber = Color(0xFFFFB74D)
val AccentCyan = Color(0xFF4DD0E1)
val AccentGreen = Color(0xFF66BB6A)

private val DarkColors = darkColorScheme(
    primary = YouTubeRed,
    onPrimary = Color.White,
    secondary = AccentCyan,
    onSecondary = Color.Black,
    background = SurfaceDark,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF2E2E38)
)

@Composable
fun WeightTrainerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
