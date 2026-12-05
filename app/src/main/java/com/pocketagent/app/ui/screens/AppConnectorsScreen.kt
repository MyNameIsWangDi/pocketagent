package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.AppConnectorEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.EmbeddedWebView
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 连接应用（开放平台 OAuth）。
 *
 * 抖音需要用户在开放平台控制台创建应用，把 client_key / client_secret /
 * 回调地址填进来，再点「连接」走 OAuth 授权，授权后 AI 才能读数据。
 */
@Composable
fun AppConnectorsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val connectors by viewModel.appConnectors.collectAsStateWithLifecycle()
    val busyId by viewModel.connectorBusyId.collectAsStateWithLifecycle()
    val statusText by viewModel.connectorStatus.collectAsStateWithLifecycle()
    val authorizedIds by viewModel.authorizedConnectorIds.collectAsStateWithLifecycle()
    val authUrl by viewModel.connectorAuthUrl.collectAsStateWithLifecycle()

    var configuring by remember { mutableStateOf<AppConnectorEntity?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshConnectorAuthStates() }

    if (configuring != null) {
        ConnectorConfigDialog(
            connector = configuring!!,
            onDismiss = { configuring = null },
            onSave = { key, secret, scopes, redirect ->
                viewModel.saveConnectorConfig(configuring!!.id, key, secret, scopes, redirect) {
                    configuring = null
                }
            }
        )
    }

    // App 内 OAuth 授权页（拦截 pocketagent://connector/oauth 回调）
    if (!authUrl.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { viewModel.closeConnectorAuth() },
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
                                text = "抖音 · 授权登录",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = statusText ?: "登录并同意授权后会自动完成连接",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { viewModel.closeConnectorAuth() }) {
                            Text("取消")
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        EmbeddedWebView(
                            url = authUrl,
                            html = null,
                            reloadToken = 0,
                            onInterceptUri = { uri ->
                                val isCallback = uri.scheme.equals("pocketagent", true) &&
                                    uri.host.equals("connector", true) &&
                                    uri.path?.startsWith("/oauth") == true
                                if (isCallback) {
                                    viewModel.handleConnectorOAuthCallback(uri)
                                    true
                                } else false
                            }
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
    ) {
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
                Text("连接应用", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "开放平台 OAuth 授权后，AI 可读取官方 API 数据",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            statusText?.takeIf { it.isNotBlank() }?.let { msg ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extra.thinkingBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = extra.thinkingAccent,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            items(connectors, key = { it.id }) { c ->
                ConnectorCard(
                    connector = c,
                    busy = busyId == c.id,
                    authorized = c.id in authorizedIds,
                    configured = viewModel.isConnectorInstalled(c),
                    onToggle = { viewModel.setConnectorEnabled(c.id, it) },
                    onConfigure = { configuring = c },
                    onConnect = { viewModel.startConnectorOAuth(c.id) },
                    onDisconnect = { viewModel.disconnectConnector(c.id) }
                )
            }
        }
    }
}

@Composable
private fun ConnectorCard(
    connector: AppConnectorEntity,
    busy: Boolean,
    authorized: Boolean,
    configured: Boolean,
    onToggle: (Boolean) -> Unit,
    onConfigure: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.accentGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Text(connector.emoji, fontSize = 20.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = connector.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (connector.builtIn) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = extra.success,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (authorized) Icons.Outlined.CheckCircle else Icons.Outlined.LinkOff,
                            contentDescription = null,
                            tint = if (authorized) extra.success
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = buildString {
                                append(if (authorized) "已授权" else "未授权")
                                if (!configured) append(" · 未配置 client_key")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (configured) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
                Switch(checked = connector.enabled, onCheckedChange = onToggle)
            }

            if (connector.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = connector.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (connector.clientKey.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "client_key：${connector.clientKey}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onConfigure,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (configured) "修改配置" else "填写配置", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onConnect,
                    enabled = connector.enabled && configured && !busy,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Link,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (authorized) "重新授权" else "连接授权")
                    }
                }
            }

            if (authorized) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
                    Text("断开授权", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ConnectorConfigDialog(
    connector: AppConnectorEntity,
    onDismiss: () -> Unit,
    onSave: (clientKey: String, clientSecret: String, scopes: String, redirect: String) -> Unit
) {
    var clientKey by remember { mutableStateOf(connector.clientKey) }
    var clientSecret by remember { mutableStateOf("") }
    var scopes by remember { mutableStateOf(connector.scopes) }
    var redirect by remember { mutableStateOf(connector.redirectUri) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${connector.name} · 开放平台配置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "在抖音开放平台创建应用后，把 client_key、client_secret 填进来；" +
                        "回调地址必须与后台登记的完全一致。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = clientKey,
                    onValueChange = { clientKey = it },
                    label = { Text("client_key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    label = { Text("client_secret（留空则不修改）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scopes,
                    onValueChange = { scopes = it },
                    label = { Text("权限范围（逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = redirect,
                    onValueChange = { redirect = it },
                    label = { Text("回调地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = clientKey.isNotBlank(),
                onClick = { onSave(clientKey, clientSecret, scopes, redirect) }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
