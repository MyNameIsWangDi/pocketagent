package com.pocketagent.app.ui.screens.im.file

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketagent.app.ui.components.FileKindIcon
import com.pocketagent.app.ui.components.ImmersiveDialogBars
import com.pocketagent.app.data.file.ChatFileRepository
import com.pocketagent.app.data.file.FileKind
import com.pocketagent.app.data.file.FileKinds
import com.pocketagent.app.data.file.OfficeTextExtractor
import com.pocketagent.app.data.file.ResolvedChatFile
import com.pocketagent.app.data.file.TextEncoding
import com.pocketagent.app.data.file.openWithSystem
import com.pocketagent.app.data.file.shareFile
import com.pocketagent.app.ui.components.ImColors
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ZipRow(val name: String, val size: Long, val directory: Boolean)

/**
 * 聊天文件统一预览：先落地到本地，再按类型分派。
 * 不通用的长尾类型始终保留「用其他应用打开」逃生口。
 */
@Composable
fun FilePreviewDialog(
    fileId: String,
    name: String,
    size: Long = 0L,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var resolved by remember(fileId) { mutableStateOf<ResolvedChatFile?>(null) }
    var loading by remember(fileId) { mutableStateOf(true) }
    var progress by remember(fileId) { mutableFloatStateOf(0f) }
    var error by remember(fileId) { mutableStateOf<String?>(null) }
    var retry by remember(fileId) { mutableStateOf(0) }
    var pendingSave by remember(fileId) { mutableStateOf<File?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = pendingSave
        pendingSave = null
        if (uri != null && source != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                }
            }
        }
    }

    LaunchedEffect(fileId, retry) {
        loading = true
        error = null
        progress = 0f
        ChatFileRepository.resolve(context, fileId, name, size) { value -> progress = value }
            .onSuccess {
                resolved = it
                loading = false
            }
            .onFailure {
                error = it.message ?: "文件加载失败"
                loading = false
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ImmersiveDialogBars(lightIcons = true)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ImColors.bg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = ImColors.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name.ifBlank { "文件预览" },
                        color = ImColors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val info = resolved
                    if (info != null) {
                        Text(
                            text = "${info.kind.label} · ${formatBytes(info.size)}",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(onClick = { menuOpen = !menuOpen }) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = "更多", tint = ImColors.text)
                }
                if (menuOpen) {
                    androidx.compose.material3.DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        val info = resolved
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("用其他应用打开") },
                            enabled = info != null,
                            onClick = {
                                menuOpen = false
                                info?.let { context.openWithSystem(it.file, it.mime) }
                            }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("分享") },
                            enabled = info != null,
                            onClick = {
                                menuOpen = false
                                info?.let { context.shareFile(it.file, it.mime) }
                            }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("保存到本机") },
                            enabled = info != null,
                            onClick = {
                                menuOpen = false
                                info?.let {
                                    pendingSave = it.file
                                    saver.launch(it.file.name)
                                }
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    loading -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = ImColors.green, strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (progress > 0f) "正在获取文件 ${(progress * 100).toInt()}%"
                            else "正在获取文件…",
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                        if (progress > 0f) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .width(180.dp),
                                color = ImColors.green
                            )
                        }
                    }
                    error != null -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(error ?: "加载失败", color = ImColors.textMuted, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "点击重试",
                            color = ImColors.green,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { retry++ }
                                .padding(12.dp)
                        )
                    }
                    resolved != null -> FilePreviewContent(resolved!!)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FileAction(
                    text = "用其他应用打开",
                    icon = Icons.Outlined.OpenInNew,
                    modifier = Modifier.weight(1f)
                ) {
                    resolved?.let { context.openWithSystem(it.file, it.mime) }
                }
                FileAction(
                    text = "保存到本机",
                    icon = Icons.Outlined.Download,
                    modifier = Modifier.weight(1f)
                ) {
                    resolved?.let {
                        pendingSave = it.file
                        saver.launch(it.file.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun FileAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .background(ImColors.surface, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = ImColors.text, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = ImColors.text, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun FilePreviewContent(file: ResolvedChatFile) {
    when (file.kind) {
        FileKind.PDF -> PdfPreviewContent(file.file)
        FileKind.TEXT, FileKind.HTML -> TextPreviewContent(file.file)
        FileKind.WORD, FileKind.EXCEL, FileKind.POWERPOINT -> OfficePreviewContent(file)
        FileKind.ARCHIVE -> ZipPreviewContent(file.file)
        FileKind.APK -> ApkPreviewContent(file.file)
        FileKind.IMAGE -> ImagePreviewContent(file.file)
        FileKind.AUDIO -> AudioPreviewContent(file)
        else -> UnsupportedFileContent(file)
    }
}

/**
 * 音频文件应用内播放：进度、暂停、拖动。
 * 只做本地文件播放，不下载第二份副本。
 */
@Composable
private fun AudioPreviewContent(file: ResolvedChatFile) {
    val context = LocalContext.current
    val player = remember(file.file.absolutePath) { MediaPlayer() }
    var prepared by remember(file.file.absolutePath) { mutableStateOf(false) }
    var playing by remember(file.file.absolutePath) { mutableStateOf(false) }
    var durationMs by remember(file.file.absolutePath) { mutableIntStateOf(0) }
    var positionMs by remember(file.file.absolutePath) { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var error by remember(file.file.absolutePath) { mutableStateOf<String?>(null) }

    DisposableEffect(player) {
        onDispose {
            runCatching {
                if (player.isPlaying) player.pause()
            }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(file.file.absolutePath) {
        runCatching {
            player.setDataSource(file.file.absolutePath)
            player.prepare()
            durationMs = player.duration.coerceAtLeast(0)
            prepared = true
            player.setOnCompletionListener {
                playing = false
                positionMs = durationMs
            }
        }.onFailure {
            error = "无法播放这个音频：${it.message ?: "格式不支持"}"
        }
    }

    LaunchedEffect(playing, prepared) {
        while (playing && prepared) {
            if (!dragging) {
                positionMs = runCatching { player.currentPosition }.getOrDefault(0)
                if (runCatching { !player.isPlaying }.getOrDefault(true)) playing = false
            }
            delay(200)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(ImColors.surface, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = ImColors.textMuted,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = file.file.name,
            color = ImColors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(22.dp))
        if (error != null) {
            CenterNotice(error!!)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "用其他应用打开",
                color = ImColors.green,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { context.openWithSystem(file.file, file.mime) }
                    .padding(12.dp)
            )
            return@Column
        }
        Slider(
            value = if (dragging) dragValue else positionMs.toFloat(),
            onValueChange = {
                dragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                val target = dragValue.toInt()
                runCatching { player.seekTo(target) }
                positionMs = target
                dragging = false
            },
            valueRange = 0f..(durationMs.coerceAtLeast(1)).toFloat(),
            enabled = prepared,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDuration(if (dragging) dragValue.toInt() else positionMs), color = ImColors.textMuted, fontSize = 11.sp)
            Text(formatDuration(durationMs), color = ImColors.textMuted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(58.dp)
                .background(ImColors.green, RoundedCornerShape(29.dp))
                .clickable(enabled = prepared) {
                    runCatching {
                        if (player.isPlaying) {
                            player.pause()
                            playing = false
                        } else {
                            player.start()
                            playing = true
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) {
                    Icons.Outlined.Pause
                } else {
                    Icons.Outlined.PlayArrow
                },
                contentDescription = if (playing) "暂停" else "播放",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (prepared) "${file.kind.label} · ${formatBytes(file.size)}" else "正在准备音频…",
            color = ImColors.textMuted,
            fontSize = 11.sp
        )
    }
}

private fun formatDuration(ms: Int): String {
    val total = (ms.coerceAtLeast(0) + 500) / 1000
    val minutes = total / 60
    val seconds = total % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun ImagePreviewContent(file: File) {
    val bitmap = remember(file.absolutePath) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) > 1600 || bounds.outHeight / (sample * 2) > 1600) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        UnsupportedFileContent(ResolvedChatFile(file, "image/*", file.length(), FileKind.IMAGE))
    }
}

@Composable
private fun PdfPreviewContent(file: File) {
    var pages by remember(file.absolutePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var error by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(file.absolutePath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    val renderer = PdfRenderer(pfd)
                    try {
                        val count = minOf(renderer.pageCount, 20)
                        val out = ArrayList<Bitmap>(count)
                        repeat(count) { index ->
                            renderer.openPage(index).use { page ->
                                val width = 720
                                val height = (width.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt()
                                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                bitmap.eraseColor(AndroidColor.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                out.add(bitmap)
                            }
                        }
                        out
                    } finally {
                        renderer.close()
                    }
                } finally {
                    pfd.close()
                }
            }.onSuccess { pages = it }
                .onFailure { error = it.message ?: "PDF 无法打开" }
        }
    }
    when {
        error != null -> CenterNotice(error!!, "PDF 可能已加密或损坏")
        pages.isEmpty() -> CenterNotice("正在渲染 PDF…")
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(pages) { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((bitmap.height.toFloat() / bitmap.width * 360f).dp)
                        .background(Color.White),
                    contentScale = ContentScale.Fit
                )
            }
            item {
                Text(
                    text = "仅渲染前 20 页；需要完整版请用其他应用打开",
                    color = ImColors.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun TextPreviewContent(file: File) {
    val loaded = remember(file.absolutePath) {
        runCatching { TextEncoding.read(file) }.getOrNull()
    }
    val (text, truncated) = loaded ?: ("" to false)
    if (text.isBlank()) {
        CenterNotice("文本为空或无法解码")
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        if (truncated) {
            Text(
                text = "仅显示前 2MB",
                color = ImColors.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
        SelectionContainer(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                color = ImColors.text,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun OfficePreviewContent(file: ResolvedChatFile) {
    var text by remember(file.file.absolutePath) { mutableStateOf<String?>(null) }
    var error by remember(file.file.absolutePath) { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(file.file.absolutePath) {
        OfficeTextExtractor.extract(file.file, file.kind)
            .onSuccess { text = it.ifBlank { "文档没有可提取的文本" } }
            .onFailure { error = it.message ?: "解析失败" }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "文本预览 · 排版与图片不保留",
            color = Color(0xFF8A6D1D),
            fontSize = 11.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFFF5D6))
                .padding(horizontal = 14.dp, vertical = 7.dp)
        )
        when {
            error != null -> CenterNotice(error!!)
            text == null -> CenterNotice("正在解析 Office 文档…")
            else -> SelectionContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = text.orEmpty(),
                    color = ImColors.text,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun ZipPreviewContent(file: File) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember(file.absolutePath) { mutableStateOf<File?>(null) }
    var selectedName by remember(file.absolutePath) { mutableStateOf("") }
    var notice by remember(file.absolutePath) { mutableStateOf("") }
    var extractedBytes by remember(file.absolutePath) { mutableLongStateOf(0L) }
    val entries = remember(file.absolutePath) {
        runCatching {
            ZipFile(file).use { zip ->
                zip.entries().asSequence()
                    .take(300)
                    .map { ZipRow(it.name, it.size.takeIf { size -> size >= 0 } ?: 0L, it.isDirectory) }
                    .toList()
            }
        }.getOrElse { emptyList() }
    }
    if (entries.isEmpty()) {
        CenterNotice("压缩包为空或无法读取")
        return
    }
    val current = selected
    if (current != null) {
        val kind = remember(current.absolutePath) {
            FileKinds.detect("", current.name, current.name)
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selected = null
                        selectedName = ""
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("‹ 返回压缩包", color = ImColors.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(selectedName, color = ImColors.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.weight(1f)) {
                when (kind) {
                    FileKind.IMAGE -> ImagePreviewContent(current)
                    FileKind.TEXT, FileKind.HTML -> TextPreviewContent(current)
                    FileKind.AUDIO -> AudioPreviewContent(ResolvedChatFile(current, FileKinds.mimeFor(kind, FileKinds.extOf(current.name)), current.length(), kind))
                    else -> CenterNotice("这个条目需要解压后用其他应用打开", "已解压到缓存目录")
                }
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        if (notice.isNotBlank()) {
            item {
                Text(
                    notice,
                    color = Color(0xFFB4553F),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
        items(entries) { entry ->
            val kind = remember(entry.name) { FileKinds.detect("", entry.name, entry.name) }
            val previewable = !entry.directory && kind in setOf(FileKind.IMAGE, FileKind.TEXT, FileKind.HTML, FileKind.AUDIO)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = previewable) {
                        notice = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val target = File(
                                        File(context.cacheDir, "zip_preview").apply { mkdirs() },
                                        File(entry.name).name.ifBlank { "entry" }
                                    )
                                    ZipFile(file).use { zip ->
                                        val zipEntry = zip.getEntry(entry.name)
                                            ?: error("条目已不存在")
                                        val size = zipEntry.size
                                        if (size > 20L * 1024 * 1024) error("单个条目超过 20MB，暂不支持预览")
                                        if (extractedBytes + size > 100L * 1024 * 1024) error("本次已解压超过 100MB，请重新打开压缩包")
                                        zip.getInputStream(zipEntry).use { input ->
                                            target.outputStream().use { output -> input.copyTo(output) }
                                        }
                                        extractedBytes += size.coerceAtLeast(0L)
                                    }
                                    target
                                }
                            }
                            result.onSuccess {
                                selected = it
                                selectedName = entry.name
                            }.onFailure {
                                notice = it.message ?: "解压失败"
                            }
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (entry.directory) "📁" else "📄",
                    fontSize = 14.sp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.name,
                    color = ImColors.text,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!entry.directory) {
                    Text(formatBytes(entry.size), color = ImColors.textMuted, fontSize = 10.sp)
                    if (previewable) {
                        Spacer(Modifier.width(6.dp))
                        Text("›", color = ImColors.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkPreviewContent(file: File) {
    val context = LocalContext.current
    val info = remember(file.absolutePath) {
        runCatching {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                android.content.pm.PackageManager.GET_PERMISSIONS
            )
        }.getOrNull()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(Color(0xFFE8F7EE), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("APK", color = Color(0xFF148A4E), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = info?.applicationInfo?.loadLabel(context.packageManager)?.toString() ?: file.name,
            color = ImColors.text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = info?.packageName ?: "无法读取包名",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = "版本 ${info?.versionName ?: "-"} · ${info?.requestedPermissions?.size ?: 0} 项权限",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "安装",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .background(Color(0xFF148A4E), RoundedCornerShape(14.dp))
                .clickable {
                    context.openWithSystem(file, "application/vnd.android.package-archive")
                }
                .padding(horizontal = 36.dp, vertical = 11.dp)
        )
    }
}

@Composable
private fun UnsupportedFileContent(file: ResolvedChatFile) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        FileKindIcon(
            kind = file.kind,
            size = 64.dp
        )
        Spacer(Modifier.height(14.dp))
        Text("这类文件暂不支持应用内预览", color = ImColors.text, fontSize = 14.sp)
        Text(
            text = "可以交给系统里已安装的应用打开",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "用其他应用打开",
            color = ImColors.green,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clickable { context.openWithSystem(file.file, file.mime) }
                .padding(12.dp)
        )
    }
}

@Composable
private fun CenterNotice(text: String, subtitle: String? = null) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text, color = ImColors.textMuted, fontSize = 13.sp)
        if (subtitle != null) {
            Text(
                subtitle,
                color = ImColors.textMuted.copy(alpha = 0.75f),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return if (index == 0) "${value.toInt()} ${units[index]}"
    else String.format("%.1f %s", value, units[index])
}
