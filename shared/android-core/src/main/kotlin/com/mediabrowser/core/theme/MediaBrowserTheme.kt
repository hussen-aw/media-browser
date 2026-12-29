package com.mediabrowser.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MediaColors {
    val BgOled = Color(0xFF09090B)
    val Surface = Color(0xFF121216)
    val SurfaceElevated = Color(0xFF1C1C24)
    val BorderSubtle = Color(0xFF272732)
    val Primary = Color(0xFF6366F1)
    val FocusRing = Color(0xFF22D3EE)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)
    val StatusConnected = Color(0xFF10B981)
    val StatusBlocked = Color(0xFFF43F5E)
    val StatusWarning = Color(0xFFF59E0B)
}

private val OledDarkColorScheme = darkColorScheme(
    primary = MediaColors.Primary,
    secondary = MediaColors.FocusRing,
    background = MediaColors.BgOled,
    surface = MediaColors.Surface,
    surfaceVariant = MediaColors.SurfaceElevated,
    onPrimary = Color.White,
    onBackground = MediaColors.TextPrimary,
    onSurface = MediaColors.TextPrimary,
    onSurfaceVariant = MediaColors.TextSecondary,
    error = MediaColors.StatusBlocked
)

@Composable
fun MediaBrowserTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledDarkColorScheme,
        content = content
    )
}
