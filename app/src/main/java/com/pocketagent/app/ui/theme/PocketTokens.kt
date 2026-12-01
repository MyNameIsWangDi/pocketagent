package com.pocketagent.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 霜蓝设计令牌：对应旅游攻略小程序 theme-next（霜蓝）。
 *
 * rpx 在 750 设计稿基准下换算为 Android dp，不把 rpx 数值直接抄进 Compose。
 */
object PocketSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

object PocketRadius {
    /** 大壳、页面卡片、设备框 */
    val shell = 32.dp

    /** 普通卡片 */
    val card = 22.dp

    /** 内层卡片 / 信息块 */
    val inner = 12.dp

    /** 输入框、小控件 */
    val control = 14.dp

    /** 按钮、标签、头像 */
    val pill = 999.dp

    val shellShape = RoundedCornerShape(shell)
    val cardShape = RoundedCornerShape(card)
    val innerShape = RoundedCornerShape(inner)
    val controlShape = RoundedCornerShape(control)
    val pillShape = RoundedCornerShape(pill)
}

val PocketShapes = Shapes(
    small = PocketRadius.controlShape,
    medium = PocketRadius.cardShape,
    large = PocketRadius.shellShape
)

object PocketShadow {
    val cardElevation = 2.dp
    val barElevation = 5.dp
    val smallElevation = 1.dp
}
