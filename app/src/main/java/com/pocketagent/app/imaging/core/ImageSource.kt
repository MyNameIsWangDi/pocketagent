package com.pocketagent.app.imaging.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.max

/**
 * 统一的读图入口：按像素预算降采样解码，并按 EXIF 把方向摆正。
 *
 * 预览和导出都从这里出图，保证两者的像素基准一致；解码只做一次，
 * 之后所有合成都在内存里完成，不产生中间文件、不重复压缩。
 */
object ImageSource {

    /** 预览用：最长边不超过 [maxDim]，足够看清边框和水印。 */
    fun decodePreview(context: Context, uri: Uri, maxDim: Int = 1400): Bitmap? =
        decode(context, uri, maxPixels = Long.MAX_VALUE, maxDim = maxDim)

    /** 导出用：像素数不超过 [maxPixels]，超出按 2 的幂降采样，避免整幅位图 OOM。 */
    fun decodeFull(context: Context, uri: Uri, maxPixels: Long = PixelBudget.MAX_EXPORT_PIXELS): Bitmap? =
        decode(context, uri, maxPixels = maxPixels, maxDim = PixelBudget.MAX_EXPORT_EDGE)

    private fun decode(context: Context, uri: Uri, maxPixels: Long, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        // 找到仍满足预算的最大 2 的幂降采样：超预算就继续降，直到不再超。
        var sample = 1
        while (true) {
            val pw = w / sample
            val ph = h / sample
            if (pw * ph.toLong() <= maxPixels && max(pw, ph) <= maxDim) break
            val next = sample * 2
            if (w / next < 1 || h / next < 1) break
            sample = next
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = runCatching {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null

        return applyExifOrientation(context, uri, raw)
    }

    /** EXIF 里记录的方向（手机竖拍常见 6/8），不摆正会导致导出后图片躺倒。 */
    private fun applyExifOrientation(context: Context, uri: Uri, src: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f); matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f); matrix.postScale(-1f, 1f)
            }
            else -> return src
        }
        return runCatching {
            val fixed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (fixed !== src) src.recycle()
            fixed
        }.getOrDefault(src)
    }
}

/** 像素预算：超出就降采样，宁可少一点尺寸也不让用户点到崩。 */
object PixelBudget {
    /** 约 8000 万像素，8000×10000 级别。 */
    const val MAX_EXPORT_PIXELS: Long = 80_000_000L
    /** 单边上限，防止极端长图。 */
    const val MAX_EXPORT_EDGE: Int = 12_000
}