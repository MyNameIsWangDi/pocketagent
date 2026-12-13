package com.pocketagent.app.ui.screens.photo

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.imaging.ai.PhotoAiAdvisor
import com.pocketagent.app.imaging.core.ExportResult
import com.pocketagent.app.imaging.core.ImageSource
import com.pocketagent.app.imaging.core.PhotoExporter
import com.pocketagent.app.imaging.editor.EditParams
import com.pocketagent.app.imaging.editor.PhotoEditorEngine
import com.pocketagent.app.imaging.raw.RawLoader
import com.pocketagent.app.media.ImageFormat
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import com.pocketagent.app.ui.screens.media.MediaPickerPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 模块标签：固定在页面最底部。 */
private enum class EditorTab(val label: String, val icon: String) {
    LIGHT("光效", "✦"),
    COLOR("颜色", "◐"),
    CURVE("曲线", "∿"),
    DETAIL("细节", "◈"),
    CROP("裁剪", "⌗"),
    AI("AI", "✧");

    companion object {
        val all = entries.toList()
    }
}

/**
 * Lightroom 风格修图编辑器。
 *
 * 布局（自上而下）：顶部操作栏 → 大图预览（长按对比原图）→ 参数面板 → 底部模块标签栏。
 * 引擎走 [PhotoEditorEngine]，页面与 AI 工具共用同一套无 UI 依赖接口。
 */
@Composable
internal fun PhotoEditorPage(
    onBack: () -> Unit,
    initialUri: Uri? = null,
    /** 从 RAW 页转过来时直接按原包路径解码，省一次格式判断。 */
    initialRaw: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf(initialUri) }
    var isRaw by remember { mutableStateOf(initialRaw) }
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var params by remember { mutableStateOf(EditParams.DEFAULT) }
    var tab by remember { mutableIntStateOf(EditorTab.LIGHT.ordinal) }
    var showPicker by remember { mutableStateOf(initialUri == null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var comparing by remember { mutableStateOf(false) }

    // AI 参谋状态：建议、套用快照、追问内容。
    var aiResult by remember { mutableStateOf<PhotoAiAdvisor.AiResult?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiApplied by remember { mutableStateOf(false) }
    var aiSnapshot by remember { mutableStateOf<EditParams?>(null) }
    var followUp by remember { mutableStateOf("") }

    // 撤销 / 重做历史栈：保存参数快照。
    val undoStack = remember { mutableListOf<EditParams>() }
    val redoStack = remember { mutableListOf<EditParams>() }

    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        loading = true
        preview = null
        val name = queryDisplayName(context, uri)
        val raw = initialRaw || ImageFormat.of(name).isRaw
        isRaw = raw
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                if (raw) {
                    RawLoader.load(context, uri, name, maxEdge = 1600).decode.bitmap
                } else {
                    ImageSource.decodePreview(context, uri)
                }
            }.getOrNull()
        }
        srcBitmap = bmp
        loading = false
        if (bmp == null) {
            Toast.makeText(context, "这张图读不出来，换一张试试", Toast.LENGTH_SHORT).show()
        }
    }

    // 参数变化后短暂防抖再合成，拖动滑块时不会每一帧都重算。
    LaunchedEffect(params, srcBitmap) {
        val src = srcBitmap ?: return@LaunchedEffect
        delay(70)
        val rendered = withContext(Dispatchers.Default) {
            runCatching { PhotoEditorEngine.render(src, params) }.getOrNull()
        }
        if (rendered != null) preview = rendered.asImageBitmap()
    }

    fun pushHistory(next: EditParams) {
        undoStack.add(params)
        if (undoStack.size > 50) undoStack.removeAt(0)
        redoStack.clear()
        params = next
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(params)
        params = undoStack.removeAt(undoStack.lastIndex)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(params)
        params = redoStack.removeAt(redoStack.lastIndex)
    }

    fun save() {
        val uri = sourceUri ?: return
        if (saving) return
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryDisplayName(context, uri)
                    val full = if (isRaw) {
                        RawLoader.decodeFull(context, uri, name, maxEdge = 4096)
                    } else {
                        ImageSource.decodeFull(context, uri)
                    } ?: throw IllegalStateException("原图读取失败")
                    val out = PhotoEditorEngine.render(full, params)
                    val exported: ExportResult = PhotoExporter.export(context, out, png = false)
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

    fun runAi() {
        val src = srcBitmap ?: return
        aiLoading = true
        aiError = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    PhotoAiAdvisor.analyze(
                        context = context,
                        preview = src,
                        params = params,
                        metaLines = if (isRaw) listOf("来源：相机 RAW 原包（$sourceUri）") else emptyList(),
                    )
                }
            }
            aiLoading = false
            outcome.onSuccess {
                aiResult = it
                aiApplied = false
                aiSnapshot = params
            }.onFailure { aiError = it.message ?: "分析失败" }
        }
    }

    fun sendFollowUp() {
        val src = srcBitmap ?: return
        val prev = (aiResult as? PhotoAiAdvisor.AiResult.Suggested)?.suggestion ?: return
        val text = followUp.trim()
        if (text.isEmpty()) return
        aiLoading = true
        aiError = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    PhotoAiAdvisor.followUp(
                        context = context,
                        preview = src,
                        params = params,
                        previous = prev,
                        followUp = text,
                    )
                }
            }
            aiLoading = false
            outcome.onSuccess {
                aiResult = it
                aiApplied = false
                followUp = ""
            }.onFailure { aiError = it.message ?: "修改失败" }
        }
    }

    ImPageScaffold(
        title = "修图",
        onBack = onBack,
        trailing = {
            if (sourceUri != null) {
                ActionButton(
                    text = if (saving) "保存中" else "完成",
                    primary = true,
                    loading = saving,
                    onClick = { save() }
                )
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val panelMaxHeight = (maxHeight * 0.42f).coerceIn(150.dp, 280.dp)
            Column(modifier = Modifier.fillMaxSize()) {
                // ── 预览区 ──────────────────────────────────────────
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(EditorTokens.previewBg),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loading -> CircularProgressIndicator(color = EditorTokens.accent)
                        preview != null -> Image(
                            bitmap = if (comparing) srcBitmap!!.asImageBitmap() else preview!!,
                            contentDescription = "修图预览",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            comparing = true
                                            tryAwaitRelease()
                                            comparing = false
                                        }
                                    )
                                }
                        )
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyArtwork()
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "选一张图开始修图",
                                color = EditorTokens.textSub,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            ActionButton("选择图片", primary = true) { showPicker = true }
                        }
                    }

                    if (preview != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionButton("撤销", enabled = undoStack.isNotEmpty()) { undo() }
                            ActionButton("重做", enabled = redoStack.isNotEmpty()) { redo() }
                            ActionButton("重置") { pushHistory(EditParams.DEFAULT) }
                        }
                    }
                }

                // ── 参数面板（夹在预览与底部标签之间，带淡入上滑） ─────
                AnimatedVisibility(
                    visible = preview != null,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 },
                    exit = fadeOut(tween(140))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = panelMaxHeight)
                            .background(EditorTokens.panelBg)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (tab) {
                            EditorTab.LIGHT.ordinal -> LightPanel(params) { pushHistory(it) }
                            EditorTab.COLOR.ordinal -> ColorPanel(params) { pushHistory(it) }
                            EditorTab.CURVE.ordinal -> CurvePanel(params) { pushHistory(it) }
                            EditorTab.DETAIL.ordinal -> DetailPanel(params) { pushHistory(it) }
                            EditorTab.CROP.ordinal -> CropPanel(params) { pushHistory(it) }
                            else -> EditorAiPanel(
                                result = aiResult,
                                loading = aiLoading,
                                error = aiError,
                                applied = aiApplied,
                                followUp = followUp,
                                onFollowUpChange = { followUp = it },
                                onAnalyze = { runAi() },
                                onFollowUpSend = { sendFollowUp() },
                                onApply = { suggestion ->
                                    aiSnapshot = params
                                    pushHistory(suggestion.mergeInto(params))
                                    aiApplied = true
                                },
                                onCancel = {
                                    aiSnapshot?.let { pushHistory(it) }
                                    aiApplied = false
                                },
                                onDismiss = {
                                    aiResult = null
                                    aiApplied = false
                                    aiSnapshot = null
                                    followUp = ""
                                }
                            )
                        }
                    }
                }

                // ── 底部模块标签栏（固定在最底部） ───────────────────
                EditorTabBar(
                    selected = tab,
                    onSelect = { tab = it }
                )
            }
        }
    }

    if (showPicker) {
        MediaPickerPage(
            onBack = { if (sourceUri != null) showPicker = false else onBack() },
            title = "选择图片",
            onPicked = { item ->
                showPicker = false
                isRaw = item.format.isRaw
                sourceUri = item.uri
            }
        )
    }
}

// ── 底部标签栏 ──────────────────────────────────────────────

@Composable
private fun EditorTabBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EditorTokens.barBg)
            .border(width = 0.5.dp, color = EditorTokens.hairline)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorTab.all.forEachIndexed { index, tab ->
            val active = index == selected
            val scale by animateFloatAsState(
                targetValue = if (active) 1f else 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "tabScale"
            )
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tab.icon,
                    color = if (active) EditorTokens.accent else EditorTokens.textSub,
                    fontSize = 15.sp * scale
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tab.label,
                    color = if (active) EditorTokens.text else EditorTokens.textSub,
                    fontSize = 12.sp * scale,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(if (active) 20.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(EditorTokens.accent, EditorTokens.accentSoft)
                            )
                        )
                )
            }
        }
    }
}

// ── 各参数面板 ──────────────────────────────────────────────

@Composable
private fun LightPanel(params: EditParams, onChange: (EditParams) -> Unit) {
    PanelHeader("光效", "影调 · 明暗分布")
    EditorSlider("曝光", params.exposure, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(exposure = it)) }
    EditorSlider("对比度", params.contrast, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(contrast = it)) }
    EditorSlider("高光", params.highlights, -100f, 100f, accent = EditorTokens.amber) { onChange(params.copy(highlights = it)) }
    EditorSlider("阴影", params.shadows, -100f, 100f, accent = EditorTokens.cyan) { onChange(params.copy(shadows = it)) }
    EditorSlider("白场", params.whites, -100f, 100f, accent = EditorTokens.amber) { onChange(params.copy(whites = it)) }
    EditorSlider("黑场", params.blacks, -100f, 100f, accent = EditorTokens.cyan) { onChange(params.copy(blacks = it)) }
    EditorSlider("清晰度", params.clarity, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(clarity = it)) }
    EditorSlider("去朦胧", params.dehaze, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(dehaze = it)) }
}

@Composable
private fun ColorPanel(params: EditParams, onChange: (EditParams) -> Unit) {
    PanelHeader("颜色", "色温 · 饱和度")
    EditorSlider("色温", params.temperature, -100f, 100f, accent = EditorTokens.amber) { onChange(params.copy(temperature = it)) }
    EditorSlider("色调", params.tint, -100f, 100f, accent = EditorTokens.cyan) { onChange(params.copy(tint = it)) }
    EditorSlider("自然饱和度", params.vibrance, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(vibrance = it)) }
    EditorSlider("饱和度", params.saturation, -100f, 100f, accent = EditorTokens.accent) { onChange(params.copy(saturation = it)) }
    PanelNote("HSL 分通道调色与蒙版为二期能力，当前先提供整组颜色调整。")
}

@Composable
private fun CurvePanel(params: EditParams, onChange: (EditParams) -> Unit) {
    PanelHeader("曲线", "RGB 复合 · 拖动锚点")
    CurveEditor(
        shadows = params.curveShadows,
        mids = params.curveMids,
        highlights = params.curveHighlights,
        onShadows = { onChange(params.copy(curveShadows = it)) },
        onMids = { onChange(params.copy(curveMids = it)) },
        onHighlights = { onChange(params.copy(curveHighlights = it)) }
    )
    PanelNote("R/G/B 单通道曲线为二期，当前调整整幅画面的影调曲线。")
}

@Composable
private fun DetailPanel(params: EditParams, onChange: (EditParams) -> Unit) {
    PanelHeader("细节", "锐化 · 暗角")
    EditorSlider("锐化", params.sharpen, 0f, 100f, accent = EditorTokens.cyan) { onChange(params.copy(sharpen = it)) }
    EditorSlider("暗角", params.vignette, 0f, 100f, accent = EditorTokens.amber) { onChange(params.copy(vignette = it)) }
}

@Composable
private fun CropPanel(params: EditParams, onChange: (EditParams) -> Unit) {
    PanelHeader("裁剪与变换", "比例 · 旋转 · 翻转")
    AspectRow(
        selected = params.aspectIndex,
        onSelect = { onChange(params.copy(aspectIndex = it)) }
    )
    EditorSlider(
        "旋转",
        params.rotateDeg / 90f,
        -1f, 1f,
        unit = "°",
        formatValue = { "${params.rotateDeg.roundToInt()}°" },
        accent = EditorTokens.accent
    ) { onChange(params.copy(rotateDeg = it * 90f)) }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TogglePill(
            label = if (params.flipH) "水平翻转 · 开" else "水平翻转",
            active = params.flipH
        ) { onChange(params.copy(flipH = !params.flipH)) }
        TogglePill(
            label = if (params.flipV) "垂直翻转 · 开" else "垂直翻转",
            active = params.flipV
        ) { onChange(params.copy(flipV = !params.flipV)) }
    }
}

// ── 通用控件 ───────────────────────────────────────────────

@Composable
private fun PanelHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(title, color = EditorTokens.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = EditorTokens.textMuted, fontSize = 11.sp)
    }
}

@Composable
private fun PanelNote(text: String) {
    Text(text, color = EditorTokens.textMuted, fontSize = 11.sp, lineHeight = 15.sp)
}

/**
 * 自研双色轨滑块：中线为零点，左侧冷色、右侧强调色；
 * 拇指带光晕，按压放大；标签右侧浮层数值胶囊。
 */
@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    unit: String = "",
    formatValue: ((Float) -> String)? = null,
    accent: Color = EditorTokens.accent,
    onChange: (Float) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val thumbSize by animateDpAsState(
        targetValue = if (pressed) 20.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbSize"
    )

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = EditorTokens.textSub, fontSize = 13.sp)
            ValueChip(
                text = formatValue?.invoke(value) ?: when (unit) {
                    "°" -> "${value.roundToInt()}°"
                    else -> "${value.roundToInt()}"
                }
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(min, max) {
                    detectTapGestures { offset ->
                        onChange(((offset.x / size.width) * (max - min) + min).coerceIn(min, max))
                    }
                }
                .pointerInput(min, max) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            onChange(((offset.x / size.width) * (max - min) + min).coerceIn(min, max))
                        },
                        onDrag = { change, _ ->
                            onChange(((change.position.x / size.width) * (max - min) + min).coerceIn(min, max))
                        }
                    )
                }
        ) {
            val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = 6.dp.toPx()
                val cy = size.height / 2f
                // 轨道底
                drawRoundRect(
                    color = EditorTokens.track,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = androidx.compose.ui.geometry.Size(size.width, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
                )
                // 已填充段（中线到拇指）
                val center = size.width * 0.5f
                val thumbX = fraction * size.width
                val fillStart = minOf(center, thumbX)
                val fillEnd = maxOf(center, thumbX)
                if (fillEnd - fillStart > 0.5f) {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(fillStart, cy - trackH / 2f),
                        size = androidx.compose.ui.geometry.Size(fillEnd - fillStart, trackH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
                    )
                }
                // 拇指光晕
                drawCircle(
                    color = accent.copy(alpha = if (pressed) 0.28f else 0.14f),
                    radius = thumbSize.toPx() * 1.35f,
                    center = Offset(thumbX, cy)
                )
                // 拇指本体
                drawCircle(Color.White, radius = thumbSize.toPx() / 2f, center = Offset(thumbX, cy))
                drawCircle(
                    accent,
                    radius = thumbSize.toPx() / 2f * 0.62f,
                    center = Offset(thumbX, cy)
                )
            }
        }
    }
}

/** 数值胶囊：深底 + 强调色描边，按压时轻微上浮。 */
@Composable
private fun ValueChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EditorTokens.chipBg)
            .border(0.5.dp, EditorTokens.hairline, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(text, color = EditorTokens.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AspectRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EditParams.ASPECT_LABELS.forEachIndexed { index, label ->
            TogglePill(label, active = index == selected) { onSelect(index) }
        }
    }
}

@Composable
private fun TogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) EditorTokens.accentSoft else EditorTokens.chipBg
    val textColor = if (active) EditorTokens.accent else EditorTokens.textSub
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                0.5.dp,
                if (active) EditorTokens.accent.copy(alpha = 0.5f) else EditorTokens.hairline,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = textColor, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** 玻璃质感操作钮：半透明深底 + 细描边 + 按压回弹；主按钮用强调色渐变。 */
@Composable
private fun ActionButton(
    text: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "actionScale"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (primary) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            listOf(EditorTokens.accent, EditorTokens.accentSoft)
                        )
                    )
                } else {
                    Modifier.background(EditorTokens.glassBg)
                        .border(0.5.dp, EditorTokens.hairline, RoundedCornerShape(14.dp))
                }
            )
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text,
                color = if (primary) Color.White else if (enabled) EditorTokens.text else EditorTokens.textMuted,
                fontSize = 13.sp,
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/** 空态装饰：渐变描边相机轮廓。 */
@Composable
private fun EmptyArtwork() {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(EditorTokens.chipBg)
            .border(
                1.dp,
                Brush.linearGradient(listOf(EditorTokens.accentSoft, EditorTokens.hairline)),
                RoundedCornerShape(24.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text("◱", color = EditorTokens.textSub, fontSize = 34.sp)
    }
}

/** 曲线面板：可拖动锚点 + 发光曲线 + 描边网格。 */
@Composable
private fun CurveEditor(
    shadows: Float,
    mids: Float,
    highlights: Float,
    onShadows: (Float) -> Unit,
    onMids: (Float) -> Unit,
    onHighlights: (Float) -> Unit
) {
    val anchors = remember { floatArrayOf(0.25f, 0.5f, 0.75f) }
    val values = remember(shadows, mids, highlights) { floatArrayOf(shadows, mids, highlights) }
    val callbacks = remember { listOf(onShadows, onMids, onHighlights) }
    val accent = EditorTokens.accent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(EditorTokens.curveBg)
            .border(0.5.dp, EditorTokens.hairline, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        var nearest = 0
                        var best = Float.MAX_VALUE
                        anchors.forEachIndexed { i, ax ->
                            val dx = kotlin.math.abs(offset.x - ax * w)
                            if (dx < best) { best = dx; nearest = i }
                        }
                        val y = 1f - (offset.y / h).coerceIn(0f, 1f)
                        callbacks[nearest](y)
                        tryAwaitRelease()
                    }
                )
            }
            .pointerInput(anchors) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        var nearest = 0
                        var best = Float.MAX_VALUE
                        anchors.forEachIndexed { i, ax ->
                            val dx = kotlin.math.abs(change.position.x - ax * w)
                            if (dx < best) { best = dx; nearest = i }
                        }
                        val y = 1f - (change.position.y / h).coerceIn(0f, 1f)
                        callbacks[nearest](y)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 网格
            val grid = EditorTokens.hairline
            for (i in 1..3) {
                val gx = w * i / 4f
                drawLine(grid, start = Offset(gx, 0f), end = Offset(gx, h), strokeWidth = 1f)
                val gy = h * i / 4f
                drawLine(grid, start = Offset(0f, gy), end = Offset(w, gy), strokeWidth = 1f)
            }
            // 对角参考线
            drawLine(
                EditorTokens.track,
                start = Offset(0f, h),
                end = Offset(w, 0f),
                strokeWidth = 1f
            )
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(anchors[0] * w, h * (1 - values[0]))
                lineTo(anchors[1] * w, h * (1 - values[1]))
                lineTo(anchors[2] * w, h * (1 - values[2]))
                lineTo(w, 0f)
            }
            // 发光底层
            drawPath(
                path,
                accent.copy(alpha = 0.18f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8f)
            )
            drawPath(
                path,
                accent,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
            // 锚点
            anchors.forEachIndexed { i, ax ->
                val center = Offset(ax * w, h * (1 - values[i]))
                drawCircle(accent.copy(alpha = 0.25f), radius = 11f, center = center)
                drawCircle(Color.White, radius = 7f, center = center)
                drawCircle(accent, radius = 4.5f, center = center)
            }
        }
    }
}

// ── AI 面板 ────────────────────────────────────────────────

/**
 * AI 参谋面板：位图与 RAW 共用。
 *
 * 建议里的数值直接对应 [EditParams] 字段，点「应用」即写入滑块；
 * 「取消」还原到套用前的参数快照；下方输入框可继续给意见让 AI 改建议。
 */
@Composable
private fun EditorAiPanel(
    result: PhotoAiAdvisor.AiResult?,
    loading: Boolean,
    error: String?,
    applied: Boolean,
    followUp: String,
    onFollowUpChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onFollowUpSend: () -> Unit,
    onApply: (PhotoAiAdvisor.Suggestion) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            PanelHeader("AI 参谋", "直方图 + 画面 · 可应用可撤销")
        }
        Text(
            text = if (result == null) "开始" else "重新分析",
            color = if (loading) EditorTokens.textMuted else EditorTokens.accent,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(enabled = !loading, onClick = onAnalyze)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }

    if (loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.width(14.dp).height(14.dp),
                strokeWidth = 2.dp,
                color = EditorTokens.accent
            )
            Spacer(Modifier.width(8.dp))
            Text("模型正在看这张图…", color = EditorTokens.textMuted, fontSize = 11.sp)
        }
    }

    error?.let {
        Text(it, color = Color(0xFFE5534B), fontSize = 11.sp, lineHeight = 15.sp)
    }

    when (result) {
        null -> PanelNote(
            "把当前画面、直方图统计和你的参数一起发给当前模型，它会给出一组可直接套用的数值。"
        )
        is PhotoAiAdvisor.AiResult.TextOnly -> {
            Text(result.notes, color = EditorTokens.text, fontSize = 12.sp, lineHeight = 17.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AiChip("关闭", EditorTokens.textSub, onDismiss)
            }
        }
        is PhotoAiAdvisor.AiResult.Suggested -> {
            val s = result.suggestion
            Text(s.notes, color = EditorTokens.text, fontSize = 12.sp, lineHeight = 17.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiParamChip("曝光", s.exposure)
                AiParamChip("对比", s.contrast)
                AiParamChip("高光", s.highlights)
                AiParamChip("阴影", s.shadows)
                AiParamChip("色温", s.temperature)
                AiParamChip("色调", s.tint)
                AiParamChip("饱和", s.saturation)
                AiParamChip("自然饱和", s.vibrance)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!applied) {
                    AiChip("应用建议", EditorTokens.accent) { onApply(s) }
                    AiChip("忽略", EditorTokens.textSub, onDismiss)
                } else {
                    AiChip("已应用 · 取消", EditorTokens.amber, onCancel)
                    AiChip("关闭", EditorTokens.textSub, onDismiss)
                }
            }
        }
    }

    if (result != null && !loading) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EditorTokens.chipBg)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                if (followUp.isEmpty()) {
                    Text("补充意见，比如「再暖一点，保留云层细节」", color = EditorTokens.textMuted, fontSize = 11.sp)
                }
                BasicTextField(
                    value = followUp,
                    onValueChange = onFollowUpChange,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        color = EditorTokens.text,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AiChip("发送", EditorTokens.accent, onFollowUpSend)
        }
    }
}

@Composable
private fun AiParamChip(label: String, value: Float) {
    val text = if (value == 0f) "0" else "%+d".format(value.roundToInt())
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EditorTokens.chipBg)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = EditorTokens.textMuted, fontSize = 10.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            color = if (value == 0f) EditorTokens.textSub else EditorTokens.accent,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AiChip(label: String, color: Color, onClick: () -> Unit) {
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

private fun queryDisplayName(context: android.content.Context, uri: Uri): String = runCatching {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}.getOrNull() ?: uri.lastPathSegment.orEmpty()

/** 调色板：自研深色修图台令牌。 */
private object EditorTokens {
    val previewBg = Color(0xFF14161B)
    val panelBg = Color(0xFF101217)
    val barBg = Color(0xFF16181F)
    val hairline = Color(0xFF2C2F38)
    val track = Color(0xFF343844)
    val chipBg = Color(0xFF1E2129)
    val glassBg = Color(0xFF20232B)
    val curveBg = Color(0xFF1B1E25)

    val text = Color(0xFFF3F5F8)
    val textSub = Color(0xFFA6ADBB)
    val textMuted = Color(0xFF6E7584)

    // 主强调色（紫蓝），与论坛品牌色接近
    val accent = Color(0xFF8B7CFF)
    val accentSoft = Color(0xFF6E5BE0)
    // 辅助语义色
    val amber = Color(0xFFF2A65A)
    val cyan = Color(0xFF4FC3D9)
}
