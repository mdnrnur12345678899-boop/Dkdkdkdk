package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class RcPanelPalette(
    val isDark: Boolean,
    val panelBackground: Color,
    val inputBackground: Color,
    val inputBorder: Color,
    val drawerBackground: Color,
    val drawerInactiveItem: Color,
    val drawerInactiveText: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accentCyan: Color,
    val dialogBackground: Color,
    val dialogCard: Color,
    val dialogBorder: Color
)

val DarkRcPalette = RcPanelPalette(
    isDark = true,
    panelBackground = PanelDarkBg,
    inputBackground = PanelDarkSurface,
    inputBorder = PanelDarkBorder,
    drawerBackground = DrawerDarkBg,
    drawerInactiveItem = DrawerItemDarkBg,
    drawerInactiveText = Color(0xFFE2E8F0),
    primaryText = TextWhite,
    secondaryText = TextMuted,
    accentCyan = BrandCyan,
    dialogBackground = Color(0xFF0B1120),
    dialogCard = Color(0xFF111827),
    dialogBorder = Color(0xFF1E293B)
)

val LightRcPalette = RcPanelPalette(
    isDark = false,
    panelBackground = PanelLightBg,
    inputBackground = PanelLightSurface,
    inputBorder = PanelLightBorder,
    drawerBackground = DrawerLightBg,
    drawerInactiveItem = DrawerItemLightBg,
    drawerInactiveText = Color(0xFF1E293B),
    primaryText = TextDark,
    secondaryText = Color(0xFF475569),
    accentCyan = Color(0xFF0284C7),
    dialogBackground = Color(0xFFF8FAFC),
    dialogCard = Color(0xFFFFFFFF),
    dialogBorder = Color(0xFFCBD5E1)
)

val LocalRcPalette = staticCompositionLocalOf { DarkRcPalette }

private val DarkColorScheme = darkColorScheme(
    primary = BrandCyan,
    secondary = Btn2FaPurple,
    tertiary = SectionGreen,
    background = PanelDarkBg,
    surface = PanelDarkSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextWhite,
    onSurface = TextWhite
)

private val LightColorScheme = lightColorScheme(
    primary = BtnFbBlue,
    secondary = Btn2FaPurple,
    tertiary = BtnRangeTeal,
    background = PanelLightBg,
    surface = PanelLightSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextDark,
    onSurface = TextDark
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val palette = if (darkTheme) DarkRcPalette else LightRcPalette

    CompositionLocalProvider(LocalRcPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
