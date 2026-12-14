package com.rc.agent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AgentEmerald = Color(0xFF10B981)
val AgentAmber = Color(0xFFF59E0B)
val AgentCyan = Color(0xFF06B6D4)
val AgentRed = Color(0xFFEF4444)
val AgentBgDark = Color(0xFF090D16)
val AgentSurfaceDark = Color(0xFF111827)
val AgentSurfaceElevated = Color(0xFF1E293B)
val AgentTextMuted = Color(0xFF94A3B8)

private val AgentDarkColorScheme = darkColorScheme(
    primary = AgentEmerald,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = AgentEmerald.copy(alpha = 0.2f),
    onPrimaryContainer = AgentEmerald,
    secondary = AgentAmber,
    onSecondary = Color(0xFF451A03),
    background = AgentBgDark,
    surface = AgentSurfaceDark,
    onSurface = Color.White,
    onBackground = Color.White
)

@Composable
fun AgentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AgentDarkColorScheme,
        content = content
    )
}
