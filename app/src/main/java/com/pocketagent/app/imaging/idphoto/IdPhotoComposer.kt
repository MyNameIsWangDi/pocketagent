package com.pocketagent.app.imaging.idphoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 证件照合成：取景框裁切 → 缩放到目标像素 → 抠图换底。
 *
 * 没有蒙版时就是纯裁剪 + 缩放（模型没下载也能出图）；有蒙版时按 alpha 混合，
 * 并对边缘做去溢色，避免白底照片换蓝底后留一圈白边。
 */
object IdPhotoComposer {

    fun compose(
        source: Bitmap,
        crop: CropRect,
        targetWidth: Int,
        targetHeight: Int,
        background: Int,
        mask: AlphaMask? = null
    ): Bitmap {
        val rect = crop.fitting(source.width, source.height)
        val left = rect.left.roundToInt().coerceIn(0, max(0, source.width - 1))
        val top = rect.top.roundToInt().coerceIn(0, max(0, source.height - 1))
        val width = rect.width.roundToInt().coerceIn(1, source.width - left)
        val height = rect.height.roundToInt().coerceIn(1, source.height - top)

        val region = Bitmap.createBitmap(source, left, top, width, height)
        val fg = Bitmap.createScaledBitmap(region, targetWidth, targetHeight, true)
        if (region !== fg) region.recycle()

        val out = if (mask == null) {
            compositeOpaque(fg, targetWidth, targetHeight, background)
        } else {
            val fgPixels = IntArray(targetWidth * targetHeight)
            fg.getPixels(fgPixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
            val alpha = resizeAlpha(mask, targetWidth, targetHeight)
            val composed = blend(fgPixels, alpha, background)
            Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).apply {
                setPixels(composed, 0, targetWidth, 0, 0, targetWidth, targetHeight)
            }
        }
        fg.recycle()
        return out
    }

    private fun compositeOpaque(fg: Bitmap, width: Int, height: Int, background: Int): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(fg, null, android.graphics.Rect(0, 0, width, height), paint)
        return out
    }

    /** 双线性把蒙版放大到目标尺寸，再做三遍盒式模糊当羽化。 */
    private fun resizeAlpha(mask: AlphaMask, width: Int, height: Int): FloatArray {
        val result = FloatArray(width * height)
        val sw = mask.width
        val sh = mask.height
        for (y in 0 until height) {
            val sy = ((y + 0.5f) * sh / height - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = sy.toInt()
            val y1 = min(y0 + 1, sh - 1)
            val fy = sy - y0
            for (x in 0 until width) {
                val sx = ((x + 0.5f) * sw / width - 0.5f).coerceIn(0f, (sw - 1).toFloat())
                val x0 = sx.toInt()
                val x1 = min(x0 + 1, sw - 1)
                val fx = sx - x0
                val v00 = mask.data[y0 * sw + x0]
                val v10 = mask.data[y0 * sw + x1]
                val v01 = mask.data[y1 * sw + x0]
                val v11 = mask.data[y1 * sw + x1]
                val top = v00 + (v10 - v00) * fx
                val bottom = v01 + (v11 - v01) * fx
                result[y * width + x] = top + (bottom - top) * fy
            }
        }
        val radius = max(1, width / 900)
        feather(result, width, height, radius)
        return result
    }

    private fun feather(data: FloatArray, width: Int, height: Int, radius: Int) {
        val temp = FloatArray(data.size)
        repeat(3) {
            boxBlurHorizontal(data, temp, width, height, radius)
            boxBlurVertical(temp, data, width, height, radius)
        }
    }

    private fun boxBlurHorizontal(src: FloatArray, dst: FloatArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until height) {
            var sum = 0f
            val row = y * width
            for (i in -radius..radius) {
                sum += src[row + i.coerceIn(0, width - 1)]
            }
            for (x in 0 until width) {
                dst[row + x] = sum / window
                sum -= src[row + (x - radius).coerceIn(0, width - 1)]
                sum += src[row + (x + radius + 1).coerceIn(0, width - 1)]
            }
        }
    }

    private fun boxBlurVertical(src: FloatArray, dst: FloatArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var sum = 0f
            for (i in -radius..radius) {
                sum += src[i.coerceIn(0, height - 1) * width + x]
            }
            for (y in 0 until height) {
                dst[y * width + x] = sum / window
                sum -= src[(y - radius).coerceIn(0, height - 1) * width + x]
                sum += src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            }
        }
    }

    /** 按 alpha 混合前景与底色，并把边缘像素往底色拉一点去掉白边。 */
    private fun blend(fg: IntArray, alpha: FloatArray, background: Int): IntArray {
        val bgR = Color.red(background)
        val bgG = Color.green(background)
        val bgB = Color.blue(background)
        val out = IntArray(fg.size)
        for (i in fg.indices) {
            val a = alpha[i]
            if (a <= 0.002f) {
                out[i] = background
                continue
            }
            val color = fg[i]
            if (a >= 0.998f) {
                out[i] = color or 0xFF000000.toInt()
                continue
            }
            val pull = (1f - a) * 0.35f
            val r = Color.red(color) + (bgR - Color.red(color)) * pull
            val g = Color.green(color) + (bgG - Color.green(color)) * pull
            val b = Color.blue(color) + (bgB - Color.blue(color)) * pull
            val mixR = (r * a + bgR * (1f - a)).roundToInt().coerceIn(0, 255)
            val mixG = (g * a + bgG * (1f - a)).roundToInt().coerceIn(0, 255)
            val mixB = (b * a + bgB * (1f - a)).roundToInt().coerceIn(0, 255)
            out[i] = Color.rgb(mixR, mixG, mixB)
        }
        return out
    }
}