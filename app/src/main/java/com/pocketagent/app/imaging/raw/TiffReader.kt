package com.pocketagent.app.imaging.raw

/**
 * 极简 TIFF 读取器：只做 DNG 需要的那部分。
 *
 * DNG 就是个 TIFF 容器（IFD 目录 + 标签 + 数据块），这里负责按字节序解析目录、
 * 取整型/有理数/字符串标签，并把 SubIFD、Exif 子目录一并暴露出来。
 */
class TiffReader(val data: ByteArray) {

    val littleEndian: Boolean

    init {
        require(data.size >= 16) { "文件太小" }
        val b0 = data[0].toInt() and 0xFF
        val b1 = data[1].toInt() and 0xFF
        littleEndian = when {
            b0 == 0x49 && b1 == 0x49 -> true
            b0 == 0x4D && b1 == 0x4D -> false
            else -> throw IllegalArgumentException("不是 TIFF/DNG 文件")
        }
        val magic = u16(2)
        require(magic == 42) { "不是标准 TIFF（可能是 BigTIFF）" }
    }

    private val ifdCache = HashMap<Int, TiffIfd>()

    val firstIfdOffset: Int get() = u32(4).toInt()

    fun u8(pos: Int): Int {
        if (pos < 0 || pos >= data.size) return 0
        return data[pos].toInt() and 0xFF
    }

    fun u16(pos: Int): Int {
        if (pos < 0 || pos + 2 > data.size) return 0
        val a = data[pos].toInt() and 0xFF
        val b = data[pos + 1].toInt() and 0xFF
        return if (littleEndian) a or (b shl 8) else (a shl 8) or b
    }

    fun i16(pos: Int): Short = u16(pos).toShort()

    fun u32(pos: Int): Long {
        if (pos < 0 || pos + 4 > data.size) return 0L
        val b0 = data[pos].toLong() and 0xFF
        val b1 = data[pos + 1].toLong() and 0xFF
        val b2 = data[pos + 2].toLong() and 0xFF
        val b3 = data[pos + 3].toLong() and 0xFF
        return if (littleEndian) {
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        } else {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
    }

    fun i32(pos: Int): Int = u32(pos).toInt()

    fun ifd(offset: Int): TiffIfd = ifdCache.getOrPut(offset) { parseIfd(offset) }

    private fun parseIfd(offset: Int): TiffIfd {
        val count = u16(offset).coerceAtMost(4096)
        val entries = LinkedHashMap<Int, TiffEntry>(count)
        for (index in 0 until count) {
            val base = offset + 2 + index * 12
            if (base + 12 > data.size) break
            val tag = u16(base)
            val type = u16(base + 2)
            val valueCount = u32(base + 4).toInt()
            val entry = TiffEntry(this, tag, type, valueCount, base + 8)
            entries[tag] = entry
        }
        val nextPos = offset + 2 + count * 12
        val next = if (nextPos + 4 <= data.size) u32(nextPos).toInt() else 0
        return TiffIfd(entries, next)
    }

    companion object {
        fun typeSize(type: Int): Int = when (type) {
            1, 2, 6, 7 -> 1
            3, 8 -> 2
            4, 9, 11, 13 -> 4
            5, 10, 12 -> 8
            else -> 0
        }
    }
}

/** 一个 IFD 目录，按 tag 查值。 */
class TiffIfd(val entries: Map<Int, TiffEntry>, val nextOffset: Int) {

    fun has(tag: Int): Boolean = entries.containsKey(tag)

    fun entry(tag: Int): TiffEntry? = entries[tag]

    fun int(tag: Int, default: Int = 0): Int {
        val values = entries[tag]?.longs ?: return default
        return if (values.isNotEmpty()) values[0].toInt() else default
    }

    fun intArray(tag: Int): IntArray? {
        val values = entries[tag]?.longs ?: return null
        return values.map { it.toInt() }.toIntArray()
    }

    fun longArray(tag: Int): LongArray? = entries[tag]?.longs

    fun double(tag: Int, default: Double = 0.0): Double {
        val values = entries[tag]?.doubles ?: return default
        return if (values.isNotEmpty()) values[0] else default
    }

    fun doubleArray(tag: Int): DoubleArray? = entries[tag]?.doubles

    fun string(tag: Int): String? = entries[tag]?.text?.takeIf { it.isNotBlank() }
}

/** TIFF 标签值；整数、有理数、字符串按需惰性解析。 */
class TiffEntry(
    private val reader: TiffReader,
    val tag: Int,
    val type: Int,
    val count: Int,
    private val valuePos: Int
) {

    private val unitSize = TiffReader.typeSize(type)

    /** 值区起始位置：4 字节以内直接内联在 entry 里。 */
    private val dataPos: Int
        get() = if (unitSize > 0 && count * unitSize <= 4) valuePos else reader.u32(valuePos).toInt()

    val longs: LongArray by lazy {
        val safeCount = count.coerceAtMost(1 shl 20).coerceAtLeast(0)
        val start = dataPos
        LongArray(safeCount) { index ->
            val pos = start + index * unitSize
            when (type) {
                1, 7 -> reader.u8(pos).toLong()
                6 -> reader.u8(pos).toByte().toLong()
                3 -> reader.u16(pos).toLong()
                8 -> reader.i16(pos).toLong()
                4, 13 -> reader.u32(pos)
                9 -> reader.i32(pos).toLong()
                else -> 0L
            }
        }
    }

    val doubles: DoubleArray by lazy {
        val safeCount = count.coerceAtMost(1 shl 20).coerceAtLeast(0)
        val start = dataPos
        DoubleArray(safeCount) { index ->
            val pos = start + index * unitSize
            when (type) {
                5 -> { // RATIONAL：无符号分子/分母
                    val num = reader.u32(pos)
                    val den = reader.u32(pos + 4)
                    if (den == 0L) 0.0 else num.toDouble() / den.toDouble()
                }
                10 -> { // SRATIONAL
                    val num = reader.i32(pos).toLong()
                    val den = reader.i32(pos + 4).toLong()
                    if (den == 0L) 0.0 else num.toDouble() / den.toDouble()
                }
                11 -> readFloat(pos).toDouble()
                12 -> readDouble(pos)
                3 -> reader.u16(pos).toDouble()
                4 -> reader.u32(pos).toDouble()
                8 -> reader.i16(pos).toDouble()
                9 -> reader.i32(pos).toDouble()
                else -> 0.0
            }
        }
    }

    val text: String by lazy {
        if (type != 2 && type != 7) return@lazy ""
        val start = dataPos
        val end = (start + count).coerceAtMost(reader.data.size)
        if (start >= end) return@lazy ""
        var stop = start
        while (stop < end && reader.data[stop].toInt() != 0) stop++
        String(reader.data, start, stop - start, Charsets.UTF_8).trim()
    }

    private fun readFloat(pos: Int): Float {
        val bits = reader.u32(pos).toInt()
        return java.lang.Float.intBitsToFloat(bits)
    }

    private fun readDouble(pos: Int): Double {
        val bits = reader.u32(pos)
        val high = reader.u32(pos + 4)
        val combined = if (reader.littleEndian) {
            (high shl 32) or bits
        } else {
            (bits shl 32) or high
        }
        return java.lang.Double.longBitsToDouble(combined)
    }
}