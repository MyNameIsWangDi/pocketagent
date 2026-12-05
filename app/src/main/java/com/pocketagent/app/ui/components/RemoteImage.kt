package com.pocketagent.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * 轻量图片加载器：不引入 Coil/Glide，直接用 HttpURLConnection + BitmapFactory。
 *
 * 优点：零新依赖、包体不变；缺点：无磁盘缓存。
 * 卡片里的图片通常只有几张，够用；要长期用建议换成 Coil。
 */
@Composable
fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    /** 图片高度；null 时按 160dp 固定 */
    height: Dp? = null,
    contentScale: ContentScale = ContentScale.Crop
) {
    val extra = LocalPocketColors.current
    var bitmap by remember(url) { mutableStateOf(ImageMemoryCache.get(url)) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        val cached = ImageMemoryCache.get(url)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            fetchScaledBitmap(url)?.also { ImageMemoryCache.put(url, it) }
        }
        if (bmp != null) bitmap = bmp else failed = true
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(height ?: 160.dp)
            .fillMaxWidth()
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
                modifier = Modifier.fillMaxSize()
            )
            failed -> Text(
                text = "图片加载失败\n$url",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
            )
            else -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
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

private fun fetchScaledBitmap(rawUrl: String, maxDim: Int = 1080): Bitmap? = runCatching {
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
        val bytes = conn.inputStream.use { it.readBytes() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } finally {
        conn.disconnect()
    }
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

    val appContext = context.applicationContext
    val player = remember(url) {
        ExoPlayer.Builder(appContext).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            volume = if (muted) 0f else 1f
            playWhenReady = autoplay
            prepare()
        }
    }

    // 离开页面时暂停，切 URL 或卸载时及时释放，避免泄漏播放器与 Context
    DisposableEffect(lifecycleOwner, url, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // 封面：未开始播放时盖在播放器上方
        if (!started && poster != null) {
            RemoteImage(
                url = poster,
                height = 190.dp,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            update = { pv ->
                if (pv.player !== player) pv.player = player
            },
            onRelease = { pv ->
                pv.player = null
            },
            modifier = Modifier.fillMaxSize()
        )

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
                            player.play()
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
