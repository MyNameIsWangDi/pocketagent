package com.pocketagent.app.ui.screens.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.imaging.core.PhotoExporter
import com.pocketagent.app.imaging.raw.RawAiAnalyzer
import com.pocketagent.app.imaging.raw.RawDecodeResult
import com.pocketagent.app.imaging.raw.RawLoader
import com.pocketagent.app.imaging.raw.RawMeta
import com.pocketagent.app.ui.screens.media.MediaPickerPage
import com.pocketagent.app.imaging.raw.RawStats
import com.pocketagent.app.imaging.raw.contrastApprox
import com.pocketagent.app.imaging.raw.formatBytes
import com.pocketagent.app.imaging.raw.formatDateTime
import com.pocketagent.app.imaging.raw.formatExposure
import com.pocketagent.app.imaging.raw.trimNumber
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * RAW 页：读 RAW → 去马赛克 → 调曝光/对比度/饱和度/色温 → 导出 JPG。
 *
 * 预览用 1600 长边、导出重解到 4096 长边；颜色调整是一张 ColorMatrix，
 * 预览交给 GPU（零成本实时），导出在 CPU 上按同一张矩阵重画，所以所见即所得。
 */
@Composable
internal fun RawInfoPage(onBack: () -> Unit, onOpenEditor: ((Uri) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fileName by remember { mutableStateOf("") }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var meta by remember { mutableStateOf<RawMeta?>(null) }
    var result by remember { mutableStateOf<RawDecodeResult?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var exposure by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(0f) }
    var saturation by remember { mutableStateOf(1f) }
    var temperature by remember { mutableStateOf(0f) }

    var exporting by remember { mutableStateOf(false) }
    var exportNote by remember { mutableStateOf<String?>(null) }

    var aiResult by remember { mutableStateOf<RawAiAnalyzer.AiResult?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiApplied by remember { mutableStateOf(false) }
    var aiSnapshot by remember { mutableStateOf<RawAiAnalyzer.Adjustments?>(null) }
    var followUpText by remember { mutableStateOf("") }

    fun currentAdjustments() = RawAiAnalyzer.Adjustments(
        exposureEv = exposure,
        contrast = contrast,
        saturation = saturation,
        temperature = temperature
    )

    val matrix = remember(exposure, contrast, saturation, temperature) {
        buildColorMatrix(exposure, contrast, saturation, temperature)
    }
    val isNeutral = exposure == 0f && contrast == 0f && saturation == 1f && temperature == 0f

    fun loadUri(uri: Uri) {
        loading = true
        error = null
        exportNote = null
        aiResult = null
        aiError = null
        aiApplied = false
        aiSnapshot = null
        followUpText = ""
        result = null
        bitmap = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryFileName(context, uri)
                    name to RawLoader.load(context, uri, name, maxEdge = 1600)
                }
            }
            loading = false
            outcome.onSuccess { (name, loaded) ->
                fileName = name
                sourceUri = uri
                meta = loaded.meta
                result = loaded.decode
                bitmap = loaded.decode.bitmap
                exposure = 0f
                contrast = 0f
                saturation = 1f
                temperature = 0f
            }.onFailure {
                error = it.message ?: "解析失败"
                meta = null
                sourceUri = null
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadUri(uri)
    }

    var showMediaPicker by remember { mutableStateOf(false) }

    if (showMediaPicker) {
        MediaPickerPage(
            onBack = { showMediaPicker = false },
            rawOnly = true,
            title = "选择 RAW",
            onPicked = { item ->
                showMediaPicker = false
                loadUri(item.uri)
            }
        )
        return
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
                PillAction("从媒体库选") { showMediaPicker = true }
                if (result != null) {
                    PillAction("换一张") { runCatching { picker.launch(arrayOf("*/*")) } }
                }
                if (result != null && onOpenEditor != null) {
                    PillAction("转入修图") {
                        sourceUri?.let(onOpenEditor)
                    }
                }
                if (result != null) {
                    PillAction(
                        text = if (exporting) "导出中…" else "导出 JPG",
                        enabled = !exporting
                    ) {
                        val uri = sourceUri ?: return@PillAction
                        exporting = true
                        exportNote = null
                        scope.launch {
                            val outcome = withContext(Dispatchers.IO) {
                                runCatching {
                                    val full = RawLoader.decodeFull(
                                        context, uri, fileName, maxEdge = 4096
                                    )
                                    val rendered = if (isNeutral) full else renderWithMatrix(full, matrix)
                                    PhotoExporter.export(
                                        context = context,
                                        bitmap = rendered,
                                        png = false,
                                        namePrefix = "RAW"
                                    )
                                }
                            }
                            exporting = false
                            outcome.onSuccess {
                                exportNote = "已保存 ${it.displayPath}（${formatBytes(it.bytes)}）"
                            }.onFailure {
                                exportNote = "导出失败：${it.message}"
                            }
                        }
                    }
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
                    Text("正在解码 RAW，相机原包要几秒…", color = ImColors.textSub, fontSize = 12.sp)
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
                result != null && meta != null -> {
                    val decoded = result!!
                    val info = meta!!
                    Column {
                    val preview = bitmap
                    if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "RAW 预览",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (isNeutral) {
                                null
                            } else {
                                ColorFilter.colorMatrix(ComposeColorMatrix(matrix.array))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF101114))
                                .aspectRatio(preview.width.toFloat() / preview.height.toFloat())
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "预览 ${decoded.sampledWidth}×${decoded.sampledHeight}" +
                                " · 解码 ${decoded.elapsedMs} ms · ${info.engine}",
                            color = ImColors.textMuted,
                            fontSize = 10.sp
                        )
                    }

                    if (exportNote != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(exportNote ?: "", color = ImColors.green, fontSize = 11.sp)
                    }

                    AdjustPanel(
                        exposure = exposure,
                        contrast = contrast,
                        saturation = saturation,
                        temperature = temperature,
                        onExposure = { exposure = it },
                        onContrast = { contrast = it },
                        onSaturation = { saturation = it },
                        onTemperature = { temperature = it },
                        onReset = {
                            exposure = 0f
                            contrast = 0f
                            saturation = 1f
                            temperature = 0f
                        }
                    )

                    AiPanel(
                        result = aiResult,
                        loading = aiLoading,
                        error = aiError,
                        applied = aiApplied,
                        followUp = followUpText,
                        onFollowUpChange = { followUpText = it },
                        onAnalyze = {
                            val source = bitmap
                            aiLoading = true
                            aiError = null
                            followUpText = ""
                            scope.launch {
                                val outcome = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val shot = when {
                                            source == null -> null
                                            isNeutral -> source
                                            else -> renderWithMatrix(source, matrix)
                                        }
                                        RawAiAnalyzer.analyze(
                                            context = context,
                                            meta = info,
                                            stats = decoded.stats,
                                            adjustments = currentAdjustments(),
                                            preview = shot
                                        )
                                    }
                                }
                                aiLoading = false
                                outcome.onSuccess { result ->
                                    aiResult = result
                                    aiApplied = false
                                    aiSnapshot = currentAdjustments()
                                }.onFailure { aiError = it.message ?: "分析失败" }
                            }
                        },
                        onApply = { suggestion ->
                            aiSnapshot = currentAdjustments()
                            exposure = suggestion.exposureEv
                            contrast = suggestion.contrast
                            saturation = suggestion.saturation
                            temperature = suggestion.temperature
                            aiApplied = true
                        },
                        onCancel = {
                            aiSnapshot?.let {
                                exposure = it.exposureEv
                                contrast = it.contrast
                                saturation = it.saturation
                                temperature = it.temperature
                            }
                            aiApplied = false
                        },
                        onDismiss = {
                            aiResult = null
                            aiApplied = false
                            aiSnapshot = null
                            followUpText = ""
                        },
                        onFollowUpSend = {
                            val prev = (aiResult as? RawAiAnalyzer.AiResult.Suggested)?.suggestion
                                ?: return@AiPanel
                            val text = followUpText.trim()
                            if (text.isEmpty()) return@AiPanel
                            aiLoading = true
                            aiError = null
                            scope.launch {
                                val outcome = withContext(Dispatchers.IO) {
                                    runCatching {
                                        RawAiAnalyzer.followUp(
                                            context = context,
                                            meta = info,
                                            stats = decoded.stats,
                                            previous = prev,
                                            followUp = text
                                        )
                                    }
                                }
                                aiLoading = false
                                outcome.onSuccess { result ->
                                    aiResult = result
                                    aiApplied = false
                                    aiSnapshot = currentAdjustments()
                                    followUpText = ""
                                }.onFailure { aiError = it.message ?: "修改失败" }
                            }
                        }
                    )

                    RawContent(meta = info, result = decoded, fileName = fileName)
                    }
                }
                else -> Text(
                    "支持 DNG，以及佳能 CR2/CR3、尼康 NEF、索尼 ARW、富士 RAF、" +
                        "奥林巴斯 ORF、松下 RW2、宾得 PEF 等相机原包。",
                    color = ImColors.textMuted,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AdjustPanel(
    exposure: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    onExposure: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onTemperature: (Float) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("调整", color = ImColors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "重置",
                color = ImColors.textMuted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        AdjustSlider(
            label = "曝光",
            value = exposure,
            range = -2f..2f,
            display = { if (it == 0f) "0 EV" else String.format("%+.1f EV", it) },
            onChange = onExposure
        )
        AdjustSlider(
            label = "对比度",
            value = contrast,
            range = -0.5f..0.5f,
            display = { String.format("%+d", (it * 100).roundToInt()) },
            onChange = onContrast
        )
        AdjustSlider(
            label = "饱和度",
            value = saturation,
            range = 0f..2f,
            display = { "${(it * 100).roundToInt()}%" },
            onChange = onSaturation
        )
        AdjustSlider(
            label = "色温",
            value = temperature,
            range = -1f..1f,
            display = {
                when {
                    it > 0.02f -> "暖 ${(it * 100).roundToInt()}"
                    it < -0.02f -> "冷 ${(it * 100).roundToInt()}"
                    else -> "标准"
                }
            },
            onChange = onTemperature
        )
    }
}

@Composable
private fun AiPanel(
    result: RawAiAnalyzer.AiResult?,
    loading: Boolean,
    error: String?,
    applied: Boolean,
    followUp: String,
    onFollowUpChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onApply: (RawAiAnalyzer.Suggestion) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onFollowUpSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.surface)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "AI 分析",
                    color = ImColors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "参数 + 直方图交给当前模型，建议可直接套到滑块",
                    color = ImColors.textMuted,
                    fontSize = 10.sp
                )
            }
            Text(
                text = if (result == null) "开始" else "重新分析",
                color = if (loading) ImColors.textMuted else ImColors.green,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !loading, onClick = onAnalyze)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        if (loading) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.width(14.dp).height(14.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
                Spacer(Modifier.width(8.dp))
                Text("模型正在读数据…", color = ImColors.textMuted, fontSize = 11.sp)
            }
        }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Color(0xFFE5534B), fontSize = 11.sp)
        }

        when (result) {
            null -> Unit
            is RawAiAnalyzer.AiResult.TextOnly -> {
                Spacer(Modifier.height(8.dp))
                Text(result.notes, color = ImColors.text, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.End) {
                    AiAction("关闭", ImColors.textMuted, onDismiss)
                }
            }
            is RawAiAnalyzer.AiResult.Suggested -> {
                val s = result.suggestion
                Spacer(Modifier.height(8.dp))
                Text(s.notes, color = ImColors.text, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ParamChip("曝光", "%+.2f EV".format(s.exposureEv))
                    ParamChip("对比", "%+.0f".format(s.contrast * 100))
                    ParamChip("饱和", "%.0f%%".format(s.saturation * 100))
                    ParamChip("色温", "%+.0f".format(s.temperature * 100))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!applied) {
                        AiAction("应用建议", ImColors.green, onClick = { onApply(s) })
                        AiAction("忽略", ImColors.textMuted, onClick = onDismiss)
                    } else {
                        AiAction("已应用 · 取消", ImColors.greenText, onClick = onCancel)
                        AiAction("关闭", ImColors.textMuted, onClick = onDismiss)
                    }
                }
            }
        }

        if (result != null && !loading) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ImColors.greenSoft)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (followUp.isEmpty()) {
                        Text(
                            "补充意见，让 AI 调整建议…",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    BasicTextField(
                        value = followUp,
                        onValueChange = onFollowUpChange,
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            color = ImColors.text,
                            fontSize = 11.sp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    "发送",
                    color = ImColors.green,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(onClick = onFollowUpSend)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ParamChip(label: String, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ImColors.greenSoft)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = ImColors.textMuted, fontSize = 10.sp)
        Spacer(Modifier.width(4.dp))
        Text(value, color = ImColors.text, fontSize = 11.sp)
    }
}

@Composable
private fun AiAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        color = color,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ImColors.textSub, fontSize = 11.sp)
            Text(display(value), color = ImColors.text, fontSize = 11.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ImColors.green,
                activeTrackColor = ImColors.green,
                inactiveTrackColor = Color(0xFF2A2F38)
            ),
            modifier = Modifier.fillMaxWidth().height(26.dp)
        )
    }
}

@Composable
private fun RawContent(
    meta: RawMeta,
    result: RawDecodeResult,
    fileName: String,
) {
    Column {
        Section("文件")
        MetaRow("文件名", fileName.ifBlank { "—" })
        MetaRow("大小", if (meta.fileSize > 0) formatBytes(meta.fileSize) else "—")
        MetaRow("格式", meta.format)
        MetaRow("解码引擎", meta.engine)
        MetaRow("尺寸", "${meta.width} × ${meta.height}")
        MetaRow("像素", String.format("%.1f MP", meta.megapixels))
        MetaRow("位深", meta.bitsLabel)
        MetaRow("通道", meta.channels)
        MetaRow("CFA", meta.cfa)
        MetaRow("压缩", meta.compression)
        MetaRow("数据块", meta.dataBlocks)
        MetaRow("内嵌缩略图", if (meta.hasThumbnail) "有" else "无")

        Section("拍摄")
        MetaRow("相机", meta.cameraLabel)
        MetaRow("镜头", meta.lens.ifBlank { "—" })
        MetaRow("软件", meta.software.ifBlank { "—" })
        MetaRow("时间", formatDateTime(meta.dateTime))
        MetaRow("ISO", if (meta.iso > 0) meta.iso.toString() else "—")
        MetaRow("快门", formatExposure(meta.exposureSeconds))
        MetaRow("光圈", if (meta.fNumber > 0) "f/${trimNumber(meta.fNumber)}" else "—")
        MetaRow("焦距", if (meta.focalLengthMm > 0) "${trimNumber(meta.focalLengthMm)} mm" else "—")
        MetaRow("白平衡", meta.whiteBalance)
        MetaRow("黑电平", meta.blackLevel)
        MetaRow("白电平", meta.whiteLevel)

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
                val barWidth = size.width / layer.bins.size
                for (index in layer.bins.indices) {
                    val value = layer.bins[index]
                    if (value <= 0) continue
                    val h = size.height * (value.toFloat() / maxValue).coerceIn(0f, 1f)
                    drawRect(
                        color = layer.color.copy(alpha = if (bars.size > 1) 0.55f else 0.9f),
                        topLeft = Offset(index * barWidth, size.height - h),
                        size = Size(barWidth.coerceAtLeast(1f), h)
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
            val barWidth = size.width / bins.size
            for (index in bins.indices) {
                val h = size.height * (bins[index].toFloat() / maxValue).coerceIn(0f, 1f)
                drawRect(
                    color = Color.hsv(index * 10f, 0.75f, 0.95f),
                    topLeft = Offset(index * barWidth, size.height - h),
                    size = Size(barWidth.coerceAtLeast(1f), h)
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
private fun PillAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (enabled) ImColors.text else ImColors.textMuted,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ImColors.surface)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

// ── 色彩调整 ──────────────────────────────────────────────

/**
 * 曝光 → 线性增益，色温 → R/B 反向缩放，对比度 → 绕中灰旋转，饱和度 → 标准饱和度矩阵。
 * 顺序和相机里的直觉一致：先改光，再改色，最后压反差。
 */
private fun buildColorMatrix(
    exposureEv: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
): ColorMatrix {
    val gain = 2.0.pow(exposureEv.toDouble()).toFloat()

    val matrix = ColorMatrix(
        floatArrayOf(
            gain, 0f, 0f, 0f, 0f,
            0f, gain, 0f, 0f, 0f,
            0f, 0f, gain, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )

    if (temperature != 0f) {
        val warm = 1f + temperature * 0.22f
        val cool = 1f - temperature * 0.22f
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    warm, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, cool, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    if (contrast != 0f) {
        val scale = 1f + contrast
        val offset = (1f - scale) * 127.5f
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, offset,
                    0f, scale, 0f, 0f, offset,
                    0f, 0f, scale, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    if (saturation != 1f) {
        val sat = ColorMatrix()
        sat.setSaturation(saturation.coerceIn(0f, 2f))
        matrix.postConcat(sat)
    }

    return matrix
}

/** 导出用：把同一张矩阵真正画进像素。硬件加速的 Canvas 在这里也能用，几百万像素几十毫秒。 */
private fun renderWithMatrix(src: Bitmap, matrix: ColorMatrix): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(matrix)
    }
    canvas.drawBitmap(src, 0f, 0f, paint)
    return out
}

private fun queryFileName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else ""
        } ?: uri.lastPathSegment.orEmpty()
    }.getOrDefault(uri.lastPathSegment.orEmpty())
}