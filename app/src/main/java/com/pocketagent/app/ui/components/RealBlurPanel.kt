package com.pocketagent.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 真实高斯模糊面板（Android 12 / API 31+）。
 *
 * 原理：Compose 的 `Modifier.blur()` 在 API 31+ 会走 `RenderEffect.createBlurEffect`
 * （真正的 GPU 高斯模糊），低版本自动降级为无操作。
 *
 * 这里模糊的是「面板背后那张背景层」——即霜蓝渐变 + 光晕，
 * 再叠一层半透明玻璃色，得到类似 CSS `backdrop-filter: blur()` 的观感。
 *
 * 注意：Compose 无法直接采样「正在滚动的列表内容」做 backdrop-filter，
 * 那需要 PixelCopy / RenderNode 抓帧，代价大且需要真机调校。
 * 因此本组件模糊的是页面装饰背景，不模糊消息正文。
 */
@Composable
fun RealBlurPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    /** 模糊半径；API 31+ 生效 */
    blurRadius: Dp = 22.dp,
    /** 玻璃色透明度叠加（0f 完全透明，1f 完全不透明） */
    tintAlpha: Float = 0.72f,
    borderWidth: Dp = 1.dp,
    /** 自定义玻璃填色（自带 alpha，传入后忽略 tintAlpha） */
    tintColor: Color? = null,
    /** 自定义描边色 */
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalPocketColors.current
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = modifier.clip(shape)) {
        // ---- 底层：被模糊的背景（渐变 + 光晕）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    // API 31+ 才真正模糊；低版本保持原样（仍由玻璃色兜底）
                    if (supported) Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded)
                    else Modifier
                )
                .background(extra.pageBackground)
                // 深浅色都铺一层极淡品牌光晕，暗色下避免玻璃发死黑
                .background(extra.pageGlow)
                .then(
                    if (!extra.isDark) {
                        Modifier
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        extra.thinkingBg.copy(alpha = 0.95f),
                                        Color.Transparent
                                    ),
                                    center = Offset(0.06f, -0.06f),
                                    radius = 1200f
                                )
                            )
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
                    } else Modifier
                )
        )

        // ---- 上层：玻璃色 + 描边
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    tintColor ?: extra.cardElevated.copy(
                        alpha = if (supported) tintAlpha else (tintAlpha + 0.2f).coerceAtMost(1f)
                    )
                )
                .border(borderWidth, borderColor ?: extra.glassBorder, shape)
        )

        content()
    }
}

/**
 * 顶部 / 底部悬浮条的专用模糊底：
 * 只负责铺满并做模糊，不带圆角，由调用方自己控制裁剪。
 */
@Composable
fun RealBlurBackdrop(
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    tintAlpha: Float = 0.7f,
    /** 自定义玻璃填色（自带 alpha） */
    tintColor: Color? = null
) {
    val extra = LocalPocketColors.current
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(
        modifier = modifier
            .then(
                if (supported) Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded)
                else Modifier
            )
            .background(extra.pageBackground)
            .background(extra.pageGlow)
            .then(
                if (!extra.isDark) {
                    Modifier
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    extra.thinkingBg.copy(alpha = 0.95f),
                                    Color.Transparent
                                ),
                                center = Offset(0.06f, -0.06f),
                                radius = 1200f
                            )
                        )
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
                } else Modifier
            )
            .background(
                tintColor ?: extra.cardElevated.copy(
                    alpha = if (supported) tintAlpha else (tintAlpha + 0.2f).coerceAtMost(1f)
                )
            )
    )
}
