package com.pocketagent.app.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size

/** 单张媒体条目；[format] 决定分组、角标和后续解码路径。 */
data class MediaItem(
    val uri: Uri,
    val displayName: String,
    val format: ImageFormat,
    val sizeBytes: Long,
    val dateAddedMs: Long,
)

enum class ImageFormat(val label: String, val isRaw: Boolean) {
    JPG("JPG", false),
    PNG("PNG", false),
    WEBP("WEBP", false),
    HEIC("HEIC", false),
    GIF("GIF", false),
    BMP("BMP", false),
    AVIF("AVIF", false),
    DNG("DNG", true),
    CR2("CR2", true),
    CR3("CR3", true),
    NEF("NEF", true),
    ARW("ARW", true),
    RAF("RAF", true),
    ORF("ORF", true),
    RW2("RW2", true),
    PEF("PEF", true),
    SRW("SRW", true),
    OTHER_RAW("RAW", true),
    UNKNOWN("IMG", false);

    companion object {
        private val byExtension = mapOf(
            "jpg" to JPG, "jpeg" to JPG, "jpe" to JPG,
            "png" to PNG, "webp" to WEBP, "heic" to HEIC, "heif" to HEIC,
            "gif" to GIF, "bmp" to BMP, "avif" to AVIF,
            "dng" to DNG, "cr2" to CR2, "cr3" to CR3, "nef" to NEF, "nrw" to NEF,
            "arw" to ARW, "srf" to ARW, "sr2" to ARW, "raf" to RAF, "orf" to ORF,
            "rw2" to RW2, "pef" to PEF, "srw" to SRW,
            "3fr" to OTHER_RAW, "fff" to OTHER_RAW, "iiq" to OTHER_RAW, "x3f" to OTHER_RAW,
        )

        fun of(fileName: String): ImageFormat {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return byExtension[ext] ?: UNKNOWN
        }
    }
}

/** 顶部分类条。位图按常用格式合并成一组，RAW 按品牌分。 */
enum class MediaGroup(val label: String) {
    ALL("全部"),
    BITMAP("位图"),
    RAW_CANON("佳能"),
    RAW_NIKON("尼康"),
    RAW_SONY("索尼"),
    RAW_FUJI("富士"),
    RAW_OLYMPUS("奥林巴斯"),
    RAW_PANASONIC("松下"),
    RAW_PENTAX("宾得"),
    RAW_OTHER("其他 RAW");

    fun matches(item: MediaItem): Boolean = when (this) {
        ALL -> true
        BITMAP -> !item.format.isRaw
        RAW_CANON -> item.format == ImageFormat.CR2 || item.format == ImageFormat.CR3
        RAW_NIKON -> item.format == ImageFormat.NEF
        RAW_SONY -> item.format == ImageFormat.ARW
        RAW_FUJI -> item.format == ImageFormat.RAF
        RAW_OLYMPUS -> item.format == ImageFormat.ORF
        RAW_PANASONIC -> item.format == ImageFormat.RW2
        RAW_PENTAX -> item.format == ImageFormat.PEF
        RAW_OTHER -> item.format.isRaw && item.format != ImageFormat.CR2 &&
            item.format != ImageFormat.CR3 && item.format != ImageFormat.NEF &&
            item.format != ImageFormat.ARW && item.format != ImageFormat.RAF &&
            item.format != ImageFormat.ORF && item.format != ImageFormat.RW2 &&
            item.format != ImageFormat.PEF
    }

    companion object {
        val all = entries.toList()
    }
}

/**
 * 媒体库读取：位图和相机原包分两条查询。
 *
 * 相机 RAW 基本不会被系统媒体库收进 `Images`，只能走 `MediaStore.Files` 按扩展名筛，
 * 否则用户在分类里根本看不到自己的 DNG/CR2。
 */
object MediaGalleryRepository {

    private const val RAW_EXTS =
        "dng,cr2,cr3,nef,nrw,arw,srf,sr2,raf,orf,rw2,pef,srw,3fr,fff,iiq,x3f"

    private val thumbCache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** 一次性把位图和 RAW 都读出来；失败的分支返回空表，不影响另一支。 */
    fun loadAll(context: Context): List<MediaItem> {
        val merged = LinkedHashMap<String, MediaItem>()
        queryBitmaps(context).forEach { merged[it.uri.toString()] = it }
        queryRaw(context).forEach { merged.putIfAbsent(it.uri.toString(), it) }
        return merged.values.sortedByDescending { it.dateAddedMs }
    }

    private fun queryBitmaps(context: Context): List<MediaItem> = runCatching {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
        )
        val result = ArrayList<MediaItem>()
        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameCol) ?: "image"
                val format = ImageFormat.of(name)
                result += MediaItem(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol)),
                    displayName = name,
                    format = if (format.isRaw) ImageFormat.UNKNOWN else format,
                    sizeBytes = cursor.getLong(sizeCol),
                    dateAddedMs = cursor.getLong(dateCol) * 1000L,
                )
            }
        }
        result
    }.getOrDefault(emptyList())

    private fun queryRaw(context: Context): List<MediaItem> = runCatching {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
        )
        val extConditions = RAW_EXTS.split(',').joinToString(" OR ") {
            "LOWER(${MediaStore.Files.FileColumns.DISPLAY_NAME}) LIKE '%.$it'"
        }
        val selection = "($extConditions)"
        val result = ArrayList<MediaItem>()
        context.contentResolver.query(
            collection, projection, selection, null,
            "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameCol) ?: continue
                val format = ImageFormat.of(name)
                if (!format.isRaw) continue
                result += MediaItem(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol)),
                    displayName = name,
                    format = format,
                    sizeBytes = cursor.getLong(sizeCol),
                    dateAddedMs = cursor.getLong(dateCol) * 1000L,
                )
            }
        }
        result
    }.getOrDefault(emptyList())

    /**
     * 网格缩略图。RAW 没有系统缩略图，直接返回 null，由 UI 画格式角标占位，
     * 避免在选择器里对几十张原包做真解码把内存打满。
     */
    fun thumbnail(context: Context, item: MediaItem, sizePx: Int = 320): Bitmap? {
        val key = "${item.uri}@$sizePx"
        thumbCache.get(key)?.let { return it }
        if (item.format.isRaw) return null
        val bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(item.uri, Size(sizePx, sizePx), null)
            } else {
                decodeSampled(context, item.uri, sizePx)
            }
        }.getOrNull() ?: return null
        thumbCache.put(key, bitmap)
        return bitmap
    }

    private fun decodeSampled(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx || bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    fun clearThumbnailCache() = thumbCache.evictAll()
}