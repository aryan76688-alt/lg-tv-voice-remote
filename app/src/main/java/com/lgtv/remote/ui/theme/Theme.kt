package com.lgtv.remote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B0F17)
val SurfaceDark = Color(0xFF151C28)
val SurfaceElevated = Color(0xFF1E2738)
val SurfaceButton = Color(0xFF232E42)
val LgAccent = Color(0xFFD91B5C)
val LgAccentSoft = Color(0x33D91B5C)
val TextPrimary = Color(0xFFF3F6FC)
val TextSecondary = Color(0xFF94A3B8)
val StatusGreen = Color(0xFF22C55E)
val StatusAmber = Color(0xFFF59E0B)
val StatusRed = Color(0xFFEF4444)

private val RemoteDarkColors = darkColorScheme(
    primary = LgAccent,
    onPrimary = Color.White,
    secondary = Color(0xFF38BDF8),
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = StatusRed
)

@Composable
fun LgRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RemoteDarkColors,
        content = content
    )
}
