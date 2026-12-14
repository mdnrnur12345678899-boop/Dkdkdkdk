package com.rc.admin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AdminBgDark = Color(0xFF070C18)
val AdminSurfaceDark = Color(0xFF111827)
val AdminSurfaceElevated = Color(0xFF1E293B)
val AdminEmerald = Color(0xFF10B981)
val AdminAmber = Color(0xFFF59E0B)
val AdminRed = Color(0xFFEF4444)
val AdminCyan = Color(0xFF06B6D4)
val AdminTextPrimary = Color(0xFFF8FAFC)
val AdminTextMuted = Color(0xFF94A3B8)

private val AdminDarkScheme = darkColorScheme(
    primary = AdminEmerald,
    onPrimary = Color(0xFF042F2E),
    secondary = AdminAmber,
    onSecondary = Color(0xFF451A03),
    tertiary = AdminCyan,
    background = AdminBgDark,
    onBackground = AdminTextPrimary,
    surface = AdminSurfaceDark,
    onSurface = AdminTextPrimary,
    surfaceVariant = AdminSurfaceElevated,
    onSurfaceVariant = AdminTextMuted,
    error = AdminRed,
    onError = Color.White
)

@Composable
fun AdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AdminDarkScheme,
        content = content
    )
}
