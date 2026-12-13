package com.pocketagent.app.imaging.raw

/** DNG 里用到的 TIFF 标签号。 */
object DngTag {
    const val NEW_SUBFILE_TYPE = 254
    const val IMAGE_WIDTH = 256
    const val IMAGE_LENGTH = 257
    const val BITS_PER_SAMPLE = 258
    const val COMPRESSION = 259
    const val PHOTOMETRIC = 262
    const val MAKE = 271
    const val MODEL = 272
    const val STRIP_OFFSETS = 273
    const val ORIENTATION = 274
    const val SAMPLES_PER_PIXEL = 277
    const val ROWS_PER_STRIP = 278
    const val STRIP_BYTE_COUNTS = 279
    const val PLANAR_CONFIG = 284
    const val SOFTWARE = 305
    const val DATETIME = 306
    const val PREDICTOR = 317
    const val TILE_WIDTH = 322
    const val TILE_LENGTH = 323
    const val TILE_OFFSETS = 324
    const val TILE_BYTE_COUNTS = 325
    const val SUB_IFDS = 330
    const val EXIF_IFD = 34665
    const val EXPOSURE_TIME = 33434
    const val F_NUMBER = 33437
    const val ISO = 34855
    const val FOCAL_LENGTH = 37386
    const val LENS_MODEL = 42036
    const val CFA_REPEAT_PATTERN_DIM = 33421
    const val CFA_PATTERN = 33422
    const val CFALAYOUT = 50711
    const val BLACK_LEVEL = 50714
    const val BLACK_LEVEL_REPEAT_DIM = 50713
    const val WHITE_LEVEL = 50717
    const val DEFAULT_CROP_ORIGIN = 50719
    const val DEFAULT_CROP_SIZE = 50720
    const val COLOR_MATRIX_1 = 50721
    const val AS_SHOT_NEUTRAL = 50728
}

/** 压缩方式，只认手机和常见转换工具会写的几种。 */
object DngCompression {
    const val NONE = 1
    const val PACK_BITS = 32773
    const val DEFLATE = 8
    const val DEFLATE_OLD = 32946
    const val JPEG = 7
    const val JPEG_LOSSLESS = 34892

    fun label(value: Int): String = when (value) {
        NONE -> "未压缩"
        PACK_BITS -> "PackBits"
        DEFLATE, DEFLATE_OLD -> "Deflate"
        JPEG -> "JPEG 压缩"
        JPEG_LOSSLESS -> "无损 JPEG（暂不支持）"
        else -> "未知（$value）"
    }

    fun supported(value: Int): Boolean =
        value == NONE || value == PACK_BITS || value == DEFLATE || value == DEFLATE_OLD
}

/** 解析出来的 DNG 元数据。 */
data class DngInfo(
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val bitsPerSample: Int,
    val compression: Int,
    val samplesPerPixel: Int,
    val cfaPattern: IntArray?,
    val blackLevel: Double,
    val whiteLevel: Int,
    val make: String,
    val model: String,
    val lensModel: String,
    val software: String,
    val dateTime: String,
    val iso: Int,
    val exposureSeconds: Double,
    val fNumber: Double,
    val focalLengthMm: Double,
    val asShotNeutral: DoubleArray?,
    val orientation: Int,
    val tileCount: Int,
    val hasThumbnail: Boolean
) {
    val megapixels: Double get() = width.toLong() * height.toLong() / 1_000_000.0

    val cfaLabel: String
        get() {
            val pattern = cfaPattern ?: return "未知"
            if (pattern.size < 4) return "未知"
            val names = "RGB"
            val top = pattern.take(2).joinToString("") { names[it.coerceIn(0, 2)].toString() }
            val bottom = pattern.drop(2).take(2).joinToString("") { names[it.coerceIn(0, 2)].toString() }
            return "$top$bottom"
        }

    fun compressionLabel(): String = DngCompression.label(compression)

    val compressionSupported: Boolean get() = DngCompression.supported(compression)
}

/**
 * 一个已打开的 DNG：保留读取器和真正装 RAW 数据的那个 IFD。
 *
 * 手机和 Adobe DNG Converter 产出的文件里，IFD0 常常只是缩略图，全尺寸数据在
 * SubIFD 里，所以要按「像素最多且有数据块」挑一遍。
 */
class DngFile private constructor(
    val reader: TiffReader,
    val rawIfd: TiffIfd,
    val info: DngInfo
) {

    companion object {

        fun load(data: ByteArray): DngFile {
            val reader = TiffReader(data)
            val ifd0 = reader.ifd(reader.firstIfdOffset)

            val all = ArrayList<TiffIfd>()
            val visited = HashSet<Int>()
            fun visit(ifd: TiffIfd, depth: Int) {
                if (depth > 4) return
                if (!visited.add(System.identityHashCode(ifd))) return
                all.add(ifd)
                ifd.longArray(DngTag.SUB_IFDS)?.forEach { offset ->
                    val pos = offset.toInt()
                    if (pos > 0 && pos < data.size) runCatching { visit(reader.ifd(pos), depth + 1) }
                }
                val next = ifd.nextOffset
                if (next > 0 && next < data.size) runCatching { visit(reader.ifd(next), depth + 1) }
            }
            visit(ifd0, 0)

            val raw = all
                .filter { it.has(DngTag.STRIP_OFFSETS) || it.has(DngTag.TILE_OFFSETS) }
                .maxByOrNull {
                    it.int(DngTag.IMAGE_WIDTH).toLong() * it.int(DngTag.IMAGE_LENGTH).toLong()
                }
                ?: throw IllegalArgumentException("文件里没找到 RAW 数据段")

            // Exif 子目录里的拍摄参数更全，优先取它。
            val exifOffset = ifd0.int(DngTag.EXIF_IFD)
            val exif = if (exifOffset > 0 && exifOffset < data.size) {
                runCatching { reader.ifd(exifOffset) }.getOrNull()
            } else {
                all.firstOrNull { it.has(DngTag.ISO) || it.has(DngTag.EXPOSURE_TIME) }
            }

            fun string(tag: Int): String =
                raw.string(tag) ?: ifd0.string(tag) ?: exif?.string(tag) ?: ""

            fun number(tag: Int): Double =
                when {
                    raw.has(tag) -> raw.double(tag)
                    ifd0.has(tag) -> ifd0.double(tag)
                    exif?.has(tag) == true -> exif.double(tag)
                    else -> 0.0
                }

            fun integer(tag: Int): Int =
                when {
                    raw.has(tag) -> raw.int(tag)
                    ifd0.has(tag) -> ifd0.int(tag)
                    exif?.has(tag) == true -> exif.int(tag)
                    else -> 0
                }

            val cfaPattern = raw.intArray(DngTag.CFA_PATTERN)
                ?: ifd0.intArray(DngTag.CFA_PATTERN)

            val blackLevels = raw.doubleArray(DngTag.BLACK_LEVEL) ?: ifd0.doubleArray(DngTag.BLACK_LEVEL)
            val blackLevel = when {
                blackLevels == null || blackLevels.isEmpty() -> 0.0
                else -> blackLevels.average()
            }
            val whiteLevels = raw.intArray(DngTag.WHITE_LEVEL) ?: ifd0.intArray(DngTag.WHITE_LEVEL)
            val bits = raw.int(DngTag.BITS_PER_SAMPLE, ifd0.int(DngTag.BITS_PER_SAMPLE, 16))

            val stripCount = raw.intArray(DngTag.STRIP_OFFSETS)?.size
                ?: raw.intArray(DngTag.TILE_OFFSETS)?.size ?: 0

            val thumbnails = all.count { it.int(DngTag.NEW_SUBFILE_TYPE) and 1 == 1 }

            val info = DngInfo(
                fileSize = data.size.toLong(),
                width = raw.int(DngTag.IMAGE_WIDTH),
                height = raw.int(DngTag.IMAGE_LENGTH),
                bitsPerSample = if (bits in 8..32) bits else 16,
                compression = raw.int(DngTag.COMPRESSION, 1),
                samplesPerPixel = raw.int(DngTag.SAMPLES_PER_PIXEL, 1),
                cfaPattern = cfaPattern,
                blackLevel = blackLevel,
                whiteLevel = whiteLevels?.firstOrNull() ?: ((1 shl bits.coerceIn(8, 16)) - 1),
                make = string(DngTag.MAKE),
                model = string(DngTag.MODEL),
                lensModel = string(DngTag.LENS_MODEL),
                software = string(DngTag.SOFTWARE),
                dateTime = string(DngTag.DATETIME),
                iso = integer(DngTag.ISO),
                exposureSeconds = number(DngTag.EXPOSURE_TIME),
                fNumber = number(DngTag.F_NUMBER),
                focalLengthMm = number(DngTag.FOCAL_LENGTH),
                asShotNeutral = raw.doubleArray(DngTag.AS_SHOT_NEUTRAL)
                    ?: ifd0.doubleArray(DngTag.AS_SHOT_NEUTRAL),
                orientation = ifd0.int(DngTag.ORIENTATION, 1),
                tileCount = stripCount,
                hasThumbnail = thumbnails > 0
            )

            if (info.width <= 0 || info.height <= 0) {
                throw IllegalArgumentException("RAW 尺寸信息缺失")
            }
            return DngFile(reader, raw, info)
        }
    }
}