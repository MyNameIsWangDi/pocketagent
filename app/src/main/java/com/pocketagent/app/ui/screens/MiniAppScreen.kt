package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.AiViewRenderer
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 我的小程序。
 *
 * 未打开：列表（含 AI 模块入口，二者已合并）。
 * 打开后：全屏沉浸 —— 只有小程序自己的界面，右上角留一个微信式胶囊（··· / ⊙），
 * 其余系统栏、标题栏全部隐藏。
 */
@Composable
fun MiniAppScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onAskAi: () -> Unit,
    initialAppId: Long = 0L
) {
    val extra = LocalPocketColors.current
    val apps by viewModel.miniApps.collectAsStateWithLifecycle()
    val viewState by viewModel.miniAppView.collectAsStateWithLifecycle()

    var opened by remember { mutableStateOf<MiniAppEntity?>(null) }
    var showCode by remember { mutableStateOf(false) }
    var runNonce by remember { mutableStateOf(0) }

    if (opened != null) {
        // ---------------- 沉浸式运行态
        Box(
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
        ) {
            val isWeb = opened?.mode == "web"
            if (isWeb) {
                // 网页模式：整屏 WebView，页面自己负责一切
                androidx.compose.runtime.key(opened?.id, runNonce) {
                    WebMiniApp(
                        html = opened?.code.orEmpty(),
                        appName = opened?.name.orEmpty(),
                        appId = opened?.id ?: 0L,
                        snapshotJson = viewState.webSnapshot,
                        onSnapshot = { json ->
                            val id = opened?.id ?: 0L
                            if (id > 0L) viewModel.backupWebMiniAppData(id, json)
                        },
                        modifier = Modifier.fillMaxSize(),
                        onHostAction = { type, payload ->
                        when (type) {
                            "notify" -> viewModel.showNotice(payload)
                            "copy" -> {
                                val cm = android.content.Context.CLIPBOARD_SERVICE
                                val cb = viewModel.getApplication<android.app.Application>()
                                    .getSystemService(cm) as? android.content.ClipboardManager
                                cb?.setPrimaryClip(
                                    android.content.ClipData.newPlainText("mini_app", payload)
                                )
                                viewModel.showNotice("已复制")
                            }
                            "vibrate" -> viewModel.vibrateShort()
                            "share" -> viewModel.shareText(payload)
                            "openUrl" -> viewModel.openUrl(payload)
                        }
                    }
                )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                if (showCode) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E222D),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 12.dp)
                            .height(180.dp)
                    ) {
                        Text(
                            text = opened?.code.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }

                when {
                    // 顺序很重要：已有界面时优先渲染界面，只有首次打开/重试无内容时才显示加载态，
                    // 否则点一次按钮就会整屏闪成「正在渲染…」。
                    viewState.node != null -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp, top = 56.dp, bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            // key 固定，避免每次重渲染都重建整棵子树造成闪烁/滚动位置丢失
                            androidx.compose.runtime.key(opened?.id) {
                                if (opened?.mode == "wechat") {
                                    com.pocketagent.app.ui.components.WeChatMiniAppTheme {
                                        AiViewRenderer(
                                            root = viewState.node!!,
                                            onAction = { action ->
                                                viewModel.dispatchMiniAppAction(action)
                                            }
                                        )
                                    }
                                } else {
                                    AiViewRenderer(
                                        root = viewState.node!!,
                                        onAction = { action ->
                                            viewModel.dispatchMiniAppAction(action)
                                        }
                                    )
                                }
                            }
                        }
                        if (viewState.logs.isNotEmpty()) {
                            item {
                                Text(
                                    text = "日志：" + viewState.logs.joinToString(" | "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    viewState.error != null -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "小程序运行出错",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = viewState.error.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .heightIn(max = 160.dp)
                                        .verticalScroll(rememberScrollState())
                                )
                                if (viewState.failedAction.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "触发动作：${viewState.failedAction}" +
                                            viewState.failedPayload.takeIf { it.isNotBlank() }
                                                ?.let { "（$it）" }.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.requestMiniAppFix() },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Outlined.AutoFixHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("让 AI 修复")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val cur = opened
                                            if (cur != null) viewModel.openMiniApp(cur)
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("重试")
                                    }
                                }
                                Text(
                                    text = "修复会把错误信息与代码一起发给 AI，改完会自动自测。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }

                    viewState.loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在渲染…", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    else -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "尚未渲染",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            }

            // ---------------- 右上角微信式胶囊（唯一保留的宿主 UI）
            WeChatCapsule(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 12.dp),
                onMore = { showCode = !showCode },
                onRerun = {
                    val cur = opened
                    if (cur != null) {
                        if (cur.mode == "web") runNonce++ else viewModel.openMiniApp(cur)
                    }
                },
                onClose = { opened = null }
            )
        }
    } else {
        // ---------------- 列表态
        Column(
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
        ) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extra.glassFill,
                    border = BorderStroke(1.dp, extra.glassBorder),
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("我的小程序", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "AI 生成的完整界面，点开即用",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = extra.thinkingBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = extra.thinkingAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "让 AI 给你做一个小程序",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extra.thinkingAccent
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "说「给我做一个小程序：番茄钟，有开始/暂停按钮和倒计时」这类需求，" +
                                    "AI 会写出带状态、能交互的完整界面。按钮点击在本机即时响应，不需要联网。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onAskAi,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extra.coral,
                                        contentColor = Color.White
                                    )
                                ) { Text("去和 AI 说") }
                            }
                        }
                    }
                }

                if (apps.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("还没有小程序", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "对 Agent 描述你的需求，它会直接写出来。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(apps, key = { it.id }) { app ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { opened = app }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(extra.accentGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(app.emoji, fontSize = 20.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = app.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        // 模式标签：内置 / 网页 / 原生
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = when {
                                                app.builtIn -> extra.successContainer
                                                app.mode == "web" -> extra.coralSoft
                                                else -> extra.thinkingBg
                                            }
                                        ) {
                                            Text(
                                                text = when {
                                                    app.builtIn -> "内置 · 只读"
                                                    app.mode == "web" -> "网页"
                                                    else -> "原生"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    app.builtIn -> extra.success
                                                    app.mode == "web" -> extra.coral
                                                    else -> extra.thinkingAccent
                                                },
                                                modifier = Modifier.padding(
                                                    horizontal = 5.dp, vertical = 1.dp
                                                )
                                            )
                                        }
                                    }
                                    Text(
                                        text = app.description.ifBlank { "点击打开" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!app.builtIn) {
                                    IconButton(onClick = { viewModel.deleteMiniApp(app.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    LaunchedEffect(opened?.id) {
        opened?.let { viewModel.openMiniApp(it) }
    }

    LaunchedEffect(initialAppId, apps) {
        if (initialAppId > 0 && opened == null) {
            apps.firstOrNull { it.id == initialAppId }?.let { opened = it }
        }
    }
}

/**
 * 微信式胶囊：一个圆角胶囊，内含 `···` 与 `⊙` 两个按钮。
 * 这是小程序运行时唯一保留的宿主 UI。
 */
@Composable
private fun WeChatCapsule(
    modifier: Modifier = Modifier,
    onMore: () -> Unit,
    onRerun: () -> Unit,
    onClose: () -> Unit
) {
    val extra = LocalPocketColors.current
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
            modifier = Modifier.height(32.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable { showMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.MoreHoriz,
                        contentDescription = "更多",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                // 分隔线
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(Color.White.copy(alpha = 0.3f))
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.RadioButtonChecked,
                        contentDescription = "退出",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = extra.glassFillStrong,
            border = BorderStroke(1.dp, extra.glassBorder),
            shadowElevation = 8.dp
        ) {
            DropdownMenuItem(
                text = { Text("查看代码", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(Icons.Outlined.Extension, null, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    showMenu = false
                    onMore()
                }
            )
            DropdownMenuItem(
                text = { Text("重新运行", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    showMenu = false
                    onRerun()
                }
            )
        }
    }
}
