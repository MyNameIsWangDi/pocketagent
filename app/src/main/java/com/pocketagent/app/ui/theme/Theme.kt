package com.pocketagent.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 霜蓝（frost blue）设计语言，参考 lvyou 项目 theme-next / theme-frame：
 * 冷白渐变底 + 蓝墨强调 + 大圆角卡片 + 珊瑚橙主操作。
 */
@Immutable
data class PocketExtraColors(
    val borderSubtle: Color,
    val borderSoft: Color,
    val cardElevated: Color,
    val surfaceSoft: Color,
    val assistantSurface: Color,
    val thinkingBg: Color,
    val thinkingAccent: Color,
    val toolBg: Color,
    val toolAccent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val coral: Color,
    val coralSoft: Color,
    val accentGradient: Brush,
    val coralGradient: Brush,
    val userBubbleGradient: Brush,
    val heroGradient: Brush,
    val pageBackground: Brush,
    // ---- 毛玻璃（frosted glass）token：参考 lvyou ui-next.wxss 的 rgba + backdrop-filter
    /** 玻璃面板填充（半透明） */
    val glassFill: Color,
    /** 更实的玻璃（菜单/弹层，避免文字糊在背景上） */
    val glassFillStrong: Color,
    /** 玻璃描边（白色内高光） */
    val glassBorder: Color,
    /** 玻璃顶部高光渐变 */
    val glassHighlight: Brush,
    /** 页面角落的品牌色光晕（径向渐变叠加层） */
    val pageGlow: Brush
)

private val LightExtra = PocketExtraColors(
    borderSubtle = Color(0xFFE2E4F1),
    borderSoft = Color(0xFFEEF0F8),
    cardElevated = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF7F8FD),
    assistantSurface = Color(0xFFFFFFFF),
    thinkingBg = Color(0xFFF4F5FE),
    thinkingAccent = Color(0xFF4A5FE0),
    toolBg = Color(0xFFF0FAF5),
    toolAccent = Color(0xFF2E9C7E),
    success = Color(0xFF4FC08A),
    successContainer = Color(0xFFEAF9F1),
    warning = Color(0xFFE08A3C),
    warningContainer = Color(0xFFFDF0E3),
    coral = Color(0xFFFF7A5C),
    coralSoft = Color(0xFFFFEDE8),
    accentGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF5B6BE8), Color(0xFF4A5FE0))
    ),
    coralGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFFF8F74), Color(0xFFFF6A4C))
    ),
    userBubbleGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF5B6BE8), Color(0xFF4356DC))
    ),
    heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF33408F), Color(0xFF1E2557))
    ),
    pageBackground = Brush.verticalGradient(
        colors = listOf(Color(0xFFF3F4FC), Color(0xFFF7F8FD), Color(0xFFFBFCFF))
    ),
    glassFill = Color(0xB3FFFFFF),          // 70% 白
    glassFillStrong = Color(0xF0FFFFFF),    // 94% 白
    glassBorder = Color(0xCCFFFFFF),        // 白色描边（内高光）
    glassHighlight = Brush.verticalGradient(
        colors = listOf(Color(0x66FFFFFF), Color(0x00FFFFFF))
    ),
    pageGlow = Brush.radialGradient(
        colors = listOf(Color(0xFFE5E9FB), Color(0x00E5E9FB)),
        radius = 900f
    )
)

private val DarkExtra = PocketExtraColors(
    borderSubtle = Color(0x2996BEFF),
    borderSoft = Color(0x1496BEFF),
    cardElevated = Color(0xFF121A34),
    surfaceSoft = Color(0xFF1E2A4C),
    assistantSurface = Color(0xFF121A34),
    thinkingBg = Color(0xFF1A2547),
    thinkingAccent = Color(0xFF7CE7FF),
    toolBg = Color(0xFF10291F),
    toolAccent = Color(0xFF5FE3B0),
    success = Color(0xFF5FE3B0),
    successContainer = Color(0x245FE3B0),
    warning = Color(0xFFFFC98A),
    warningContainer = Color(0x24FFC98A),
    coral = Color(0xFFFF9BC8),
    coralSoft = Color(0x24FF9BC8),
    accentGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF7CE7FF), Color(0xFF4AA8FF))
    ),
    coralGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFFFB3D6), Color(0xFFFF9BC8))
    ),
    userBubbleGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF2C6BE0), Color(0xFF1F4FB8))
    ),
    heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF101A38), Color(0xFF203460))
    ),
    pageBackground = Brush.verticalGradient(
        colors = listOf(Color(0xFF070B1A), Color(0xFF0A1024), Color(0xFF0D142C))
    ),
    glassFill = Color(0x1F96BEFF),          // 12% 冷蓝
    glassFillStrong = Color(0xE61A2547),    // 90% 深蓝（弹层）
    glassBorder = Color(0x33FFFFFF),
    glassHighlight = Brush.verticalGradient(
        colors = listOf(Color(0x2AFFFFFF), Color(0x00FFFFFF))
    ),
    pageGlow = Brush.radialGradient(
        colors = listOf(Color(0x337CE7FF), Color(0x007CE7FF)),
        radius = 900f
    )
)

val LocalPocketColors = staticCompositionLocalOf { LightExtra }

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A5FE0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9EBFD),
    onPrimaryContainer = Color(0xFF232B72),
    secondary = Color(0xFF5B6FE9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4F5FE),
    onSecondaryContainer = Color(0xFF2C3378),
    tertiary = Color(0xFF2E9C7E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4F6EF),
    onTertiaryContainer = Color(0xFF0C3B2C),
    background = Color(0xFFF3F4FC),
    onBackground = Color(0xFF1B1D2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1D2E),
    surfaceVariant = Color(0xFFF4F5FE),
    onSurfaceVariant = Color(0xFF6A6E8C),
    outline = Color(0xFFCFD4F8),
    outlineVariant = Color(0xFFE5E8F6),
    error = Color(0xFFE0533F),
    errorContainer = Color(0xFFFDEDEA),
    onErrorContainer = Color(0xFF7A2418)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CE7FF),
    onPrimary = Color(0xFF04101C),
    primaryContainer = Color(0x247CE7FF),
    onPrimaryContainer = Color(0xFFBFF3FF),
    secondary = Color(0xFF6FC3FF),
    onSecondary = Color(0xFF04101C),
    secondaryContainer = Color(0xFF1E2A4C),
    onSecondaryContainer = Color(0xFFD8E3FF),
    tertiary = Color(0xFF5FE3B0),
    onTertiary = Color(0xFF04211A),
    tertiaryContainer = Color(0x245FE3B0),
    onTertiaryContainer = Color(0xFFC9F8E7),
    background = Color(0xFF070B1A),
    onBackground = Color(0xFFF3F7FF),
    surface = Color(0xFF121A34),
    onSurface = Color(0xFFF3F7FF),
    surfaceVariant = Color(0xFF1E2A4C),
    onSurfaceVariant = Color(0xFFA9B8E6),
    outline = Color(0x4D96BEFF),
    outlineVariant = Color(0x1F96BEFF),
    error = Color(0xFFFF7FA0),
    errorContainer = Color(0x24FF7FA0),
    onErrorContainer = Color(0xFFFFD5E0)
)

private val PocketTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun PocketAgentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    PocketAgentTheme(
        mode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
        dynamicColor = dynamicColor,
        content = content
    )
}

/**
 * 按 ThemeMode 解析实际深浅色；SYSTEM 时跟随系统。
 */
@Composable
fun PocketAgentTheme(
    mode: ThemeMode,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColors
        else -> LightColors
    }

    val extraColors = if (useDark) DarkExtra else LightExtra

    CompositionLocalProvider(LocalPocketColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PocketTypography,
            content = content
        )
    }
}
