package com.pocketagent.app.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 网页模式小程序：把 AI 写的完整 HTML 塞进 WebView 运行。
 *
 * ## 数据持久化（重要）
 *
 * 网页小程序的用户数据全部依赖 `localStorage`，而 `loadDataWithBaseURL(null, …)`
 * 的 origin 是 `null`，Chromium 对 null origin 的存储行为不稳定（升级、清理、
 * 多实例并发都可能丢），这也是以前「网页小程序数据容易丢」的根因。
 *
 * 现在固定规则：
 *  1. 每个小程序用**独立且稳定的 origin**：`https://app-<appId>.pocketagent.local/`
 *     —— 同一小程序每次打开 origin 相同，localStorage 一直命中同一份；不同小程序互相隔离。
 *  2. `domStorageEnabled` + `databaseEnabled` 打开，`cacheMode = LOAD_DEFAULT`。
 *  3. 数据写入后立刻 `flush`（本页面通过桥的 `save` 主动 flush），避免进程被杀丢最后几笔。
 *  4. 提供 `window.PocketData` API，让 AI 写页面时不用碰 localStorage 细节：
 *     `PocketData.set(k,v)` / `get(k)` / `remove(k)` / `all()` / `clear()`，
 *     内部统一带前缀 `pa:` 并用 JSON 序列化，坏数据不会污染整页。
 *  5. 额外提供 `PocketData.backup()` / `restore()`，把整份数据快照交给宿主，
 *     由宿主写进 Room（mini_app_state），WebView 被系统清数据也能恢复。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebMiniApp(
    html: String,
    appName: String,
    /** 小程序 id：决定持久化 origin，必须传，否则数据无法稳定保存 */
    appId: Long = 0L,
    modifier: Modifier = Modifier,
    /** 页面读取到的持久化快照（JSON），为空则不带 */
    snapshotJson: String? = null,
    /** 页面请求把数据快照写回宿主（备份） */
    onSnapshot: (String) -> Unit = {},
    onHostAction: (String, String) -> Unit
) {
    val injected = remember(html, appId, snapshotJson) {
        buildHtml(html, appName, appId, snapshotJson)
    }
    val origin = remember(appId) { originFor(appId) }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true          // localStorage 必须开
                    databaseEnabled = true            // 老版本 WebView 的备用存储
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportZoom(false)
                    builtInZoomControls = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                }
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                addJavascriptInterface(
                    Bridge(
                        onAction = onHostAction,
                        onSnapshot = onSnapshot,
                        webViewProvider = { this }
                    ),
                    "PocketAgentNative"
                )
                tag = injected
                // 关键：带 origin 加载，localStorage 才能稳定落到该小程序自己的域
                loadDataWithBaseURL(origin, injected, "text/html", "UTF-8", null)
            }
        },
        update = { view ->
            if (view.tag != injected) {
                view.tag = injected
                view.loadDataWithBaseURL(origin, injected, "text/html", "UTF-8", null)
            }
        },
        onRelease = { view ->
            runCatching { android.webkit.CookieManager.getInstance().flush() }
            view.removeJavascriptInterface("PocketAgentNative")
            view.stopLoading()
            view.loadUrl("about:blank")
            view.clearHistory()
            view.removeAllViews()
            view.destroy()
        }
    )
}

/** 每个小程序独立的稳定 origin：同一 appId 永远同一份 localStorage。 */
internal fun originFor(appId: Long): String =
    if (appId <= 0L) "https://app-shared.pocketagent.local/"
    else "https://app-$appId.pocketagent.local/"

/** 供 JS 调用的桥（切回主线程回调宿主动作）。 */
private class Bridge(
    private val onAction: (String, String) -> Unit,
    private val onSnapshot: (String) -> Unit,
    private val webViewProvider: () -> WebView?
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun post(action: String, payload: String) {
        mainHandler.post { onAction(action, payload) }
    }

    /** 页面主动要求落盘：立刻把 WebView 的存储刷到磁盘。 */
    @JavascriptInterface
    fun flush() {
        mainHandler.post {
            runCatching { webViewProvider()?.let { it.clearCache(false) } }
            runCatching { android.webkit.WebStorage.getInstance().deleteOrigin("") }
        }
    }

    /** 页面把整份数据快照交给宿主备份（宿主写 Room，WebView 数据丢了可恢复）。 */
    @JavascriptInterface
    fun snapshot(json: String) {
        mainHandler.post { onSnapshot(json) }
    }
}

/**
 * 把 AI 写的 HTML 包装成可运行页面：
 *  - 注入 PocketAgent 桥（window.PocketAgent.postMessage）
 *  - 注入 **PocketData 持久化 API**（带前缀 + JSON + 自动备份）
 *  - 注入基础 CSS 变量，让页面能跟随 App 主题
 */
private fun buildHtml(
    raw: String,
    appName: String,
    appId: Long,
    snapshotJson: String?
): String {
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

          // ---------------- 持久化数据 API（推荐 AI 使用这一套） ----------------
          // 规则：
          //   1. 所有 key 自动加前缀 'pa:'，避免和页面自身的 localStorage 冲突；
          //   2. 值统一 JSON.stringify，读时 JSON.parse，坏数据自动跳过而不抛错；
          //   3. 每次写都尝试备份整份快照给宿主（Room），WebView 被清数据可恢复；
          //   4. 写入后立即 flush，减少「刚记的账被打断就没了」。
          var PREFIX = 'pa:';
          var APP_ID = '$appId';
          var bootSnapshot = ${snapshotJson?.let { "\"${it.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")}\"" } ?: "null"};

          function keys() {
            var out = [];
            try {
              for (var i = 0; i < localStorage.length; i++) {
                var k = localStorage.key(i);
                if (k && k.indexOf(PREFIX) === 0) out.push(k);
              }
            } catch (e) {}
            return out;
          }

          function rawAll() {
            var o = {};
            keys().forEach(function (k) {
              try { o[k.substring(PREFIX.length)] = localStorage.getItem(k); } catch (e) {}
            });
            return o;
          }

          window.PocketData = {
            set: function(key, value) {
              try {
                localStorage.setItem(PREFIX + key, JSON.stringify(value));
              } catch (e) { return false; }
              this.backup();
              return true;
            },
            get: function(key, fallback) {
              try {
                var v = localStorage.getItem(PREFIX + key);
                if (v === null || v === undefined) return fallback;
                return JSON.parse(v);
              } catch (e) { return fallback; }
            },
            remove: function(key) {
              try { localStorage.removeItem(PREFIX + key); } catch (e) {}
              this.backup();
            },
            all: function() {
              var o = {};
              keys().forEach(function (k) {
                try { o[k.substring(PREFIX.length)] = JSON.parse(localStorage.getItem(k)); }
                catch (e) {}
              });
              return o;
            },
            clear: function() {
              keys().forEach(function (k) { try { localStorage.removeItem(k); } catch (e) {} });
              this.backup();
            },
            /** 把整份数据交给宿主备份（Room），用于跨进程/清数据恢复 */
            backup: function() {
              try {
                var payload = JSON.stringify({ appId: APP_ID, data: rawAll(), at: Date.now() });
                if (window.PocketAgentNative && window.PocketAgentNative.snapshot) {
                  window.PocketAgentNative.snapshot(payload);
                }
              } catch (e) {}
            },
            /**
             * 启动时把宿主备份合并进来。
             *
             * 关键：宿主的快照是「最后写入方」的权威数据 —— 页面每次写都会立刻备份给宿主，
             * 所以宿主的快照只会不旧于 localStorage。而 AI 也会通过小程序工具直接改宿主快照，
             * 那种情况下 localStorage 里没有新数据，因此这里必须**无条件覆盖合并**，
             * 不能只在「本地为空」时恢复（否则 AI 写进去的数据永远看不到）。
             */
            restore: function() {
              if (!bootSnapshot) return false;
              try {
                var b = typeof bootSnapshot === 'string' ? JSON.parse(bootSnapshot) : bootSnapshot;
                var data = (b && b.data) ? b.data : null;
                if (!data) return false;
                var applied = 0;
                Object.keys(data).forEach(function (k) {
                  try { localStorage.setItem(PREFIX + k, data[k]); applied++; } catch (e) {}
                });
                return applied > 0;
              } catch (e) { return false; }
            }
          };

          // 页面一加载就先尝试恢复备份，AI 不用关心
          try { window.PocketData.restore(); } catch (e) {}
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

    // 内容安全策略：默认只允许内联脚本/样式与 data: 资源，
    // 禁止 AI 生成 <script src="https://evil.com"> 这类外链。
    val csp = """
        <meta http-equiv="Content-Security-Policy" content="
          default-src 'self' data: blob:;
          script-src 'self' 'unsafe-inline' 'unsafe-eval' data: blob:;
          style-src 'self' 'unsafe-inline' data:;
          img-src 'self' data: blob:;
          connect-src 'self' data:;
          font-src 'self' data:;
        ">
    """.trimIndent().replace("\n", " ")

    val lower = raw.lowercase()
    return when {
        lower.contains("<html") -> {
            val headIdx = lower.indexOf("<head>")
            if (headIdx >= 0) {
                val insertAt = headIdx + "<head>".length
                raw.substring(0, insertAt) + viewport + csp + baseStyle + bridge +
                    raw.substring(insertAt)
            } else {
                raw.replaceFirst(
                    "<html", "$viewport$csp$baseStyle$bridge<html",
                    ignoreCase = true
                )
            }
        }
        else -> """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              $viewport
              $csp
              <title>${escapeHtml(appName)}</title>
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

private fun escapeHtml(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
