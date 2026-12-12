package com.pocketagent.app.ui.screens.photo

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.imaging.core.ExportResult
import com.pocketagent.app.imaging.core.ImageSource
import com.pocketagent.app.imaging.core.PhotoExporter
import com.pocketagent.app.imaging.frame.BackgroundMode
import com.pocketagent.app.imaging.frame.FrameComposer
import com.pocketagent.app.imaging.frame.FramePreset
import com.pocketagent.app.imaging.frame.FramePresets
import com.pocketagent.app.imaging.frame.FrameSpec
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.screens.im.ImImagePickerDialog
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val SWATCHES = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFF5F2EC, 0xFF101114,
    0xFFE9ECF2, 0xFFC9CDD4, 0xFF7B61FF, 0xFFFF7BC5,
    0xFF6C7BFF, 0xFF2E9C7E, 0xFFF6C453, 0xFF1F6FEB
).map { it.toInt() }

private val ASPECT_LABELS = listOf("原图", "1:1", "4:5", "3:4", "16:9", "9:16", "2:3")

/**
 * 加边框水印：选一张图 → 实时预览 → 保存到相册。
 * 参数全部相对画布宽度计算，预览和导出完全同构。
 */
@Composable
internal fun PhotoFramePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var spec by remember { mutableStateOf(FrameSpec.DEFAULT) }
    var tab by remember { mutableIntStateOf(1) }
    var showPicker by remember { mutableStateOf(sourceUri == null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        loading = true
        preview = null
        // 旧位图交给 GC：这里还在被预览持有，直接 recycle 有概率让正在绘制的一帧崩掉。
        val bmp = withContext(Dispatchers.IO) {
            runCatching { ImageSource.decodePreview(context, uri) }.getOrNull()
        }
        srcBitmap = bmp
        loading = false
        if (bmp == null) {
            Toast.makeText(context, "这张图读不出来，换一张试试", Toast.LENGTH_SHORT).show()
        }
    }

    // 参数变化后短暂防抖再合成，拖动滑块时不会每一帧都重算。
    LaunchedEffect(spec, srcBitmap) {
        val src = srcBitmap ?: return@LaunchedEffect
        delay(80)
        val rendered = withContext(Dispatchers.Default) {
            runCatching { FrameComposer.compose(src, spec) }.getOrNull()
        }
        if (rendered != null) {
            preview = rendered.asImageBitmap()
        }
    }

    fun save(png: Boolean) {
        val uri = sourceUri ?: return
        if (saving) return
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val full = ImageSource.decodeFull(context, uri)
                        ?: throw IllegalStateException("原图读取失败")
                    val out = FrameComposer.compose(full, spec)
                    val exported: ExportResult = PhotoExporter.export(context, out, png)
                    out.recycle()
                    full.recycle()
                    exported
                }
            }
            saving = false
            result.onSuccess { Toast.makeText(context, "已保存到 ${it.displayPath}", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_LONG).show() }
        }
    }

    ImPageScaffold(
        title = "加边框水印",
        onBack = onBack,
        trailing = {
            if (sourceUri != null) {
                TextButton(onClick = { save(spec.exportPng) }, enabled = !saving) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ImColors.green
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (saving) "保存中" else "保存",
                        color = ImColors.green,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ImColors.press),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loading -> CircularProgressIndicator(color = ImColors.green)
                    preview != null -> Image(
                        bitmap = preview!!,
                        contentDescription = "预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("选一张图开始", color = ImColors.textSub, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("选择图片") { showPicker = true }
                    }
                }

                if (preview != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillButton("换图") { showPicker = true }
                        PillButton("重置") { spec = FrameSpec.DEFAULT }
                    }
                }
            }

            TabStrip(
                titles = listOf("模板", "边框", "背景", "水印"),
                selected = tab,
                onSelect = { tab = it }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(272.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    0 -> TemplateTab(spec) { spec = it }
                    1 -> BorderTab(spec) { spec = it }
                    2 -> BackgroundTab(spec) { spec = it }
                    else -> WatermarkTab(spec) { spec = it }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showPicker) {
        ImImagePickerDialog(
            maxSelection = 1,
            title = "选择图片",
            onDismiss = { showPicker = false },
            onPicked = { uris ->
                showPicker = false
                uris.firstOrNull()?.let { sourceUri = it }
            }
        )
    }
}

// ── 各个参数页 ────────────────────────────────────────────

@Composable
private fun TemplateTab(spec: FrameSpec, onPick: (FrameSpec) -> Unit) {
    SectionLabel("内置模板 · 套用后还能继续微调")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FramePresets.all.forEach { preset -> PresetCard(preset, spec, onPick) }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "模板只改排版参数，你输入的水印文字会保留。",
        color = ImColors.textMuted,
        fontSize = 11.sp
    )
}

@Composable
private fun PresetCard(preset: FramePreset, current: FrameSpec, onPick: (FrameSpec) -> Unit) {
    val selected = preset.spec.trimmedEquals(current)
    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.surface)
            .border(
                width = if (selected) 1.5.dp else 0.5.dp,
                color = if (selected) ImColors.green else ImColors.hairline,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable {
                onPick(
                    preset.spec.copy(
                        watermarkText = current.watermarkText,
                        showDate = current.showDate,
                        showModel = current.showModel,
                        exportPng = current.exportPng
                    )
                )
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when (preset.spec.bgMode) {
                        BackgroundMode.GRADIENT -> Color(preset.spec.bgColor)
                        BackgroundMode.BLUR -> Color(0xFF9AA3B2)
                        BackgroundMode.SOLID -> Color(preset.spec.bgColor)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape((preset.spec.imageRadius * 220).roundToInt().dp))
                    .background(Color(0xFF6E7B8B))
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(preset.name, color = ImColors.text, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun BorderTab(spec: FrameSpec, onChange: (FrameSpec) -> Unit) {
    SectionLabel("画布比例")
    ChipRow(
        options = ASPECT_LABELS,
        selectedIndex = spec.aspectIndex,
        onSelect = { onChange(spec.copy(aspectIndex = it)) }
    )

    SectionLabel("边距")
    ToggleLine("四边统一", spec.linkMargins) { onChange(spec.copy(linkMargins = it)) }
    if (spec.linkMargins) {
        SpecSlider("边距", spec.marginTop, 0f, 0.28f, "%") { onChange(spec.withUniformMargin(it)) }
    } else {
        SpecSlider("上下边距", spec.marginTop, 0f, 0.28f, "%") {
            onChange(spec.copy(marginTop = it, marginBottom = it))
        }
        SpecSlider("左右边距", spec.marginLeft, 0f, 0.28f, "%") {
            onChange(spec.copy(marginLeft = it, marginRight = it))
        }
    }

    SectionLabel("圆角")
    SpecSlider("图片圆角", spec.imageRadius, 0f, 0.09f, "r") { onChange(spec.copy(imageRadius = it)) }
    SpecSlider("画布圆角", spec.canvasRadius, 0f, 0.09f, "r") { onChange(spec.copy(canvasRadius = it)) }

    SectionLabel("描边")
    SpecSlider("内描边", spec.innerStroke, 0f, 0.012f, "w") { onChange(spec.copy(innerStroke = it)) }
    if (spec.innerStroke > 0f) {
        Swatches(spec.innerStrokeColor) { onChange(spec.copy(innerStrokeColor = it)) }
    }
    SpecSlider("外描边", spec.outerStroke, 0f, 0.012f, "w") { onChange(spec.copy(outerStroke = it)) }
    if (spec.outerStroke > 0f) {
        Swatches(spec.outerStrokeColor) { onChange(spec.copy(outerStrokeColor = it)) }
    }

    SectionLabel("投影")
    ToggleLine("柔和投影", spec.shadow) { onChange(spec.copy(shadow = it)) }
    if (spec.shadow) {
        SpecSlider("投影强度", spec.shadowStrength, 0.08f, 0.75f, "") {
            onChange(spec.copy(shadowStrength = it))
        }
    }
}

@Composable
private fun BackgroundTab(spec: FrameSpec, onChange: (FrameSpec) -> Unit) {
    SectionLabel("背景类型")
    ChipRow(
        options = listOf("纯色", "渐变", "模糊"),
        selectedIndex = when (spec.bgMode) {
            BackgroundMode.SOLID -> 0
            BackgroundMode.GRADIENT -> 1
            BackgroundMode.BLUR -> 2
        },
        onSelect = {
            onChange(
                spec.copy(
                    bgMode = when (it) {
                        0 -> BackgroundMode.SOLID
                        1 -> BackgroundMode.GRADIENT
                        else -> BackgroundMode.BLUR
                    }
                )
            )
        }
    )

    when (spec.bgMode) {
        BackgroundMode.SOLID -> {
            SectionLabel("颜色")
            Swatches(spec.bgColor) { onChange(spec.copy(bgColor = it)) }
        }

        BackgroundMode.GRADIENT -> {
            SectionLabel("起始色")
            Swatches(spec.bgColor) { onChange(spec.copy(bgColor = it)) }
            SectionLabel("结束色")
            Swatches(spec.bgColor2) { onChange(spec.copy(bgColor2 = it)) }
            SpecSlider("角度", spec.gradientAngle / 360f, 0f, 1f, "°") {
                onChange(spec.copy(gradientAngle = it * 360f))
            }
        }

        BackgroundMode.BLUR -> {
            SpecSlider("模糊强度", spec.blurStrength, 0.05f, 1f, "") {
                onChange(spec.copy(blurStrength = it))
            }
            SpecSlider("压暗", spec.blurDim, 0f, 0.55f, "") { onChange(spec.copy(blurDim = it)) }
            Text(
                "背景取画面中心区域做高斯模糊，水印压白字会更清楚。",
                color = ImColors.textMuted,
                fontSize = 11.sp
            )
        }
    }

    SectionLabel("导出")
    ToggleLine("PNG 无损（体积更大）", spec.exportPng) { onChange(spec.copy(exportPng = it)) }
    Text(
        "关闭时导出 JPEG 质量 100，肉眼基本无损；需要绝对无损再开 PNG。",
        color = ImColors.textMuted,
        fontSize = 11.sp
    )
}

@Composable
private fun WatermarkTab(spec: FrameSpec, onChange: (FrameSpec) -> Unit) {
    SectionLabel("文字")
    OutlinedTextField(
        value = spec.watermarkText,
        onValueChange = { if (it.length <= 60) onChange(spec.copy(watermarkText = it)) },
        placeholder = { Text("例如 @昵称 · PocketAgent", fontSize = 13.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    SectionLabel("位置")
    NineGrid(spec.watermarkPosition) { onChange(spec.copy(watermarkPosition = it)) }

    SpecSlider("字号", spec.watermarkSize, 0.012f, 0.08f, "") { onChange(spec.copy(watermarkSize = it)) }
    SpecSlider("透明度", spec.watermarkAlpha, 0.05f, 1f, "") {
        onChange(spec.copy(watermarkAlpha = it))
    }
    SpecSlider("旋转", (spec.watermarkRotation + 90f) / 180f, 0f, 1f, "°") {
        onChange(spec.copy(watermarkRotation = it * 180f - 90f))
    }

    SectionLabel("颜色")
    Swatches(spec.watermarkColor) { onChange(spec.copy(watermarkColor = it)) }

    ToggleLine("加粗", spec.watermarkBold) { onChange(spec.copy(watermarkBold = it)) }
    ToggleLine("显示拍摄日期", spec.showDate) { onChange(spec.copy(showDate = it)) }
    ToggleLine("显示机型", spec.showModel) { onChange(spec.copy(showModel = it)) }

    SectionLabel("平铺水印")
    ToggleLine("铺满整幅画面", spec.watermarkTile) { onChange(spec.copy(watermarkTile = it)) }
    if (spec.watermarkTile) {
        SpecSlider("倾角", (spec.tileAngle + 90f) / 180f, 0f, 1f, "°") {
            onChange(spec.copy(tileAngle = it * 180f - 90f))
        }
        SpecSlider("间距", spec.tileGap, 0.1f, 0.6f, "") { onChange(spec.copy(tileGap = it)) }
    }
}

// ── 通用控件 ──────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = ImColors.textSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = ImColors.text,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ImColors.surface.copy(alpha = 0.92f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun TabStrip(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        titles.forEachIndexed { index, title ->
            val active = index == selected
            Text(
                text = title,
                color = if (active) Color.White else ImColors.textSub,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (active) ImColors.green else ImColors.press)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun ChipRow(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEachIndexed { index, option ->
            val active = index == selectedIndex
            Text(
                text = option,
                color = if (active) ImColors.green else ImColors.textSub,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) ImColors.greenSoft else ImColors.press)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SpecSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    unit: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = ImColors.textSub, fontSize = 12.sp)
            Text(
                text = when (unit) {
                    "%" -> "${(value * 100).roundToInt()}%"
                    "°" -> "${(value * 360f).roundToInt()}°"
                    "r" -> String.format("%.1f", value * 100f)
                    "w" -> String.format("%.2f", value * 100f)
                    else -> String.format("%.2f", value)
                },
                color = ImColors.textMuted,
                fontSize = 12.sp
            )
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            valueRange = min..max
        )
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = ImColors.text, fontSize = 13.sp)
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(50))
                .background(if (checked) ImColors.green else ImColors.press),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun Swatches(selected: Int, onPick: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SWATCHES.forEach { color ->
            val active = color == selected
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(color))
                    .border(
                        width = if (active) 2.dp else 0.5.dp,
                        color = if (active) ImColors.green else ImColors.hairline,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable { onPick(color) }
            )
        }
    }
}

@Composable
private fun NineGrid(position: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 3) {
                    val index = row * 3 + col
                    val active = index == position.coerceIn(0, 8)
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) ImColors.greenSoft else ImColors.press)
                            .border(
                                width = if (active) 1.2.dp else 0.5.dp,
                                color = if (active) ImColors.green else ImColors.hairline,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onPick(index) }
                    )
                }
            }
        }
    }
}

/** 模板选中判断：忽略水印文字这类用户输入的内容。 */
private fun FrameSpec.trimmedEquals(other: FrameSpec): Boolean =
    copy(watermarkText = "", exportPng = false) == other.copy(watermarkText = "", exportPng = false)