package com.pocketagent.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.pocketagent.app.ui.theme.LocalPocketColors
import com.pocketagent.app.ui.theme.PocketMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * 轻量图片加载器：不引入 Coil/Glide，直接用 HttpURLConnection + BitmapFactory。
 *
 * 内存 24MB + 磁盘 80MB 两级缓存；零新依赖，包体不变。
 */
@Composable
fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    /** 图片高度；null 时按 160dp 固定 */
    height: Dp? = null,
    contentScale: ContentScale = ContentScale.Crop,
    /** 解码完成后回调原图宽高（已按采样缩放，比例不变），用于按真实比例排版 */
    onIntrinsicSize: ((Int, Int) -> Unit)? = null,
    /** true 时尺寸完全由外部 modifier 决定，不再强制高度与整行宽度 */
    fillBounds: Boolean = false,
    /** 首次拿到位图时淡入，避免刷新 feed 时满屏图片“啪”地出现 */
    fadeIn: Boolean = true,
    /** 圆角半径；传 0.dp 显示直角（广场帖子图片用直角） */
    cornerRadius: Dp = 12.dp
) {
    val extra = LocalPocketColors.current
    val appContext = LocalContext.current.applicationContext
    var bitmap by remember(url) { mutableStateOf(ImageMemoryCache.get(url)) }
    var failed by remember(url) { mutableStateOf(false) }
    var showSpinner by remember(url) { mutableStateOf(false) }
    val imageAlpha by animateFloatAsState(
        targetValue = when {
            !fadeIn -> 1f
            bitmap != null -> 1f
            else -> 0f
        },
        animationSpec = tween(PocketMotion.imageFadeMs),
        label = "remote_image_fade"
    )

    LaunchedEffect(url) {
        if (bitmap != null) {
            bitmap?.let { onIntrinsicSize?.invoke(it.width, it.height) }
            return@LaunchedEffect
        }
        val cached = ImageMemoryCache.get(url)
        if (cached != null) {
            bitmap = cached
            onIntrinsicSize?.invoke(cached.width, cached.height)
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            loadScaledBitmap(appContext, url, 1080)?.also { ImageMemoryCache.put(url, it) }
        }
        if (bmp != null) {
            bitmap = bmp
            onIntrinsicSize?.invoke(bmp.width, bmp.height)
        } else {
            failed = true
        }
    }

    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        delay(500)
        if (bitmap == null) showSpinner = true
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .then(
                if (fillBounds) {
                    Modifier
                } else {
                    Modifier.height(height ?: 160.dp).fillMaxWidth()
                }
            )
            .clip(shape)
            .background(extra.surfaceSoft),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        when {
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha }
            )
            failed -> Text(
                text = "图片加载失败\n$url",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
            )
            showSpinner -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
            else -> Spacer(Modifier.size(1.dp))
        }
    }
}

/** 视频首帧缓存：客户端抽帧，避免列表里先是黑块。 */
internal object VideoPosterCache {
    // 列表里纯视频帖的封面也走这里，8 条太小会反复解码，调到 24 条。
    private val cache = LruCache<String, Bitmap>(24)
    // 时长角标：同样按 URL 缓存，避免每次重组都重新读元数据。
    private val durations = LruCache<String, Long>(64)

    fun get(url: String): Bitmap? = cache.get(url)

    fun getDuration(url: String): Long = durations.get(url) ?: 0L

    suspend fun loadDuration(url: String): Long = withContext(Dispatchers.IO) {
        val cached = durations.get(url)
        if (cached != null) return@withContext cached
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                runCatching { retriever.setDataSource(url, emptyMap()) }
                    .recoverCatching { retriever.setDataSource(url) }
                    .getOrThrow()
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L).also { if (it > 0L) durations.put(url, it) }
    }

    suspend fun load(url: String): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(url)?.let { return@withContext it }
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                runCatching { retriever.setDataSource(url, emptyMap()) }
                    .recoverCatching { retriever.setDataSource(url) }
                    .getOrThrow()
                retriever.getFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.frameAtTime
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()?.also { cache.put(url, it) }
    }
}

/** 视频播放位置：滑出屏幕再回来时接着播。 */
internal object VideoPlaybackPositions {
    private val positions = object : LruCache<String, Long>(64) {
        override fun sizeOf(key: String, value: Long): Int = 1
    }

    fun get(url: String): Long = positions.get(url) ?: 0L

    fun put(url: String, position: Long) {
        if (position > 0L) positions.put(url, position)
    }
}

/** 按字节大小淘汰的进程内图片缓存（上限 24MB），并限制解码尺寸防止 OOM。 */
object ImageMemoryCache {
    private const val MAX_KB = 24 * 1024
    private val cache = object : android.util.LruCache<String, Bitmap>(MAX_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
    }

    fun clear() = cache.evictAll()
}

/** 图片磁盘缓存：URL 哈希命名，最多 80MB，按最后访问时间淘汰。 */
internal object ImageDiskCache {
    private const val MAX_BYTES = 80L * 1024 * 1024
    private const val MAX_FILES = 400
    private const val MAX_ITEM_BYTES = 8 * 1024 * 1024

    private fun dir(context: Context): java.io.File =
        java.io.File(context.cacheDir, "image_disk").apply { mkdirs() }

    private fun key(url: String): String =
        java.security.MessageDigest.getInstance("MD5")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun read(context: Context, url: String): ByteArray? = runCatching {
        val file = java.io.File(dir(context), key(url))
        if (!file.exists()) return null
        file.setLastModified(System.currentTimeMillis())
        file.readBytes()
    }.getOrNull()

    fun write(context: Context, url: String, bytes: ByteArray) {
        if (bytes.size > MAX_ITEM_BYTES) return
        runCatching {
            val folder = dir(context)
            java.io.File(folder, key(url)).writeBytes(bytes)
            val files = folder.listFiles()?.sortedByDescending { it.lastModified() } ?: return
            var total = 0L
            files.forEachIndexed { index, file ->
                total += file.length()
                if (index >= MAX_FILES || total > MAX_BYTES) file.delete()
            }
        }
    }
}

private fun decodeSampledBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
        sample *= 2
    }
    return BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    )
}

private fun downloadBytes(rawUrl: String): ByteArray? = runCatching {
    val parsed = URL(rawUrl)
    val proto = parsed.protocol.lowercase()
    if (proto != "http" && proto != "https") return null
    val conn = (parsed.openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "PocketAgent/1.0")
    }
    try {
        if (conn.responseCode !in 200..299) return null
        conn.inputStream.use { it.readBytes() }
    } finally {
        conn.disconnect()
    }
}.getOrNull()

/** 优先读磁盘缓存，未命中再下载并落盘；本地路径直接解码。 */
internal fun loadScaledBitmap(context: Context, rawUrl: String, maxDim: Int = 1080): Bitmap? {
    if (!rawUrl.startsWith("http://", ignoreCase = true) &&
        !rawUrl.startsWith("https://", ignoreCase = true)
    ) {
        return fetchScaledBitmap(rawUrl, maxDim)
    }
    val bytes = ImageDiskCache.read(context, rawUrl)
        ?: downloadBytes(rawUrl)?.also { ImageDiskCache.write(context, rawUrl, it) }
        ?: return null
    return decodeSampledBytes(bytes, maxDim)
}

internal fun fetchScaledBitmap(rawUrl: String, maxDim: Int = 1080): Bitmap? = runCatching {
    if (!rawUrl.startsWith("http://", ignoreCase = true) &&
        !rawUrl.startsWith("https://", ignoreCase = true)
    ) {
        val localFile = java.io.File(rawUrl.removePrefix("file://"))
        if (!localFile.exists() || !localFile.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(localFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        return BitmapFactory.decodeFile(
            localFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
    val bytes = downloadBytes(rawUrl) ?: return null
    decodeSampledBytes(bytes, maxDim)
}.getOrNull()

/**
 * 内嵌视频播放器（Media3 ExoPlayer）。
 *
 * 特性：
 * - 卡片内直接播放，不跳转外部 App
 * - 自动释放播放器（离开组合 / 页面不可见时暂停）
 * - 有封面时先显示封面，点击后开始播放
 * - 支持静音、循环
 */
@Composable
fun InlineVideoCard(
    url: String,
    poster: String? = null,
    title: String? = null,
    muted: Boolean = false,
    loop: Boolean = false,
    autoplay: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var started by remember(url) { mutableStateOf(autoplay) }
    var retryKey by remember(url) { mutableStateOf(0) }
    var videoAspect by remember(url) { mutableStateOf<Float?>(null) }
    var playbackError by remember(url) { mutableStateOf<String?>(null) }
    var fullscreen by remember(url) { mutableStateOf(false) }
    var mutedState by remember(url) { mutableStateOf(muted) }
    var posterBitmap by remember(url) { mutableStateOf(VideoPosterCache.get(url)) }
    var isPlaying by remember(url) { mutableStateOf(autoplay) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var durationMs by remember(url) { mutableLongStateOf(0L) }

    val appContext = context.applicationContext
    LaunchedEffect(url) {
        if (posterBitmap == null && poster == null) {
            posterBitmap = VideoPosterCache.load(url)
        }
    }
    // 未点击播放前不创建播放器，避免列表里每条视频都发请求、占内存。
    val player = remember(url, retryKey, started) {
        if (!started) {
            null
        } else {
            ExoPlayer.Builder(appContext).build().apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                volume = if (muted) 0f else 1f
                prepare()
                seekTo(VideoPlaybackPositions.get(url))
            }
        }
    }

    // 离开页面时暂停，切 URL 或卸载时及时释放，避免泄漏播放器与 Context
    DisposableEffect(lifecycleOwner, url, player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.height > 0 && videoSize.width > 0) {
                    videoAspect = videoSize.width.toFloat() / videoSize.height
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playbackError = error.errorCodeName
            }
        }
        player.addListener(listener)
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        })
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            VideoPlaybackPositions.put(url, player.currentPosition)
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, started) {
        if (started) player?.play()
    }
    LaunchedEffect(player, mutedState) {
        player?.volume = if (mutedState) 0f else 1f
    }
    LaunchedEffect(player) {
        while (player != null) {
            positionMs = player.currentPosition
            durationMs = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    val ratio = (videoAspect ?: (16f / 9f)).coerceIn(0.75f, 2.2f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            update = { pv ->
                val target = if (fullscreen) null else player
                if (pv.player !== target) pv.player = target
            },
            onRelease = { pv ->
                pv.player = null
            },
            modifier = Modifier.fillMaxSize()
        )

        // 封面：客户端抽首帧，抽不到时回退业务方给的 poster。
        if (!started) {
            when {
                posterBitmap != null -> Image(
                    bitmap = posterBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                poster != null -> RemoteImage(
                    url = poster,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 未开始：半透明播放按钮，点了才真正播放（省流量）
        if (!started) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .then(
                        Modifier.clickableNoRipple {
                            started = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("▶", fontSize = 24.sp, color = Color.White)
            }
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }
        }

        playbackError?.let {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("视频加载失败", color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "点击重试",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickableNoRipple {
                            playbackError = null
                            started = true
                            retryKey += 1
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        if (player != null && playbackError == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoOverlayButton(text = if (mutedState) "🔇" else "🔊") {
                    mutedState = !mutedState
                }
                VideoOverlayButton(text = "⛶") { fullscreen = true }
            }
            VideoControlBar(
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                muted = mutedState,
                onTogglePlay = {
                    if (player.isPlaying) player.pause() else player.play()
                },
                onMute = { mutedState = !mutedState },
                onSeek = { player.seekTo(it) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (fullscreen && player != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { fullscreen = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            ImmersiveDialogBars(lightIcons = false)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    },
                    update = { pv -> if (pv.player !== player) pv.player = player },
                    onRelease = { pv -> pv.player = null },
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VideoOverlayButton(text = if (mutedState) "🔇" else "🔊") {
                        mutedState = !mutedState
                    }
                    VideoOverlayButton(text = "✕") { fullscreen = false }
                }
                VideoControlBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    muted = mutedState,
                    onTogglePlay = {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                    onMute = { mutedState = !mutedState },
                    onSeek = { player.seekTo(it) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoControlBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    muted: Boolean,
    onTogglePlay: () -> Unit,
    onMute: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.52f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isPlaying) "⏸" else "▶",
            color = Color.White,
            fontSize = 17.sp,
            modifier = Modifier
                .size(32.dp)
                .clickableNoRipple(onTogglePlay)
                .padding(start = 6.dp, top = 5.dp)
        )
        Slider(
            value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.weight(1f).height(28.dp)
        )
        Text(
            text = "${formatVideoTime(positionMs)} / ${formatVideoTime(durationMs)}",
            color = Color.White,
            fontSize = 10.sp,
            maxLines = 1
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (muted) "🔇" else "🔊",
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier
                .size(32.dp)
                .clickableNoRipple(onMute)
                .padding(start = 6.dp, top = 6.dp)
        )
    }
}

private fun formatVideoTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val minutes = total / 60L
    val seconds = total % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

@Composable
private fun VideoOverlayButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.55f))
            .clickableNoRipple(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 16.sp)
    }
}

/** 低干扰点击（视频按钮不留水波纹，且复用 InteractionSource 避免重组分配）。 */
@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    return this.clickable(
        interactionSource = source,
        indication = null,
        onClick = onClick
    )
}

/** 音乐播放条：内嵌 ExoPlayer，支持退后台自动暂停与播完复位。 */
@Composable
fun InlineAudioRow(
    url: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val extra = LocalPocketColors.current
    var playing by remember(url) { mutableStateOf(false) }

    val player = remember(url) {
        ExoPlayer.Builder(appContext).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }

    DisposableEffect(lifecycleOwner, url, player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playing = false
                    player.seekTo(0)
                    player.pause()
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
            }
        }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(12.dp),
        color = extra.surfaceSoft,
        modifier = modifier.fillMaxWidth()
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .then(
                        Modifier.clickableNoRipple {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (playing) "⏸" else "▶",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
