package com.pocketagent.app.imaging.raw

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * RAW 加载的统一入口：按文件类型挑解码器。
 *
 * - DNG 且压缩方式在纯 Kotlin 支持范围内 → 走 [DngDecoder]（不用过 JNI，启动快）；
 * - 其余（厂商原包、无损 JPEG DNG）→ 走 [LibRawBridge]。
 *
 * 纯 Kotlin 那条路失败时也回退到 LibRaw，避免「明明是 DNG 却打不开」。
 */
internal object RawLoader {

    data class Loaded(
        val meta: RawMeta,
        val decode: RawDecodeResult,
    )

    private val dngExtensions = setOf("dng")

    fun load(
        context: Context,
        uri: Uri,
        fileName: String,
        maxEdge: Int = 2048,
    ): Loaded {
        val size = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize }
        }.getOrNull() ?: 0L

        val extension = fileName.substringAfterLast('.', "").lowercase()
        var kotlinError: String? = null

        if (extension in dngExtensions) {
            val attempt = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("文件读不出来")
                val dng = DngFile.load(bytes)
                if (!dng.info.compressionSupported) {
                    error("${dng.info.compressionLabel()} 压缩的 DNG，内置解码不支持")
                }
                val decoded = DngDecoder.decode(dng, maxEdge)
                Loaded(dng.info.toRawMeta(), decoded)
            }
            attempt.getOrNull()?.let { return it }
            kotlinError = attempt.exceptionOrNull()?.message
        }

        if (!LibRawBridge.available) {
            error("${kotlinError ?: "这种格式需要 LibRaw 解码"}；但原生库没有加载成功")
        }

        return withLocalPath(context, uri) { path ->
            val started = System.currentTimeMillis()
            val probe = LibRawBridge.probe(path)
            val bitmap = LibRawBridge.decode(path, maxEdge, quality = 3)
            val elapsed = System.currentTimeMillis() - started

            val stats = statsOf(bitmap)
            val shortEdge = max(probe.rawWidth, probe.rawHeight)
            val step = max(1, (shortEdge.toDouble() / max(bitmap.width, bitmap.height)).roundToInt())

            Loaded(
                meta = probe.toRawMeta(size, "LibRaw ${LibRawBridge.version}"),
                decode = RawDecodeResult(
                    bitmap = bitmap,
                    stats = stats,
                    sampledWidth = bitmap.width,
                    sampledHeight = bitmap.height,
                    step = step,
                    elapsedMs = elapsed,
                ),
            )
        }
    }

    /**
     * 只解码、不统计，给导出用。
     *
     * 导出走的是同一套解压路径，只是 [maxEdge] 放大到 4096；
     * 顺手跳过直方图，能省掉一份几十兆的 IntArray。
     */
    fun decodeFull(
        context: Context,
        uri: Uri,
        fileName: String,
        maxEdge: Int = 4096,
    ): Bitmap {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension in dngExtensions) {
            val attempt = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("文件读不出来")
                val dng = DngFile.load(bytes)
                if (!dng.info.compressionSupported) {
                    error("${dng.info.compressionLabel()} 压缩的 DNG，内置解码不支持")
                }
                DngDecoder.decode(dng, maxEdge).bitmap
            }
            attempt.getOrNull()?.let { return it }
        }
        if (!LibRawBridge.available) error("原生库没有加载成功，无法解码这个文件")
        return withLocalPath(context, uri) { path ->
            LibRawBridge.decode(path, maxEdge, quality = 3)
        }
    }

    /** 直方图统计直接吃解码后的 Bitmap，保证屏幕上的图和直方图是同一份数据。 */
    private fun statsOf(bitmap: Bitmap): RawStats {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return DngDecoder.buildStats(pixels, width, height)
    }

    /**
     * SAF 的 Uri 拿不到真实路径。优先用 `/proc/self/fd/<fd>`（内核层面等价于原文件，
     * 不用复制几十兆），管道类 Uri 才落盘到缓存目录。
     */
    private inline fun <T> withLocalPath(context: Context, uri: Uri, block: (String) -> T): T {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("无法打开这个文件")
        descriptor.use { desc ->
            val procPath = "/proc/self/fd/${desc.fd}"
            if (File(procPath).exists()) return block(procPath)

            val temp = File.createTempFile("raw_", ".bin", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output, 1 shl 16) }
                } ?: error("文件读不出来")
                return block(temp.absolutePath)
            } finally {
                temp.delete()
            }
        }
    }
}