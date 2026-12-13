package com.pocketagent.app.imaging.idphoto

import android.graphics.Bitmap
import android.media.FaceDetector
import kotlin.math.max
import kotlin.math.min

/**
 * 原图上的取景框（像素坐标）。裁剪和缩放都以它为基准。
 */
data class CropRect(val left: Float, val top: Float, val width: Float, val height: Float) {

    val right: Float get() = left + width
    val bottom: Float get() = top + height

    /** 平移 + 缩放后的新框；缩放以框中心为原点。 */
    fun transformed(dx: Float, dy: Float, zoom: Float): CropRect {
        val w = width * zoom
        val h = height * zoom
        val cx = left + width / 2f + dx
        val cy = top + height / 2f + dy
        return CropRect(cx - w / 2f, cy - h / 2f, w, h)
    }

    /** 夹回图片范围内：比例保持不变，放不下就整体等比缩小。 */
    fun fitting(imageWidth: Int, imageHeight: Int): CropRect {
        val ratio = (width / height).coerceAtLeast(0.01f)
        var w = width
        var h = height
        if (w > imageWidth || h > imageHeight) {
            val scale = min(imageWidth / w, imageHeight / h)
            w *= scale
            h *= scale
        }
        if (h * ratio > w) w = h * ratio else h = w / ratio
        val l = left.coerceIn(0f, (imageWidth - w).coerceAtLeast(0f))
        val t = top.coerceIn(0f, (imageHeight - h).coerceAtLeast(0f))
        return CropRect(l, t, w, h)
    }
}

/**
 * 用系统自带的 FaceDetector 找人脸，推算证件照取景框。
 *
 * 没有额外模型：FaceDetector 只吃 RGB_565 的正脸图，所以先把图缩到 1024 以内再检测；
 * 检测不到就退回居中最大取景框，由用户手动调整。
 */
object FaceAligner {

    private const val DETECT_EDGE = 1024
    /** 脸宽占画幅的比例，国内证件照惯例 60%–65%。 */
    private const val FACE_WIDTH_RATIO = 0.62f

    fun autoCrop(src: Bitmap, aspect: Float, headroom: Float = 0.10f): CropRect {
        val face = detect(src)
        val fallback = centeredCrop(src.width, src.height, aspect)
        if (face == null) return fallback

        val d = face.eyesDistancePx
        if (d <= 1f) return fallback

        val faceWidth = d * 1.9f
        val cropWidth = faceWidth / FACE_WIDTH_RATIO
        val cropHeight = cropWidth / aspect
        val left = face.centerX - cropWidth / 2f
        val top = face.headTopY - cropHeight * headroom
        val rect = CropRect(left, top, cropWidth, cropHeight)

        // 框出界就原地缩小一次再试，仍不行用居中框，避免贴边把人裁掉。
        if (rect.left < 0f || rect.top < 0f ||
            rect.right > src.width || rect.bottom > src.height
        ) {
            val shrunk = shrinkInto(rect, src.width, src.height)
            return shrunk ?: fallback
        }
        return rect
    }

    private fun centeredCrop(imageWidth: Int, imageHeight: Int, aspect: Float): CropRect {
        val imageAspect = imageWidth.toFloat() / imageHeight.toFloat()
        return if (imageAspect > aspect) {
            // 图更宽：高度撑满
            val h = imageHeight.toFloat()
            val w = h * aspect
            CropRect((imageWidth - w) / 2f, 0f, w, h)
        } else {
            val w = imageWidth.toFloat()
            val h = w / aspect
            CropRect(0f, (imageHeight - h) / 2f, w, h)
        }
    }

    private fun shrinkInto(rect: CropRect, imageWidth: Int, imageHeight: Int): CropRect? {
        var w = min(rect.width, imageWidth.toFloat())
        var h = min(rect.height, imageHeight.toFloat())
        val ratio = rect.width / rect.height
        if (h * ratio > w) h = w / ratio else w = h * ratio
        if (w < imageWidth * 0.2f || h < imageHeight * 0.2f) return null
        // 保持脸在水平中心、头顶留白不变，再夹回画面内。
        val left = (rect.left + rect.width / 2f - w / 2f).coerceIn(0f, imageWidth - w)
        val top = (rect.top + (rect.height - h) / 2f).coerceIn(0f, imageHeight - h)
        return CropRect(left, top, w, h)
    }

    private data class FaceBox(
        val centerX: Float,
        val eyesDistancePx: Float,
        val headTopY: Float
    )

    private fun detect(src: Bitmap): FaceBox? {
        val scale = min(1f, DETECT_EDGE.toFloat() / max(src.width, src.height))
        val w = (src.width * scale).toInt().let { if (it % 2 == 0) it else it - 1 }
        val h = (src.height * scale).toInt().let { if (it % 2 == 0) it else it - 1 }
        if (w < 24 || h < 24) return null

        val small = runCatching {
            Bitmap.createScaledBitmap(src, w, h, true).let { scaled ->
                if (scaled.config == Bitmap.Config.RGB_565 || scaled === src) {
                    scaled
                } else {
                    val converted = scaled.copy(Bitmap.Config.RGB_565, false)
                    if (converted !== scaled) scaled.recycle()
                    converted
                }
            }
        }.getOrNull() ?: return null

        return try {
            val detector = FaceDetector(small.width, small.height, 3)
            val faces = arrayOfNulls<FaceDetector.Face>(3)
            val count = runCatching { detector.findFaces(small, faces) }.getOrDefault(0)
            val best = (0 until count.coerceAtMost(3))
                .mapNotNull { faces[it] }
                .maxByOrNull { it.eyesDistance() }
                ?: return null
            val mid = android.graphics.PointF()
            best.getMidPoint(mid)
            val d = best.eyesDistance() / scale
            FaceBox(
                centerX = mid.x / scale,
                eyesDistancePx = d,
                headTopY = mid.y / scale - d * 1.55f
            )
        } catch (t: Throwable) {
            null
        } finally {
            small.recycle()
        }
    }
}