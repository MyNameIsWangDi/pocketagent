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
    /** 页面角落的品牌色光晕（浅色保留柔和光晕，深色给一层极淡冷蓝，避免死黑） */
    val pageGlow: Brush,
    // ---- 霜蓝顶栏 / 侧栏（对应 lvyou `.nav-bar`）
    /** 顶栏玻璃胶囊填充：浅色 rgba(255,255,255,.82)，深色冷蓝玻璃 */
    val navBarFill: Color,
    /** 顶栏玻璃胶囊描边：rgba(46,52,110,.10) */
    val navBarBorder: Color,
    /** 顶栏柔和投影：rgba(46,52,110,.14) */
    val navBarShadow: Color,
    /** 侧栏玻璃容器背景（渐变，避免整块灰） */
    val drawerFill: Brush,
    /** 列表/侧栏选中态填充（品牌浅底，替代中性灰） */
    val selectionFill: Color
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
    ),
    navBarFill = Color(0xD1FFFFFF),          // rgba(255,255,255,.82)
    navBarBorder = Color(0x1A2E346E),        // rgba(46,52,110,.10)
    navBarShadow = Color(0x242E346E),        // rgba(46,52,110,.14)
    drawerFill = Brush.verticalGradient(
        colors = listOf(Color(0xF7FFFFFF), Color(0xF2FAFBFF), Color(0xF0FFFFFF))
    ),
    selectionFill = Color(0xFFE9EBFD)        // brand-100
)

/**
 * 深色模式：霜蓝的夜版。
 *
 * 用「冷调深蓝黑」而不是中性灰，层级靠亮度差 + 低透明品牌蓝描边拉开；
 * 文字、图标、描边整体提亮到可读阈值，避免暗色下发灰、发糊。
 */
private val DarkExtra = PocketExtraColors(
    isDark = true,
    borderSubtle = Color(0x3D8FA3FF),   // 冷蓝描边，替代中性灰线
    borderSoft = Color(0x1F8FA3FF),
    cardElevated = Color(0xFF171B26),
    surfaceSoft = Color(0xFF1C212F),    // 冷灰蓝，不再发脏灰
    assistantSurface = Color(0xFF161A24),
    thinkingBg = Color(0xFF1E2436),
    thinkingAccent = Color(0xFF9AA9FF),
    toolBg = Color(0xFF15251F),
    toolAccent = Color(0xFF6FD3A6),
    success = Color(0xFF6FD3A6),
    successContainer = Color(0x2E6FD3A6),
    warning = Color(0xFFE8B477),
    warningContainer = Color(0x2EE8B477),
    coral = Color(0xFFF08A6E),
    coralSoft = Color(0x2EF08A6E),
    accentGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF5A6BE0), Color(0xFF4453C6))
    ),
    coralGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFE8846A), Color(0xFFD06A52))
    ),
    userBubbleGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF2F3A5C), Color(0xFF262E49))
    ),
    heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF182033), Color(0xFF10141F))
    ),
    pageBackground = Brush.verticalGradient(
        colors = listOf(Color(0xFF0B0D14), Color(0xFF0E1119), Color(0xFF101522))
    ),
    glassFill = Color(0xD11A2130),
    glassFillStrong = Color(0xF0141822),
    glassBorder = Color(0x33FFFFFF),
    glassHighlight = Brush.verticalGradient(
        colors = listOf(Color(0x1FFFFFFF), Color(0x00FFFFFF))
    ),
    pageGlow = Brush.radialGradient(
        colors = listOf(Color(0x33202C4E), Color(0x00202C4E)),
        radius = 900f
    ),
    navBarFill = Color(0xE8161B26),        // 冷蓝玻璃，替代纯黑
    navBarBorder = Color(0x338FA3FF),
    navBarShadow = Color(0x66000000),
    drawerFill = Brush.verticalGradient(
        colors = listOf(Color(0xF60D1118), Color(0xF6141825), Color(0xF60C1017))
    ),
    selectionFill = Color(0x2E8FA3FF)      // 品牌蓝 18%，有色彩不是灰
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
    // 容器层级：统一成霜蓝冷白，避免 Material 默认灰调
    surfaceDim = Color(0xFFE7E9F6),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFF),
    surfaceContainer = Color(0xFFF7F8FD),
    surfaceContainerHigh = Color(0xFFF2F4FC),
    surfaceContainerHighest = Color(0xFFEDEFF9),
    error = Color(0xFFE0533F),
    errorContainer = Color(0xFFFDEDEA),
    onErrorContainer = Color(0xFF7A2418)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9AABFF),
    onPrimary = Color(0xFF0A0E1A),
    primaryContainer = Color(0xFF242C46),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFFAFB9D4),
    onSecondary = Color(0xFF0A0E1A),
    secondaryContainer = Color(0xFF1F2534),
    onSecondaryContainer = Color(0xFFE1E7F5),
    tertiary = Color(0xFF6FD3A6),
    onTertiary = Color(0xFF07211A),
    tertiaryContainer = Color(0xFF172A23),
    onTertiaryContainer = Color(0xFFCDF2E2),
    background = Color(0xFF0B0D14),
    onBackground = Color(0xFFF1F3FA),
    surface = Color(0xFF171B26),
    onSurface = Color(0xFFF1F3FA),
    surfaceVariant = Color(0xFF1C212F),
    onSurfaceVariant = Color(0xFFA7AFC4),   // 提亮：暗色下次要文字可读
    outline = Color(0xFF3D4760),
    outlineVariant = Color(0xFF262C3B),
    // 容器层级：冷调深蓝黑，替换 Material 默认的紫灰，菜单/弹层不再是灰块
    surfaceDim = Color(0xFF0B0D14),
    surfaceBright = Color(0xFF232A3A),
    surfaceContainerLowest = Color(0xFF0E1118),
    surfaceContainerLow = Color(0xFF141823),
    surfaceContainer = Color(0xFF171B26),
    surfaceContainerHigh = Color(0xFF1B2030),
    surfaceContainerHighest = Color(0xFF1F2536),
    error = Color(0xFFF08C8C),
    errorContainer = Color(0xFF33191C),
    onErrorContainer = Color(0xFFFBD0D2)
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
