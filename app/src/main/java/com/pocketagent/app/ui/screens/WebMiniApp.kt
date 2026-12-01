package com.pocketagent.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 网页模式小程序：把 AI 写的完整 HTML 塞进 WebView 运行。
 *
 * 与原生模式的取舍：
 *  - 原生：交互快、跟 App 风格一致，但只能用我们提供的组件
 *  - 网页：CSS/JS 完全自由（渐变、动画、Canvas、图表库都能用），代价是重一点
 *
 * 宿主桥接：页面里调用
 * ```js
 * window.PocketAgent.postMessage(JSON.stringify({ type: 'notify', text: '保存成功' }))
 * ```
 * 支持 type: notify / copy / vibrate / share / openUrl
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebMiniApp(
    html: String,
    appName: String,
    modifier: Modifier = Modifier,
    onHostAction: (String, String) -> Unit
) {
    val injected = remember(html) { buildHtml(html, appName) }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true          // localStorage 可用
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportZoom(false)
                    builtInZoomControls = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mediaPlaybackRequiresUserGesture = false
                }
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                addJavascriptInterface(
                    Bridge { type, payload -> onHostAction(type, payload) },
                    "PocketAgentNative"
                )
                loadDataWithBaseURL(null, injected, "text/html", "UTF-8", null)
            }
        },
        update = { view ->
            // 内容变化时重载（例如重新生成后）
            if (view.tag != injected) {
                view.tag = injected
                view.loadDataWithBaseURL(null, injected, "text/html", "UTF-8", null)
            }
        }
    )
}

/** 供 JS 调用的桥。方法名固定，页面里用 window.PocketAgentNative.* */
private class Bridge(private val onAction: (String, String) -> Unit) {
    @JavascriptInterface
    fun post(action: String, payload: String) {
        onAction(action, payload)
    }
}

/**
 * 把 AI 写的 HTML 包装成可运行页面：
 *  - 注入 PocketAgent 桥（window.PocketAgent.postMessage）
 *  - 注入基础 CSS 变量，让页面能跟随 App 主题
 *  - 兜底 viewport / 禁止长按选择
 */
private fun buildHtml(raw: String, appName: String): String {
    val bridge = """
        <script>
        (function(){
          window.PocketAgent = {
            postMessage: function(msg) {
              try {
                var o = typeof msg === 'string' ? JSON.parse(msg) : msg;
                var t = o.type || o.action || '';
                var p = o.text || o.payload || o.value || '';
                if (window.PocketAgentNative && window.PocketAgentNative.post) {
                  window.PocketAgentNative.post(String(t), String(p));
                }
              } catch(e) {}
            },
            notify: function(t){ this.postMessage({type:'notify', text:t}); },
            copy:   function(t){ this.postMessage({type:'copy',   text:t}); },
            vibrate:function(ms){ this.postMessage({type:'vibrate',text:String(ms||30)}); },
            share:  function(t){ this.postMessage({type:'share',  text:t}); },
            open:   function(u){ this.postMessage({type:'openUrl',text:u}); }
          };
        })();
        </script>
    """.trimIndent()

    val baseStyle = """
        <style>
          :root {
            --pa-brand: #4A5FE0;
            --pa-coral: #FF7A5C;
            --pa-bg: #F3F4FC;
            --pa-surface: #FFFFFF;
            --pa-ink: #1B1D2E;
            --pa-ink-sub: #6A6E8C;
            --pa-line: #E2E4F1;
          }
          html, body {
            margin: 0; padding: 0;
            background: var(--pa-bg);
            color: var(--pa-ink);
            font-family: -apple-system, "PingFang SC", "Noto Sans CJK SC", sans-serif;
            -webkit-text-size-adjust: 100%;
            -webkit-tap-highlight-color: transparent;
          }
          * { box-sizing: border-box; -webkit-user-select: none; user-select: none; }
          input, textarea { -webkit-user-select: text; user-select: text; }
          button { font-family: inherit; }
        </style>
    """.trimIndent()

    val viewport =
        """<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">"""

    // 若 AI 已经给了完整文档，就注入到 <head> 里；否则补全骨架
    val lower = raw.lowercase()
    return when {
        lower.contains("<html") -> {
            val headIdx = lower.indexOf("<head>")
            if (headIdx >= 0) {
                val insertAt = headIdx + "<head>".length
                raw.substring(0, insertAt) + viewport + baseStyle + bridge +
                    raw.substring(insertAt)
            } else {
                raw.replaceFirst("<html", "$viewport$baseStyle$bridge<html", ignoreCase = true)
            }
        }
        else -> """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              $viewport
              <title>$appName</title>
              $baseStyle
              $bridge
            </head>
            <body>
              $raw
            </body>
            </html>
        """.trimIndent()
    }
}
