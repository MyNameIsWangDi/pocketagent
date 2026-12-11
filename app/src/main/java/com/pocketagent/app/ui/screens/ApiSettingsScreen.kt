package com.pocketagent.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Icon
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
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.model.ApiPresets
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.DefaultApiConfig
import com.pocketagent.app.data.model.DefaultVoiceApiConfig
import com.pocketagent.app.data.model.VoiceConfig
import com.pocketagent.app.overlay.OverlayController
import com.pocketagent.app.ui.ConnectionUiState
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.OverlayToggleCard
import com.pocketagent.app.ui.components.StatusDashboardCard
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboardState.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val extra = LocalPocketColors.current

    var overlayEnabled by remember { mutableStateOf(false) }
    val overlayPermission = remember { OverlayController.canDrawOverlays(context) }

    val overlayLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { overlayEnabled = OverlayController.canDrawOverlays(context) }

    val defaultProfile = remember(profiles, activeProfile) {
        activeProfile ?: profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()
    }
    LaunchedEffect(defaultProfile) { viewModel.refreshDashboard(defaultProfile) }

    var editingProfile by remember { mutableStateOf<ApiProfile?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var savingProfile by remember { mutableStateOf(false) }

    if (showEditor) {
        ApiProfileEditorSheet(
            initial = editingProfile,
            connectionState = connectionState,
            saving = savingProfile,
            onDismiss = {
                showEditor = false
                savingProfile = false
                viewModel.resetConnectionState()
            },
            onTestConnection = { viewModel.testApiConnection(it) },
            onFetchModels = { url, key -> viewModel.fetchAvailableModels(url, key) },
            onSave = { profile ->
                if (!savingProfile) {
                    savingProfile = true
                    viewModel.saveApiProfile(
                        profile,
                        onSaved = {
                            savingProfile = false
                            showEditor = false
                            viewModel.resetConnectionState()
                        },
                        onFailed = { savingProfile = false }
                    )
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                modifier = Modifier.fillMaxWidth()
            ) {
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
                        Column {
                            Text(
                                text = "API 与系统设置",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "配置模型密钥、测试连通性与无障碍权限",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = extra.borderSubtle.copy(alpha = 0.6f))
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProfile = null
                    viewModel.resetConnectionState()
                    showEditor = true
                },
                containerColor = extra.coral,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "添加 API 配置")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ConcurrencyLimitCard(
                    limit = viewModel.concurrencyLimit.collectAsStateWithLifecycle().value,
                    runningCount = viewModel.runningConversationIds
                        .collectAsStateWithLifecycle().value.size,
                    onChange = { viewModel.setConcurrencyLimit(it) }
                )
            }

            item {
                StatusDashboardCard(
                    state = dashboard,
                    onRefresh = { viewModel.checkApiHealth(defaultProfile) }
                )
            }

            item {
                VoiceSettingsCard(
                    config = viewModel.voiceConfig.collectAsStateWithLifecycle().value,
                    onSave = { viewModel.saveVoiceConfig(it) },
                    onReset = { viewModel.resetVoiceConfig() }
                )
            }

            item {
                OverlayToggleCard(
                    overlayEnabled = overlayEnabled,
                    hasPermission = OverlayController.canDrawOverlays(context),
                    onToggle = { enabled ->
                        overlayEnabled = enabled
                        if (enabled) {
                            OverlayController.start(context)
                            viewModel.refreshDashboard(defaultProfile)
                        } else {
                            OverlayController.stop(context)
                        }
                    },
                    onRequestPermission = {
                        overlayLauncher.launch(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(
                        1.dp,
                        if (accessibilityConnected) extra.success.copy(alpha = 0.4f) else extra.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (accessibilityConnected) extra.successContainer else extra.warningContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.AccessibilityNew,
                                    contentDescription = null,
                                    tint = if (accessibilityConnected) extra.success else extra.warning
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "手机自动化无障碍",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (accessibilityConnected) extra.successContainer else extra.warningContainer
                                    ) {
                                        Text(
                                            text = if (accessibilityConnected) "已连接" else "未开启",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (accessibilityConnected) extra.success else extra.warning,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "用于读取前台屏幕并执行点击、输入、滑动等自动化操作。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        OutlinedButton(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        ) {
                            Text(if (accessibilityConnected) "管理" else "去开启")
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "模型 API 配置 (${profiles.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (profiles.any { it.apiKey.isBlank() }) {
                                    "留空 Key = 云端默认；填写后 Keystore 加密并优先直连"
                                } else {
                                    "API Key 经 Android Keystore 本地加密保存"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (profiles.isEmpty()) {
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
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("还没有添加 API 配置", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "支持 DeepSeek、OpenAI、通义千问、硅基流动及任意 OpenAI 兼容接口。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                shape = RoundedCornerShape(50),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = extra.coral,
                                    contentColor = Color.White
                                ),
                                onClick = {
                                    editingProfile = null
                                    viewModel.resetConnectionState()
                                    showEditor = true
                                }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("添加第一条 API 配置")
                            }
                        }
                    }
                }
            } else {
                items(profiles, key = { it.id }) { prof ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = extra.cardElevated,
                        border = BorderStroke(
                            width = if (prof.isDefault) 1.5.dp else 1.dp,
                            color = if (prof.isDefault) MaterialTheme.colorScheme.primary else extra.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (prof.isDefault) extra.accentGradient
                                                else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceVariant)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = prof.name.take(1).uppercase(),
                                            color = if (prof.isDefault) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = prof.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (prof.isDefault) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "默认",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = prof.model,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Row {
                                    IconButton(onClick = {
                                        editingProfile = prof
                                        viewModel.resetConnectionState()
                                        showEditor = true
                                    }) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "编辑",
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteProfile(prof.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除",
                                            modifier = Modifier.size(19.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = extra.borderSubtle.copy(alpha = 0.6f))
                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = prof.baseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (prof.apiKey.isBlank()) "云端默认" else prof.maskedApiKey(),
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (prof.supportsToolCalling) extra.toolBg else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (prof.supportsToolCalling) "工具调用" else "纯对话",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (prof.supportsToolCalling) extra.toolAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (!prof.isDefault) {
                                    TextButton(onClick = { viewModel.setDefaultProfile(prof.id) }) {
                                        Text("设为默认")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/** 并行对话上限：0 = 无上限。 */
@Composable
private fun ConcurrencyLimitCard(
    limit: Int,
    runningCount: Int,
    onChange: (Int) -> Unit
) {
    val extra = LocalPocketColors.current
    val options = listOf(0, 1, 2, 3, 5)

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
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.thinkingBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "并行对话上限",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (limit == 0) "不限制，可同时进行多个对话" else "最多同时进行 $limit 个对话",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (runningCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extra.successContainer
                    ) {
                        Text(
                            text = "运行中 $runningCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = extra.success,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { opt ->
                    val selected = limit == opt
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else extra.surfaceSoft
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else extra.borderSubtle,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onChange(opt) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (opt == 0) "不限" else "$opt",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "同一对话连发消息时会自动排队，不受此上限影响。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApiProfileEditorSheet(
    initial: ApiProfile?,
    connectionState: ConnectionUiState,
    saving: Boolean,
    onDismiss: () -> Unit,
    onTestConnection: (ApiProfile) -> Unit,
    onFetchModels: (String, String) -> Unit,
    onSave: (ApiProfile) -> Unit
) {
    val extra = LocalPocketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(initial?.name ?: ApiPresets.list.first().name) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: ApiPresets.list.first().baseUrl) }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: ApiPresets.list.first().defaultModel) }
    var temperature by remember { mutableFloatStateOf(initial?.temperature ?: 0.7f) }
    var maxTokensText by remember { mutableStateOf((initial?.maxTokens ?: 8192).toString()) }
    var supportsToolCalling by remember { mutableStateOf(initial?.supportsToolCalling ?: true) }
    var isDefault by remember { mutableStateOf(initial?.isDefault ?: (initial == null)) }
    var showKey by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }

    fun buildDraft() = ApiProfile(
        id = initial?.id ?: 0,
        name = name.ifBlank { "自定义 API" },
        baseUrl = baseUrl.trim(),
        apiKey = apiKey.trim(),
        model = model.trim(),
        temperature = temperature,
        maxTokens = maxTokensText.toIntOrNull() ?: 4096,
        supportsToolCalling = supportsToolCalling,
        isDefault = isDefault,
        createdAt = initial?.createdAt ?: System.currentTimeMillis()
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "添加 API 配置" else "编辑 API 配置",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "一键套用常见接口预设",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ApiPresets.list.forEach { preset ->
                    val selected = baseUrl == preset.baseUrl && preset.defaultModel.isNotEmpty()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else extra.cardElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else extra.borderSubtle
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                name = preset.name
                                baseUrl = preset.baseUrl
                                if (preset.defaultModel.isNotEmpty()) {
                                    model = preset.defaultModel
                                }
                                supportsToolCalling = preset.supportsTools
                                if (preset.defaultMaxTokens != null) {
                                    maxTokensText = preset.defaultMaxTokens.toString()
                                }
                                // 自建中继不校验 Key，填个占位值避免被当成「走云端网关」。
                                if (preset.keyless) {
                                    apiKey = DefaultApiConfig.RELAY_PLACEHOLDER_KEY
                                }
                            }
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("配置名称") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL (OpenAI 兼容地址)") },
                placeholder = { Text("https://api.deepseek.com/v1") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                placeholder = { Text("留空使用云端默认，或填写 sk-...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                supportingText = {
                    Text(
                        if (apiKey == DefaultApiConfig.RELAY_PLACEHOLDER_KEY) {
                            "自建中继不做鉴权，这里已自动填好占位值，不用改。"
                        } else {
                            "留空 = 使用已登录账号的云端默认模型；填写 = 用你的 Key 直连，" +
                                "Key 只加密保存在本机。"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "显示/隐藏密钥"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("模型名称 (Model)") },
                    placeholder = { Text("deepseek-chat / gpt-4o-mini") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (connectionState.isFetchingModels) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(
                                enabled = apiKey.isNotBlank(),
                                onClick = {
                                    onFetchModels(baseUrl.trim(), apiKey.trim())
                                    showModelPicker = true
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.CloudDownload,
                                    contentDescription = if (apiKey.isBlank()) {
                                        "云端默认模型由服务端管理"
                                    } else {
                                        "拉取模型列表"
                                    },
                                    tint = if (apiKey.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = showModelPicker && connectionState.fetchedModels.isNotEmpty(),
                    onDismissRequest = { showModelPicker = false }
                ) {
                    connectionState.fetchedModels.take(30).forEach { modelId ->
                        DropdownMenuItem(
                            text = { Text(modelId) },
                            onClick = {
                                model = modelId
                                showModelPicker = false
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, extra.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("采样温度 (Temperature)", style = MaterialTheme.typography.labelLarge)
                        Text(
                            String.format(Locale.US, "%.2f", temperature),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        valueRange = 0f..1.5f
                    )

                    OutlinedTextField(
                        value = maxTokensText,
                        onValueChange = { maxTokensText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Max Tokens") },
                        singleLine = true,
                        supportingText = {
                            Text(
                                "单次回复上限。推理模型思考也占额度，" +
                                    "太小会出现「思考到一半就断」。建议 8192 以上。",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("支持 Function Calling 工具调用", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = supportsToolCalling, onCheckedChange = { supportsToolCalling = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("设为默认 API 配置", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                    }
                }
            }

            OutlinedButton(
                onClick = { onTestConnection(buildDraft()) },
                enabled = !connectionState.isTesting &&
                    (apiKey.isBlank() || (baseUrl.isNotBlank() && model.isNotBlank())),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (connectionState.isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("正在验证连通性...")
                } else {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("测试 API 连接")
                }
            }

            connectionState.testMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (connectionState.isSuccess) extra.successContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (connectionState.isSuccess) extra.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("取消")
                }
                Button(
                    onClick = { onSave(buildDraft()) },
                    enabled = !saving &&
                        (apiKey.isBlank() || (baseUrl.isNotBlank() && model.isNotBlank())),
                    shape = RoundedCornerShape(50),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (saving) "保存中…" else "保存配置")
                }
            }
        }
    }
}

@Composable
private fun VoiceSettingsCard(
    config: VoiceConfig,
    onSave: (VoiceConfig) -> Unit,
    onReset: () -> Unit
) {
    val extra = LocalPocketColors.current
    var expanded by remember { mutableStateOf(false) }
    var endpoint by remember(config.endpoint) { mutableStateOf(config.endpoint) }
    var apiKey by remember(config.apiKey) { mutableStateOf(config.apiKey) }
    var showKey by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(extra.surfaceSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "语音识别引擎",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when {
                                !config.useTeleAi -> "系统本地语音识别"
                                config.apiKey.isBlank() -> "未配置天翼密钥 · 将使用系统识别"
                                else -> "天翼 AI 短语音识别 · ${config.maskedKey()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = config.useTeleAi,
                    onCheckedChange = { enabled ->
                        onSave(config.copy(useTeleAi = enabled))
                    }
                )
            }

            if (config.useTeleAi) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "短语音识别 · 单次上传 · 最长 60 秒",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(if (expanded) "收起配置" else "编辑天翼密钥")
                    }
                }
            }

            if (config.useTeleAi && expanded) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = extra.borderSubtle)
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("ASR 接口地址") },
                    placeholder = { Text(DefaultVoiceApiConfig.ENDPOINT) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("天翼 AI 语音 API Key") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showKey) "隐藏密钥" else "显示密钥"
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "提示：短语音接口按次计费；识别失败不会自动重试，未检测到人声时不会上传。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onReset()
                            expanded = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("恢复默认")
                    }
                    Button(
                        onClick = {
                            onSave(
                                config.copy(
                                    endpoint = endpoint.trim().ifBlank { DefaultVoiceApiConfig.ENDPOINT },
                                    apiKey = apiKey.trim(),
                                    model = config.model
                                )
                            )
                            expanded = false
                        },
                        enabled = apiKey.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保存语音配置")
                    }
                }
            }
        }
    }
}
