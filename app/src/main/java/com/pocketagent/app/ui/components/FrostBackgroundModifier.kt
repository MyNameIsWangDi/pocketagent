package com.pocketagent.app.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.pocketagent.app.ui.theme.PocketExtraColors

/**
 * 霜蓝页面背景：渐变底 + 左上冷蓝光晕 + 右上暖橙光晕。
 *
 * 对应 lvyou ui-next.wxss：
 * ```
 * background:
 *   radial-gradient(120% 48% at 6% -8%, #E5E9FB 0%, transparent 62%),
 *   radial-gradient(96% 42% at 98% 0%, #FCEDE6 0%, transparent 58%),
 *   linear-gradient(180deg, #F3F4FC 0%, #F6F7FD 52%, #FAFBFF 100%);
 * ```
 * 用 drawBehind 绘制，不占用布局空间。
 */
fun Modifier.frostBackground(extra: PocketExtraColors): Modifier = this
    .drawBehind {
        // 底色渐变
        drawRect(brush = extra.pageBackground)
        // 左上冷蓝光晕
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(extra.thinkingBg.copy(alpha = 0.92f), androidx.compose.ui.graphics.Color.Transparent),
                center = Offset(size.width * 0.06f, -size.height * 0.06f),
                radius = size.width * 1.15f
            )
        )
        // 右上暖橙光晕
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(extra.coralSoft.copy(alpha = 0.62f), androidx.compose.ui.graphics.Color.Transparent),
                center = Offset(size.width * 0.98f, 0f),
                radius = size.width * 0.92f
            )
        )
    }
