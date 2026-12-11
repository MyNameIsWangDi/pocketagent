package com.pocketagent.app.ui.screens.im

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.LocationManager
import android.media.ExifInterface
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.pocketagent.app.data.social.SocialNearbyUser
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.aura.AuraPostCard
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.theme.PocketMotion
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 发现页的三个二级页：看一看、扫一扫、附近的人。
 *
 * 三个都是真数据：看一看复用广场动态按赞排序；扫一扫拍照后用 zxing 解二维码；
 * 附近的人读设备定位、把位置共享给云端，再拉回同样共享过位置的人按距离排。
 */

// ------------------------------------------------------------------ 看一看

@Composable
internal fun LookPage(
    posts: List<SocialPost>,
    me: SocialProfile?,
    onBack: () -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onComment: (SocialPost) -> Unit,
    onEdit: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit = {}
) {
    val ranked = remember(posts) {
        posts.sortedWith(
            compareByDescending<SocialPost> { it.likeCount }
                .thenByDescending { it.commentCount }
                .thenByDescending { it.createdAt }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "看一看", onBack = onBack) {}
        if (ranked.isEmpty()) {
            ImEmptyState(
                title = "还没有可看的动态",
                subtitle = "广场发一条，这里就会按热度排出来",
                action = "返回" to onBack
            )
        } else {
            Text(
                text = "好友都在看的动态 · 按赞排序",
                color = ImColors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ranked, key = { it.id }) { post ->
                    AuraPostCard(
                        post = post,
                        selfUid = me?.uid.orEmpty(),
                        onOpen = { onOpenPost(post) },
                        onOpenPerson = {},
                        onLike = { onLike(post) },
                        onComment = { onComment(post) },
                        onShareToChat = null,
                        onEdit = { onEdit(post) },
                        onDelete = { onDelete(post) },
                        onFeedback = null,
                        onClickTag = {},
                        onToggleActivityJoin = {},
                        onCreateActivityGroup = {},
                        onModuleAction = { _, _ -> },
                        onContactAuthor = {},
                        onSummarizeCourse = {},
                        onAskFoodAi = {},
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 扫一扫

@Composable
internal fun ScanPage(
    onBack: () -> Unit,
    onScanned: (String) -> Unit,
    onJoinGroup: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var photoPath by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }

    fun newPhotoFile(): File {
        val dir = File(context.cacheDir, "scan").apply { mkdirs() }
        return File(dir, "qr_${System.currentTimeMillis()}.jpg")
    }

    var pending by remember { mutableStateOf<File?>(null) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pending
        if (!ok || file == null || !file.exists()) return@rememberLauncherForActivityResult
        photoPath = file.absolutePath
        result = decodeQr(file.absolutePath).orEmpty()
    }

    fun launchCamera() {
        val file = newPhotoFile()
        pending = file
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file
        )
        takePicture.launch(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        val previewHeight = minOf(
            240.dp,
            (LocalConfiguration.current.screenHeightDp * 0.38f).dp
        )
        ImTopBar(title = "扫一扫", onBack = onBack) {}

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (photoPath.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ImColors.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = ImColors.textMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "对着二维码拍一张，自动识别微信号",
                            color = ImColors.textMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                val bitmap = remember(photoPath) { BitmapFactory.decodeFile(photoPath) }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeight)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ImColors.surface)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (result.isBlank()) "没识别到二维码，再来一张" else "识别到：$result",
                    color = if (result.isBlank()) ImColors.textMuted else ImColors.text,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { launchCamera() }) {
                    Text(if (photoPath.isBlank()) "拍照扫码" else "再扫一次")
                }
                if (result.isNotBlank()) {
                    val groupId = parseGroupId(result)
                    if (groupId != null) {
                        OutlinedButton(onClick = { onJoinGroup(groupId) }) {
                            Text("加入这个群聊")
                        }
                    } else {
                        OutlinedButton(onClick = { onScanned(parseUid(result)) }) {
                            Text("用这个微信号加好友")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "认得出 pocketagent://uid/xxx 名片码、pocketagent://group/xxx 群码，也认纯微信号。",
                color = ImColors.textMuted,
                fontSize = 12.sp
            )
        }
    }
}

private fun parseGroupId(raw: String): String? {
    val text = raw.trim()
    val marker = "/group/"
    val index = text.indexOf(marker)
    if (index < 0) return null
    val value = text.substring(index + marker.length).substringBefore('/').substringBefore('?').trim()
    return value.take(80).takeIf { it.isNotBlank() }
}

/** 名片码里取 uid；普通二维码就当微信号原样用。 */
private fun parseUid(raw: String): String {
    val text = raw.trim()
    val marker = "/uid/"
    val index = text.indexOf(marker)
    val value = if (index >= 0) text.substring(index + marker.length) else text
    return value.substringBefore('/').substringBefore('?').take(64)
}

private fun decodeQr(path: String): String? {
    val bitmap = BitmapFactory.decodeFile(path) ?: return null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    bitmap.recycle()
    val source = RGBLuminanceSource(width, height, pixels)
    val binary = BinaryBitmap(HybridBinarizer(source))
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.TRY_HARDER to true))
    }
    return runCatching { reader.decode(binary).text }.getOrNull()
}

/**
 * 微信式扫码页（新实现，旧 ScanPage 暂留兼容）：
 * - 相机权限按需申请，拒绝/永久拒绝都有引导
 * - 相册走 Photo Picker，不申请存储权限
 * - 解码在 Default 线程，长边压到 1600px 并处理 EXIF 旋转
 * - 非 pocketagent:// 内容只展示/复制，不再误跳添加好友
 */
@Composable
internal fun ScanPageV2(
    onBack: () -> Unit,
    onScanned: (String) -> Unit,
    onJoinGroup: (String) -> Unit = {},
    onOpenMyQr: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val activity = context.findActivity()
    var photoPath by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<File?>(null) }
    var flashOn by remember { mutableStateOf(false) }
    var liveMode by remember { mutableStateOf(false) }
    var liveError by remember { mutableStateOf("") }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    // COMPATIBLE(TextureView)：默认的 PERFORMANCE(SurfaceView) 在 Compose 容器里、
    // 特别是被 clip/滚动包裹时会渲染成纯黑，扫码就"什么都看不到"。
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            setBackgroundColor(android.graphics.Color.BLACK)
        }
    }
    val foundOnce = remember { AtomicBoolean(false) }
    val lastDecodeAt = remember { AtomicLong(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    fun newPhotoFile(): File {
        val dir = File(context.cacheDir, "scan").apply { mkdirs() }
        return File(dir, "qr_${System.currentTimeMillis()}.jpg")
    }

    fun consume(path: String, cleanup: File?) {
        photoPath = path
        scanning = true
        tip = ""
        scope.launch {
            val outcome = withContext(Dispatchers.Default) { scanImage(path) }
            preview = outcome.second
            result = outcome.first
            scanning = false
            cleanup?.delete()
        }
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pending
        pending = null
        if (!ok || file == null || !file.exists()) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        consume(file.absolutePath, file)
    }

    fun launchTakePicture(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                file
            )
            takePicture.launch(uri)
        }.onFailure {
            file.delete()
            tip = "没有可用的相机应用"
        }
    }

    fun beginLiveScan() {
        result = null
        preview = null
        tip = ""
        liveError = ""
        foundOnce.set(false)
        lastDecodeAt.set(0L)
        liveMode = true
    }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginLiveScan()
        } else {
            val permanentlyDenied = activity?.shouldShowRequestPermissionRationale(
                Manifest.permission.CAMERA
            ) == false
            if (permanentlyDenied) showSettings = true else tip = "需要相机权限才能扫码"
        }
    }

    fun requestCamera() {
        if (liveMode) {
            liveMode = false
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginLiveScan()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    // 进页面就开取景（和微信扫一扫一致）；没给权限才等用户点按钮。
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) beginLiveScan()
    }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val file = newPhotoFile()
        scope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("读取相册图片失败")
                    true
                }.getOrDefault(false)
            }
            if (copied) consume(file.absolutePath, file) else {
                file.delete()
                tip = "读取相册图片失败"
            }
        }
    }

    DisposableEffect(liveMode, lifecycleOwner) {
        if (!liveMode) {
            onDispose { }
        } else {
            var provider: ProcessCameraProvider? = null
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                runCatching {
                    val p = future.get()
                    provider = p
                    val previewUseCase = CameraPreview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(cameraExecutor) { image ->
                        val now = System.currentTimeMillis()
                        if (now - lastDecodeAt.get() < 320L) {
                            image.close()
                            return@setAnalyzer
                        }
                        lastDecodeAt.set(now)
                        val text = runCatching { decodeYuvQr(image) }.getOrNull()
                        image.close()
                        if (!text.isNullOrBlank() && foundOnce.compareAndSet(false, true)) {
                            scope.launch {
                                result = text
                                liveMode = false
                            }
                        }
                    }
                    p.unbindAll()
                    camera = p.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        previewUseCase,
                        analysis
                    )
                }.onFailure {
                    liveError = "实时取景不可用，已切换为拍照扫码"
                    liveMode = false
                    launchTakePicture(newPhotoFile())
                }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                runCatching { provider?.unbindAll() }
                camera = null
            }
        }
    }

    LaunchedEffect(flashOn, camera) {
        runCatching { camera?.cameraControl?.enableTorch(flashOn) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101216))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White
                )
            }
            Text(
                text = "扫一扫",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenMyQr) {
                Icon(
                    Icons.Outlined.QrCode2,
                    contentDescription = "我的二维码",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            val frameSize = minOf(
                (LocalConfiguration.current.screenWidthDp - 72).dp,
                300.dp
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(frameSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1A1D23)),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = preview
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (liveMode) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = Color(0xFF7C828C),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "将二维码放入框内",
                            color = Color(0xFF9AA0AA),
                            fontSize = 13.sp
                        )
                    }
                }
                ScanFrameCorners(modifier = Modifier.fillMaxSize())
                if (preview == null && !scanning) {
                    ScanLine(modifier = Modifier.fillMaxSize())
                }
                if (scanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = Color(0xFF57D07A),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("识别中…", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "拍照或从相册选择，识别不会上传照片",
                color = Color(0xFF7C828C),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            if (liveError.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = liveError,
                    color = Color(0xFFE9A23B),
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            // 识别结果与提示放在可滚动区，取景框本身不参与滚动，
            // 避免 TextureView 被滚动层裁剪后出现"黑屏/什么都看不到"。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(16.dp))
                result?.let { text ->
                val groupId = parseScanGroupId(text)
                val uid = parseScanUid(text)
                when {
                    text.isBlank() -> Text(
                        "没识别到二维码，换个角度再试",
                        color = Color(0xFF9AA0AA),
                        fontSize = 14.sp
                    )
                    groupId != null -> Column {
                        Text("识别到群二维码", color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onJoinGroup(groupId) }) {
                            Text("加入这个群聊")
                        }
                    }
                    uid != null -> Column {
                        Text("识别到 PocketAgent 名片", color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onScanned(uid) }) {
                            Text("用这个微信号加好友")
                        }
                    }
                    else -> Column {
                        Text(
                            "这不是 PocketAgent 的二维码",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = text.take(300),
                            color = Color(0xFF9AA0AA),
                            fontSize = 12.sp,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(text))
                            tip = "内容已复制"
                        }) {
                            Text("复制内容", color = Color.White)
                        }
                    }
                }
            }
            if (tip.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(tip, color = Color(0xFF6FD48B), fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DarkScanEntry(
                label = "相册",
                icon = Icons.Outlined.PhotoLibrary,
                modifier = Modifier.weight(1f)
            ) {
                pickPhoto.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            DarkScanEntry(
                label = if (flashOn) "闪光灯 开" else "闪光灯",
                icon = if (flashOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                modifier = Modifier.weight(1f)
            ) {
                flashOn = !flashOn
                tip = when {
                    liveMode -> ""
                    flashOn -> "拍照时可在系统相机里开启闪光灯"
                    else -> ""
                }
            }
            DarkScanEntry(
                label = "我的二维码",
                icon = Icons.Outlined.QrCode2,
                modifier = Modifier.weight(1f)
            ) { onOpenMyQr() }
        }
        Button(
            onClick = { requestCamera() },
            enabled = !scanning,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp)
                .navigationBarsPadding()
                .height(48.dp)
        ) {
            Text(
                when {
                    liveMode -> "停止扫码"
                    result != null -> "再扫一次"
                    else -> "开始扫码"
                }
            )
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("相机权限已被关闭") },
            text = { Text("需要相机权限才能扫码。也可以直接从相册选择二维码图片。") },
            confirmButton = {
                Text(
                    "去设置",
                    color = ImColors.link,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable {
                            showSettings = false
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        .padding(12.dp)
                )
            },
            dismissButton = {
                Text(
                    "取消",
                    color = ImColors.textMuted,
                    modifier = Modifier
                        .clickable { showSettings = false }
                        .padding(12.dp)
                )
            }
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

/** CameraX 实时帧：取 Y 平面做二维码识别，避免每帧转 Bitmap。 */
private fun decodeYuvQr(image: ImageProxy): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val width = image.width
    val height = image.height
    if (width <= 0 || height <= 0) return null
    val buffer = plane.buffer.duplicate()
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride.coerceAtLeast(1)
    val data = ByteArray(width * height)
    if (rowStride == width && pixelStride == 1) {
        val len = minOf(buffer.remaining(), data.size)
        buffer.get(data, 0, len)
    } else {
        val row = ByteArray(rowStride)
        var out = 0
        for (y in 0 until height) {
            val toRead = minOf(rowStride, buffer.remaining())
            if (toRead <= 0) break
            buffer.get(row, 0, toRead)
            var x = 0
            var src = 0
            while (x < width && src < toRead && out < data.size) {
                data[out++] = row[src]
                src += pixelStride
                x++
            }
        }
    }
    val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
    val binary = BinaryBitmap(HybridBinarizer(source))
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.TRY_HARDER to true))
    }
    return try {
        reader.decodeWithState(binary).text
    } catch (e: Exception) {
        null
    } finally {
        reader.reset()
    }
}

@Composable
private fun ScanFrameCorners(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val color = Color(0xFF57D07A)
        val inset = 9.dp.toPx()
        val len = size.minDimension * 0.10f
        val width = 3.dp.toPx()
        drawLine(color, Offset(inset, inset), Offset(inset + len, inset), width, StrokeCap.Round)
        drawLine(color, Offset(inset, inset), Offset(inset, inset + len), width, StrokeCap.Round)
        drawLine(color, Offset(size.width - inset - len, inset), Offset(size.width - inset, inset), width, StrokeCap.Round)
        drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset, inset + len), width, StrokeCap.Round)
        drawLine(color, Offset(inset, size.height - inset), Offset(inset + len, size.height - inset), width, StrokeCap.Round)
        drawLine(color, Offset(inset, size.height - inset - len), Offset(inset, size.height - inset), width, StrokeCap.Round)
        drawLine(
            color,
            Offset(size.width - inset - len, size.height - inset),
            Offset(size.width - inset, size.height - inset),
            width,
            StrokeCap.Round
        )
        drawLine(
            color,
            Offset(size.width - inset, size.height - inset - len),
            Offset(size.width - inset, size.height - inset),
            width,
            StrokeCap.Round
        )
    }
}

@Composable
private fun ScanLine(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scanLine")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(PocketMotion.shimmerDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLineProgress"
    )
    Canvas(modifier = modifier) {
        val inset = 14.dp.toPx()
        val y = inset + (size.height - inset * 2).coerceAtLeast(1f) * progress
        drawLine(
            color = Color(0xFF57D07A).copy(alpha = 0.9f),
            start = Offset(inset, y),
            end = Offset(size.width - inset, y),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun DarkScanEntry(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A1D23))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, color = Color(0xFFD5D8DE), fontSize = 11.sp)
    }
}

private fun parseScanGroupId(raw: String): String? {
    val text = raw.trim()
    if (!text.startsWith("pocketagent://group/")) return null
    return text.removePrefix("pocketagent://group/")
        .substringBefore('/')
        .substringBefore('?')
        .trim()
        .take(80)
        .takeIf { it.isNotBlank() }
}

private fun parseScanUid(raw: String): String? {
    val text = raw.trim()
    if (!text.startsWith("pocketagent://uid/")) return null
    return text.removePrefix("pocketagent://uid/")
        .substringBefore('/')
        .substringBefore('?')
        .trim()
        .take(64)
        .takeIf { it.isNotBlank() }
}

/** 采样解码 + EXIF 旋转 + zxing，返回 (识别内容, 预览图)。 */
private fun scanImage(path: String): Pair<String?, Bitmap?> {
    val bitmap = loadScanBitmap(path, maxDim = 1600) ?: return null to null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) {
        bitmap.recycle()
        return null to null
    }
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val text = runCatching {
        val source = RGBLuminanceSource(width, height, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val reader = MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.TRY_HARDER to true))
        }
        reader.decode(binary).text
    }.getOrNull()
    val preview = if (width > 1000) {
        val ratio = 1000f / width
        Bitmap.createScaledBitmap(bitmap, 1000, (height * ratio).toInt().coerceAtLeast(1), true)
            .also { bitmap.recycle() }
    } else {
        bitmap
    }
    return text to preview
}

private fun loadScanBitmap(path: String, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) {
        sample *= 2
    }
    val raw = BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null
    val rotation = runCatching {
        when (
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    if (rotation == 0f) {
        raw
    } else {
        Bitmap.createBitmap(
            raw,
            0,
            0,
            raw.width,
            raw.height,
            Matrix().apply { postRotate(rotation) },
            true
        ).also { raw.recycle() }
    }
}.getOrNull()

// ------------------------------------------------------------------ 附近的人

@Composable
internal fun NearbyPage(
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onTip: (String) -> Unit
) {
    val context = LocalContext.current
    var users by remember { mutableStateOf<List<SocialNearbyUser>>(emptyList()) }
    var mine by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }

    fun load(lat: Double, lng: Double) {
        loading = true
        mine = lat to lng
        viewModel.shareLocation(lat, lng) {
            viewModel.nearby { list ->
                users = list
                loading = false
            }
        }
    }

    fun locate() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onTip("这台设备没有定位服务")
            return
        }
        val best = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (best == null) {
            onTip("还没拿到定位，先到空旷处或打开定位开关再试")
        } else {
            load(best.latitude, best.longitude)
        }
    }

    val askLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) locate() else onTip("没有定位权限，附近的人看不了")
    }

    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            locate()
        } else {
            askLocation.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val rows = remember(users, mine) {
        val origin = mine
        users.map { user ->
            val meters = when {
                user.distanceMeters >= 0 -> user.distanceMeters.toDouble()
                origin == null -> -1.0
                else -> distanceMeters(origin.first, origin.second, user.lat, user.lng)
            }
            user to meters
        }.sortedBy { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "附近的人", onBack = onBack) {
            Icon(
                Icons.Outlined.MyLocation,
                contentDescription = "重新定位",
                tint = ImColors.text,
                modifier = Modifier
                    .size(22.dp)
                    .clickable { locate() }
            )
        }

        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }

            rows.isEmpty() -> ImEmptyState(
                title = "附近还没有人",
                subtitle = "你已共享位置，等同学也打开社交页就能互相看见",
                action = "重新定位" to { locate() }
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(rows, key = { it.first.uid }) { (user, meters) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = user.nickName.ifBlank { "?" },
                            seed = user.avatarSeed,
                            size = 44.dp,
                            avatarUrl = user.avatarUrl
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = user.distanceLabel.ifBlank {
                                    if (meters < 0) "距离未知" else formatDistance(meters)
                                },
                                color = ImColors.textMuted,
                                fontSize = 13.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    viewModel.openChatWith(user.uid) { convId -> onOpenChat(convId) }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "打招呼",
                                tint = ImColors.greenText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("打招呼", color = ImColors.greenText, fontSize = 13.sp)
                        }
                    }
                    HorizontalDivider(
                        color = ImColors.hairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 72.dp)
                    )
                }
            }
        }
    }
}

private fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    if (lat2 == 0.0 && lng2 == 0.0) return -1.0
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}

private fun formatDistance(meters: Double): String = when {
    meters < 0 -> "距离未知"
    meters < 1000 -> "${meters.roundToInt()} m"
    meters < 10_000 -> String.format("%.1f km", meters / 1000)
    else -> "${(meters / 1000).roundToInt()} km"
}
