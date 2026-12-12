package com.pocketagent.app.imaging.frame

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.pocketagent.app.imaging.core.PixelBudget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 本地合成：背景（纯色 / 渐变 / 原图高斯模糊）+ 边距 + 圆角 + 描边 + 投影 + 水印。
 *
 * 全程 CPU Canvas，一次成型，不依赖网络和第三方库；所有尺寸都按画布宽度换算，
 * 因此 1400px 预览与 4000px 导出的视觉比例完全一致。
 */
object FrameComposer {

    fun compose(src: Bitmap, spec: FrameSpec, modelName: String? = null): Bitmap {
        val geo = Geometry.of(src.width, src.height, spec)
        val out = Bitmap.createBitmap(geo.canvasW, geo.canvasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // JPEG 没有透明通道，先铺白，避免圆角处导出后变黑块。
        canvas.drawColor(Color.WHITE)

        val canvasRadiusPx = spec.canvasRadius * geo.canvasW
        val outerPath = Path().apply {
            addRoundRect(
                RectF(0f, 0f, geo.canvasW.toFloat(), geo.canvasH.toFloat()),
                canvasRadiusPx, canvasRadiusPx, Path.Direction.CW
            )
        }
        val clipped = canvasRadiusPx > 0.5f
        if (clipped) canvas.clipPath(outerPath)

        drawBackground(canvas, src, geo, spec)

        val radiusPx = spec.imageRadius * geo.canvasW
        val dst = geo.dst

        // 投影：先画一层带 shadowLayer 的圆角矩形，随后被图片本身盖住。
        if (spec.shadow) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                setShadowLayer(
                    max(2f, geo.canvasW * 0.022f * spec.shadowStrength.coerceIn(0.05f, 1f)),
                    0f,
                    geo.canvasW * 0.012f * spec.shadowStrength.coerceIn(0.05f, 1f),
                    Color.argb(
                        (255 * spec.shadowStrength.coerceIn(0f, 0.8f) * 0.55f).roundToInt().coerceIn(0, 255),
                        0, 0, 0
                    )
                )
            }
            canvas.drawRoundRect(dst, radiusPx, radiusPx, shadowPaint)
        }

        val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (radiusPx > 0.5f) {
            canvas.save()
            val imagePath = Path().apply {
                addRoundRect(dst, radiusPx, radiusPx, Path.Direction.CW)
            }
            canvas.clipPath(imagePath)
            canvas.drawBitmap(src, null, dst, imagePaint)
            canvas.restore()
        } else {
            canvas.drawBitmap(src, null, dst, imagePaint)
        }

        if (spec.innerStroke > 0f) {
            val w = spec.innerStroke * geo.canvasW
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = w
                color = spec.innerStrokeColor
            }
            val inset = w / 2f
            val r = RectF(dst.left + inset, dst.top + inset, dst.right - inset, dst.bottom - inset)
            canvas.drawRoundRect(
                r,
                max(0f, radiusPx - inset), max(0f, radiusPx - inset),
                strokePaint
            )
        }

        drawWatermark(canvas, geo, spec, modelName)

        if (spec.outerStroke > 0f) {
            val w = spec.outerStroke * geo.canvasW
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = w
                color = spec.outerStrokeColor
            }
            if (clipped) {
                val inset = w / 2f
                val r = RectF(inset, inset, geo.canvasW - inset, geo.canvasH - inset)
                canvas.drawRoundRect(
                    r,
                    max(0f, canvasRadiusPx - inset), max(0f, canvasRadiusPx - inset),
                    strokePaint
                )
            } else {
                val inset = w / 2f
                canvas.drawRect(inset, inset, geo.canvasW - inset, geo.canvasH - inset, strokePaint)
            }
        }

        return out
    }

    // ── 背景 ──────────────────────────────────────────────

    private fun drawBackground(canvas: Canvas, src: Bitmap, geo: Geometry, spec: FrameSpec) {
        val w = geo.canvasW.toFloat()
        val h = geo.canvasH.toFloat()
        when (spec.bgMode) {
            BackgroundMode.SOLID -> canvas.drawColor(spec.bgColor)

            BackgroundMode.GRADIENT -> {
                val rad = Math.toRadians(spec.gradientAngle.toDouble())
                val dx = cos(rad).toFloat()
                val dy = sin(rad).toFloat()
                val cx = w / 2f
                val cy = h / 2f
                val len = max(w, h)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx - dx * len / 2f, cy - dy * len / 2f,
                        cx + dx * len / 2f, cy + dy * len / 2f,
                        spec.bgColor, spec.bgColor2, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, paint)
            }

            BackgroundMode.BLUR -> {
                val blurred = blurredBackdrop(src, geo, spec.blurStrength)
                canvas.drawBitmap(blurred, null, RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                blurred.recycle()
                if (spec.blurDim > 0f) {
                    val dim = Paint().apply {
                        color = Color.argb(
                            (255 * spec.blurDim.coerceIn(0f, 0.6f)).roundToInt(), 0, 0, 0
                        )
                    }
                    canvas.drawRect(0f, 0f, w, h, dim)
                }
            }
        }
    }

    /**
     * 高斯模糊近似：先按画布比例居中裁切，缩到约 200px 宽，做三遍可分离盒式模糊，
     * 再放大绘制。直接在全尺寸上做模糊既慢又吃内存，这个精度对背景完全够用。
     */
    private fun blurredBackdrop(src: Bitmap, geo: Geometry, strength: Float): Bitmap {
        val canvasW = geo.canvasW
        val canvasH = geo.canvasH
        val srcRatio = src.width.toFloat() / src.height
        val dstRatio = canvasW.toFloat() / canvasH
        val cropRect: Rect = if (srcRatio > dstRatio) {
            val cutW = (src.height * dstRatio).roundToInt().coerceIn(1, src.width)
            val left = (src.width - cutW) / 2
            Rect(left, 0, left + cutW, src.height)
        } else {
            val cutH = (src.width / dstRatio).roundToInt().coerceIn(1, src.height)
            val top = (src.height - cutH) / 2
            Rect(0, top, src.width, top + cutH)
        }

        val targetW = 220
        val smallW = min(targetW, cropRect.width()).coerceAtLeast(16)
        val smallH = max(16, (smallW.toFloat() * canvasH / canvasW).roundToInt())
        val small = Bitmap.createScaledBitmap(
            Bitmap.createBitmap(src, cropRect.left, cropRect.top, cropRect.width(), cropRect.height()),
            smallW, smallH, true
        )
        val radius = ((strength.coerceIn(0.05f, 1f) * smallW / 12f).roundToInt()).coerceIn(1, 80)

        val pixels = IntArray(smallW * smallH)
        small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        var buf = pixels
        repeat(3) {
            buf = boxBlurPass(buf, smallW, smallH, radius, horizontal = true)
            buf = boxBlurPass(buf, smallW, smallH, radius, horizontal = false)
        }
        small.setPixels(buf, 0, smallW, 0, 0, smallW, smallH)
        return small
    }

    private fun boxBlurPass(src: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean): IntArray {
        val dst = IntArray(src.size)
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val div = r * 2 + 1
        val last = len - 1
        for (line in 0 until lines) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (i in -r..r) {
                val p = if (horizontal) line * w + i.coerceIn(0, last) else i.coerceIn(0, last) * w + line
                val c = src[p]
                val a = (c ushr 24) and 0xFF
                val rr = (c ushr 16) and 0xFF
                val gg = (c ushr 8) and 0xFF
                val bb = c and 0xFF
                sumA += a; sumR += rr; sumG += gg; sumB += bb
            }
            for (i in 0 until len) {
                val outIdx = if (horizontal) line * w + i else i * w + line
                dst[outIdx] = ((sumA / div) shl 24) or
                    ((sumR / div) shl 16) or
                    ((sumG / div) shl 8) or
                    (sumB / div)
                val outPos = (i - r).coerceIn(0, last)
                val inPos = (i + r + 1).coerceIn(0, last)
                val o = src[if (horizontal) line * w + outPos else outPos * w + line]
                val n = src[if (horizontal) line * w + inPos else inPos * w + line]
                sumA += ((n ushr 24) and 0xFF) - ((o ushr 24) and 0xFF)
                sumR += ((n ushr 16) and 0xFF) - ((o ushr 16) and 0xFF)
                sumG += ((n ushr 8) and 0xFF) - ((o ushr 8) and 0xFF)
                sumB += (n and 0xFF) - (o and 0xFF)
            }
        }
        return dst
    }

    // ── 水印 ──────────────────────────────────────────────

    private fun drawWatermark(canvas: Canvas, geo: Geometry, spec: FrameSpec, modelName: String?) {
        val lines = buildList {
            if (spec.watermarkText.isNotBlank()) add(spec.watermarkText)
            if (spec.showDate) {
                add(SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()).format(Date()))
            }
            if (spec.showModel) add(modelName ?: Build.MODEL ?: "Android")
        }
        if (lines.isEmpty()) return

        val textSize = max(8f, spec.watermarkSize * geo.canvasW)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = spec.watermarkColor
            alpha = (255 * spec.watermarkAlpha.coerceIn(0.03f, 1f)).roundToInt().coerceIn(1, 255)
            this.textSize = textSize
            isFakeBoldText = spec.watermarkBold
            isAntiAlias = true
        }
        val lineHeight = textSize * 1.32f

        if (spec.watermarkTile) {
            paint.textAlign = Paint.Align.LEFT
            val stepX = max(textSize * 2f, spec.tileGap * geo.canvasW)
            val stepY = lineHeight * 1.9f
            val diagonal = sqrt(
                geo.canvasW.toFloat() * geo.canvasW + geo.canvasH.toFloat() * geo.canvasH
            )
            canvas.save()
            canvas.rotate(spec.tileAngle, geo.canvasW / 2f, geo.canvasH / 2f)
            var y = -diagonal
            while (y < geo.canvasH + diagonal) {
                var x = -diagonal
                var i = 0
                while (x < geo.canvasW + diagonal) {
                    val text = lines[i % lines.size]
                    canvas.drawText(text, x, y, paint)
                    x += stepX
                    i++
                }
                y += stepY
            }
            canvas.restore()
            return
        }

        paint.textAlign = Paint.Align.LEFT
        val blockW = lines.maxOf { paint.measureText(it) }
        val blockH = lineHeight * lines.size

        val areaLeft = spec.marginLeft * geo.canvasW
        val areaTop = spec.marginTop * geo.canvasH
        val areaRight = geo.canvasW - spec.marginRight * geo.canvasW
        val areaBottom = geo.canvasH - spec.marginBottom * geo.canvasH
        val pad = textSize * 0.55f

        val col = spec.watermarkPosition.coerceIn(0, 8) % 3
        val row = spec.watermarkPosition.coerceIn(0, 8) / 3
        val anchorX = when (col) {
            0 -> areaLeft + pad
            1 -> (areaLeft + areaRight) / 2f - blockW / 2f
            else -> areaRight - pad - blockW
        }
        // 文字基线：把整块文字放进对应格子里，避免压到图片边缘。
        val anchorY = when (row) {
            0 -> areaTop + pad + textSize
            1 -> (areaTop + areaBottom) / 2f - blockH / 2f + textSize
            else -> areaBottom - pad - blockH + textSize
        }

        canvas.save()
        if (spec.watermarkRotation != 0f) {
            canvas.rotate(
                spec.watermarkRotation,
                anchorX + blockW / 2f,
                anchorY - textSize / 2f + blockH / 2f
            )
        }
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, anchorX, anchorY + index * lineHeight, paint)
        }
        canvas.restore()
    }

    // ── 几何 ──────────────────────────────────────────────

    private data class Geometry(
        val canvasW: Int,
        val canvasH: Int,
        val dst: RectF
    ) {
        companion object {
            fun of(srcW: Int, srcH: Int, spec: FrameSpec): Geometry {
                val ratio = srcW.toFloat() / srcH.coerceAtLeast(1)
                val mL = spec.marginLeft.coerceIn(0f, 0.34f)
                val mR = spec.marginRight.coerceIn(0f, 0.34f)
                val mT = spec.marginTop.coerceIn(0f, 0.34f)
                val mB = spec.marginBottom.coerceIn(0f, 0.34f)

                val imgW1 = (1f - mL - mR).coerceAtLeast(0.2f)
                val imgH1 = imgW1 / ratio
                val canvasH1 = imgH1 / (1f - mT - mB).coerceAtLeast(0.2f)

                var cw1 = 1f
                var ch1 = canvasH1
                val target = spec.targetRatio
                if (target > 0f) {
                    val hIfW1 = 1f / target
                    if (hIfW1 >= canvasH1) {
                        ch1 = hIfW1
                    } else {
                        cw1 = target * canvasH1
                    }
                }

                var canvasW = (srcW / imgW1).roundToInt().coerceAtLeast(16)
                var canvasH = (canvasW * (ch1 / cw1)).roundToInt().coerceAtLeast(16)

                val pixels = canvasW.toLong() * canvasH.toLong()
                if (pixels > PixelBudget.MAX_EXPORT_PIXELS) {
                    val s = sqrt(PixelBudget.MAX_EXPORT_PIXELS.toDouble() / pixels).toFloat()
                    canvasW = (canvasW * s).roundToInt().coerceAtLeast(16)
                    canvasH = (canvasH * s).roundToInt().coerceAtLeast(16)
                }

                val imgW = canvasW * imgW1
                val imgH = imgW / ratio
                val left = (canvasW - imgW) / 2f
                val top = (canvasH - imgH) / 2f
                return Geometry(
                    canvasW = canvasW,
                    canvasH = canvasH,
                    dst = RectF(left, top, left + imgW, top + imgH)
                )
            }
        }
    }
}