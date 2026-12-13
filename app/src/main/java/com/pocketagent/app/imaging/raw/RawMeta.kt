package com.pocketagent.app.imaging.raw

import kotlin.math.roundToInt

/**
 * RAW 元数据的统一视图：不管文件是内置 DNG 解码还是 LibRaw 解码，
 * UI 只认这一个结构，避免页面上到处判空。
 */
internal data class RawMeta(
    val engine: String,
    val format: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val bitsPerSample: Int,
    val channels: String,
    val cfa: String,
    val compression: String,
    val dataBlocks: String,
    val hasThumbnail: Boolean,
    val make: String,
    val model: String,
    val lens: String,
    val software: String,
    val dateTime: String,
    val iso: Int,
    val exposureSeconds: Double,
    val fNumber: Double,
    val focalLengthMm: Double,
    val whiteBalance: String,
    val blackLevel: String,
    val whiteLevel: String,
) {
    val megapixels: Double get() = width.toLong() * height.toLong() / 1_000_000.0

    val cameraLabel: String
        get() = listOf(make, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "—" }

    val bitsLabel: String get() = if (bitsPerSample > 0) "$bitsPerSample bit" else "未报告"
}

internal fun DngInfo.toRawMeta(): RawMeta = RawMeta(
    engine = "内置 DNG 解码",
    format = "DNG",
    fileSize = fileSize,
    width = width,
    height = height,
    bitsPerSample = bitsPerSample,
    channels = if (samplesPerPixel == 1) "1（Bayer CFA）" else "$samplesPerPixel",
    cfa = cfaLabel,
    compression = compressionLabel(),
    dataBlocks = "$tileCount 段",
    hasThumbnail = hasThumbnail,
    make = make,
    model = model,
    lens = lensModel,
    software = software,
    dateTime = dateTime,
    iso = iso,
    exposureSeconds = exposureSeconds,
    fNumber = fNumber,
    focalLengthMm = focalLengthMm,
    whiteBalance = formatWhiteBalance(asShotNeutral),
    blackLevel = trimNumber(blackLevel),
    whiteLevel = whiteLevel.toString(),
)

internal fun LibRawBridge.Probe.toRawMeta(fileSize: Long, engine: String): RawMeta = RawMeta(
    engine = engine,
    format = decoder.ifBlank { "厂商原包" },
    fileSize = fileSize,
    width = rawWidth,
    height = rawHeight,
    bitsPerSample = bitsPerSample,
    channels = if (colors <= 1) "1（单色）" else "$colors（Bayer CFA）",
    cfa = cfa,
    compression = "由 LibRaw 处理",
    dataBlocks = "—",
    hasThumbnail = hasThumbnail,
    make = make,
    model = model,
    lens = lens,
    software = software,
    dateTime = timestamp,
    iso = iso,
    exposureSeconds = shutter,
    fNumber = aperture,
    focalLengthMm = focal,
    whiteBalance = formatWhiteBalance(camMul),
    blackLevel = trimNumber(black),
    whiteLevel = if (maximum > 0) trimNumber(maximum) else "—",
)

// ── 共享格式化 ────────────────────────────────────────────────

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format("%.2f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

internal fun formatDateTime(raw: String): String {
    if (raw.isBlank()) return "—"
    // TIFF 的格式是 2026:12:13 14:05:00，前两个冒号换成日期分隔符更好读。
    val parts = raw.trim().split(" ")
    val date = parts.getOrNull(0)?.replace(':', '-') ?: raw
    val time = parts.getOrNull(1) ?: ""
    return if (time.isBlank()) date else "$date $time"
}

internal fun formatExposure(seconds: Double): String = when {
    seconds <= 0.0 -> "—"
    seconds >= 1.0 -> "${trimNumber(seconds)} s"
    else -> "1/${(1.0 / seconds).roundToInt()} s"
}

internal fun trimNumber(value: Double): String {
    if (value == value.toLong().toDouble()) return value.toLong().toString()
    return String.format("%.2f", value).trimEnd('0').trimEnd('.')
}

/**
 * 白平衡归一化到 G=1。[values] 既可能是 DNG 的 AsShotNeutral（要取倒数才是增益），
 * 也可能是 LibRaw 的 cam_mul（本身就是增益），由调用方决定传哪个。
 */
internal fun formatWhiteBalance(gainsRaw: DoubleArray?): String {
    if (gainsRaw == null || gainsRaw.size < 3) return "未记录"
    val r = gainsRaw[0]
    val g = gainsRaw[1]
    val b = gainsRaw[2]
    if (g <= 0.0) return "未记录"
    return "R %.2f / G %.2f / B %.2f".format(r / g, 1.0, b / g)
}

/** DNG 的 AsShotNeutral 存的是「中性灰的倒数」，转成增益后直接复用上面的格式化。 */
internal fun formatNeutral(neutral: DoubleArray?): String {
    if (neutral == null || neutral.size < 3) return "未记录"
    val gains = neutral.map { if (it > 0.0) 1.0 / it else 1.0 }.toDoubleArray()
    return formatWhiteBalance(gains)
}