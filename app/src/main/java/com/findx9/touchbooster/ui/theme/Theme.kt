package com.findx9.touchbooster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbWarm: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassFillActive: Color,
    val glassFillDanger: Color,
    val glassHighlightTop: Color,
    val glassBorderTop: Color,
    val glassBorderMid: Color,
    val glassBorderBottom: Color,
    val glassShadow: Color,
    val innerWellBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentBlue: Color,
    val accentGreen: Color,
    val accentCyan: Color,
    val accentPink: Color,
    val accentAmber: Color,
    val danger: Color,
    val divider: Color
)

val LightLiquidGlassPalette = LiquidGlassPalette(
    isDark = false,
    bgTop = Color(0xFFEEF3F9),
    bgBottom = Color(0xFFE5EDF7),
    orbPrimary = Color(0xFF38BDF8),   // ฟ้าอ่อน
    orbSecondary = Color(0xFFA78BFA), // ลาเวนเดอร์นุ่มๆ
    orbTertiary = Color(0xFF34D399),  // มิ้นต์นุ่มๆ
    orbWarm = Color(0xFF60A5FA),
    glassFill = Color(0xB8FFFFFF),
    glassFillElevated = Color(0xD8FFFFFF),
    glassFillActive = Color(0xCCE8FDF2),
    glassFillDanger = Color(0xCCFFF0F0),
    glassHighlightTop = Color(0xE6FFFFFF),
    glassBorderTop = Color(0xF5FFFFFF),
    glassBorderMid = Color(0x6694A3B8),
    glassBorderBottom = Color(0xB8FFFFFF),
    glassShadow = Color(0x1C1E293B),
    innerWellBg = Color(0x8CE6ECF6),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF526075),
    accentBlue = Color(0xFF0A84FF),
    accentGreen = Color(0xFF28CD41),
    accentCyan = Color(0xFF00B4D8),
    accentPink = Color(0xFFFF2D78),
    accentAmber = Color(0xFFF59E0B),
    danger = Color(0xFFFF3B30),
    divider = Color(0x28475569)
)

val DarkLiquidGlassPalette = LiquidGlassPalette(
    isDark = true,
    bgTop = Color(0xFF070A12),
    bgBottom = Color(0xFF0C1222),
    orbPrimary = Color(0xFF00E5FF),   // Cyan
    orbSecondary = Color(0xFF6366F1), // Indigo
    orbTertiary = Color(0xFF8B5CF6),  // Violet
    orbWarm = Color(0xFF00E5A0),      // Mint accent
    glassFill = Color(0x9E192234),
    glassFillElevated = Color(0xBA202B40),
    glassFillActive = Color(0xA811312A),
    glassFillDanger = Color(0xA8361920),
    glassHighlightTop = Color(0x30FFFFFF),
    glassBorderTop = Color(0x52FFFFFF),
    glassBorderMid = Color(0x2694A3B8),
    glassBorderBottom = Color(0x22FFFFFF),
    glassShadow = Color(0x55000000),
    innerWellBg = Color(0xA80B101B),
    textPrimary = Color(0xFFF4F7FC),
    textSecondary = Color(0xFF98A6BD),
    accentBlue = Color(0xFF38BDF8),
    accentGreen = Color(0xFF00E5A0),
    accentCyan = Color(0xFF22D3EE),
    accentPink = Color(0xFFF472B6),
    accentAmber = Color(0xFFFFB020),
    danger = Color(0xFFFF5C5C),
    divider = Color(0x2E94A3B8)
)

val LocalLiquidGlass = staticCompositionLocalOf { LightLiquidGlassPalette }

private val LightM3Scheme = lightColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    secondary = Color(0xFF28CD41),
    background = Color(0xFFEEF2F8),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF5F7FB),
    onSurface = Color(0xFF0F172A),
    error = Color(0xFFFF3B30),
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkM3Scheme = darkColorScheme(
    primary = Color(0xFF00E5A0),
    onPrimary = Color(0xFF05070B),
    secondary = Color(0xFF38BDF8),
    background = Color(0xFF05070B),
    onBackground = Color(0xFFF4F7FC),
    surface = Color(0xFF101724),
    onSurface = Color(0xFFF4F7FC),
    error = Color(0xFFFF5C5C),
    errorContainer = Color(0xFF3D1719),
    onErrorContainer = Color(0xFFFFB4AB)
)

@Composable
fun TouchBoosterTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkLiquidGlassPalette else LightLiquidGlassPalette
    val m3Scheme = if (darkTheme) DarkM3Scheme else LightM3Scheme

    CompositionLocalProvider(LocalLiquidGlass provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
