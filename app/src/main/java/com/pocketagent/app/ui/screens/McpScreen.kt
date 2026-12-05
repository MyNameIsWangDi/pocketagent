package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.mcp.McpCatalog
import com.pocketagent.app.mcp.McpCatalogEntry
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.EmbeddedWebView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McpScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val servers by viewModel.mcpServers.collectAsStateWithLifecycle()
    val probe by viewModel.mcpProbe.collectAsStateWithLifecycle()
    val catalog by viewModel.mcpCatalog.collectAsStateWithLifecycle()
    val auth by viewModel.mcpAuthState.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var installingEntry by remember { mutableStateOf<McpCatalogEntry?>(null) }

    // 浏览目录与 AI 模型配置完全解耦，进入页面即拉取
    LaunchedEffect(Unit) {
        if (catalog.fetchedAt == 0L) viewModel.refreshMcpCatalog()
    }

    val inAppUrl = auth.inAppAuthUrl
    if (!inAppUrl.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { viewModel.resetMcpAuth() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extra.cardElevated)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "应用内授权连接 ${auth.serverName.ifBlank { "MCP" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = auth.status ?: "登录后同意授权即可自动完成连接",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { viewModel.openExternalMcpOAuth(inAppUrl) }) {
                            Text("外部浏览器", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = { viewModel.resetMcpAuth() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "关闭")
                        }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                    Box(modifier = Modifier.weight(1f)) {
                        EmbeddedWebView(
                            url = inAppUrl,
                            html = null,
                            reloadToken = auth.serverId.toInt(),
                            onInterceptUri = { uri ->
                                val isMcpCallback = uri.scheme.equals("pocketagent", ignoreCase = true) &&
                                    uri.host.equals("mcp", ignoreCase = true) &&
                                    uri.path?.startsWith("/oauth") == true
                                if (isMcpCallback) {
                                    viewModel.handleMcpOAuthCallback(uri, auth.serverId)
                                    true
                                } else {
                                    false
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (installingEntry != null) {
        McpInstallSheet(
            entry = installingEntry!!,
            existing = servers.firstOrNull { it.catalogId == installingEntry!!.id },
            authStatus = if (auth.serverId != 0L) auth.status else null,
            busy = auth.waiting || (auth.status?.contains("正在") == true),
            onDismiss = {
                installingEntry = null
                viewModel.resetMcpAuth()
            },
            onOneTapConnect = { name, endpoint ->
                viewModel.connectMcpWithOAuth(
                    name = name,
                    endpoint = endpoint,
                    catalogId = installingEntry!!.id,
                    note = installingEntry!!.provider
                )
            },
            onInstallWithToken = { form ->
                viewModel.installMcpServer(
                    name = form.name,
                    endpoint = form.endpoint,
                    headersJson = form.headers,
                    catalogId = installingEntry!!.id,
                    note = installingEntry!!.provider,
                    authType = "token",
                    authHeaderMode = form.authHeaderMode,
                    transportMode = form.transportMode
                )
                installingEntry = null
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f)) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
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
                            Text("MCP 工具", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "浏览可下载服务器，支持令牌或浏览器授权",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshMcpCatalog() },
                            enabled = !catalog.loading
                        ) {
                            if (catalog.loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "刷新目录")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(extra.surfaceSoft)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        McpTab(
                            title = "可下载 (${catalog.entries.size})",
                            selected = tab == 0,
                            modifier = Modifier.weight(1f)
                        ) { tab = 0 }
                        McpTab(
                            title = "已安装 (${servers.size})",
                            selected = tab == 1,
                            modifier = Modifier.weight(1f)
                        ) { tab = 1 }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        }
    ) { innerPadding ->
        if (tab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .frostBackground(extra)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extra.thinkingBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp)) {
                            Icon(
                                Icons.Outlined.Hub,
                                contentDescription = null,
                                tint = extra.thinkingAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text(
                                    text = "浏览 MCP 服务器无需配置 AI 模型。安装后 Agent 会自动发现工具；" +
                                        "OAuth 类服务器通过浏览器授权，令牌类填入密钥即可。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (catalog.remoteCount > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "已从官方注册表加载 ${catalog.remoteCount} 个额外服务器",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.thinkingAccent
                                    )
                                }
                                catalog.error?.let { err ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "注册表不可用（已回退内置目录）：$err",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                items(catalog.entries, key = { it.id }) { entry ->
                    val installed = servers.any { it.catalogId == entry.id }
                    McpCatalogCard(
                        entry = entry,
                        installed = installed,
                        onClick = { installingEntry = entry }
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .frostBackground(extra)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (servers.isEmpty()) {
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
                                Text("尚未安装 MCP 服务器", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "切换到「可下载」选择 CloudBase、GitHub 等一键安装。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(servers, key = { it.id }) { server ->
                        InstalledMcpCard(
                            server = server,
                            probeLoading = probe.loading && probe.serverId == server.id,
                            probeMessage = if (probe.serverId == server.id) probe.message else null,
                            probeSuccess = if (probe.serverId == server.id) probe.success else null,
                            probeTools = if (probe.serverId == server.id) probe.toolNames else emptyList(),
                            authMessage = if (auth.serverId == server.id) auth.status else null,                            onToggle = { viewModel.toggleMcpServer(server, it) },
                            onProbe = { viewModel.probeMcpServer(server.id) },
                            onDelete = { viewModel.deleteMcpServer(server.id) },
                            onAuthorize = { viewModel.reauthorizeMcp(server.id) },
                            onDisconnect = { viewModel.disconnectMcpOAuth(server.id) }
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun McpTab(
    title: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) extra.cardElevated else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun McpCatalogCard(
    entry: McpCatalogEntry,
    installed: Boolean,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.accentGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Hub,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.provider,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (entry.authType == "oauth") {
                            Spacer(Modifier.width(6.dp))
                            Surface(shape = CircleShape, color = extra.thinkingBg) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = extra.thinkingAccent,
                                        modifier = Modifier.size(9.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "授权",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.thinkingAccent
                                    )
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (installed) Modifier.background(extra.successContainer)
                            else Modifier.background(extra.coralGradient)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (installed) Icons.Outlined.Refresh else Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            tint = if (installed) extra.toolAccent else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (installed) "配置" else "安装",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (installed) extra.toolAccent else Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (entry.endpoint.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = extra.surfaceSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.endpoint,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (entry.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.tags.forEach { tag ->
                        Surface(shape = CircleShape, color = extra.thinkingBg) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.thinkingAccent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledMcpCard(
    server: McpServerEntity,
    probeLoading: Boolean,
    probeMessage: String?,
    probeSuccess: Boolean?,
    probeTools: List<String>,
    authMessage: String?,
    onToggle: (Boolean) -> Unit,
    onProbe: () -> Unit,
    onDelete: () -> Unit,
    onAuthorize: () -> Unit,
    onDisconnect: () -> Unit
) {
    val extra = LocalPocketColors.current
    var toolDetail by remember(server.id) { mutableStateOf<String?>(null) }
    val isOAuth = server.authType == "oauth"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (server.enabled) Modifier.background(extra.accentGradient)
                            else Modifier.background(extra.surfaceSoft)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Extension,
                        contentDescription = null,
                        tint = if (server.enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = server.endpoint,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(checked = server.enabled, onCheckedChange = onToggle)
            }

            if (server.authType == "oauth" || server.authType == "token") {
                Spacer(Modifier.height(6.dp))
                Surface(shape = CircleShape, color = extra.surfaceSoft) {
                    Text(
                        text = if (isOAuth) "OAuth 授权" else "静态令牌",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            authMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = extra.thinkingBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.thinkingAccent,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (probeMessage != null) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = when (probeSuccess) {
                        true -> extra.successContainer
                        false -> MaterialTheme.colorScheme.errorContainer
                        null -> extra.surfaceSoft
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = probeMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (probeSuccess) {
                            true -> extra.toolAccent
                            false -> MaterialTheme.colorScheme.error
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (probeTools.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { toolDetail = probeTools.joinToString("\n") }
                        .background(extra.surfaceSoft)
                        .padding(9.dp)
                ) {
                    Text(
                        text = "工具：${probeTools.joinToString("、")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isOAuth) {
                    TextButton(onClick = onAuthorize) { Text("重新授权") }
                    TextButton(onClick = onDisconnect) {
                        Text("断开", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onProbe, enabled = !probeLoading) {
                    if (probeLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("连接中...")
                    } else {
                        Text("测试连接")
                    }
                }
                TextButton(onClick = onDelete) {
                    Text("移除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    toolDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = { toolDetail = null },
            title = { Text("${server.name} 可用工具") },
            text = {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            },
            confirmButton = {
                TextButton(onClick = { toolDetail = null }) { Text("关闭") }
            }
        )
    }
}

/** 安装表单数据。 */
data class McpTokenForm(
    val name: String,
    val endpoint: String,
    val headers: String,
    val authHeaderMode: String,
    val transportMode: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun McpInstallSheet(
    entry: McpCatalogEntry,
    existing: McpServerEntity?,
    authStatus: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onOneTapConnect: (name: String, endpoint: String) -> Unit,
    onInstallWithToken: (McpTokenForm) -> Unit
) {
    val extra = LocalPocketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name ?: entry.name) }
    var endpoint by remember { mutableStateOf(existing?.endpoint ?: entry.endpoint) }
    var showTokenForm by remember { mutableStateOf(existing?.authType == "token") }
    var token by remember { mutableStateOf("") }
    var authHeaderMode by remember {
        mutableStateOf(existing?.authHeaderMode ?: entry.authHeaderMode.ifBlank { "bearer" })
    }
    var transportMode by remember {
        mutableStateOf(existing?.transportMode ?: entry.transportMode.ifBlank { "auto" })
    }
    var headers by remember {
        mutableStateOf(
            existing?.headersJson?.takeIf { it != "{}" }
                ?: entry.headerTemplate.replace("{token}", "")
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "连接 ${entry.name}" else "配置 ${entry.name}",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = entry.authHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("显示名称") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text("MCP 端点 URL") },
                placeholder = { Text("https://example.com/mcp") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 一键连接（主路径）
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extra.thinkingBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = extra.thinkingAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "无需填写任何配置",
                            style = MaterialTheme.typography.labelLarge,
                            color = extra.thinkingAccent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "点击下方按钮后，应用会自动发现该服务器的授权方式并打开登录页。" +
                            "你在浏览器里登录并点「允许」，就会自动跳回应用完成连接。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            authStatus?.let { status ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extra.surfaceSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = { onOneTapConnect(name, endpoint) },
                enabled = name.isNotBlank() && endpoint.startsWith("http") && !busy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.coral,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (busy) "正在连接..." else "一键连接并授权")
            }

            TextButton(
                onClick = { showTokenForm = !showTokenForm },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (showTokenForm) "隐藏令牌方式" else "改用令牌 / API Key 方式",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            if (showTokenForm) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("访问令牌 / API Key") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // 认证头格式：腾讯云这类要求裸令牌
                Text(
                    "Authorization 头格式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("bearer" to "Bearer xxx", "raw" to "裸令牌", "none" to "不加").forEach { (key, label) ->
                        val selected = authHeaderMode == key
                        Surface(
                            shape = CircleShape,
                            color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extra.borderSoft
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { authHeaderMode = key }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (authHeaderMode == "raw") {
                    Text(
                        "腾讯云 CloudBase 等服务的 API Key 需要直接作为 Authorization 值。",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.thinkingAccent
                    )
                }

                // 传输方式
                Text(
                    "传输方式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("auto" to "自动", "streamable" to "Streamable", "sse" to "HTTP+SSE").forEach { (key, label) ->
                        val selected = transportMode == key
                        Surface(
                            shape = CircleShape,
                            color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extra.borderSoft
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { transportMode = key }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = headers,
                    onValueChange = { headers = it },
                    label = { Text("额外请求头 (JSON)") },
                    minLines = 2,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val resolved = if (token.isNotBlank() && authHeaderMode != "none") {
                            val value = if (authHeaderMode == "raw") token.trim() else "Bearer ${token.trim()}"
                            "{\"Authorization\":\"$value\"}"
                        } else {
                            headers.ifBlank { "{}" }
                        }
                        onInstallWithToken(
                            McpTokenForm(
                                name = name,
                                endpoint = endpoint,
                                headers = resolved,
                                authHeaderMode = authHeaderMode,
                                transportMode = transportMode
                            )
                        )
                    },
                    enabled = name.isNotBlank() && endpoint.startsWith("http"),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存令牌配置")
                }
            }

            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("取消")
            }
        }
    }
}
