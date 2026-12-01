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
    val isDark: Boolean,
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
    // ---- 毛玻璃（frosted glass）token
    /** 玻璃面板填充（半透明） */
    val glassFill: Color,
    /** 更实的玻璃（菜单/弹层，避免文字糊在背景上） */
    val glassFillStrong: Color,
    /** 玻璃描边 */
    val glassBorder: Color,
    /** 玻璃顶部高光渐变 */
    val glassHighlight: Brush,
    /** 页面角落的品牌色光晕（浅色保留柔和光晕，深色保持干净极简） */
    val pageGlow: Brush
)

private val LightExtra = PocketExtraColors(
    isDark = false,
    borderSubtle = Color(0x1F2E346E),
    borderSoft = Color(0x122E346E),
    cardElevated = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF7F8FD),
    assistantSurface = Color(0xFFFFFFFF),
    thinkingBg = Color(0xFFF4F5FE),
    thinkingAccent = Color(0xFF4A5FE0),
    toolBg = Color(0xFFE7F5F0),
    toolAccent = Color(0xFF2E9C7E),
    success = Color(0xFF2E9C7E),
    successContainer = Color(0xFFE7F5F0),
    warning = Color(0xFFE08A3C),
    warningContainer = Color(0xFFFDF0E3),
    coral = Color(0xFFFF7A5C),
    coralSoft = Color(0xFFFFF0EB),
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

/** 极简克制的深色模式：中性深灰层级 + 细微描边 + 克制低饱和点缀，去除了高饱和霓虹蓝粉渐变与光晕。 */
private val DarkExtra = PocketExtraColors(
    isDark = true,
    borderSubtle = Color(0xFF2A2D35),
    borderSoft = Color(0xFF20232A),
    cardElevated = Color(0xFF181A1F),
    surfaceSoft = Color(0xFF21242B),
    assistantSurface = Color(0xFF17191E),
    thinkingBg = Color(0xFF1E222D),
    thinkingAccent = Color(0xFF8EA2FF),
    toolBg = Color(0xFF182420),
    toolAccent = Color(0xFF63C79B),
    success = Color(0xFF63C79B),
    successContainer = Color(0x2263C79B),
    warning = Color(0xFFE2A866),
    warningContainer = Color(0x22E2A866),
    coral = Color(0xFFE07A62),
    coralSoft = Color(0x22E07A62),
    accentGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF4757A8), Color(0xFF3D4B94))
    ),
    coralGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFDC7860), Color(0xFFC9654E))
    ),
    userBubbleGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF2A3142), Color(0xFF242A39))
    ),
    heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF1B1E26), Color(0xFF14171D))
    ),
    pageBackground = Brush.verticalGradient(
        colors = listOf(Color(0xFF101114), Color(0xFF111216))
    ),
    glassFill = Color(0xCC181A1F),
    glassFillStrong = Color(0xF2181A1F),
    glassBorder = Color(0xFF2A2D35),
    glassHighlight = Brush.verticalGradient(
        colors = listOf(Color(0x14FFFFFF), Color(0x00FFFFFF))
    ),
    pageGlow = Brush.radialGradient(
        colors = listOf(Color.Transparent, Color.Transparent),
        radius = 1f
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
    tertiaryContainer = Color(0xFFE7F5F0),
    onTertiaryContainer = Color(0xFF0C3B2C),
    background = Color(0xFFF3F4FC),
    onBackground = Color(0xFF1B1D2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1D2E),
    surfaceVariant = Color(0xFFF7F8FD),
    onSurfaceVariant = Color(0xFF6A6E8C),
    outline = Color(0xFFCFD4F8),
    outlineVariant = Color(0xFFE9EBF7),
    error = Color(0xFFE0533F),
    errorContainer = Color(0xFFFDEDEA),
    onErrorContainer = Color(0xFF7A2418)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8EA2FF),
    onPrimary = Color(0xFF10131C),
    primaryContainer = Color(0xFF232838),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFF9AA4B8),
    onSecondary = Color(0xFF101114),
    secondaryContainer = Color(0xFF21242B),
    onSecondaryContainer = Color(0xFFDCE0E8),
    tertiary = Color(0xFF63C79B),
    onTertiary = Color(0xFF0C1D15),
    tertiaryContainer = Color(0xFF182620),
    onTertiaryContainer = Color(0xFFC8EEDF),
    background = Color(0xFF101114),
    onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF181A1F),
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF21242B),
    onSurfaceVariant = Color(0xFF969CA8),
    outline = Color(0xFF333741),
    outlineVariant = Color(0xFF24272F),
    error = Color(0xFFE57373),
    errorContainer = Color(0xFF2C1B1E),
    onErrorContainer = Color(0xFFF8C6C9)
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
            shapes = PocketShapes,
            content = content
        )
    }
}
