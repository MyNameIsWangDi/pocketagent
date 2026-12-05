package com.pocketagent.app.ui.components

/**
 * 原生小程序的设计令牌。
 *
 * 目的：让 AI 即使**什么都不写样式**，产出的界面也有统一的间距、圆角、字号层级，
 * 而不是一堆挤在一起、字号相同、没有层次的控件。
 *
 * 所有数值都取 4 的倍数，保证任意组合下节奏一致。
 */
internal object MiniDesign {
    // ---- 间距（dp）
    const val GAP_XS = 4f
    const val GAP_SM = 8f
    const val GAP = 10f
    const val GAP_LG = 16f
    const val GAP_XL = 24f

    const val PAD_CARD = 16f
    const val PAD_SCREEN = 16f
    const val PAD_SECTION = 4f

    // ---- 圆角（dp）
    const val RADIUS_CARD = 16f
    const val RADIUS_TILE = 14f
    const val RADIUS_CTRL = 12f
    const val RADIUS_PILL = 999f

    // ---- 字号（sp）
    const val FS_HERO = 26f
    const val FS_TITLE = 17f
    const val FS_BODY = 14.5f
    const val FS_CAPTION = 12.5f
    const val FS_METRIC = 22f

    // ---- 常用行高倍率
    const val LINE = 1.45f
}

/**
 * 允许的间距档位（全局唯一事实来源）。
 *
 * 渲染器默认值、提示词说明、交付前设计体检都读这里，
 * 避免「规范说 10 可以用、体检却判 10 违规」这种自相矛盾。
 */
internal object MiniGaps {
    val ALLOWED = setOf(4f, 8f, 10f, 12f, 16f, 20f, 24f)
    val DISPLAY = ALLOWED.joinToString(" / ") { it.toInt().toString() }
}

/** 按钮视觉级别。AI 用 `variant` 指定，默认 primary。 */
internal enum class ButtonVariant { PRIMARY, SECONDARY, GHOST, DANGER }

internal fun buttonVariantOf(raw: String?): ButtonVariant = when (raw?.lowercase()) {
    "secondary", "soft", "tinted" -> ButtonVariant.SECONDARY
    "ghost", "text", "plain" -> ButtonVariant.GHOST
    "danger", "destructive", "warn" -> ButtonVariant.DANGER
    else -> ButtonVariant.PRIMARY
}
