package com.pocketagent.app.imaging.raw

import android.graphics.Bitmap
import org.json.JSONObject

/**
 * LibRaw 原生桥（`librawbridge.so`，源码在 `app/src/main/cpp`）。
 *
 * 负责纯 Kotlin 读不了的部分：佳能 CR2/CR3、尼康 NEF、索尼 ARW、富士 RAF、
 * 奥林巴斯 ORF、松下 RW2、宾得 PEF 等厂商原包，以及无损 JPEG 压缩的 DNG。
 *
 * 原生库按 ABI 打进 APK，加载失败时 [available] 为 false，调用方要给出可读提示，
 * 不能让 App 直接崩。
 */
internal object LibRawBridge {

    /** 纯 Kotlin 解不了、只能交给 LibRaw 的厂商原包后缀。 */
    private val vendorExtensions = setOf(
        "cr2", "cr3", "crw", "nef", "nrw", "arw", "srf", "sr2", "raf", "orf",
        "rw2", "raw", "pef", "srw", "3fr", "fff", "iiq", "mos", "mrw", "x3f",
        "dcr", "kdc", "erf", "mef", "rwl", "gpr", "qtk"
    )

    private val loaded: Boolean by lazy {
        runCatching { System.loadLibrary("rawbridge") }.isSuccess
    }

    val available: Boolean get() = loaded

    private external fun nativeProbe(path: String): String
    private external fun nativeDecode(path: String, maxEdge: Int, quality: Int): Bitmap?
    private external fun nativeLastError(): String
    private external fun nativeVersion(): String

    val version: String
        get() = if (loaded) runCatching { nativeVersion() }.getOrDefault("LibRaw") else "LibRaw"

    fun isVendorRaw(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in vendorExtensions

    data class Probe(
        val decoder: String,
        val make: String,
        val model: String,
        val lens: String,
        val software: String,
        val timestamp: String,
        val iso: Int,
        val shutter: Double,
        val aperture: Double,
        val focal: Double,
        val rawWidth: Int,
        val rawHeight: Int,
        val colors: Int,
        val cfa: String,
        val flip: Int,
        val black: Double,
        val maximum: Double,
        val bitsPerSample: Int,
        val camMul: DoubleArray,
        val thumbWidth: Int,
        val thumbHeight: Int,
    ) {
        val hasThumbnail: Boolean get() = thumbWidth > 0 && thumbHeight > 0
    }

    class BridgeException(message: String) : IllegalStateException(message)

    /** 只读元数据，不 unpack 像素，几毫秒到几十毫秒。 */
    fun probe(path: String): Probe {
        check(loaded) { "LibRaw 原生库未加载" }
        val raw = runCatching { nativeProbe(path) }
            .getOrElse { throw BridgeException("LibRaw 探测失败：${it.message}") }
        val json = runCatching { JSONObject(raw) }
            .getOrElse { throw BridgeException("LibRaw 返回了无法解析的元数据") }
        if (!json.optBoolean("ok", false)) {
            throw BridgeException(json.optString("error", "LibRaw 无法识别这个文件"))
        }
        return Probe(
            decoder = json.optString("decoder", "LibRaw"),
            make = json.optString("make"),
            model = json.optString("normalizedModel").ifBlank { json.optString("model") },
            lens = json.optString("lens"),
            software = json.optString("software"),
            timestamp = json.optString("timestamp"),
            iso = json.optDouble("iso", 0.0).toInt(),
            shutter = json.optDouble("shutter", 0.0),
            aperture = json.optDouble("aperture", 0.0),
            focal = json.optDouble("focal", 0.0),
            rawWidth = json.optInt("rawWidth"),
            rawHeight = json.optInt("rawHeight"),
            colors = json.optInt("colors", 3),
            cfa = json.optString("cfa", "未知"),
            flip = json.optInt("flip"),
            black = json.optDouble("black", 0.0),
            maximum = json.optDouble("maximum", 0.0),
            bitsPerSample = json.optInt("bps", 0),
            camMul = json.optJSONArray("camMul")?.let { array ->
                DoubleArray(array.length()) { array.optDouble(it, 0.0) }
            } ?: DoubleArray(4),
            thumbWidth = json.optInt("thumbWidth"),
            thumbHeight = json.optInt("thumbHeight"),
        )
    }

    /** 解码为 Bitmap，长边不超过 [maxEdge]；[quality] 见 LibRaw 的 user_qual（3 = AHD）。 */
    fun decode(path: String, maxEdge: Int, quality: Int = 3): Bitmap {
        check(loaded) { "LibRaw 原生库未加载" }
        return nativeDecode(path, maxEdge, quality)
            ?: throw BridgeException(nativeLastError().ifBlank { "LibRaw 解码失败" })
    }
}