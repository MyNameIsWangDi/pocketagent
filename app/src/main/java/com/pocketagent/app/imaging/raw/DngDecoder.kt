package com.pocketagent.app.imaging.raw

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 亮度 / 通道 / 色相的分布统计，直方图直接用它。 */
data class RawStats(
    val luma: IntArray,
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray,
    val hue: IntArray,
    val meanLuma: Float,
    val clippedRatio: Float,
    val shadowRatio: Float,
    val peakLuma: Float,
    val sampleCount: Int,
    val saturationMean: Float
)

/** 一次解码的结果：预览图 + 统计。 */
data class RawDecodeResult(
    val bitmap: Bitmap,
    val stats: RawStats,
    val sampledWidth: Int,
    val sampledHeight: Int,
    val step: Int,
    val elapsedMs: Long
)

/**
 * DNG 像素解码：解 strip、去压缩、去马赛克、白平衡、gamma。
 *
 * 只做「能看、能统计」这一步，不做影调曲线。为控制内存，全分辨率 DNG 会按 2 的幂
 * 抽样去马赛克（Bayer 相位保持不变），统计和显示用的是同一批采样点。
 */
object DngDecoder {

    fun decode(file: DngFile, maxEdge: Int = 2048): RawDecodeResult {
        val started = System.currentTimeMillis()
        val info = file.info
        require(info.compressionSupported) {
            "暂不支持 ${info.compressionLabel()} 的 DNG，先用未压缩或 Deflate 的文件"
        }

        val raw = readSamples(file)
        val w = info.width
        val h = info.height

        // step 必须是偶数，否则 2×2 的 Bayer 相位会错位，颜色直接出错。
        var step = 2
        while (max(w / step, h / step) > maxEdge && step < 32) step += 2

        val whiteBalance = whiteBalanceGains(info.asShotNeutral)
        val rgb = demosaic(raw, w, h, info, step, whiteBalance)
        val outW = w / step
        val outH = h / step
        val stats = buildStats(rgb, outW, outH)

        var bitmap = Bitmap.createBitmap(rgb, outW, outH, Bitmap.Config.ARGB_8888)
        bitmap = applyOrientation(bitmap, info.orientation)

        return RawDecodeResult(
            bitmap = bitmap,
            stats = stats,
            sampledWidth = outW,
            sampledHeight = outH,
            step = step,
            elapsedMs = System.currentTimeMillis() - started
        )
    }

    // ── 像素读取 ───────────────────────────────────────────

    /** 解出整幅 CFA 原始值（未做白电平归一），单测和统计都从这里过。 */
    internal fun readSamples(file: DngFile): ShortArray {
        val info = file.info
        val ifd = file.rawIfd
        val reader = file.reader
        val width = info.width
        val height = info.height
        val result = ShortArray(width * height)

        val stripOffsets = ifd.intArray(DngTag.STRIP_OFFSETS)
        val tileOffsets = ifd.intArray(DngTag.TILE_OFFSETS)

        if (stripOffsets != null) {
            val byteCounts = ifd.intArray(DngTag.STRIP_BYTE_COUNTS) ?: IntArray(0)
            val rowsPerStrip = ifd.int(DngTag.ROWS_PER_STRIP, height).coerceAtLeast(1)
            for (index in stripOffsets.indices) {
                val count = byteCounts.getOrNull(index) ?: 0
                val bytes = readBlock(reader, stripOffsets[index], count, info.compression, ifd)
                val startRow = index * rowsPerStrip
                if (startRow >= height) break
                val rows = min(rowsPerStrip, height - startRow)
                fillRows(result, bytes, width, startRow, rows, info.bitsPerSample)
            }
            return result
        }

        if (tileOffsets != null) {
            val byteCounts = ifd.intArray(DngTag.TILE_BYTE_COUNTS) ?: IntArray(0)
            val tileWidth = ifd.int(DngTag.TILE_WIDTH, width).coerceAtLeast(1)
            val tileHeight = ifd.int(DngTag.TILE_LENGTH, height).coerceAtLeast(1)
            val tilesAcross = (width + tileWidth - 1) / tileWidth
            for (index in tileOffsets.indices) {
                val count = byteCounts.getOrNull(index) ?: 0
                val bytes = readBlock(reader, tileOffsets[index], count, info.compression, ifd)
                val tileX = (index % tilesAcross) * tileWidth
                val tileY = (index / tilesAcross) * tileHeight
                fillTile(result, bytes, width, height, tileX, tileY, tileWidth, tileHeight, info.bitsPerSample)
            }
            return result
        }

        throw IllegalArgumentException("DNG 里没有 strip 或 tile 数据")
    }

    private fun readBlock(
        reader: TiffReader,
        offset: Int,
        byteCount: Int,
        compression: Int,
        ifd: TiffIfd
    ): ByteArray {
        val end = (offset + byteCount).coerceAtMost(reader.data.size)
        if (offset < 0 || offset >= end) return ByteArray(0)
        return when (compression) {
            DngCompression.NONE -> reader.data.copyOfRange(offset, end)
            DngCompression.DEFLATE, DngCompression.DEFLATE_OLD -> {
                val inflated = inflate(reader.data, offset, end - offset)
                if (ifd.int(DngTag.PREDICTOR, 1) == 2) undoHorizontalPredictor(inflated) else inflated
            }
            DngCompression.PACK_BITS -> unpackBits(reader.data, offset, end - offset)
            else -> ByteArray(0)
        }
    }

    private fun inflate(source: ByteArray, offset: Int, length: Int): ByteArray {
        for (nowrap in intArrayOf(0, 1)) {
            val inflater = Inflater(nowrap == 1)
            try {
                inflater.setInput(source, offset, length)
                val out = ByteArrayOutputStream(max(length, 1 shl 16))
                val buffer = ByteArray(1 shl 16)
                while (!inflater.finished()) {
                    val read = inflater.inflate(buffer)
                    if (read == 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    } else {
                        out.write(buffer, 0, read)
                    }
                }
                if (out.size() > 0) return out.toByteArray()
            } catch (t: Throwable) {
                // 换一种封包格式再试
            } finally {
                inflater.end()
            }
        }
        return ByteArray(0)
    }

    private fun undoHorizontalPredictor(bytes: ByteArray): ByteArray {
        var index = 0
        while (index + 1 < bytes.size) {
            val v = ((bytes[index].toInt() and 0xFF) or ((bytes[index + 1].toInt() and 0xFF) shl 8))
            val prevPos = index - 2
            val prev = if (prevPos >= 0) {
                (bytes[prevPos].toInt() and 0xFF) or ((bytes[prevPos + 1].toInt() and 0xFF) shl 8)
            } else 0
            val sum = (v + prev) and 0xFFFF
            bytes[index] = (sum and 0xFF).toByte()
            bytes[index + 1] = ((sum shr 8) and 0xFF).toByte()
            index += 2
        }
        return bytes
    }

    private fun unpackBits(source: ByteArray, offset: Int, length: Int): ByteArray {
        val out = ByteArrayOutputStream(length * 2)
        var position = offset
        val end = offset + length
        while (position < end) {
            val n = source[position].toInt()
            position++
            when {
                n >= 0 -> {
                    val count = min(n + 1, end - position)
                    out.write(source, position, count)
                    position += count
                }
                n != -128 -> {
                    if (position < end) {
                        val value = source[position]
                        position++
                        repeat(1 - n) { out.write(value.toInt()) }
                    }
                }
            }
        }
        return out.toByteArray()
    }

    private fun fillRows(
        target: ShortArray,
        bytes: ByteArray,
        width: Int,
        startRow: Int,
        rows: Int,
        bits: Int
    ) {
        val total = width * rows
        if (bits <= 8) {
            for (index in 0 until min(total, bytes.size)) {
                val value = (bytes[index].toInt() and 0xFF) shl (16 - bits)
                target[startRow * width + index] = value.coerceIn(0, 65535).toShort()
            }
        } else {
            val step = if (bits > 16) (bits + 7) / 8 else 2
            for (index in 0 until total) {
                val base = index * step
                if (base + 1 >= bytes.size) break
                val value = (bytes[base].toInt() and 0xFF) or ((bytes[base + 1].toInt() and 0xFF) shl 8)
                target[startRow * width + index] = value.toShort()
            }
        }
    }

    private fun fillTile(
        target: ShortArray,
        bytes: ByteArray,
        width: Int,
        height: Int,
        tileX: Int,
        tileY: Int,
        tileWidth: Int,
        tileHeight: Int,
        bits: Int
    ) {
        val rowBytes = if (bits <= 8) tileWidth else tileWidth * 2
        for (row in 0 until tileHeight) {
            val destY = tileY + row
            if (destY >= height) break
            for (col in 0 until tileWidth) {
                val destX = tileX + col
                if (destX >= width) break
                val srcIndex = row * rowBytes + if (bits <= 8) col else col * 2
                if (srcIndex + 1 >= bytes.size) continue
                val value = if (bits <= 8) {
                    (bytes[srcIndex].toInt() and 0xFF) shl 8
                } else {
                    (bytes[srcIndex].toInt() and 0xFF) or ((bytes[srcIndex + 1].toInt() and 0xFF) shl 8)
                }
                target[destY * width + destX] = value.toShort()
            }
        }
    }

    // ── 白平衡 / 去马赛克 ────────────────────────────────

    private fun whiteBalanceGains(neutral: DoubleArray?): FloatArray {
        if (neutral == null || neutral.size < 3) return floatArrayOf(1f, 1f, 1f)
        val r = neutral[0]
        val g = neutral[1]
        val b = neutral[2]
        if (r <= 0.0 || g <= 0.0 || b <= 0.0) return floatArrayOf(1f, 1f, 1f)
        val gainR = (1.0 / r).toFloat()
        val gainG = (1.0 / g).toFloat()
        val gainB = (1.0 / b).toFloat()
        val norm = gainG.coerceAtLeast(1e-6f)
        return floatArrayOf(
            (gainR / norm).coerceIn(0.2f, 6f),
            1f,
            (gainB / norm).coerceIn(0.2f, 6f)
        )
    }

    private fun demosaic(
        raw: ShortArray,
        width: Int,
        height: Int,
        info: DngInfo,
        step: Int,
        gains: FloatArray
    ): IntArray {
        val pattern = info.cfaPattern?.takeIf { it.size >= 4 } ?: intArrayOf(0, 1, 1, 2)
        val black = info.blackLevel
        val white = (info.whiteLevel.coerceAtLeast(1)).toDouble()
        val range = (white - black).coerceAtLeast(1.0)

        val outW = width / step
        val outH = height / step
        val pixels = IntArray(outW * outH)

        fun value(x: Int, y: Int): Float {
            val cx = x.coerceIn(0, width - 1)
            val cy = y.coerceIn(0, height - 1)
            val v = (raw[cy * width + cx].toInt() and 0xFFFF).toDouble()
            return ((v - black) / range).toFloat().coerceIn(0f, 1f)
        }

        val blockSize = (step * step).toFloat()

        for (oy in 0 until outH) {
            for (ox in 0 until outW) {
                var rSum = 0f
                var gSum = 0f
                var bSum = 0f
                // 一整块采样点分别去马赛克再平均：既不丢颜色，也把输出压到能显示的大小。
                for (dy in 0 until step) {
                    val sy = oy * step + dy
                    val rowParity = sy % 2
                    for (dx in 0 until step) {
                        val sx = ox * step + dx
                        val colParity = sx % 2
                        val index = (rowParity * 2 + colParity).coerceIn(0, 3)
                        val centerColor = pattern[index]
                        val center = value(sx, sy)
                        var r = 0f
                        var g = 0f
                        var b = 0f
                        when (centerColor) {
                            0 -> {
                                r = center
                                g = average(
                                    value(sx - 1, sy), value(sx + 1, sy),
                                    value(sx, sy - 1), value(sx, sy + 1)
                                )
                                b = average(
                                    value(sx - 1, sy - 1), value(sx + 1, sy - 1),
                                    value(sx - 1, sy + 1), value(sx + 1, sy + 1)
                                )
                            }
                            1 -> {
                                g = center
                                val horizontalColor = pattern[(rowParity * 2 + (1 - colParity)).coerceIn(0, 3)]
                                val horizontal = average(value(sx - 1, sy), value(sx + 1, sy))
                                val vertical = average(value(sx, sy - 1), value(sx, sy + 1))
                                if (horizontalColor == 0) {
                                    r = horizontal
                                    b = vertical
                                } else {
                                    b = horizontal
                                    r = vertical
                                }
                            }
                            else -> {
                                b = center
                                g = average(
                                    value(sx - 1, sy), value(sx + 1, sy),
                                    value(sx, sy - 1), value(sx, sy + 1)
                                )
                                r = average(
                                    value(sx - 1, sy - 1), value(sx + 1, sy - 1),
                                    value(sx - 1, sy + 1), value(sx + 1, sy + 1)
                                )
                            }
                        }
                        rSum += r
                        gSum += g
                        bSum += b
                    }
                }

                val r = (rSum / blockSize * gains[0]).coerceIn(0f, 1f)
                val g = (gSum / blockSize * gains[1]).coerceIn(0f, 1f)
                val b = (bSum / blockSize * gains[2]).coerceIn(0f, 1f)

                pixels[oy * outW + ox] = (0xFF shl 24) or
                    (gamma(r) shl 16) or (gamma(g) shl 8) or gamma(b)
            }
        }
        return pixels
    }

    private fun average(a: Float, b: Float, c: Float, d: Float): Float =
        (a + b + c + d) * 0.25f

    private fun average(a: Float, b: Float): Float = (a + b) * 0.5f

    private fun gamma(linear: Float): Int {
        val encoded = if (linear <= 0.0031308f) {
            linear * 12.92f
        } else {
            1.055f * linear.pow(1f / 2.4f) - 0.055f
        }
        return (encoded * 255f).roundToInt().coerceIn(0, 255)
    }

    private fun applyOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = android.graphics.Matrix()
        when (orientation) {
            2 -> matrix.postScale(-1f, 1f)
            3 -> matrix.postRotate(180f)
            4 -> matrix.postScale(1f, -1f)
            5 -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            6 -> matrix.postRotate(90f)
            7 -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            8 -> matrix.postRotate(270f)
            else -> return source
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            if (rotated !== source) source.recycle()
            rotated
        }.getOrDefault(source)
    }

    // ── 统计 ──────────────────────────────────────────────

    fun buildStats(pixels: IntArray, width: Int, height: Int): RawStats {
        val luma = IntArray(256)
        val red = IntArray(256)
        val green = IntArray(256)
        val blue = IntArray(256)
        val hue = IntArray(36)

        var lumaSum = 0.0
        var clipped = 0
        var shadow = 0
        var peak = 0
        var saturationSum = 0.0

        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            red[r]++
            green[g]++
            blue[b]++
            val y = ((r * 2126 + g * 7152 + b * 722) / 10000)
            luma[y.coerceIn(0, 255)]++
            lumaSum += y
            if (y > 250) clipped++
            if (y < 6) shadow++
            if (y > peak) peak = y

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            saturationSum += if (maxC == 0) 0.0 else delta.toDouble() / maxC

            if (delta > 8) {
                val hueValue = when (maxC) {
                    r -> (60.0 * (g - b) / delta + 360.0) % 360.0
                    g -> 60.0 * (b - r) / delta + 120.0
                    else -> 60.0 * (r - g) / delta + 240.0
                }
                hue[((hueValue / 10.0).toInt()).coerceIn(0, 35)]++
            }
        }

        val count = pixels.size.coerceAtLeast(1)
        return RawStats(
            luma = luma,
            red = red,
            green = green,
            blue = blue,
            hue = hue,
            meanLuma = (lumaSum / count / 255.0).toFloat(),
            clippedRatio = clipped.toFloat() / count,
            shadowRatio = shadow.toFloat() / count,
            peakLuma = peak / 255f,
            sampleCount = count,
            saturationMean = (saturationSum / count).toFloat()
        )
    }
}

/** 供外部做调试用的近似标准差。 */
internal fun RawStats.contrastApprox(): Float {
    var sum = 0.0
    var sumSq = 0.0
    var total = 0
    for (index in luma.indices) {
        val v = luma[index].toDouble()
        sum += index * v
        sumSq += index.toDouble() * index * v
        total += luma[index]
    }
    if (total == 0) return 0f
    val mean = sum / total
    val variance = (sumSq / total) - mean * mean
    return sqrt(abs(variance)).toFloat() / 255f
}