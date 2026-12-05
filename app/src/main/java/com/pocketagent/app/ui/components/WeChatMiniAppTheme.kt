package com.pocketagent.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 微信小程序风格的主题覆盖。
 *
 * 参考微信小程序的实际观感：
 *  - 背景：`#EDEDED`（浅灰，不是纯白）
 *  - 卡片：纯白 + 无边框 + 极轻阴影，圆角 8dp（比 App 的 16dp 小）
 *  - 主色：微信绿 `#07C160`
 *  - 文字：`#191919` 主 / `#888888` 次
 *  - 按钮：绿色填充、圆角 8dp、字号 16
 *  - 分割线：`#E5E5E5` 极细
 *
 * 做法：构造一份「微信版」的 PocketExtraColors，用 CompositionLocal
 * 覆盖给子树，这样 AiViewRenderer 里所有读 LocalPocketColors 的地方
 * 自动变成微信风，不需要改渲染逻辑。
 */
@Composable
fun WeChatMiniAppTheme(content: @Composable () -> Unit) {
    val base = LocalPocketColors.current
    val wx = remember(base) {
        val wxGrad = Brush.linearGradient(colors = listOf(Color(0xFF09BB5A), Color(0xFF07C160)))
        base.copy(
            // 微信绿作为强调色
            thinkingAccent = WeChatGreen,
            thinkingBg = Color(0xFFE8F7EE),
            // 卡片：纯白，几乎无边框
            cardElevated = Color(0xFFFFFFFF),
            surfaceSoft = Color(0xFFF7F7F7),
            borderSubtle = Color(0xFFE5E5E5),
            borderSoft = Color(0xFFEDEDED),
            // 主按钮用微信绿
            coral = WeChatGreen,
            coralSoft = Color(0xFFE8F7EE),
            coralGradient = wxGrad,
            accentGradient = wxGrad,
            success = Color(0xFF07C160),
            successContainer = Color(0xFFE8F7EE)
        )
    }
    CompositionLocalProvider(
        LocalPocketColors provides wx,
        // 微信风格：卡片圆角更小、文字更接近纯黑
        LocalMiniAppStyle provides MiniAppStyle.WECHAT
    ) {
        content()
    }
}

/** 微信绿 */
val WeChatGreen = Color(0xFF07C160)

/** 小程序视觉风格标记，渲染器据此微调圆角/间距。 */
enum class MiniAppStyle { DEFAULT, WECHAT }

/** 当前小程序风格。默认 DEFAULT（跟随 App 霜蓝）。 */
val LocalMiniAppStyle = androidx.compose.runtime.staticCompositionLocalOf {
    MiniAppStyle.DEFAULT
}
