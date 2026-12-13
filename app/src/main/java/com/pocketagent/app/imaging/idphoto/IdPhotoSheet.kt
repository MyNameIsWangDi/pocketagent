package com.pocketagent.app.imaging.idphoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min

/** 一张相纸上能排多少张、每张多大。 */
data class SheetLayout(
    val cols: Int,
    val rows: Int,
    val photoWidth: Int,
    val photoHeight: Int,
    val gap: Int,
    val markLength: Int
) {
    val count: Int get() = cols * rows

    val sheetWidth: Int get() = cols * photoWidth + (cols - 1) * gap
    val sheetHeight: Int get() = rows * photoHeight + (rows - 1) * gap
}

/**
 * 排版打印：把一张证件照拼成可冲印的整版（6 寸 / 5 寸 / A4），带裁切角标。
 * 300 DPI 下 1mm ≈ 11.81px，间距 3mm、边距 8mm，和线下冲印店的习惯一致。
 */
object IdPhotoSheet {

    private const val PX_PER_MM = ID_PHOTO_DPI / 25.4f

    private fun mm(value: Float): Int = (value * PX_PER_MM).toInt()

    fun layout(paper: IdPhotoPaper, photoWidth: Int, photoHeight: Int): SheetLayout {
        val gap = mm(3f)
        val margin = mm(8f)
        val availableW = paper.widthPx - margin * 2
        val availableH = paper.heightPx - margin * 2

        var pw = photoWidth
        var ph = photoHeight
        var cols = (availableW + gap) / (pw + gap)
        var rows = (availableH + gap) / (ph + gap)

        if (cols < 1 || rows < 1) {
            // 规格太大就先等比缩到能放下一张，宁可小一点也不能排不出。
            val scale = min(
                availableW.toFloat() / photoWidth,
                availableH.toFloat() / photoHeight
            )
            pw = max(1, (photoWidth * scale).toInt())
            ph = max(1, (photoHeight * scale).toInt())
            cols = max(1, (availableW + gap) / (pw + gap))
            rows = max(1, (availableH + gap) / (ph + gap))
        }

        return SheetLayout(
            cols = max(1, cols),
            rows = max(1, rows),
            photoWidth = pw,
            photoHeight = ph,
            gap = gap,
            markLength = mm(3f)
        )
    }

    fun compose(photo: Bitmap, paper: IdPhotoPaper, layout: SheetLayout): Bitmap {
        val out = Bitmap.createBitmap(paper.widthPx, paper.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val gridWidth = layout.sheetWidth
        val gridHeight = layout.sheetHeight
        val startX = (paper.widthPx - gridWidth) / 2
        val startY = (paper.heightPx - gridHeight) / 2

        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (row in 0 until layout.rows) {
            for (col in 0 until layout.cols) {
                val x = startX + col * (layout.photoWidth + layout.gap)
                val y = startY + row * (layout.photoHeight + layout.gap)
                canvas.drawBitmap(
                    photo,
                    null,
                    Rect(x, y, x + layout.photoWidth, y + layout.photoHeight),
                    photoPaint
                )
            }
        }

        drawCropMarks(canvas, startX, startY, layout)
        return out
    }

    /** 每个格子四角画 L 形短线，方便沿角剪开。 */
    private fun drawCropMarks(canvas: Canvas, startX: Int, startY: Int, layout: SheetLayout) {
        val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9AA0A6")
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val len = layout.markLength
        val offset = 2
        for (row in 0 until layout.rows) {
            for (col in 0 until layout.cols) {
                val x = startX + col * (layout.photoWidth + layout.gap)
                val y = startY + row * (layout.photoHeight + layout.gap)
                val right = x + layout.photoWidth
                val bottom = y + layout.photoHeight

                canvas.drawLine((x - offset).toFloat(), (y - offset).toFloat(), (x - offset + len).toFloat(), (y - offset).toFloat(), mark)
                canvas.drawLine((x - offset).toFloat(), (y - offset).toFloat(), (x - offset).toFloat(), (y - offset + len).toFloat(), mark)

                canvas.drawLine((right + offset - len).toFloat(), (y - offset).toFloat(), (right + offset).toFloat(), (y - offset).toFloat(), mark)
                canvas.drawLine((right + offset).toFloat(), (y - offset).toFloat(), (right + offset).toFloat(), (y - offset + len).toFloat(), mark)

                canvas.drawLine((x - offset).toFloat(), (bottom + offset).toFloat(), (x - offset + len).toFloat(), (bottom + offset).toFloat(), mark)
                canvas.drawLine((x - offset).toFloat(), (bottom + offset - len).toFloat(), (x - offset).toFloat(), (bottom + offset).toFloat(), mark)

                canvas.drawLine((right + offset - len).toFloat(), (bottom + offset).toFloat(), (right + offset).toFloat(), (bottom + offset).toFloat(), mark)
                canvas.drawLine((right + offset).toFloat(), (bottom + offset - len).toFloat(), (right + offset).toFloat(), (bottom + offset).toFloat(), mark)
            }
        }
    }
}