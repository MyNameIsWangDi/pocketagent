package com.pocketagent.app.imaging.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出结果：可读的描述 + 落盘位置。 */
data class ExportResult(val displayPath: String, val uri: Uri?, val bytes: Long)

/**
 * 把合成好的位图写到相册。Android 10 以上走 MediaStore 的 Pictures/PocketAgent，
 * 不需要任何存储权限；老系统退回到应用外置目录，避免再要一次写权限。
 */
object PhotoExporter {

    /**
     * @param namePrefix 文件名前缀，例如 `ID_一寸`；默认 `PA`。
     * @param dpi 写入图片元数据的打印分辨率，0 表示不写（证件照传 300）。
     */
    fun export(
        context: Context,
        bitmap: Bitmap,
        png: Boolean,
        namePrefix: String = "PA",
        dpi: Int = 0
    ): ExportResult {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safePrefix = namePrefix.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .ifBlank { "PA" }
        val name = "${safePrefix}_$stamp.${if (png) "png" else "jpg"}"
        val mime = if (png) "image/png" else "image/jpeg"
        val quality = 100

        // TIFF 精度得靠 EXIF 写进文件头，先落到私有临时文件再搬进相册。
        val needsDpi = dpi > 0 && !png
        val temp: File? = if (needsDpi) writeTemp(context, bitmap, png, quality, dpi) else null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/PocketAgent"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("相册不可用")
            var bytes = 0L
            runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    if (temp != null) {
                        temp.inputStream().use { it.copyTo(out) }
                    } else {
                        bitmap.compress(
                            if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                            quality,
                            out
                        )
                    }
                    out.flush()
                } ?: throw IllegalStateException("写入失败")
                bytes = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.onFailure {
                resolver.delete(uri, null, null)
                temp?.delete()
                throw it
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            temp?.delete()
            return ExportResult("相册/Pictures/PocketAgent/$name", uri, bytes)
        }

        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir,
            "PocketAgent"
        ).apply { mkdirs() }
        val file = File(dir, name)
        if (temp != null && temp.renameTo(file)) {
            return ExportResult(file.absolutePath, null, file.length())
        }
        FileOutputStream(file).use { out ->
            if (temp != null) {
                temp.inputStream().use { it.copyTo(out) }
            } else {
                bitmap.compress(
                    if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                    quality,
                    out
                )
            }
            out.flush()
        }
        temp?.delete()
        return ExportResult(file.absolutePath, null, file.length())
    }

    private fun writeTemp(
        context: Context,
        bitmap: Bitmap,
        png: Boolean,
        quality: Int,
        dpi: Int
    ): File {
        val file = File(context.cacheDir, "export_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}")
        FileOutputStream(file).use { out ->
            bitmap.compress(
                if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                quality,
                out
            )
            out.flush()
        }
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            exif.setAttribute(ExifInterface.TAG_X_RESOLUTION, "$dpi/1")
            exif.setAttribute(ExifInterface.TAG_Y_RESOLUTION, "$dpi/1")
            exif.setAttribute(ExifInterface.TAG_RESOLUTION_UNIT, "2")
            exif.saveAttributes()
        }
        return file
    }
}