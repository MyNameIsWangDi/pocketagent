package com.pocketagent.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.model.UiNode
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 节点参数不足时的占位，避免直接白屏让人以为坏了。 */
@Composable
fun NotImplementedNode(node: UiNode, reason: String) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extra.surfaceSoft,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "⚠️ ${node.type} 无法渲染",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

/**
 * 二维码：用 ZXing 生成**真正可扫描**的二维码。
 *
 * 支持中文（UTF-8 字节模式）、自动纠错级别（内容越长自动降到 M/L）。
 */
private object QrMemoryCache {
    private val cache = android.util.LruCache<String, Bitmap>(16)
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
    }
}

@Composable
fun QrCodeView(
    content: String,
    size: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = QrMemoryCache.get(content), content) {
        if (value == null && content.isNotBlank()) {
            val generated = withContext(Dispatchers.Default) {
                generateQr(content, 512)
            }
            if (generated != null) QrMemoryCache.put(content, generated)
            value = generated
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .padding(8.dp)
    ) {
        val bmp = bitmap
        if (bmp != null) {
            androidx.compose.foundation.Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "二维码",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = "二维码生成失败（内容过长或非法）",
                style = MaterialTheme.typography.labelSmall,
                color = Color.DarkGray,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}

/** 用 ZXing 把文本编码成二维码位图。 */
fun generateQr(content: String, sizePx: Int = 512): Bitmap? = runCatching {
    if (content.isBlank()) return null
    // 内容越长纠错级别越低，尽量塞得下
    val level = when {
        content.length <= 60 -> com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.H
        content.length <= 180 -> com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M
        else -> com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L
    }
    val hints = mapOf(
        com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8",
        com.google.zxing.EncodeHintType.ERROR_CORRECTION to level,
        com.google.zxing.EncodeHintType.MARGIN to 1
    )
    val matrix = com.google.zxing.qrcode.QRCodeWriter()
        .encode(content, com.google.zxing.BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        for (x in 0 until w) {
            pixels[y * w + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
    }
    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, w, 0, 0, w, h)
    }
}.getOrNull()

/** 复制到剪贴板。 */
fun copyToClipboard(text: String) {
    val ctx = AppContextHolder.context ?: return
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("PocketAgent", text))
}

/** 全局 Context 持有者：给非 Composable 地方（如 RenderNode 内部）用。 */
object AppContextHolder {
    var context: Context? = null
}
