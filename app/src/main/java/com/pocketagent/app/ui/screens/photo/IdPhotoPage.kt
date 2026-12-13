package com.pocketagent.app.ui.screens.photo

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.imaging.core.ExportResult
import com.pocketagent.app.imaging.core.ImageSource
import com.pocketagent.app.imaging.core.PhotoExporter
import com.pocketagent.app.imaging.idphoto.CropRect
import com.pocketagent.app.imaging.idphoto.FaceAligner
import com.pocketagent.app.imaging.idphoto.ID_PHOTO_DPI
import com.pocketagent.app.imaging.idphoto.IdPhotoBackgrounds
import com.pocketagent.app.imaging.idphoto.IdPhotoComposer
import com.pocketagent.app.imaging.idphoto.IdPhotoPaper
import com.pocketagent.app.imaging.idphoto.IdPhotoPapers
import com.pocketagent.app.imaging.idphoto.IdPhotoPreset
import com.pocketagent.app.imaging.idphoto.IdPhotoPresets
import com.pocketagent.app.imaging.idphoto.IdPhotoSheet
import com.pocketagent.app.imaging.idphoto.MatteEngine
import com.pocketagent.app.imaging.idphoto.MatteModelStore
import com.pocketagent.app.imaging.idphoto.ModelStatus
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.screens.im.ImImagePickerDialog
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 证件照：选图/拍照 → 自动对人脸取景 → 按需下载模型换底色 → 出单张或整版。
 *
 * 模型是可选的：没下载时只做裁切和四周补底色（不抠图），下载后才有真正的换背景。
 */
@Composable
internal fun IdPhotoPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStore = remember { MatteModelStore.get(context) }
    val status by modelStore.status.collectAsStateWithLifecycle()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var crop by remember { mutableStateOf<CropRect?>(null) }
    var preset by remember { mutableStateOf(IdPhotoPresets.all.first()) }
    var backgroundId by remember { mutableStateOf(IdPhotoBackgrounds.all.first().id) }
    var headroom by remember { mutableStateOf(0.10f) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var sheetPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var sheetMode by remember { mutableStateOf(false) }
    var paper by remember { mutableStateOf(IdPhotoPapers.all.first()) }
    var showPicker by remember { mutableStateOf(sourceUri == null) }
    var showCustomSize by remember { mutableStateOf(false) }
    var showAlign by remember { mutableStateOf(false) }
    var loadingSource by remember { mutableStateOf(false) }
    var rendering by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var boxWidth by remember { mutableIntStateOf(1) }
    var boxHeight by remember { mutableIntStateOf(1) }

    val engine = remember { mutableStateOf<MatteEngine?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            engine.value?.close()
            engine.value = null
        }
    }

    val readyModel = status as? ModelStatus.Ready
    LaunchedEffect(readyModel) {
        val ready = readyModel ?: return@LaunchedEffect
        if (engine.value != null) return@LaunchedEffect
        val opened = withContext(Dispatchers.IO) {
            runCatching { MatteEngine.open(ready.file, ready.model.inputSize) }.getOrNull()
        }
        if (opened != null) {
            engine.value = opened
        } else {
            Toast.makeText(context, "模型打不开，先按不抠图处理", Toast.LENGTH_SHORT).show()
        }
    }

    val background = IdPhotoBackgrounds.byId(backgroundId).color
    val backgroundName = IdPhotoBackgrounds.byId(backgroundId).name

    // 选图后读一张预览图，并按当前规格算初始取景框。
    fun loadSource(uri: Uri) {
        sourceUri = uri
        loadingSource = true
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { ImageSource.decodePreview(context, uri, maxDim = 2048) }.getOrNull()
            }
            loadingSource = false
            if (bmp == null) {
                Toast.makeText(context, "这张图读不出来，换一张试试", Toast.LENGTH_SHORT).show()
                return@launch
            }
            srcBitmap = bmp
            crop = withContext(Dispatchers.Default) {
                FaceAligner.autoCrop(bmp, preset.aspect, headroom)
            }
        }
    }

    // 预览：分辨率固定 720 宽，参数变了防抖后重算；拖动取景时只做快速重排。
    LaunchedEffect(srcBitmap, crop, preset, backgroundId, readyModel) {
        val src = srcBitmap ?: return@LaunchedEffect
        val rect = crop ?: return@LaunchedEffect
        delay(140)
        rendering = true
        val targetWidth = 720
        val targetHeight = (targetWidth / preset.aspect).roundToInt().coerceAtLeast(1)
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                val mask = engine.value?.let { eng ->
                    runCatching {
                        val region = cropRegion(src, rect, 1024)
                        val alpha = eng.alpha(region)
                        region.recycle()
                        alpha
                    }.getOrNull()
                }
                IdPhotoComposer.compose(src, rect, targetWidth, targetHeight, background, mask)
            }.getOrNull()
        }
        preview = rendered?.asImageBitmap()
        rendering = false
    }

    // 排版预览跟着单张预览和纸张走，尺寸减半省内存。
    LaunchedEffect(sheetMode, preview, paper) {
        val single = preview ?: run {
            sheetPreview = null
            return@LaunchedEffect
        }
        if (!sheetMode) {
            sheetPreview = null
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                val smallPaper = paper.copy(
                    widthPx = paper.widthPx / 2,
                    heightPx = paper.heightPx / 2
                )
                val layout = IdPhotoSheet.layout(
                    smallPaper,
                    (preset.widthPx / 2).coerceAtLeast(1),
                    (preset.heightPx / 2).coerceAtLeast(1)
                )
                IdPhotoSheet.compose(single.asAndroidBitmap(), smallPaper, layout)
            }.getOrNull()
        }
        sheetPreview = rendered?.asImageBitmap()
    }

    fun save() {
        val uri = sourceUri ?: return
        if (saving) return
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val full = ImageSource.decodeFull(context, uri)
                        ?: throw IllegalStateException("原图读取失败")
                    val previewSource = srcBitmap
                    val rect = crop ?: throw IllegalStateException("还没有取景")
                    // 取景框是在预览图上算的，按同一比例映射回原图。
                    val scaleX = if (previewSource != null) {
                        full.width.toFloat() / previewSource.width.toFloat()
                    } else 1f
                    val scaleY = if (previewSource != null) {
                        full.height.toFloat() / previewSource.height.toFloat()
                    } else 1f
                    val fullRect = CropRect(
                        rect.left * scaleX,
                        rect.top * scaleY,
                        rect.width * scaleX,
                        rect.height * scaleY
                    )
                    val mask = engine.value?.let { eng ->
                        val region = cropRegion(full, fullRect, 1024)
                        val alpha = runCatching { eng.alpha(region) }.getOrNull()
                        region.recycle()
                        alpha
                    }
                    val single = IdPhotoComposer.compose(
                        full,
                        fullRect,
                        preset.widthPx,
                        preset.heightPx,
                        background,
                        mask
                    )
                    val output = if (sheetMode) {
                        val layout = IdPhotoSheet.layout(paper, preset.widthPx, preset.heightPx)
                        val sheet = IdPhotoSheet.compose(single, paper, layout)
                        single.recycle()
                        sheet
                    } else {
                        single
                    }
                    val exported: ExportResult = PhotoExporter.export(
                        context,
                        output,
                        png = false,
                        namePrefix = "ID_${preset.id}",
                        dpi = ID_PHOTO_DPI
                    )
                    output.recycle()
                    full.recycle()
                    exported
                }
            }
            saving = false
            result.onSuccess {
                Toast.makeText(context, "已保存到 ${it.displayPath}", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_LONG).show()
            }
        }
    }

    ImPageScaffold(
        title = "证件照",
        subtitle = "${preset.name} · ${preset.widthPx}×${preset.heightPx}px · 300DPI",
        onBack = onBack,
        trailing = {
            if (sourceUri != null) {
                TextButton(onClick = { save() }, enabled = !saving) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ImColors.green
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (saving) "保存中" else if (sheetMode) "保存整版" else "保存",
                        color = ImColors.green,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // 预览区
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF15171A))
                    .onSizeChanged {
                        boxWidth = it.width.coerceAtLeast(1)
                        boxHeight = it.height.coerceAtLeast(1)
                    },
                contentAlignment = Alignment.Center
            ) {
                val shown = if (sheetMode) sheetPreview ?: preview else preview
                when {
                    loadingSource -> CircularProgressIndicator(color = ImColors.green)
                    shown != null -> Image(
                        bitmap = shown,
                        contentDescription = "预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .pointerInput(sheetMode, preset) {
                                if (sheetMode) return@pointerInput
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val current = crop ?: return@detectTransformGestures
                                    val bitmap = srcBitmap ?: return@detectTransformGestures
                                    val imageAspect = preset.aspect
                                    val displayWidth = min(
                                        boxWidth.toFloat(),
                                        boxHeight.toFloat() * imageAspect
                                    ).coerceAtLeast(1f)
                                    val pxPerScreen = bitmap.width / displayWidth
                                    val zoomFactor = (1f / zoom).coerceIn(0.7f, 1.4f)
                                    val next = current
                                        .transformed(
                                            dx = -pan.x * pxPerScreen,
                                            dy = -pan.y * pxPerScreen,
                                            zoom = zoomFactor
                                        )
                                        .fitting(bitmap.width, bitmap.height)
                                    crop = next
                                }
                            }
                    )
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("选一张正面照开始", color = ImColors.textSub, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "选择照片",
                            color = ImColors.text,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .clickable { showPicker = true }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                if (rendering && shown != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x99000000))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("合成中…", color = Color.White, fontSize = 11.sp)
                    }
                }

                if (sourceUri != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DarkPill(if (sheetMode) "看单张" else "排版") {
                            sheetMode = !sheetMode
                        }
                        DarkPill("换图") { showPicker = true }
                        if (!sheetMode) DarkPill("对齐") { showAlign = !showAlign }
                    }
                }
            }

            // 模型未就绪时的下载卡片
            val statusValue = status
            if (sourceUri != null && statusValue !is ModelStatus.Ready) {
                ModelCard(
                    status = statusValue,
                    onDownload = { scope.launch { modelStore.download() } },
                    onCancel = { modelStore.cancel() }
                )
            }

            if (showAlign && !sheetMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("头顶留白", color = ImColors.textSub, fontSize = 12.sp)
                        Text(
                            "${(headroom * 100).roundToInt()}%",
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    Slider(
                        value = headroom,
                        onValueChange = { headroom = it },
                        onValueChangeFinished = {
                            val bitmap = srcBitmap
                            if (bitmap != null) {
                                crop = FaceAligner.autoCrop(bitmap, preset.aspect, headroom)
                            }
                        },
                        valueRange = 0.05f..0.15f
                    )
                    Text(
                        "松手后按新留白重新对脸；也可以直接在预览上拖动、双指缩放。",
                        color = ImColors.textMuted,
                        fontSize = 11.sp
                    )
                }
            }

            if (sheetMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IdPhotoPapers.all.forEach { item ->
                        val active = item.id == paper.id
                        Text(
                            text = item.name,
                            color = if (active) ImColors.green else ImColors.textSub,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) ImColors.greenSoft else ImColors.press)
                                .clickable { paper = item }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    val layout = IdPhotoSheet.layout(paper, preset.widthPx, preset.heightPx)
                    Text(
                        text = "可排 ${layout.count} 张",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                    )
                }
            } else {
                // 规格
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IdPhotoPresets.all.forEach { item ->
                        SizeChip(item, selected = item.id == preset.id) {
                            preset = item
                            val bitmap = srcBitmap
                            if (bitmap != null) crop = FaceAligner.autoCrop(bitmap, item.aspect, headroom)
                        }
                    }
                    SizeChip(
                        IdPhotoPresets.custom(25f, 35f),
                        selected = preset.id == "custom",
                        label = "自定义"
                    ) { showCustomSize = true }
                }

                // 底色
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("底色", color = ImColors.textSub, fontSize = 12.sp)
                    IdPhotoBackgrounds.all.forEach { item ->
                        val active = item.id == backgroundId
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(item.color))
                                    .border(
                                        width = if (active) 2.dp else 0.5.dp,
                                        color = if (active) ImColors.green else ImColors.hairline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { backgroundId = item.id }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.name,
                                color = if (active) ImColors.green else ImColors.textMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Text(
                        "当前 $backgroundName",
                        color = ImColors.textMuted,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showPicker) {
        ImImagePickerDialog(
            maxSelection = 1,
            title = "选择照片",
            onDismiss = { showPicker = false },
            onPicked = { uris ->
                showPicker = false
                uris.firstOrNull()?.let { loadSource(it) }
            }
        )
    }

    if (showCustomSize) {
        CustomSizeDialog(
            onDismiss = { showCustomSize = false },
            onConfirm = { w, h ->
                showCustomSize = false
                val item = IdPhotoPresets.custom(w, h)
                preset = item
                val bitmap = srcBitmap
                if (bitmap != null) crop = FaceAligner.autoCrop(bitmap, item.aspect, headroom)
            }
        )
    }
}

// ── 小部件 ────────────────────────────────────────────────

@Composable
private fun DarkPill(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x66000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun SizeChip(
    item: IdPhotoPreset,
    selected: Boolean,
    label: String = item.name,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ImColors.greenSoft else ImColors.press)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (selected) ImColors.green else ImColors.textSub,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = item.detail,
            color = ImColors.textMuted,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun ModelCard(
    status: ModelStatus,
    onDownload: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ImColors.greenSoft)
            .padding(12.dp)
    ) {
        when (status) {
            is ModelStatus.Downloading -> {
                Text("正在下载人像模型", color = ImColors.text, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { status.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${status.received / 1024 / 1024} / ${status.total / 1024 / 1024} MB",
                        color = ImColors.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        "取消",
                        color = ImColors.link,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable(onClick = onCancel)
                    )
                }
            }
            is ModelStatus.Verifying -> Text("校验模型…", color = ImColors.text, fontSize = 12.sp)
            is ModelStatus.Failed -> {
                Text(status.message, color = ImColors.text, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "重试",
                        color = ImColors.green,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onDownload)
                    )
                    Text("先不抠图也能存", color = ImColors.textMuted, fontSize = 11.sp)
                }
            }
            else -> {
                Text(
                    "AI 抠图模型约 25MB，只在本机运行，照片不上传。",
                    color = ImColors.text,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "下载并使用",
                        color = ImColors.green,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onDownload)
                    )
                    Text("不下载也能裁切", color = ImColors.textMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun CustomSizeDialog(onDismiss: () -> Unit, onConfirm: (Float, Float) -> Unit) {
    var widthText by remember { mutableStateOf("25") }
    var heightText by remember { mutableStateOf("35") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义尺寸（毫米）", fontSize = 15.sp) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("宽") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("高") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("范围 10–120mm，按 300DPI 换算像素", color = ImColors.textMuted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val w = widthText.toFloatOrNull() ?: 25f
                val h = heightText.toFloatOrNull() ?: 35f
                onConfirm(w, h)
            }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 从原图里取一块出来并缩到 [maxEdge] 内，给推理用（推理只要 512，别喂整张原图）。 */
private fun cropRegion(source: Bitmap, rect: CropRect, maxEdge: Int): Bitmap {
    val fitted = rect.fitting(source.width, source.height)
    val left = fitted.left.roundToInt().coerceIn(0, max(0, source.width - 1))
    val top = fitted.top.roundToInt().coerceIn(0, max(0, source.height - 1))
    val width = fitted.width.roundToInt().coerceIn(1, source.width - left)
    val height = fitted.height.roundToInt().coerceIn(1, source.height - top)
    val region = Bitmap.createBitmap(source, left, top, width, height)
    val longest = max(width, height)
    if (longest <= maxEdge) return region
    val scale = maxEdge.toFloat() / longest
    val scaled = Bitmap.createScaledBitmap(
        region,
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        true
    )
    if (scaled !== region) region.recycle()
    return scaled
}