package com.pocketagent.app.imaging.frame

import org.json.JSONObject

/** 画布底色：纯色、线性渐变、原图高斯模糊。 */
enum class BackgroundMode {
    SOLID,
    GRADIENT,
    BLUR
}

/**
 * 加边框 + 水印的全部参数。
 *
 * 所有几何量都用「相对画布宽度的比例」表示，这样同一套参数在预览图和原图上
 * 出来的效果完全一致，不会出现小图好看、导出后框变细的问题。
 */
data class FrameSpec(
    // ── 画布 ──────────────────────────────────────────────
    /** 0=原图比例 1=1:1 2=4:5 3=3:4 4=16:9 5=9:16 6=2:3 */
    val aspectIndex: Int = 0,
    val linkMargins: Boolean = true,
    val marginTop: Float = 0.06f,
    val marginBottom: Float = 0.06f,
    val marginLeft: Float = 0.06f,
    val marginRight: Float = 0.06f,
    /** 外框整体圆角（含背景），0 表示直角。 */
    val canvasRadius: Float = 0f,
    /** 图片自身圆角。 */
    val imageRadius: Float = 0.015f,
    val bgMode: BackgroundMode = BackgroundMode.SOLID,
    val bgColor: Int = 0xFFFFFFFF.toInt(),
    val bgColor2: Int = 0xFFE9ECF2.toInt(),
    /** 渐变角度，0=从左到右，90=从上到下。 */
    val gradientAngle: Float = 135f,
    /** 模糊半径，0..1。 */
    val blurStrength: Float = 0.5f,
    /** 模糊背景上压一层黑的浓度，0..0.6，让白字更清楚。 */
    val blurDim: Float = 0.18f,

    // ── 描边与投影 ────────────────────────────────────────
    /** 图片内描边宽度（相对宽度）。 */
    val innerStroke: Float = 0f,
    val innerStrokeColor: Int = 0xFF000000.toInt(),
    /** 画布外描边宽度。 */
    val outerStroke: Float = 0f,
    val outerStrokeColor: Int = 0xFFFFFFFF.toInt(),
    val shadow: Boolean = false,
    val shadowStrength: Float = 0.35f,

    // ── 水印 ──────────────────────────────────────────────
    val watermarkText: String = "",
    /** 字号相对画布宽度。 */
    val watermarkSize: Float = 0.032f,
    val watermarkColor: Int = 0xFF000000.toInt(),
    val watermarkAlpha: Float = 0.5f,
    /** 九宫格：0 左上 … 4 居中 … 8 右下。平铺时忽略。 */
    val watermarkPosition: Int = 6,
    val watermarkRotation: Float = 0f,
    val watermarkTile: Boolean = false,
    val tileAngle: Float = -28f,
    /** 平铺间距（相对宽度）。 */
    val tileGap: Float = 0.26f,
    val watermarkBold: Boolean = true,
    val showDate: Boolean = false,
    val showModel: Boolean = false,

    // ── 导出 ──────────────────────────────────────────────
    val exportPng: Boolean = false
) {
    val targetRatio: Float
        get() = when (aspectIndex) {
            1 -> 1f
            2 -> 4f / 5f
            3 -> 3f / 4f
            4 -> 16f / 9f
            5 -> 9f / 16f
            6 -> 2f / 3f
            else -> 0f
        }

    /** 左/右、上/下边距同步调整，UI 里勾「四边统一」时用。 */
    fun withUniformMargin(v: Float): FrameSpec = copy(
        marginTop = v, marginBottom = v, marginLeft = v, marginRight = v
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("aspectIndex", aspectIndex)
        put("linkMargins", linkMargins)
        put("marginTop", marginTop.toDouble())
        put("marginBottom", marginBottom.toDouble())
        put("marginLeft", marginLeft.toDouble())
        put("marginRight", marginRight.toDouble())
        put("canvasRadius", canvasRadius.toDouble())
        put("imageRadius", imageRadius.toDouble())
        put("bgMode", bgMode.name)
        put("bgColor", bgColor)
        put("bgColor2", bgColor2)
        put("gradientAngle", gradientAngle.toDouble())
        put("blurStrength", blurStrength.toDouble())
        put("blurDim", blurDim.toDouble())
        put("innerStroke", innerStroke.toDouble())
        put("innerStrokeColor", innerStrokeColor)
        put("outerStroke", outerStroke.toDouble())
        put("outerStrokeColor", outerStrokeColor)
        put("shadow", shadow)
        put("shadowStrength", shadowStrength.toDouble())
        put("watermarkText", watermarkText)
        put("watermarkSize", watermarkSize.toDouble())
        put("watermarkColor", watermarkColor)
        put("watermarkAlpha", watermarkAlpha.toDouble())
        put("watermarkPosition", watermarkPosition)
        put("watermarkRotation", watermarkRotation.toDouble())
        put("watermarkTile", watermarkTile)
        put("tileAngle", tileAngle.toDouble())
        put("tileGap", tileGap.toDouble())
        put("watermarkBold", watermarkBold)
        put("showDate", showDate)
        put("showModel", showModel)
        put("exportPng", exportPng)
    }

    companion object {
        val DEFAULT = FrameSpec()

        fun fromJson(o: JSONObject): FrameSpec = FrameSpec(
            aspectIndex = o.optInt("aspectIndex", 0),
            linkMargins = o.optBoolean("linkMargins", true),
            marginTop = o.optDouble("marginTop", 0.06).toFloat(),
            marginBottom = o.optDouble("marginBottom", 0.06).toFloat(),
            marginLeft = o.optDouble("marginLeft", 0.06).toFloat(),
            marginRight = o.optDouble("marginRight", 0.06).toFloat(),
            canvasRadius = o.optDouble("canvasRadius", 0.0).toFloat(),
            imageRadius = o.optDouble("imageRadius", 0.015).toFloat(),
            bgMode = runCatching {
                BackgroundMode.valueOf(o.optString("bgMode", "SOLID"))
            }.getOrDefault(BackgroundMode.SOLID),
            bgColor = o.optInt("bgColor", 0xFFFFFFFF.toInt()),
            bgColor2 = o.optInt("bgColor2", 0xFFE9ECF2.toInt()),
            gradientAngle = o.optDouble("gradientAngle", 135.0).toFloat(),
            blurStrength = o.optDouble("blurStrength", 0.5).toFloat(),
            blurDim = o.optDouble("blurDim", 0.18).toFloat(),
            innerStroke = o.optDouble("innerStroke", 0.0).toFloat(),
            innerStrokeColor = o.optInt("innerStrokeColor", 0xFF000000.toInt()),
            outerStroke = o.optDouble("outerStroke", 0.0).toFloat(),
            outerStrokeColor = o.optInt("outerStrokeColor", 0xFFFFFFFF.toInt()),
            shadow = o.optBoolean("shadow", false),
            shadowStrength = o.optDouble("shadowStrength", 0.35).toFloat(),
            watermarkText = o.optString("watermarkText", ""),
            watermarkSize = o.optDouble("watermarkSize", 0.032).toFloat(),
            watermarkColor = o.optInt("watermarkColor", 0xFF000000.toInt()),
            watermarkAlpha = o.optDouble("watermarkAlpha", 0.5).toFloat(),
            watermarkPosition = o.optInt("watermarkPosition", 6),
            watermarkRotation = o.optDouble("watermarkRotation", 0.0).toFloat(),
            watermarkTile = o.optBoolean("watermarkTile", false),
            tileAngle = o.optDouble("tileAngle", -28.0).toFloat(),
            tileGap = o.optDouble("tileGap", 0.26).toFloat(),
            watermarkBold = o.optBoolean("watermarkBold", true),
            showDate = o.optBoolean("showDate", false),
            showModel = o.optBoolean("showModel", false),
            exportPng = o.optBoolean("exportPng", false)
        )
    }
}

data class FramePreset(val name: String, val spec: FrameSpec)

/** 内置模板：点一下直接套用，之后还能继续改任意参数。 */
object FramePresets {

    val all: List<FramePreset> = listOf(
        FramePreset(
            "纯净白",
            FrameSpec(
                marginTop = 0.05f, marginBottom = 0.05f, marginLeft = 0.05f, marginRight = 0.05f,
                imageRadius = 0.02f,
                bgColor = 0xFFFFFFFF.toInt(),
                watermarkPosition = 6
            )
        ),
        FramePreset(
            "拍立得",
            FrameSpec(
                marginTop = 0.045f, marginLeft = 0.045f, marginRight = 0.045f, marginBottom = 0.16f,
                imageRadius = 0f, canvasRadius = 0f,
                bgColor = 0xFFFBFBF9.toInt(),
                watermarkText = "",
                watermarkPosition = 7, watermarkSize = 0.03f,
                watermarkColor = 0xFF6B6B6B.toInt(), watermarkAlpha = 0.75f
            )
        ),
        FramePreset(
            "黑卡",
            FrameSpec(
                marginTop = 0.075f, marginBottom = 0.075f, marginLeft = 0.075f, marginRight = 0.075f,
                imageRadius = 0.012f,
                bgColor = 0xFF101114.toInt(),
                watermarkText = "POCKETAGENT",
                watermarkColor = 0xFFFFFFFF.toInt(), watermarkAlpha = 0.42f,
                watermarkSize = 0.024f, watermarkPosition = 8
            )
        ),
        FramePreset(
            "胶片",
            FrameSpec(
                marginTop = 0.035f, marginBottom = 0.035f, marginLeft = 0.12f, marginRight = 0.12f,
                imageRadius = 0f,
                bgColor = 0xFF0B0B0C.toInt(),
                showDate = true, showModel = true,
                watermarkColor = 0xFFFFFFFF.toInt(), watermarkAlpha = 0.5f,
                watermarkSize = 0.022f, watermarkPosition = 8
            )
        ),
        FramePreset(
            "柔和投影",
            FrameSpec(
                marginTop = 0.085f, marginBottom = 0.085f, marginLeft = 0.085f, marginRight = 0.085f,
                imageRadius = 0.035f,
                bgColor = 0xFFF6F7F9.toInt(),
                shadow = true, shadowStrength = 0.32f
            )
        ),
        FramePreset(
            "模糊背景",
            FrameSpec(
                marginTop = 0.055f, marginBottom = 0.055f, marginLeft = 0.055f, marginRight = 0.055f,
                imageRadius = 0.03f,
                bgMode = BackgroundMode.BLUR,
                blurStrength = 0.55f, blurDim = 0.22f,
                watermarkColor = 0xFFFFFFFF.toInt(), watermarkAlpha = 0.55f,
                watermarkSize = 0.026f
            )
        ),
        FramePreset(
            "渐变紫",
            FrameSpec(
                marginTop = 0.07f, marginBottom = 0.07f, marginLeft = 0.07f, marginRight = 0.07f,
                imageRadius = 0.032f, canvasRadius = 0.045f,
                bgMode = BackgroundMode.GRADIENT,
                bgColor = 0xFF7B61FF.toInt(), bgColor2 = 0xFFFF7BC5.toInt(),
                gradientAngle = 135f
            )
        ),
        FramePreset(
            "极简细线",
            FrameSpec(
                marginTop = 0.025f, marginBottom = 0.025f, marginLeft = 0.025f, marginRight = 0.025f,
                imageRadius = 0f,
                bgColor = 0xFFFFFFFF.toInt(),
                outerStroke = 0.0025f, outerStrokeColor = 0xFFC9CDD4.toInt()
            )
        )
    )
}