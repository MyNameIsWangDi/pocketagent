package com.pocketagent.app.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DismissibleNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.script.MiniAppTemplates
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.ToolCallRecord
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.AgentStep
import com.pocketagent.app.ui.components.AgentTimeline
import com.pocketagent.app.ui.components.DrawerConversationRow
import com.pocketagent.app.ui.components.DrawerEntry
import com.pocketagent.app.ui.components.DrawerSectionHeader
import com.pocketagent.app.ui.components.MessageActionSheetContent
import com.pocketagent.app.ui.components.RealBlurBackdrop
import com.pocketagent.app.ui.components.RealBlurPanel
import com.pocketagent.app.ui.components.RichCard
import com.pocketagent.app.ui.components.StepKind
import com.pocketagent.app.ui.components.TokenUsageBar
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val markdownJson = Json { ignoreUnknownKeys = true }

/** 把消息列表归并为「用户消息 + Agent 回合（步骤时间线 + 卡片 + 回复）」。 */
private sealed class ChatRow {
    data class UserRow(val message: MessageEntity) : ChatRow()
    data class AssistantRow(
        val message: MessageEntity,
        val steps: List<AgentStep>,
        val cards: List<CardPayload>,
        /** 同组变体总数与当前序号（1-based），用于 < 2/3 > 切换 */
        val variantCount: Int = 1,
        val variantIndex: Int = 1,
        val variantIds: List<Long> = emptyList()
    ) : ChatRow()
}

private fun buildChatRows(messages: List<MessageEntity>): List<ChatRow> {
    val rows = mutableListOf<ChatRow>()
    var pendingSteps = mutableListOf<AgentStep>()
    var pendingCards = mutableListOf<CardPayload>()

    // 先按变体组归并，找出每组当前激活的那一条
    val groupMembers = messages
        .filter { it.role == "assistant" && it.variantGroupId > 0 }
        .groupBy { it.variantGroupId }

    messages.forEach { msg ->
        when (msg.role) {
            "user" -> {
                pendingSteps = mutableListOf()
                pendingCards = mutableListOf()
                rows.add(ChatRow.UserRow(msg))
            }
            "assistant" -> {
                // 同一变体组只渲染激活的那条
                if (msg.variantGroupId > 0 && !msg.isActive) return@forEach

                val calls = msg.toolCallsJson?.let { raw ->
                    runCatching { markdownJson.decodeFromString<List<ToolCallRecord>>(raw) }.getOrNull()
                }.orEmpty()

                val steps = mutableListOf<AgentStep>()
                if (!msg.reasoningContent.isNullOrBlank()) {
                    steps.add(
                        AgentStep(
                            kind = StepKind.THINKING,
                            title = "深度思考",
                            detail = msg.reasoningContent
                        )
                    )
                }
                calls.forEach { call ->
                    steps.add(
                        AgentStep(
                            kind = StepKind.PLAN,
                            title = "规划 ${call.name}",
                            detail = call.argumentsJson
                        )
                    )
                }
                steps.addAll(pendingSteps)

                val members = if (msg.variantGroupId > 0) {
                    groupMembers[msg.variantGroupId].orEmpty()
                } else {
                    emptyList()
                }
                val index = members.indexOfFirst { it.id == msg.id } + 1

                rows.add(
                    ChatRow.AssistantRow(
                        message = msg,
                        steps = steps,
                        cards = pendingCards,
                        variantCount = members.size.coerceAtLeast(1),
                        variantIndex = index.coerceAtLeast(1),
                        variantIds = members.map { it.id }
                    )
                )
                pendingSteps = mutableListOf()
                pendingCards = mutableListOf()
            }
            "tool" -> {
                val content = msg.content
                val failed = content.startsWith("错误") ||
                    content.startsWith("工具执行异常") ||
                    content.startsWith("工具返回错误")

                pendingSteps.add(
                    AgentStep(
                        kind = StepKind.TOOL,
                        title = "执行 ${msg.toolName ?: "工具"}",
                        detail = content
                    )
                )
                // 校验阶段：紧跟在执行之后，明确标出成功/失败
                pendingSteps.add(
                    AgentStep(
                        kind = if (failed) StepKind.THINKING else StepKind.REFLECT,
                        title = if (failed) "校验：${msg.toolName ?: "工具"} 失败"
                        else "校验：${msg.toolName ?: "工具"} 成功",
                        detail = content.take(120)
                    )
                )
                msg.cardJson?.let { raw ->
                    runCatching { markdownJson.decodeFromString<CardPayload>(raw) }
                        .getOrNull()
                        ?.let { pendingCards.add(it) }
                }
            }
        }
    }
    return rows
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onOpenApiSettings: () -> Unit,
    onOpenRolesAndNotes: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenMcp: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenTrip: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenMiniApps: () -> Unit,
    onOpenMiniApp: (Long) -> Unit = { onOpenMiniApps() },
    onOpenReminders: () -> Unit
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val roles by viewModel.roles.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val runState by viewModel.runState.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()
    val quots by viewModel.quotas.collectAsStateWithLifecycle()
    val usageOverview by viewModel.usageOverview.collectAsStateWithLifecycle()
    val currentQuotaTotal = remember(quots, activeProfile) {
        quots.firstOrNull { it.profileId == activeProfile?.id }?.totalQuota ?: 0L
    }

    LaunchedEffect(Unit) { viewModel.refreshUsage() }

    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceResult by viewModel.voiceResult.collectAsStateWithLifecycle()
    val customTools by viewModel.customTools.collectAsStateWithLifecycle()
    val customToolCount = customTools.count { it.enabled }
    val mcpServers by viewModel.mcpServers.collectAsStateWithLifecycle()
    val mcpServerCount = mcpServers.count { it.enabled }

    val extra = LocalPocketColors.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var inputText by remember { mutableStateOf("") }
    var showProfileMenu by remember { mutableStateOf(false) }
    var showRoleMenu by remember { mutableStateOf(false) }
    var showRoleCard by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    // 模型卡片：点击「模型」向上展开
    var showModelCard by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    // AI 创作入口（造小程序 / 造模块 / 旅行 / 工具…）
    var showCreatorSheet by remember { mutableStateOf(false) }
    var showGridSheet by remember { mutableStateOf(false) }
    var showMiniAppSheet by remember { mutableStateOf(false) }
    val inputFocus = remember { FocusRequester() }
    val miniAppList by viewModel.miniApps.collectAsStateWithLifecycle()

    if (showCreatorSheet) {
        CreatorSheet(
            onDismiss = { showCreatorSheet = false },
            onPick = { prefix ->
                showCreatorSheet = false
                inputText = prefix
            },
            onBuildMiniApp = { name, emoji, fields, kind, webMode ->
                showCreatorSheet = false
                viewModel.createMiniAppFromTemplate(
                    name, emoji, fields, kind, webMode
                ) { newId ->
                    showMiniAppSheet = false
                    onOpenMiniApp(newId)
                }
            }
        )
    }

    if (showGridSheet) {
        FunctionGridSheet(
            onDismiss = { showGridSheet = false },
            entries = listOf(
                GridEntry("✨", "AI 创作") { showCreatorSheet = true },
                GridEntry("🧩", "我的小程序") { showMiniAppSheet = true },
                GridEntry("📈", "用量统计", onOpenUsage),
                GridEntry("🔌", "MCP 工具", onOpenMcp),
                GridEntry("🧰", "工作台", onOpenWorkbench),
                GridEntry("📝", "角色备忘", onOpenRolesAndNotes),
                GridEntry("🔑", "API 配置", onOpenApiSettings),
                GridEntry("💬", "新对话") { viewModel.createNewConversation() }
            )
        )
    }

    if (showMiniAppSheet) {
        MiniAppGridSheet(
            apps = miniAppList,
            onDismiss = { showMiniAppSheet = false },
            onOpenApp = { app ->
                showMiniAppSheet = false
                onOpenMiniApp(app.id)
            },
            onCreate = {
                showMiniAppSheet = false
                inputText = "给我做一个小程序："
                inputFocus.requestFocus()
            },
            onOpenAll = {
                showMiniAppSheet = false
                onOpenMiniApps()
            },
            onDeleteApp = { app -> viewModel.deleteMiniApp(app.id) }
        )
    }
    val expertMode by viewModel.expertMode.collectAsStateWithLifecycle()
    val allowDevice by viewModel.expertAllowDevice.collectAsStateWithLifecycle()
    val expertMaxSteps by viewModel.expertMaxSteps.collectAsStateWithLifecycle()

    var actionTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showPinnedMenu by remember { mutableStateOf(false) }
    var showRecentMenu by remember { mutableStateOf(false) }
    val visibleConversations = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) conversations
        else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    // 麦克风权限
    val micPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceInput()
        else android.widget.Toast.makeText(context, "需要麦克风权限才能语音输入", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun startVoiceWithPermission() {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.startVoiceInput()
        else micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
    }

    // 识别结果写入输入框
    LaunchedEffect(voiceResult) {
        val text = voiceResult
        if (!text.isNullOrBlank()) {
            inputText = if (inputText.isBlank()) text else "$inputText $text"
            viewModel.consumeVoiceResult()
        }
    }

    // 识别错误提示
    LaunchedEffect(voiceState.error) {
        voiceState.error?.let { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    var editingMessage by remember { mutableStateOf<MessageEntity?>(null) }
    val actionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val rows = remember(messages) { buildChatRows(messages) }

    // 是否停在底部：只有用户本来就在底部时才自动跟随，避免打断向上翻阅
    val atBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = layoutInfo.totalItemsCount
            total == 0 || lastVisible >= total - 2
        }
    }
    var forceScrollTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiNotice) {
        uiNotice?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearNotice()
        }
    }

    // 切换会话：直接落到最新一条
    LaunchedEffect(activeConversation?.id) {
        if (rows.isNotEmpty()) {
            runCatching { listState.scrollToItem(rows.size - 1) }
        }
    }

    // 新消息 / 流式增量：仅在底部时跟随
    LaunchedEffect(rows.size, runState.streamingContent, runState.streamingReasoning, forceScrollTick) {
        val total = rows.size + if (runState.isRunning) 1 else 0
        if (total > 0 && (atBottom || forceScrollTick > 0)) {
            runCatching { listState.scrollToItem(total - 1) }
        }
    }

    actionTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            sheetState = actionSheetState,
            containerColor = extra.cardElevated
        ) {
            MessageActionSheetContent(
                canCopy = target.content.isNotBlank(),
                canRegenerate = target.role == "assistant" && !runState.isRunning,
                canEdit = target.role == "user" && !runState.isRunning,
                onCopy = {
                    clipboard.setText(AnnotatedString(target.content))
                    actionTarget = null
                },
                onRegenerate = {
                    actionTarget = null
                    viewModel.regenerateResponse()
                },
                onEdit = {
                    editingMessage = target
                    actionTarget = null
                },
                onDelete = {
                    actionTarget = null
                    viewModel.deleteMessage(target.id)
                },
                onCancel = { actionTarget = null }
            )
        }
    }

    editingMessage?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.content) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("编辑消息") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = draft.isNotBlank() && draft != target.content,
                    onClick = {
                        viewModel.editUserMessage(target.id, draft)
                        editingMessage = null
                    }
                ) { Text("保存并重新生成") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("取消") }
            }
        )
    }

    if (showAccessibilityDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (accessibilityConnected) extra.successContainer else extra.warningContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.AccessibilityNew,
                        contentDescription = null,
                        tint = if (accessibilityConnected) extra.toolAccent else extra.warning
                    )
                }
            },
            title = { Text("手机自动化无障碍权限") },
            text = {
                Text(
                    if (accessibilityConnected) {
                        "无障碍服务「PocketAgent 手机操控助手」已连接，Agent 可读取屏幕元素并代您点击、输入、滑动。"
                    } else {
                        "开启无障碍权限后，Agent 可识别前台界面元素并为您自动打开应用、点击按钮或输入内容。\n\n请在系统设置 →「已下载的服务」中开启「PocketAgent 手机操控助手」。"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = {
                    showAccessibilityDialog = false
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }) {
                    Text(if (accessibilityConnected) "前往管理" else "去系统设置开启")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDialog = false }) { Text("关闭") }
            }
        )
    }

    DismissibleNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            // 参考「豆包」侧栏：霜蓝玻璃底、分层列表、右侧柔和阴影
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(300.dp),
                color = extra.glassFillStrong,
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.fillMaxHeight()) {

                    // ── 顶部：搜索框 + 新对话
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = extra.surfaceSoft,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { showSearch = !showSearch }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = "搜索",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = extra.surfaceSoft,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.createNewConversation()
                                    scope.launch { drawerState.close() }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.EditNote,
                                    contentDescription = "新建对话",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("搜索会话标题") },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .padding(bottom = 8.dp)
                        )
                    }

                    // ── 功能入口
                    Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                        DrawerEntry(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "PocketAgent 助手",
                            subtitle = activeProfile?.let { "${it.name} · ${it.model}" }
                                ?: "未配置 API",
                            highlighted = true,
                            onClick = {
                                scope.launch { drawerState.close() }
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Timer,
                            title = "Agent 角色与备忘录",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenRolesAndNotes()
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Hub,
                            title = "技能 · 连接器（MCP）",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenMcp()
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Dashboard,
                            title = "功能工作台",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenWorkbench()
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Widgets,
                            title = "我的小程序",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenMiniApps()
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Insights,
                            title = "用量与额度",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenUsage()
                            }
                        )
                    }

                    HorizontalDivider(
                        color = extra.borderSoft,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    // ── 会话列表（置顶 / 最近）
                    val pinned = visibleConversations.filter { it.isPinned }
                    val recent = visibleConversations.filter { !it.isPinned }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        if (pinned.isNotEmpty()) {
                            item(key = "header_pinned") {
                                DrawerSectionHeader(
                                    title = "置顶",
                                    onClickMore = { showPinnedMenu = true }
                                )
                            }
                            items(pinned, key = { it.id }) { conv ->
                                DrawerConversationRow(
                                    title = conv.title,
                                    selected = conv.id == activeConversation?.id,
                                    pinned = true,
                                    onClick = {
                                        viewModel.selectConversation(conv.id)
                                        scope.launch { drawerState.close() }
                                    },
                                    onTogglePin = {
                                        viewModel.toggleConversationPin(conv.id, false)
                                    },
                                    onDelete = { viewModel.deleteConversation(conv.id) }
                                )
                            }
                        }

                        item(key = "header_recent") {
                            DrawerSectionHeader(
                                title = if (pinned.isEmpty()) "会话" else "最近",
                                onClickMore = { showRecentMenu = true }
                            )
                        }
                        items(recent, key = { it.id }) { conv ->
                            DrawerConversationRow(
                                title = conv.title,
                                selected = conv.id == activeConversation?.id,
                                pinned = false,
                                onClick = {
                                    viewModel.selectConversation(conv.id)
                                    scope.launch { drawerState.close() }
                                },
                                onTogglePin = {
                                    viewModel.toggleConversationPin(conv.id, true)
                                },
                                onDelete = { viewModel.deleteConversation(conv.id) }
                            )
                        }
                    }

                    HorizontalDivider(color = extra.borderSoft)

                    // ── 底部：用户 / 设置
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(extra.accentGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "P",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PocketAgent",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${conversations.size} 个会话",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenApiSettings()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = "设置",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        },
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                // 霜蓝设计稿：悬浮玻璃胶囊顶栏（圆形菜单按钮 + 头像组 + 右侧胶囊）
                // 仅对话界面持有；通栏模糊底与分割线已移除。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // 左：48dp 正圆玻璃菜单按钮（霜蓝规范：可点按钮全圆）
                    RealBlurPanel(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { scope.launch { drawerState.open() } },
                        shape = CircleShape,
                        blurRadius = 18.dp,
                        tintAlpha = 0.72f
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Menu,
                                contentDescription = "菜单",
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // 中：圆形头像 + 名字胶囊，点击查看/切换 API profile
                    Box {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                if (profiles.isEmpty()) onOpenApiSettings()
                                else showProfileMenu = true
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFEDD6B8), Color(0xFFD1AD8F))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "P",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extra.glassFillStrong,
                                border = BorderStroke(1.dp, extra.glassBorder)
                            ) {
                                Text(
                                    text = activeProfile?.name ?: "PocketAgent",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false }
                        ) {
                            profiles.forEach { prof ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(prof.name, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                prof.model,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    trailingIcon = if (prof.id == activeProfile?.id) {
                                        { Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        viewModel.switchConversationProfile(prof.id)
                                        showProfileMenu = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("管理 API 与设置...") },
                                leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                onClick = {
                                    showProfileMenu = false
                                    onOpenApiSettings()
                                }
                            )
                        }
                    }

                    // 右：玻璃胶囊，保留无障碍状态与清空/设置入口
                    RealBlurPanel(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        blurRadius = 18.dp,
                        tintAlpha = 0.72f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { showAccessibilityDialog = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AccessibilityNew,
                                    contentDescription = "无障碍状态",
                                    modifier = Modifier.size(19.dp),
                                    tint = if (accessibilityConnected) extra.toolAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (messages.isNotEmpty()) viewModel.clearCurrentConversation()
                                    else onOpenApiSettings()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (messages.isNotEmpty()) Icons.Outlined.DeleteOutline else Icons.Outlined.Settings,
                                    contentDescription = if (messages.isNotEmpty()) "清空对话" else "设置",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extra.pageBackground)
                    .drawBehind {
                        // 左上冷蓝光晕
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    extra.thinkingBg.copy(alpha = 0.9f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.05f, -size.height * 0.05f),
                                radius = size.width * 1.2f
                            )
                        )
                        // 右上暖橙光晕
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    extra.coralSoft.copy(alpha = 0.65f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width, 0f),
                                radius = size.width * 0.95f
                            )
                        )
                    }
                    .padding(top = innerPadding.calculateTopPadding())
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .imePadding()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (rows.isEmpty() && !runState.isRunning) {
                        EmptyChatWelcome(
                            hasProfile = activeProfile != null && activeProfile!!.apiKey.isNotBlank(),
                            roles = roles,
                            activeRole = activeRole,
                            onSelectRole = { viewModel.switchConversationRole(it) },
                            onOpenApiSettings = onOpenApiSettings,
                            onUsePrompt = { inputText = it }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            items(rows, key = { row ->
                                when (row) {
                                    is ChatRow.UserRow -> "u${row.message.id}"
                                    is ChatRow.AssistantRow -> "a${row.message.id}"
                                }
                            }) { row ->
                                when (row) {
                                    is ChatRow.UserRow -> UserMessageBlock(
                                        message = row.message,
                                        onLongPress = { actionTarget = row.message }
                                    )
                                    is ChatRow.AssistantRow -> AssistantBlock(
                                        message = row.message,
                                        steps = row.steps,
                                        cards = row.cards,
                                        isLast = row == rows.lastOrNull(),
                                        canRegenerate = !runState.isRunning,
                                        variantCount = row.variantCount,
                                        variantIndex = row.variantIndex,
                                        onLongPress = { actionTarget = row.message },
                                        onCopy = { clipboard.setText(AnnotatedString(row.message.content)) },
                                        onRegenerate = { viewModel.regenerateResponse() },
                                        onCardAction = { prompt ->
                                            val msg = prompt.trim()
                                            if (msg.isNotEmpty() && !runState.isRunning) {
                                                viewModel.sendMessage(msg)
                                            }
                                        },
                                        onPlanStepToggle = { goalId, stepIndex ->
                                            viewModel.togglePlanStep(goalId, stepIndex)
                                        },
                                        onVariantSwitch = { delta ->
                                            val ids = row.variantIds
                                            val current = ids.indexOf(row.message.id)
                                            if (current >= 0 && ids.isNotEmpty()) {
                                                val next = (current + delta).coerceIn(0, ids.size - 1)
                                                if (next != current) {
                                                    viewModel.switchVariant(
                                                        row.message.variantGroupId,
                                                        ids[next]
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            if (runState.isRunning && runState.activeConversationId == activeConversation?.id) {
                                item(key = "streaming") {
                                    StreamingBlock(
                                        status = runState.statusText,
                                        reasoning = runState.streamingReasoning,
                                        content = runState.streamingContent
                                    )
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    // 底部输入区：真实高斯模糊底 + 半透明玻璃
                    RealBlurBackdrop(
                        modifier = Modifier.matchParentSize(),
                        blurRadius = 28.dp,
                        tintAlpha = 0.62f
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                CapabilityPill(
                                    label = "对话",
                                    selected = false,
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    trailing = activeRole?.name,
                                    chevron = true,
                                    onClick = { showRoleMenu = true }
                                )
                                DropdownMenu(
                                    expanded = showRoleMenu,
                                    onDismissRequest = { showRoleMenu = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, (-8).dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = extra.cardElevated,
                                    border = BorderStroke(1.dp, extra.borderSubtle),
                                    shadowElevation = 0.dp
                                ) {
                                    // 二级卡片展开时，主卡片整体变淡，二级卡片浮在最上层
                                    val dimmed = showModelCard || showModelPicker
                                    Column(
                                        modifier = Modifier
                                            .width(268.dp)
                                            .alpha(if (dimmed) 0.45f else 1f)
                                    ) {
                                        // 当前对话
                                        RoleOptionRow(
                                            emoji = "💬",
                                            title = "对话",
                                            subtitle = "连续多轮聊天",
                                            selected = true,
                                            onClick = { showRoleMenu = false }
                                        )

                                        // ---- 角色 / Agent 类型：一行 + 右侧当前角色，点击弹二级卡片
                                        HorizontalDivider(color = extra.borderSoft)
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = !showRoleCard && !showModelCard && !showModelPicker) {
                                                        showRoleCard = true
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    activeRole?.emoji?.ifBlank { "🤖" } ?: "🤖",
                                                    fontSize = 16.sp
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    "角色",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    activeRole?.name ?: "选择角色",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Outlined.UnfoldMore,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            // 二级卡片：角色列表（宽 212，右对齐到主卡片内边距）
                                            DropdownMenu(
                                                expanded = showRoleCard,
                                                onDismissRequest = { showRoleCard = false },
                                                offset = androidx.compose.ui.unit.DpOffset(48.dp, (-4).dp),
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = extra.cardElevated,
                                                border = BorderStroke(1.dp, extra.borderSubtle),
                                                shadowElevation = 0.dp
                                            ) {
                                                Column(modifier = Modifier.width(212.dp)) {
                                                    roles.take(8).forEachIndexed { i, role ->
                                                        if (i > 0) {
                                                            HorizontalDivider(color = extra.borderSoft)
                                                        }
                                                        ModelOptionRow(
                                                            title = role.name,
                                                            subtitle = null,
                                                            badge = role.emoji.ifBlank { null },
                                                            selected = activeRole?.id == role.id,
                                                            onClick = {
                                                                viewModel.switchConversationRole(role)
                                                                showRoleCard = false
                                                                showRoleMenu = false
                                                            }
                                                        )
                                                    }
                                                    HorizontalDivider(color = extra.borderSoft)
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable {
                                                                showRoleCard = false
                                                                showRoleMenu = false
                                                                onOpenRolesAndNotes()
                                                            }
                                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.Settings,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                        Text(
                                                            "管理角色",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // ---- 模型：一行 + 右侧当前档位，点击在原卡片内浮出二级卡
                                        HorizontalDivider(color = extra.borderSoft)
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = !showModelCard && !showModelPicker) {
                                                        showModelPicker = false
                                                        showModelCard = true
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Psychology,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(11.dp))
                                                Text(
                                                    "模型",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    if (expertMode) "专家" else "快速",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Outlined.UnfoldMore,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            // 二级卡片：快速 / 专家（宽 196，右对齐）
                                            DropdownMenu(
                                                expanded = showModelCard,
                                                onDismissRequest = { showModelCard = false },
                                                offset = androidx.compose.ui.unit.DpOffset(30.dp, (-4).dp),
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = extra.cardElevated,
                                                border = BorderStroke(1.dp, extra.borderSubtle),
                                                shadowElevation = 0.dp
                                            ) {
                                                Column(modifier = Modifier.width(196.dp)) {
                                                    ModelOptionRow(
                                                        title = "快速",                                                        subtitle = null,
                                                        badge = null,
                                                        selected = !expertMode,
                                                        onClick = {
                                                            viewModel.setExpertMode(false)
                                                            showModelCard = false
                                                        }
                                                    )
                                                    HorizontalDivider(color = extra.borderSoft)
                                                    ModelOptionRow(
                                                        title = "专家",
                                                        subtitle = null,
                                                        badge = "工作任务",
                                                        selected = expertMode,
                                                        onClick = {
                                                            viewModel.setExpertMode(true)
                                                            showModelCard = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        // ---- 第二个模型条目：仅当存在多份配置时展示，用于切换具体模型
                                        val modelItems = remember(profiles) {
                                            profiles.map { p -> p.model }.distinct()
                                        }
                                        if (modelItems.size > 1) {
                                            HorizontalDivider(color = extra.borderSoft)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { showModelPicker = true }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Tune,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(11.dp))
                                                Text(
                                                    "具体模型",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    activeProfile?.model ?: "未配置",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Icon(
                                                    Icons.Outlined.ChevronRight,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            // 三级卡片：具体模型（宽 236，几乎占满主卡片）
                                            DropdownMenu(
                                                expanded = showModelPicker,
                                                onDismissRequest = { showModelPicker = false },
                                                offset = androidx.compose.ui.unit.DpOffset(4.dp, (-4).dp),
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = extra.cardElevated,
                                                border = BorderStroke(1.dp, extra.borderSubtle),
                                                shadowElevation = 0.dp
                                            ) {
                                                Column(modifier = Modifier.width(236.dp)) {
                                                    modelItems.forEach { model ->
                                                        ModelOptionRow(
                                                            title = model,
                                                            subtitle = formatContext(contextWindowOf(model)),
                                                            badge = null,
                                                            selected = activeProfile?.model == model,
                                                            onClick = {
                                                                viewModel.selectModel(model)
                                                                showModelPicker = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // ---- 专家档位的细项：步数 + 允许操控手机
                                        if (expertMode) {
                                            HorizontalDivider(color = extra.borderSoft)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    "单轮最多 $expertMaxSteps 步",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    listOf(12, 24, 48).forEach { n ->
                                                        val on = expertMaxSteps == n
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (on) extra.thinkingBg else extra.surfaceSoft,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .clickable { viewModel.setExpertMaxSteps(n) }
                                                        ) {
                                                            Text(
                                                                "$n 步",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (on) extra.thinkingAccent
                                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.padding(
                                                                    horizontal = 9.dp, vertical = 4.dp
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "允许自动操控手机",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                androidx.compose.material3.Switch(
                                                    checked = allowDevice,
                                                    onCheckedChange = { viewModel.setExpertAllowDevice(it) }
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = extra.borderSoft)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    showRoleMenu = false
                                                    onOpenRolesAndNotes()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.Settings,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "管理角色与备忘录",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // AI 创作：造小程序 / 造模块 / 旅行 / 提醒…
                            CapabilityPill(
                                label = "AI 创作",
                                selected = false,
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = { showCreatorSheet = true }
                            )

                            CapabilityPill(
                                label = "小程序",
                                selected = false,
                                icon = Icons.Outlined.Widgets,
                                onClick = { showMiniAppSheet = true }
                            )

                            val utilityEnabled = activeConversation?.enableUtilityTools ?: true
                            CapabilityPill(
                                label = "实用工具",
                                selected = utilityEnabled,
                                icon = Icons.Outlined.Build,
                                onClick = { viewModel.toggleUtilityTools(!utilityEnabled) }
                            )

                            val deviceEnabled = activeConversation?.enableDeviceTools ?: false
                            CapabilityPill(
                                label = if (deviceEnabled && !accessibilityConnected) "手机操控(需授权)" else "手机操控",
                                selected = deviceEnabled,
                                accentColor = if (deviceEnabled && !accessibilityConnected) extra.warning
                                else MaterialTheme.colorScheme.primary,
                                icon = Icons.Outlined.PhoneAndroid,
                                onClick = {
                                    val next = !deviceEnabled
                                    viewModel.toggleDeviceTools(next)
                                    if (next && !accessibilityConnected) showAccessibilityDialog = true
                                }
                            )

                            val customEnabled = activeConversation?.enableCustomTools ?: true
                            CapabilityPill(
                                label = if (customToolCount > 0) "我的工具($customToolCount)" else "我的工具",
                                selected = customEnabled,
                                icon = Icons.Outlined.Extension,
                                onClick = { viewModel.toggleCustomTools(!customEnabled) }
                            )

                            val mcpEnabled = activeConversation?.enableMcpTools ?: true
                            CapabilityPill(
                                label = if (mcpServerCount > 0) "MCP($mcpServerCount)" else "MCP",
                                selected = mcpEnabled,
                                icon = Icons.Outlined.Hub,
                                onClick = {
                                    if (mcpServerCount == 0) onOpenMcp()
                                    else viewModel.toggleMcpTools(!mcpEnabled)
                                }
                            )

                            CapabilityPill(
                                label = "工作台",
                                selected = false,
                                icon = Icons.Outlined.Dashboard,
                                onClick = onOpenWorkbench
                            )
                        }

                        // 用量仪表条：上下文 / 本轮 / 累计额度
                        if (runState.contextTokens > 0 || runState.sessionTokens > 0) {
                            TokenUsageBar(
                                sessionTokens = runState.sessionTokens,
                                contextTokens = runState.contextTokens,
                                contextLimit = contextWindowOf(activeProfile?.model.orEmpty()),
                                totalTokens = usageOverview.totalTokens,
                                quotaTotal = currentQuotaTotal,
                                onClick = onOpenUsage
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(30.dp),
                            color = extra.glassFillStrong,
                            border = BorderStroke(1.dp, extra.glassBorder),
                            shadowElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 左：语音 / 拍照入口
                                val micActive = voiceState.listening
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (micActive) Modifier.background(extra.thinkingBg)
                                            else Modifier.background(Color.Transparent)
                                        )
                                        .clickable {
                                            if (micActive) viewModel.stopVoiceInput()
                                            else startVoiceWithPermission()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (micActive) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Mic,
                                            contentDescription = "语音输入",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(4.dp))

                                // 中：输入区 / 按住说话
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .combinedClickable(
                                            onClick = { inputFocus.requestFocus() },
                                            onLongClick = { startVoiceWithPermission() }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (inputText.isEmpty() && !voiceState.listening) {
                                        Text(
                                            text = "发消息，或长按说话",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (voiceState.listening) {
                                        Text(
                                            text = voiceState.partialText.ifBlank { "正在聆听…" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        maxLines = 5,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(inputFocus)
                                    )
                                }

                                Spacer(Modifier.width(4.dp))

                                // 右：发送（有内容时）否则 功能面板 + 更多
                                if (runState.isRunning) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.errorContainer)
                                            .clickable { viewModel.stopGeneration() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Stop,
                                            contentDescription = "停止",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else if (inputText.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(extra.coralGradient)
                                            .clickable {
                                                val msg = inputText.trim()
                                                if (msg.isNotEmpty()) {
                                                    inputText = ""
                                                    viewModel.sendMessage(msg)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "发送",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    // ⊞：功能九宫格
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable { showGridSheet = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Apps,
                                            contentDescription = "功能",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    // +：更多入口
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable { showGridSheet = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = "更多",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityPill(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: String? = null,
    chevron: Boolean = false,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = CircleShape,
        color = if (selected) accentColor.copy(alpha = 0.10f) else extra.cardElevated,
        border = BorderStroke(
            1.dp,
            if (selected) accentColor.copy(alpha = 0.5f) else extra.borderSubtle
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
            if (!trailing.isNullOrBlank()) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (chevron) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoleOptionRow(
    emoji: String,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 17.sp)
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = "已选",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 把上下文窗口大小格式化为 128K / 1M 这样的短标签。 */
private fun formatContext(tokens: Long): String = when {
    tokens >= 1_000_000L -> "${tokens / 1_000_000L}M"
    tokens >= 1_000L -> "${tokens / 1_000L}K"
    else -> tokens.toString()
}

/** 小程序横排卡片：满宽、横向滑动，一行小程序图标。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MiniAppGridSheet(
    apps: List<MiniAppEntity>,
    onDismiss: () -> Unit,
    onOpenApp: (MiniAppEntity) -> Unit,
    onCreate: () -> Unit,
    onOpenAll: () -> Unit,
    onDeleteApp: (MiniAppEntity) -> Unit = {}
) {
    val extra = LocalPocketColors.current
    // 长按弹出的操作目标
    var actionTarget by remember { mutableStateOf<MiniAppEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardElevated,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "我的小程序",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenAll) {
                    Text("管理", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(2.dp))

            // 横向一行：满宽横滑
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "create") {
                    MiniAppCellView(
                        cell = MiniAppCell.Create,
                        modifier = Modifier.width(84.dp),
                        onClick = onCreate,
                        onLongClick = {}
                    )
                }
                items(apps, key = { it.id }) { app ->
                    MiniAppCellView(
                        cell = MiniAppCell.App(app),
                        modifier = Modifier.width(84.dp),
                        onClick = { onOpenApp(app) },
                        onLongClick = { actionTarget = app }
                    )
                }
            }
        }
    }

    // 长按：打开 / 置顶 / 删除
    val target = actionTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("${target.emoji} ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        target.description.ifBlank { "AI 生成的小程序" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "最近使用：" + if (target.lastUsedAt > 0)
                            java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(target.lastUsedAt))
                        else "从未打开",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    actionTarget = null
                    onOpenApp(target)
                }) { Text("打开") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        actionTarget = null
                        onDeleteApp(target)
                    }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { actionTarget = null }) { Text("取消") }
                }
            }
        )
    }
}

private sealed interface MiniAppCell {
    data object Create : MiniAppCell
    data class App(val app: MiniAppEntity) : MiniAppCell
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiniAppCellView(
    cell: MiniAppCell,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val extra = LocalPocketColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(
                    when (cell) {
                        MiniAppCell.Create -> Modifier.background(extra.surfaceSoft)
                        is MiniAppCell.App -> Modifier.background(extra.accentGradient)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when (cell) {
                MiniAppCell.Create -> Icon(
                    Icons.Outlined.Add,
                    contentDescription = "新建小程序",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                is MiniAppCell.App -> Text(
                    cell.app.emoji.ifBlank { "🧩" },
                    fontSize = 26.sp
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = when (cell) {
                MiniAppCell.Create -> "新建"
                is MiniAppCell.App -> cell.app.name
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 功能九宫格入口。 */
private data class GridEntry(
    val emoji: String,
    val label: String,
    val onClick: () -> Unit
)

/** 九宫格底部面板：把「用 / 造 / 管」的入口都摆出来（类似小程序中心）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FunctionGridSheet(
    onDismiss: () -> Unit,
    entries: List<GridEntry>
) {
    val extra = LocalPocketColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                "功能",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
            )
            // 每行 4 个
            entries.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { entry ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onDismiss()
                                    entry.onClick()
                                }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(extra.surfaceSoft),
                                contentAlignment = Alignment.Center
                            ) { Text(entry.emoji, fontSize = 21.sp) }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // 补足空位，保持网格对齐
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** AI 创作面板里的模式选择卡（原生 / 网页）。 */
@Composable
private fun ModeCard(
    selected: Boolean,
    emoji: String,
    title: String,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) extra.thinkingBg else extra.surfaceSoft,
        border = BorderStroke(
            1.dp,
            if (selected) extra.thinkingAccent.copy(alpha = 0.55f) else extra.borderSubtle
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 19.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) extra.thinkingAccent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** AI 创作面板：可直接生成小程序（不经大模型），也可交给 AI 继续定制。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatorSheet(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onBuildMiniApp: (String, String, List<String>, MiniAppTemplates.Kind, Boolean) -> Unit =
        { _, _, _, _, _ -> }
) {
    val extra = LocalPocketColors.current
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📋") }
    var kind by remember { mutableStateOf(MiniAppTemplates.Kind.LIST) }
    var fieldText by remember { mutableStateOf("") }
    // 原生 or 网页
    var webMode by remember { mutableStateOf(false) }

    val fields = remember(fieldText) {
        fieldText.split("，", ",", "、", " ", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = extra.coral,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("AI 创作", style = MaterialTheme.typography.titleMedium)
            }

            // ---------- 模式选择：原生 / 网页 ----------
            Text(
                text = "运行模式",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeCard(
                    selected = !webMode,
                    emoji = "⚡",
                    title = "原生",
                    desc = "快、跟 App 一致",
                    modifier = Modifier.weight(1f),
                    onClick = { webMode = false }
                )
                ModeCard(
                    selected = webMode,
                    emoji = "🎨",
                    title = "网页",
                    desc = "样式最自由",
                    modifier = Modifier.weight(1f),
                    onClick = { webMode = true }
                )
            }

            // ---------- 一、直接生成：填表单即可用 ----------
            Text(
                text = "① 直接生成（立刻可用，不需要等 AI）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniAppTemplates.Kind.entries.forEach { k ->
                    val selected = kind == k
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (selected) extra.thinkingAccent.copy(alpha = 0.5f) else extra.borderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                kind = k
                                emoji = k.emoji
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(k.emoji, fontSize = 18.sp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                k.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) extra.thinkingAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("小程序名称") },
                placeholder = { Text("例如：读书清单") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (kind == MiniAppTemplates.Kind.LIST || kind == MiniAppTemplates.Kind.LEDGER) {
                OutlinedTextField(
                    value = fieldText,
                    onValueChange = { fieldText = it },
                    label = { Text("字段（用逗号分隔）") },
                    placeholder = {
                        Text(
                            if (kind == MiniAppTemplates.Kind.LEDGER) "项目，金额"
                            else "事项，备注，日期"
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (fields.isNotEmpty()) {
                    Text(
                        text = "将生成字段：" + fields.joinToString(" / "),
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.thinkingAccent
                    )
                }
            }

            Button(
                onClick = {
                    onBuildMiniApp(
                        name.ifBlank { kind.label },
                        emoji,
                        fields,
                        kind,
                        webMode
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.coral,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("立即生成小程序")
            }

            HorizontalDivider(color = extra.borderSoft)
            Spacer(Modifier.height(2.dp))

            // ---------- 二、交给 AI：更复杂的定制 ----------
            Text(
                text = "② 交给 AI（需要更复杂的界面时）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CreatorOption(
                emoji = "🧩",
                title = "用 AI 造一个小程序",
                desc = "完整界面 + 状态 + 交互，做好就能用",
                onClick = { onPick("给我做一个小程序：") }
            )
            CreatorOption(
                emoji = "📊",
                title = "造一个 AI 模块",
                desc = "记录型模块：账单、打卡、收藏、库存…",
                onClick = { onPick("帮我做一个模块，用来记录：") }
            )
            CreatorOption(
                emoji = "✈️",
                title = "规划一次旅行",
                desc = "行程、交通、预算一次排好",
                onClick = { onPick("帮我规划一次旅行：") }
            )
            CreatorOption(
                emoji = "🔧",
                title = "造一个工具",
                desc = "接 HTTP 接口，让 Agent 能调用它",
                onClick = { onPick("帮我做一个自定义工具，用来：") }
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CreatorOption(
    emoji: String,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.surfaceSoft,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(extra.coralSoft),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 18.sp) }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    desc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 模型卡片里的一行（快速 / 专家 / 具体模型）。 */
@Composable
private fun ModelOptionRow(
    title: String,
    subtitle: String?,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Psychology,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!badge.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = extra.thinkingBg
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = extra.thinkingAccent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        Spacer(Modifier.weight(1f))
        if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = "已选",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EmptyChatWelcome(
    hasProfile: Boolean,
    roles: List<AgentRoleEntity>,
    activeRole: AgentRoleEntity?,
    onSelectRole: (AgentRoleEntity) -> Unit,
    onOpenApiSettings: () -> Unit,
    onUsePrompt: (String) -> Unit
) {
    val extra = LocalPocketColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(extra.accentGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeRole?.emoji?.ifBlank { "🤖" } ?: "🤖",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = activeRole?.greeting?.takeIf { it.isNotBlank() }
                        ?: "今天想让 ${activeRole?.name ?: "Agent"} 帮你做什么？",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "流式对话 · 联网检索 · 计算备忘 · 提醒日程 · 无障碍操控",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!hasProfile) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.coral.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(extra.coralSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = extra.coral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column {
                                Text(
                                    text = "配置您的 API Key 即可开始",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "密钥通过 Android Keystore 仅保存在本地",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(extra.coralGradient)
                                .clickable(onClick = onOpenApiSettings)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "前往设置添加 API",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "选择 Agent 角色",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    roles.forEach { role ->
                        val selected = role.id == activeRole?.id
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) extra.thinkingBg else extra.cardElevated,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else extra.borderSubtle
                            ),
                            modifier = Modifier
                                .width(176.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectRole(role) }
                        ) {
                            Column(modifier = Modifier.padding(13.dp)) {
                                Text(
                                    text = role.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = role.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "快速指令灵感",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val rolePrompts = runCatching {
            Json { ignoreUnknownKeys = true }
                .decodeFromString<List<String>>(activeRole?.quickPromptsJson ?: "[]")
        }.getOrDefault(emptyList())
        val examples = if (rolePrompts.isNotEmpty()) {
            rolePrompts.map { it to "快捷指令" }
        } else {
            listOf(
                "搜索今日科技热点并总结 3 条重点" to "联网检索 + 摘要",
                "明早 8 点提醒我吃药" to "闹钟提醒",
                "帮我规划京都五日游，预算 8000" to "旅行计划",
                "打开手机系统设置，读取屏幕告诉我有哪些菜单" to "无障碍自动化"
            )
        }
        items(examples) { (prompt, tag) ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = extra.cardElevated,
                border = BorderStroke(1.dp, extra.borderSoft),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onUsePrompt(prompt) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** RikkaHub 风格：右对齐实底气泡，无卡片框。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserMessageBlock(
    message: MessageEntity,
    onLongPress: () -> Unit
) {
    val extra = LocalPocketColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .background(extra.userBubbleGradient)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 15.dp, vertical = 11.dp)
        ) {
            Text(
                text = message.content,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/** RikkaHub 风格：左对齐无卡片正文 + 时间线步骤 + 底部操作行。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AssistantBlock(
    message: MessageEntity,
    steps: List<AgentStep>,
    cards: List<CardPayload>,
    isLast: Boolean,
    canRegenerate: Boolean,
    variantCount: Int = 1,
    variantIndex: Int = 1,
    onLongPress: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onVariantSwitch: (Int) -> Unit = {},
    onCardAction: ((String) -> Unit)? = null,
    /** 计划卡：点击某一步直接勾选（goalId, 下标从 0 开始）。 */
    onPlanStepToggle: ((Long, Int) -> Unit)? = null
) {
    val extra = LocalPocketColors.current
    var expandedStep by remember { mutableIntStateOf(-1) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(extra.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (message.isError) "请求异常" else "PocketAgent",
                style = MaterialTheme.typography.labelLarge,
                color = if (message.isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(10.dp))

        if (steps.isNotEmpty()) {
            AgentTimeline(
                steps = steps,
                expandedIndex = expandedStep.takeIf { it >= 0 },
                onStepClick = { index ->
                    expandedStep = if (expandedStep == index) -1 else index
                }
            )
            Spacer(Modifier.height(12.dp))
        }

        cards.forEach { card ->
            RichCard(
                card = card,
                onAction = { prompt -> onCardAction?.invoke(prompt) },
                onDismiss = {},
                onPlanStepToggle = onPlanStepToggle
            )
            Spacer(Modifier.height(10.dp))
        }

        if (message.content.isNotBlank()) {
            com.pocketagent.app.ui.components.MarkdownText(
                text = message.content,
                color = if (message.isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (message.content.isNotBlank()) {
                IconButton(
                    onClick = {
                        onCopy()
                        copied = true
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "复制",
                        modifier = Modifier.size(15.dp),
                        tint = if (copied) extra.toolAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (variantCount > 1) {
                    // 变体切换：< 2/3 >（对齐 LibreChat / SillyTavern 的 swipes）
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        IconButton(
                            onClick = { onVariantSwitch(-1) },
                            enabled = variantIndex > 1,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ChevronLeft,
                                contentDescription = "上一版本",
                                modifier = Modifier.size(16.dp),
                                tint = if (variantIndex > 1) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        Text(
                            text = "$variantIndex/$variantCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = { onVariantSwitch(1) },
                            enabled = variantIndex < variantCount,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = "下一版本",
                                modifier = Modifier.size(16.dp),
                                tint = if (variantIndex < variantCount) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
                if (isLast && canRegenerate) {
                    IconButton(onClick = onRegenerate, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = "重新生成",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingBlock(
    status: String,
    reasoning: String,
    content: String
) {
    val extra = LocalPocketColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = status.ifBlank { "PocketAgent 正在思考..." },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (reasoning.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            // 思考过程默认折叠：只显示一行摘要，点开才看全文
            var thinkingOpen by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = extra.thinkingBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { thinkingOpen = !thinkingOpen }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(if (thinkingOpen) 18.dp else 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(extra.thinkingAccent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Psychology,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = extra.thinkingAccent
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (thinkingOpen) "思考过程" else "思考过程 · ${reasoning.length} 字",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.thinkingAccent
                            )
                        }
                        if (thinkingOpen) {
                            Text(
                                text = reasoning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                    Icon(
                        if (thinkingOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (thinkingOpen) "收起" else "展开",
                        modifier = Modifier.size(16.dp),
                        tint = extra.thinkingAccent
                    )
                }
            }
        }

        if (content.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            com.pocketagent.app.ui.components.MarkdownText(
                text = content,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
