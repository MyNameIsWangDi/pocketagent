package com.pocketagent.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 卡片内嵌网页浏览器：直接在卡片里渲染 WebView，不跳转外部浏览器。
 * 支持 URL 页面与直接传入的 HTML 片段/整页文档。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InlineWebCard(
    title: String,
    subtitle: String?,
    url: String?,
    html: String?,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = true
) {
    val extra = LocalPocketColors.current
    val clipboard = LocalClipboardManager.current

    var expanded by remember { mutableStateOf(initialExpanded) }
    var showFullscreen by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var pageTitle by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(extra.cardElevated)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extra.surfaceSoft)
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(extra.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Language,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageTitle ?: title.ifBlank { "网页浏览" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle ?: url?.let { shortenUrl(it) } ?: "内嵌 HTML",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canGoBack) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "后退",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    reloadToken++
                    webViewRef?.reload()
                },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "刷新",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = { showFullscreen = true },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Outlined.OpenInFull,
                    contentDescription = "全屏浏览",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (expanded) 340.dp else 0.dp)
        ) {
            if (expanded) {
                EmbeddedWebView(
                    url = url,
                    html = html,
                    reloadToken = reloadToken,
                    onCreated = { webViewRef = it },
                    onProgress = { progress = it },
                    onLoading = { isLoading = it },
                    onTitle = { pageTitle = it },
                    onGoBackAvailable = { canGoBack = it }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (expanded) "收起网页" else "展开网页",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val copyText = html ?: url.orEmpty()
            if (copyText.isNotBlank()) {
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(copyText.take(20000))) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = "复制",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extra.cardElevated)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pageTitle ?: title.ifBlank { "网页浏览" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = url ?: "内嵌 HTML",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { showFullscreen = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "关闭")
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        EmbeddedWebView(
                            url = url,
                            html = html,
                            reloadToken = reloadToken,
                            onCreated = {},
                            onProgress = {},
                            onLoading = {},
                            onTitle = {},
                            onGoBackAvailable = {}
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedWebView(
    url: String?,
    html: String?,
    reloadToken: Int,
    onCreated: (WebView) -> Unit,
    onProgress: (Int) -> Unit,
    onLoading: (Boolean) -> Unit,
    onTitle: (String?) -> Unit,
    onGoBackAvailable: (Boolean) -> Unit
) {
    val isUrlMode = !url.isNullOrBlank()

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                setBackgroundColor(android.graphics.Color.WHITE)
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgress(newProgress)
                        onLoading(newProgress < 100)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) onTitle(title)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        onLoading(true)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onLoading(false)
                        onGoBackAvailable(view?.canGoBack() == true)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        // 始终在当前 WebView 内导航，绝不跳到外部浏览器
                        request?.url?.let { view?.loadUrl(it.toString()) }
                        return true
                    }
                }
                onCreated(this)
                loadContent(this, url, html, isUrlMode)
                tag = reloadToken
            }
        },
        update = { webView ->
            if (webView.tag != reloadToken) {
                webView.tag = reloadToken
                loadContent(webView, url, html, isUrlMode)
            }
        }
    )
}

private fun loadContent(webView: WebView, url: String?, html: String?, isUrlMode: Boolean) {
    if (isUrlMode && !url.isNullOrBlank()) {
        webView.loadUrl(url)
        return
    }
    val document = html?.takeIf { it.isNotBlank() }
        ?: "<html><body style='font-family:sans-serif;color:#888;display:flex;" +
            "align-items:center;justify-content:center;height:100vh;margin:0'>未提供网页内容</body></html>"
    webView.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
}

private fun shortenUrl(url: String): String {
    val stripped = url.removePrefix("https://").removePrefix("http://")
    return if (stripped.length > 48) stripped.take(48) + "…" else stripped
}
