package com.pocketagent.app.ui.screens.photo

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.imaging.raw.DngDecoder
import com.pocketagent.app.imaging.raw.DngFile
import com.pocketagent.app.imaging.raw.DngInfo
import com.pocketagent.app.imaging.raw.RawDecodeResult
import com.pocketagent.app.imaging.raw.RawStats
import com.pocketagent.app.imaging.raw.contrastApprox
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * RAW 信息页：读 DNG → 去马赛克 → 展示拍摄参数、亮度/通道/色相分布。
 *
 * 解码只做到「能看、能统计」，不做影调。统计和预览用的是同一批采样点，
 * 所以直方图反映的就是屏幕上那张图。
 */
@Composable
internal fun RawInfoPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fileName by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<DngInfo?>(null) }
    var result by remember { mutableStateOf<RawDecodeResult?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = null
        result = null
        bitmap = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryFileName(context, uri)
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("文件读不出来")
                    val dng = DngFile.load(bytes)
                    val decoded = DngDecoder.decode(dng, maxEdge = 2048)
                    Triple(name, dng.info, decoded)
                }
            }
            loading = false
            outcome.onSuccess { (name, meta, decoded) ->
                fileName = name
                info = meta
                result = decoded
                bitmap = decoded.bitmap
            }.onFailure {
                error = it.message ?: "解析失败"
            }
        }
    }

    ImPageScaffold(title = "RAW 信息", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillAction("选择 RAW 文件") {
                    runCatching { picker.launch(arrayOf("*/*")) }
                }
                if (result != null) {
                    PillAction("换一张") { runCatching { picker.launch(arrayOf("*/*")) } }
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(18.dp).height(18.dp),
                        strokeWidth = 2.dp,
                        color = ImColors.green
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("正在解码 RAW，几十兆的图要几秒…", color = ImColors.textSub, fontSize = 12.sp)
                }
                error != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.greenSoft)
                        .padding(14.dp)
                ) {
                    Text(error ?: "", color = ImColors.text, fontSize = 12.sp)
                }
                result != null && info != null -> RawContent(
                    fileName = fileName,
                    info = info!!,
                    result = result!!,
                    bitmap = bitmap
                )
                else -> Text(
                    "手机专业模式拍的 DNG、Adobe DNG Converter 转出来的都行。\n" +
                        "暂时支持未压缩和 Deflate 压缩，CR2/NEF 这类相机原包还不行。",
                    color = ImColors.textMuted,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RawContent(
    fileName: String,
    info: DngInfo,
    result: RawDecodeResult,
    bitmap: Bitmap?
) {
    Column {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "RAW 预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101114))
                    .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat())
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "预览 ${result.sampledWidth}×${result.sampledHeight}（1/${result.step} 抽样）· 解码 ${result.elapsedMs} ms",
                color = ImColors.textMuted,
                fontSize = 10.sp
            )
        }

        Section("文件")
        MetaRow("文件名", fileName.ifBlank { "—" })
        MetaRow("大小", formatBytes(info.fileSize))
        MetaRow("尺寸", "${info.width} × ${info.height}")
        MetaRow("像素", String.format("%.1f MP", info.megapixels))
        MetaRow("位深", "${info.bitsPerSample} bit")
        MetaRow("通道", if (info.samplesPerPixel == 1) "1（Bayer CFA）" else "${info.samplesPerPixel}")
        MetaRow("CFA", info.cfaLabel)
        MetaRow("压缩", info.compressionLabel())
        MetaRow("数据块", "${info.tileCount} 段")
        MetaRow("内嵌缩略图", if (info.hasThumbnail) "有" else "无")

        Section("拍摄")
        MetaRow("相机", listOf(info.make, info.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "—" })
        MetaRow("镜头", info.lensModel.ifBlank { "—" })
        MetaRow("软件", info.software.ifBlank { "—" })
        MetaRow("时间", formatDateTime(info.dateTime))
        MetaRow("ISO", if (info.iso > 0) info.iso.toString() else "—")
        MetaRow("快门", formatExposure(info.exposureSeconds))
        MetaRow("光圈", if (info.fNumber > 0) "f/${trimNumber(info.fNumber)}" else "—")
        MetaRow("焦距", if (info.focalLengthMm > 0) "${trimNumber(info.focalLengthMm)} mm" else "—")
        MetaRow("白平衡", formatNeutral(info.asShotNeutral))
        MetaRow("黑电平", trimNumber(info.blackLevel))
        MetaRow("白电平", info.whiteLevel.toString())

        Section("亮度分布")
        HistogramCard(
            title = "亮度（Y）",
            bars = listOf(HistogramLayer(result.stats.luma, Color(0xFFB9C2CC)))
        )
        Spacer(Modifier.height(10.dp))
        HistogramCard(
            title = "RGB 通道",
            bars = listOf(
                HistogramLayer(result.stats.red, Color(0xFFE5534B)),
                HistogramLayer(result.stats.green, Color(0xFF3FB950)),
                HistogramLayer(result.stats.blue, Color(0xFF3B82F6))
            )
        )

        Spacer(Modifier.height(10.dp))
        Section("色彩分布")
        HueChart(result.stats)
        Spacer(Modifier.height(10.dp))

        val stats = result.stats
        Section("统计")
        MetaRow("平均亮度", "${(stats.meanLuma * 100).roundToInt()}%")
        MetaRow("峰值亮度", "${(stats.peakLuma * 100).roundToInt()}%")
        MetaRow("高光溢出", "${String.format("%.2f", stats.clippedRatio * 100)}%")
        MetaRow("暗部死黑", "${String.format("%.2f", stats.shadowRatio * 100)}%")
        MetaRow("平均饱和度", "${(stats.saturationMean * 100).roundToInt()}%")
        MetaRow("对比度", String.format("%.3f", stats.contrastApprox()))
        MetaRow("统计点数", stats.sampleCount.toString())
    }
}

private data class HistogramLayer(val bins: IntArray, val color: Color)

@Composable
private fun HistogramCard(title: String, bars: List<HistogramLayer>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.surface)
            .padding(12.dp)
    ) {
        Text(title, color = ImColors.textSub, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(96.dp)) {
            val maxValue = bars.flatMap { it.bins.toList() }.maxOrNull()?.coerceAtLeast(1) ?: 1
            bars.forEach { layer ->
                val width = size.width / layer.bins.size
                for (index in layer.bins.indices) {
                    val value = layer.bins[index]
                    if (value <= 0) continue
                    val h = size.height * (value.toFloat() / maxValue).coerceIn(0f, 1f)
                    drawRect(
                        color = layer.color.copy(alpha = if (bars.size > 1) 0.55f else 0.9f),
                        topLeft = Offset(index * width, size.height - h),
                        size = Size(width.coerceAtLeast(1f), h)
                    )
                }
            }
        }
    }
}

@Composable
private fun HueChart(stats: RawStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.surface)
            .padding(12.dp)
    ) {
        Text("色相（10°/格，灰阶不计入）", color = ImColors.textSub, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
            val bins = stats.hue
            val maxValue = bins.maxOrNull()?.coerceAtLeast(1) ?: 1
            val width = size.width / bins.size
            for (index in bins.indices) {
                val h = size.height * (bins[index].toFloat() / maxValue).coerceIn(0f, 1f)
                drawRect(
                    color = Color.hsv(index * 10f, 0.75f, 0.95f),
                    topLeft = Offset(index * width, size.height - h),
                    size = Size(width.coerceAtLeast(1f), h)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0° 红", color = ImColors.textMuted, fontSize = 9.sp)
            Text("120° 绿", color = ImColors.textMuted, fontSize = 9.sp)
            Text("240° 蓝", color = ImColors.textMuted, fontSize = 9.sp)
            Text("360°", color = ImColors.textMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(title, color = ImColors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            color = ImColors.text,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start
        )
    }
}

@Composable
private fun PillAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = ImColors.text,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ImColors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

// ── 格式化 ────────────────────────────────────────────────

private fun queryFileName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else ""
        } ?: uri.lastPathSegment.orEmpty()
    }.getOrDefault(uri.lastPathSegment.orEmpty())
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format("%.2f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun formatDateTime(raw: String): String {
    if (raw.isBlank()) return "—"
    // TIFF 的格式是 2026:12:13 14:05:00，前两个冒号换成日期分隔符更好读。
    val parts = raw.trim().split(" ")
    val date = parts.getOrNull(0)?.replace(':', '-') ?: raw
    val time = parts.getOrNull(1) ?: ""
    return if (time.isBlank()) date else "$date $time"
}

private fun formatExposure(seconds: Double): String = when {
    seconds <= 0.0 -> "—"
    seconds >= 1.0 -> "${trimNumber(seconds)} s"
    else -> "1/${(1.0 / seconds).roundToInt()} s"
}

private fun trimNumber(value: Double): String {
    if (value == value.toLong().toDouble()) return value.toLong().toString()
    return String.format("%.2f", value).trimEnd('0').trimEnd('.')
}

private fun formatNeutral(neutral: DoubleArray?): String {
    if (neutral == null || neutral.size < 3) return "未记录"
    val gains = neutral.map { if (it > 0) 1.0 / it else 1.0 }
    val g = gains[1].coerceAtLeast(1e-6)
    return "R %.2f / G %.2f / B %.2f".format(gains[0] / g, 1.0, gains[2] / g)
}