package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 毛玻璃面板。
 *
 * Compose 没有原生 backdrop-filter，这里用两层手段逼近 lvyou 的
 * `rgba(255,255,255,.82) + backdrop-filter: blur(20rpx) saturate(150%)`：
 *  1. 半透明填充 + 1dp 白色描边（内高光）+ 可选顶部高光渐变；
 *  2. 填充色本身带 alpha，配合页面光晕背景即可产生"透过玻璃"的观感。
 *
 * 放在有背景的容器上使用，自身负责圆角裁剪与描边。
 */
@Composable
fun FrostedPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    /** 更实的玻璃（菜单/弹层），避免背景透过来影响可读性 */
    strong: Boolean = false,
    /** 叠加品牌色微光，用于强调卡 */
    tinted: Boolean = false,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalPocketColors.current
    val fill = if (strong) extra.glassFillStrong else extra.glassFill

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .then(
                if (tinted) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                extra.thinkingBg.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        )
                    )
                } else Modifier
            )
            .border(borderWidth, extra.glassBorder, shape),
        content = content
    )
}

/**
 * 页面背景：霜蓝渐变 + 两处径向光晕（左上冷蓝、右上暖橙），
 * 对应 lvyou 的
 * `radial-gradient(120% 48% at 6% -8%, #E5E9FB ...)` +
 * `radial-gradient(96% 42% at 98% 0%, #FCEDE6 ...)`。
 */
@Composable
fun FrostBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalPocketColors.current
    Box(modifier = modifier.background(extra.pageBackground)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(extra.thinkingBg, Color.Transparent),
                        center = Offset(0.06f, -0.06f),
                        radius = 1200f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            extra.coralSoft.copy(alpha = 0.7f),
                            Color.Transparent
                        ),
                        center = Offset(0.98f, 0f),
                        radius = 900f
                    )
                )
        )
        content()
    }
}
