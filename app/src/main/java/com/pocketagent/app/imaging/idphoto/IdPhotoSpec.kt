package com.pocketagent.app.imaging.idphoto

import kotlin.math.roundToInt

/** 证件照统一按 300 DPI 出图，毫米尺寸换算成像素。 */
const val ID_PHOTO_DPI = 300

/**
 * 证件照规格。国内常用尺寸全按毫米定义，少数考试只认像素，就用 [fixedWidth]/[fixedHeight]。
 */
data class IdPhotoPreset(
    val id: String,
    val name: String,
    val note: String = "",
    private val mmWidth: Float = 0f,
    private val mmHeight: Float = 0f,
    val fixedWidth: Int = 0,
    val fixedHeight: Int = 0
) {
    val widthPx: Int
        get() = if (fixedWidth > 0) fixedWidth else (mmWidth / 25.4f * ID_PHOTO_DPI).roundToInt()

    val heightPx: Int
        get() = if (fixedHeight > 0) fixedHeight else (mmHeight / 25.4f * ID_PHOTO_DPI).roundToInt()

    val aspect: Float get() = widthPx.toFloat() / heightPx.toFloat()

    /** 尺寸说明，例如「25×35mm · 295×413px」。 */
    val detail: String
        get() = if (fixedWidth > 0) {
            "${fixedWidth}×${fixedHeight}px"
        } else {
            "${mmWidth.roundToInt()}×${mmHeight.roundToInt()}mm · ${widthPx}×${heightPx}px"
        }
}

object IdPhotoPresets {

    val all: List<IdPhotoPreset> = listOf(
        IdPhotoPreset("one-inch", "一寸", "报名、简历最常用", mmWidth = 25f, mmHeight = 35f),
        IdPhotoPreset("small-one", "小一寸", "学生证、健康证", mmWidth = 22f, mmHeight = 32f),
        IdPhotoPreset("large-one", "大一寸", "护照、签证", mmWidth = 33f, mmHeight = 48f),
        IdPhotoPreset("two-inch", "二寸", "简历、职称", mmWidth = 35f, mmHeight = 49f),
        IdPhotoPreset("small-two", "小二寸", "毕业证、工作证", mmWidth = 35f, mmHeight = 45f),
        IdPhotoPreset("passport", "护照", "33×48mm", mmWidth = 33f, mmHeight = 48f),
        IdPhotoPreset("visa", "签证", "35×45mm", mmWidth = 35f, mmHeight = 45f),
        IdPhotoPreset("social-card", "社保卡", "26×32mm", mmWidth = 26f, mmHeight = 32f),
        IdPhotoPreset("driving", "驾驶证", "22×32mm", mmWidth = 22f, mmHeight = 32f),
        IdPhotoPreset("exam-480", "考研报名", "只认 480×640", fixedWidth = 480, fixedHeight = 640),
        IdPhotoPreset("teacher", "教师资格", "25×35mm", mmWidth = 25f, mmHeight = 35f),
        IdPhotoPreset("resume", "简历照", "25×35mm", mmWidth = 25f, mmHeight = 35f)
    )

    fun byId(id: String): IdPhotoPreset = all.firstOrNull { it.id == id } ?: all.first()

    fun custom(widthMm: Float, heightMm: Float): IdPhotoPreset {
        val w = widthMm.coerceIn(10f, 120f)
        val h = heightMm.coerceIn(10f, 120f)
        return IdPhotoPreset("custom", "自定义", "${w.roundToInt()}×${h.roundToInt()}mm", mmWidth = w, mmHeight = h)
    }
}

/** 换底色用的常用纯色。 */
data class IdPhotoBackground(val id: String, val name: String, val color: Int)

object IdPhotoBackgrounds {
    val all: List<IdPhotoBackground> = listOf(
        IdPhotoBackground("white", "白底", 0xFFFFFFFF.toInt()),
        IdPhotoBackground("blue", "蓝底", 0xFF438EDB.toInt()),
        IdPhotoBackground("deep-blue", "深蓝", 0xFF2E5C93.toInt()),
        IdPhotoBackground("red", "红底", 0xFFD9001B.toInt()),
        IdPhotoBackground("grey", "浅灰", 0xFFE8EBF0.toInt())
    )

    fun byId(id: String): IdPhotoBackground = all.firstOrNull { it.id == id } ?: all.first()
}

/** 排版用相纸，按 300 DPI 换算成像素。 */
data class IdPhotoPaper(val id: String, val name: String, val widthPx: Int, val heightPx: Int) {
    val label: String get() = "${name} · ${widthPx}×${heightPx}px"
}

object IdPhotoPapers {
    val all: List<IdPhotoPaper> = listOf(
        IdPhotoPaper("p6", "6 寸", 1795, 1205),
        IdPhotoPaper("p5", "5 寸", 1500, 1051),
        IdPhotoPaper("a4", "A4", 2480, 3508)
    )
}