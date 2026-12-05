package com.pocketagent.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Menu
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.script.MiniAppTemplates
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.ToolCallRecord
import com.pocketagent.app.agent.ActionKind
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.agent.AgentActionStep
import com.pocketagent.app.agent.AgentPhase
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.AgentStep
import com.pocketagent.app.ui.components.AgentTimeline
import com.pocketagent.app.ui.components.DrawerConversationRow
import com.pocketagent.app.ui.components.DrawerEntry
import com.pocketagent.app.ui.components.DrawerSectionHeader
import com.pocketagent.app.ui.components.MessageActionSheetContent
import com.pocketagent.app.ui.components.FrostBarIconButton
import com.pocketagent.app.ui.components.FrostTopBar
import com.pocketagent.app.ui.components.FrostTopBarTitle
import com.pocketagent.app.ui.components.RealBlurBackdrop
import com.pocketagent.app.ui.components.RichCard
import com.pocketagent.app.ui.components.StepKind
import com.pocketagent.app.ui.components.TokenRing
import com.pocketagent.app.ui.components.formatTokens
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val markdownJson = Json { ignoreUnknownKeys = true }

/** 把消息列表归并为「用户消息 + Agent 回合（步骤时间线 + 卡片 + 回复）」。 */
private sealed class ChatRow {
    data class UserRow(val message: MessageEntity) : ChatRow()
    data class AssistantRow(
        val turnKey: Long,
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

    // 先按变体组归并，找出每组当前激活的那一条
    val groupMembers = messages
        .filter { it.role == "assistant" && it.variantGroupId > 0 }
        .groupBy { it.variantGroupId }

    // ---------- 一个「回合」= 同一用户消息之后的全部 assistant/tool 消息 ----------
    // 这些内部消息要合并成一个气泡，只显示一个头像；否则 ReAct 每一步都会多出一个头像。
    val turnSteps = mutableListOf<AgentStep>()
    val turnCards = mutableListOf<CardPayload>()
    val turnMessages = mutableListOf<MessageEntity>()
    var pendingToolSteps = mutableListOf<AgentStep>()
    /** 最后一条 assistant 正文所在的 step 下标；定稿时它要变成气泡正文而不是时间线节点。 */
    var lastBodyStepIndex = -1
    var lastBodyOwnerId = -1L

    fun flushTurn() {
        if (turnMessages.isEmpty()) {
            turnSteps.clear(); turnCards.clear(); pendingToolSteps.clear()
            lastBodyStepIndex = -1; lastBodyOwnerId = -1L
            return
        }
        val finalMsg = turnMessages.last()
        // 末条正文升格为气泡正文，从时间线里摘掉
        if (lastBodyOwnerId == finalMsg.id && lastBodyStepIndex in turnSteps.indices) {
            turnSteps.removeAt(lastBodyStepIndex)
        }
        // 运行中可能刚落库工具结果、还没来得及落库下一条 assistant：也要挂进本回合时间线里
        if (pendingToolSteps.isNotEmpty()) {
            turnSteps.addAll(pendingToolSteps)
            pendingToolSteps.clear()
        }
        val members = if (finalMsg.variantGroupId > 0) {
            groupMembers[finalMsg.variantGroupId].orEmpty()
        } else {
            emptyList()
        }
        val index = members.indexOfFirst { it.id == finalMsg.id } + 1
        rows.add(
            ChatRow.AssistantRow(
                turnKey = turnMessages.first().id,
                message = finalMsg,
                steps = turnSteps.toList(),
                cards = turnCards.toList(),
                variantCount = members.size.coerceAtLeast(1),
                variantIndex = index.coerceAtLeast(1),
                variantIds = members.map { it.id }
            )
        )
        turnSteps.clear(); turnCards.clear(); turnMessages.clear(); pendingToolSteps.clear()
        lastBodyStepIndex = -1; lastBodyOwnerId = -1L
    }

    messages.forEach { msg ->
        when (msg.role) {
            "user" -> {
                flushTurn()
                rows.add(ChatRow.UserRow(msg))
            }
            "assistant" -> {
                // 同一变体组只渲染激活的那条
                if (msg.variantGroupId > 0 && !msg.isActive) return@forEach

                val calls = msg.toolCallsJson?.let { raw ->
                    runCatching { markdownJson.decodeFromString<List<ToolCallRecord>>(raw) }.getOrNull()
                }.orEmpty()

                if (!msg.reasoningContent.isNullOrBlank()) {
                    turnSteps.add(
                        AgentStep(
                            kind = StepKind.THINKING,
                            title = "深度思考",
                            detail = msg.reasoningContent
                        )
                    )
                }
                calls.forEach { call ->
                    turnSteps.add(
                        AgentStep(
                            kind = StepKind.PLAN,
                            title = "规划 ${call.name}",
                            detail = call.argumentsJson
                        )
                    )
                }
                // 把上一批工具结果插在「产生它们的这条回复」之后
                turnSteps.addAll(pendingToolSteps)
                pendingToolSteps = mutableListOf()

                // 过渡性的中间文本保留在时间线里（例如「我先查一下」）
                if (msg.content.isNotBlank()) {
                    turnSteps.add(
                        AgentStep(kind = StepKind.TEXT, title = msg.content, detail = null)
                    )
                    lastBodyStepIndex = turnSteps.lastIndex
                    lastBodyOwnerId = msg.id
                }
                turnMessages.add(msg)
            }
            "tool" -> {
                val content = msg.content
                val failed = content.startsWith("错误") ||
                    content.startsWith("工具执行异常") ||
                    content.startsWith("工具返回错误")

                pendingToolSteps.add(
                    AgentStep(
                        kind = StepKind.TOOL,
                        title = "执行 ${msg.toolName ?: "工具"}",
                        detail = content
                    )
                )
                // 校验阶段：紧跟在执行之后，明确标出成功/失败
                pendingToolSteps.add(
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
                        ?.let { turnCards.add(it) }
                }
            }
        }
    }
    flushTurn()
    return rows
}

/**
 * 把执行总线的实时步骤转成时间线节点。
 *
 * 流式过程中直接复用 [AgentTimeline]，让「进行中」和「已完成」是同一套视觉，
 * 避免这一轮结束时整段内容突然换形态（跳变）。
 */
private fun actionStepsToAgentSteps(steps: List<AgentActionStep>): List<AgentStep> =
    steps.mapNotNull { s ->
        // 结束标记由 finish() 追加，流式阶段不显示
        if (s.kind == ActionKind.DONE && s.text == "任务结束") return@mapNotNull null
        AgentStep(
            kind = when (s.kind) {
                ActionKind.THINKING -> StepKind.THINKING
                ActionKind.GENERATING -> StepKind.PLAN
                ActionKind.TOOL -> StepKind.TOOL
                ActionKind.DONE ->
                    if (s.phase == AgentPhase.REMEMBER) StepKind.REMEMBER else StepKind.DONE
                ActionKind.ERROR -> StepKind.REFLECT
            },
            title = s.text,
            detail = s.detail
        )
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onOpenApiSettings: () -> Unit,
    onOpenRolesAndNotes: () -> Unit,
    onOpenMcp: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenMiniApps: () -> Unit,
    onOpenMiniAppTools: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenConnectors: () -> Unit = {},
    onOpenAgentHooks: () -> Unit = {},
    onOpenToolsOverview: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onOpenMiniApp: (Long) -> Unit = { onOpenMiniApps() }
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val roles by viewModel.roles.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val runState by viewModel.runState.collectAsStateWithLifecycle()
    val runningIds by viewModel.runningConversationIds.collectAsStateWithLifecycle()
    val queuedMap by viewModel.queuedMessages.collectAsStateWithLifecycle()
    // 当前对话的实时步骤：按 conversationId 精确过滤并去重，避免其他后台并发对话触发当前页重组
    val activeConvId = activeConversation?.id ?: 0L
    val activeActionSteps by remember(activeConvId) {
        AgentActionBus.states
            .map { it[activeConvId]?.steps.orEmpty() }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val liveSteps = remember(activeActionSteps) {
        actionStepsToAgentSteps(activeActionSteps)
    }
    val queuedHere = queuedMap[activeConvId].orEmpty()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()
    val quots by viewModel.quotas.collectAsStateWithLifecycle()
    val usageOverview by viewModel.usageOverview.collectAsStateWithLifecycle()
    val currentQuotaTotal = remember(quots, activeProfile) {
        quots.firstOrNull { it.profileId == activeProfile?.id }?.totalQuota ?: 0L
    }

    LaunchedEffect(activeConvId, runState.isRunning) {
        if (!runState.isRunning) viewModel.refreshUsage()
    }

    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceResult by viewModel.voiceResult.collectAsStateWithLifecycle()
    val customTools by viewModel.customTools.collectAsStateWithLifecycle()
    val customToolCount = remember(customTools) { customTools.count { it.enabled } }
    val mcpServers by viewModel.mcpServers.collectAsStateWithLifecycle()
    val mcpServerCount = remember(mcpServers) { mcpServers.count { it.enabled } }

    val extra = LocalPocketColors.current
    // 左：聊天/角色侧栏；右：小程序网格侧栏（两者互斥）
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    // 右侧栏：和左侧抽屉同一套手感（贴边直角、边缘拖拽唤出、跟手）。
    // progress = 已露出比例 0..1；拖拽时直接改它（即时跟手），松手或点按钮才走动画。
    // 注意：不能用 Animatable + 条件挂载手势 —— 节点在拖拽中途被移除会丢掉整段手势。
    var rightPanelOpen by remember { mutableStateOf(false) }
    var rightPanelProgress by remember { mutableFloatStateOf(0f) }
    var rightPanelDragging by remember { mutableStateOf(false) }
    val rightPanelWidth = 300.dp
    val rightPanelWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        rightPanelWidth.toPx()
    }
    // 非拖拽时，progress 平滑跟随开合状态（等价于抽屉的吸附动画）
    LaunchedEffect(rightPanelOpen, rightPanelDragging) {
        if (!rightPanelDragging) {
            androidx.compose.animation.core.animate(
                initialValue = rightPanelProgress,
                targetValue = if (rightPanelOpen) 1f else 0f,
                animationSpec = androidx.compose.animation.core.tween(260)
            ) { value, _ -> rightPanelProgress = value }
        }
    }
    val openRightPanel: () -> Unit = { rightPanelOpen = true }
    val closeRightPanel: () -> Unit = { rightPanelOpen = false }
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
    var showPlanMenu by remember { mutableStateOf(false) }
    var showUsageCard by remember { mutableStateOf(false) }
    var showToolPanel by remember { mutableStateOf(false) }
    var showSkillPanel by remember { mutableStateOf(false) }
    val planMode by viewModel.planMode.collectAsStateWithLifecycle()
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
                GridEntry("🛠️", "小程序工具", onOpenMiniAppTools),
                GridEntry("🧠", "技能", onOpenSkills),
                GridEntry("🔗", "连接应用", onOpenConnectors),
                GridEntry("📈", "用量统计", onOpenUsage),
                GridEntry("🔌", "MCP 工具", onOpenMcp),
                GridEntry("📝", "角色备忘", onOpenRolesAndNotes),
                GridEntry("🔑", "API 配置", onOpenApiSettings),
                GridEntry("⚙️", "流程钩子", onOpenAgentHooks),
                GridEntry("🧠", "可用工具", onOpenToolsOverview),
                GridEntry("📨", "消息聊天", onOpenMessages),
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
    val speedMode by viewModel.speedMode.collectAsStateWithLifecycle()
    val expertMode by viewModel.expertMode.collectAsStateWithLifecycle()
    val allowDevice by viewModel.expertAllowDevice.collectAsStateWithLifecycle()
    val expertMaxSteps by viewModel.expertMaxSteps.collectAsStateWithLifecycle()
    val mcpAuthState by viewModel.mcpAuthState.collectAsStateWithLifecycle()

    var actionTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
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
    val runningHere = runState.isRunning && runState.activeConversationId == activeConversation?.id
    val mergeIntoLastAssistant = runningHere && rows.lastOrNull() is ChatRow.AssistantRow
    val showSeparateStreamingBlock = runningHere && !mergeIntoLastAssistant

    // 是否停在底部：最后一条完整可见才算，避免长内容只露出顶部就被判定为「在底部」
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) return@derivedStateOf true
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            last.index >= total - 1 &&
                last.offset + last.size <= info.viewportEndOffset + 4
        }
    }
    /**
     * 是否自动跟随最新内容。
     *
     * 默认开启：生成/思考过程中始终停在最新一行。
     * 用户一旦向上滑动离开底部就关闭，直到他回到底部才重新开启。
     */
    var autoFollow by remember { mutableStateOf(true) }
    var forceScrollTick by remember { mutableIntStateOf(0) }
    /** 用户是否正用手指拖动列表（区别于程序自身的滚动）。 */
    val isDragged by listState.interactionSource.collectIsDraggedAsState()

    // 只有「用户拖动 + 离开底部」才关闭跟随；回到底部立刻恢复。
    LaunchedEffect(isDragged, atBottom) {
        if (isDragged && !atBottom) {
            autoFollow = false
        } else if (!isDragged && atBottom) {
            autoFollow = true
        }
    }

    LaunchedEffect(uiNotice) {
        uiNotice?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearNotice()
        }
    }

    // 切换会话：直接落到最新一条
    LaunchedEffect(activeConversation?.id) {
        autoFollow = true
        if (rows.isNotEmpty()) {
            runCatching { listState.scrollToItem(rows.size - 1) }
        }
    }

    // 新消息 / 流式增量：跟随开关打开时始终贴到最新，
    // 用户往上滑后 autoFollow 关闭，回到底部才重新打开。
    LaunchedEffect(
        rows.size,
        runState.streamingContent,
        runState.streamingReasoning,
        liveSteps.size,
        showSeparateStreamingBlock,
        queuedHere.size,
        forceScrollTick
    ) {
        val total = rows.size +
            (if (showSeparateStreamingBlock) 1 else 0) +
            (if (queuedHere.isNotEmpty()) 1 else 0)
        if (total > 0 && (autoFollow || forceScrollTick > 0)) {
            runCatching { listState.scrollToItem(total - 1) }
        }
    }

    // 思考内容高度变化时也跟随（rows.size 不变但 item 会长高）
    LaunchedEffect(runningHere, runState.statusText, showSeparateStreamingBlock) {
        if (runningHere && autoFollow) {
            val total = rows.size +
                (if (showSeparateStreamingBlock) 1 else 0) +
                (if (queuedHere.isNotEmpty()) 1 else 0)
            if (total > 0) {
                runCatching { listState.scrollToItem(total - 1) }
            }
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

    // 外层底色：右侧栏推开主界面后，露出来的地方是页面底色而不是黑屏
    Box(modifier = Modifier.fillMaxSize().background(extra.pageBackground)) {
    // 右侧栏打开时把整个主界面（含左侧抽屉）向左推，做出「主页被推到一边」的效果，
    // 与左侧 DismissibleNavigationDrawer 的表现一致：内容整体跟着位移，不是盖一层遮罩。
    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset {
                androidx.compose.ui.unit.IntOffset(
                    -(rightPanelProgress * rightPanelWidthPx).toInt(), 0
                )
            }
    ) {
    // 左侧栏：直角贴边，不再用圆角与投影，避免和屏幕边缘之间出现缝隙
    DismissibleNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(304.dp)
                    .background(extra.drawerFill)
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
                            color = extra.glassFill,
                            border = BorderStroke(1.dp, extra.navBarBorder),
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
                            color = extra.glassFill,
                            border = BorderStroke(1.dp, extra.navBarBorder),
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
                        if (onBack != null) {
                            DrawerEntry(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                title = "返回社交",
                                subtitle = "会话 / 通讯录 / 朋友圈",
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onBack()
                                }
                            )
                        }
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
                            title = "Agent 角色",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenRolesAndNotes()
                            }
                        )
                        DrawerEntry(
                            icon = Icons.Outlined.Forum,
                            title = "消息 · 聊天",
                            subtitle = "会话列表 / 通讯录",
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenMessages()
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
                    val pinned = remember(visibleConversations) { visibleConversations.filter { it.isPinned } }
                    val recent = remember(visibleConversations) { visibleConversations.filter { !it.isPinned } }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        if (pinned.isNotEmpty()) {
                            item(key = "header_pinned") {
                                DrawerSectionHeader(
                                    title = "置顶",
                                    onClickMore = null
                                )
                            }
                            items(pinned, key = { it.id }) { conv ->
                                DrawerConversationRow(
                                    title = conv.title,
                                    selected = conv.id == activeConversation?.id,
                                    pinned = true,
                                    running = conv.id in runningIds,
                                    queuedCount = queuedMap[conv.id]?.size ?: 0,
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
                                onClickMore = null
                            )
                        }
                        items(recent, key = { it.id }) { conv ->
                            DrawerConversationRow(
                                title = conv.title,
                                selected = conv.id == activeConversation?.id,
                                pinned = false,
                                running = conv.id in runningIds,
                                queuedCount = queuedMap[conv.id]?.size ?: 0,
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
                // 霜蓝顶栏：整条玻璃胶囊（对标 lvyou .nav-bar 的毛玻璃）
                FrostTopBar {
                    // 左：菜单（无独立底色，靠胶囊玻璃承托）
                    FrostBarIconButton(
                        icon = Icons.Outlined.Menu,
                        contentDescription = "菜单",
                        onClick = { scope.launch { drawerState.open() } },
                        size = 44.dp
                    )

                    // 中：头像 + 名字 + 当前模型，点按切换 API profile
                    Box(modifier = Modifier.weight(1f)) {
                        FrostTopBarTitle(
                            title = activeProfile?.name ?: "PocketAgent",
                            subtitle = activeProfile?.model ?: "未配置 API",
                            onClick = {
                                if (profiles.isEmpty()) onOpenApiSettings()
                                else showProfileMenu = true
                            }
                        )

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

                    // 右：无障碍状态 + 小程序侧栏 + 清空/设置（都在同一胶囊内）
                    FrostBarIconButton(
                        icon = Icons.Outlined.AccessibilityNew,
                        contentDescription = "无障碍状态",
                        onClick = { showAccessibilityDialog = true },
                        tint = if (accessibilityConnected) extra.toolAccent
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FrostBarIconButton(
                        icon = Icons.Outlined.Widgets,
                        contentDescription = "小程序",
                        onClick = { openRightPanel() }
                    )
                    FrostBarIconButton(
                        icon = if (messages.isNotEmpty()) Icons.Outlined.DeleteOutline
                        else Icons.Outlined.Settings,
                        contentDescription = if (messages.isNotEmpty()) "清空对话" else "设置",
                        onClick = {
                            if (messages.isNotEmpty()) viewModel.clearCurrentConversation()
                            else onOpenApiSettings()
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extra.pageBackground)
                    .drawBehind {
                        // 浅色：双角落柔和光晕；深色：极淡冷蓝光晕，避免整屏死黑
                        if (!extra.isDark) {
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
                        } else {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x33202C4E),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.08f, -size.height * 0.04f),
                                    radius = size.width * 1.25f
                                )
                            )
                        }
                    }
                    .padding(top = innerPadding.calculateTopPadding())
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .imePadding()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (rows.isEmpty() && !runningHere) {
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
                                    is ChatRow.AssistantRow -> "t${row.turnKey}"
                                }
                            }) { row ->
                                when (row) {
                                    is ChatRow.UserRow -> UserMessageBlock(
                                        message = row.message,
                                        onLongPress = { actionTarget = row.message }
                                    )
                                    is ChatRow.AssistantRow -> {
                                        val isLastRow = row == rows.lastOrNull()
                                        val streamingThisTurn = mergeIntoLastAssistant && isLastRow
                                        AssistantBlock(
                                            turnKey = row.turnKey,
                                            message = row.message,
                                            steps = row.steps,
                                            cards = row.cards,
                                            isLast = isLastRow,
                                            canRegenerate = !runState.isRunning,
                                            isStreaming = streamingThisTurn,
                                            liveStatus = if (streamingThisTurn) runState.statusText else "",
                                            liveReasoning = if (streamingThisTurn) runState.streamingReasoning else "",
                                            liveContent = if (streamingThisTurn) runState.streamingContent else "",
                                            liveSteps = if (streamingThisTurn) liveSteps else emptyList(),
                                            variantCount = row.variantCount,
                                            variantIndex = row.variantIndex,
                                            onLongPress = { actionTarget = row.message },
                                            onCopy = { clipboard.setText(AnnotatedString(row.message.content)) },
                                            onRegenerate = { viewModel.regenerateResponse() },
                                            onCardAction = { prompt ->
                                                val msg = prompt.trim()
                                                if (msg.isNotEmpty()) {
                                                    viewModel.sendMessage(msg)
                                                }
                                            },
                                            onPlanStepToggle = { goalId, stepIndex ->
                                                viewModel.togglePlanStep(goalId, stepIndex)
                                            },
                                            mcpAuthServerId = mcpAuthState.serverId,
                                            mcpAuthStatus = mcpAuthState.status,
                                            mcpAuthWaiting = mcpAuthState.waiting,
                                            onMcpOAuthCallback = { uri, serverId ->
                                                viewModel.handleMcpOAuthCallback(uri, serverId)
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
                            }
                            if (showSeparateStreamingBlock) {
                                item(key = "streaming") {
                                    StreamingBlock(
                                        status = runState.statusText,
                                        reasoning = runState.streamingReasoning,
                                        content = runState.streamingContent,
                                        steps = liveSteps
                                    )
                                }
                            }
                            // 排队中的消息：可以删除或立即发送
                            if (queuedHere.isNotEmpty()) {
                                item(key = "queued") {
                                    QueuedMessagesBlock(
                                        messages = queuedHere,
                                        onRemove = { viewModel.removeQueuedMessage(activeConversation?.id ?: 0L, it) }
                                    )
                                }
                            }
                        }
                    }

                    // 回到底部：用户向上翻阅后出现，点击跳回最新消息
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !atBottom,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp),
                        enter = androidx.compose.animation.fadeIn() +
                            androidx.compose.animation.scaleIn(initialScale = 0.8f),
                        exit = androidx.compose.animation.fadeOut() +
                            androidx.compose.animation.scaleOut(targetScale = 0.8f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    autoFollow = true
                                    forceScrollTick += 1
                                    scope.launch {
                                        val total = rows.size +
                                            (if (showSeparateStreamingBlock) 1 else 0) +
                                            (if (queuedHere.isNotEmpty()) 1 else 0)
                                        if (total > 0) {
                                            runCatching { listState.animateScrollToItem(total - 1) }
                                        }
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "回到底部",
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    // 底部输入区：真实高斯模糊底 + 半透明玻璃（深色用冷调玻璃，不发灰）
                    RealBlurBackdrop(
                        modifier = Modifier.matchParentSize(),
                        blurRadius = 28.dp,
                        tintAlpha = 0.62f,
                        tintColor = if (extra.isDark) extra.glassFillStrong else null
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
                                    val dimmed = showModelCard || showModelPicker || showRoleCard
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
                                                    speedMode.label,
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

                                            // 二级卡片：极速 / 快速 / 专家
                                            DropdownMenu(
                                                expanded = showModelCard,
                                                onDismissRequest = { showModelCard = false },
                                                offset = androidx.compose.ui.unit.DpOffset(30.dp, (-4).dp),
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = extra.cardElevated,
                                                border = BorderStroke(1.dp, extra.borderSubtle),
                                                shadowElevation = 0.dp
                                            ) {
                                                Column(modifier = Modifier.width(214.dp)) {
                                                    ModelOptionRow(
                                                        title = MainViewModel.SpeedMode.TURBO.label,
                                                        subtitle = null,
                                                        badge = MainViewModel.SpeedMode.TURBO.badge,
                                                        selected = speedMode == MainViewModel.SpeedMode.TURBO,
                                                        onClick = {
                                                            viewModel.setSpeedMode(MainViewModel.SpeedMode.TURBO)
                                                            showModelCard = false
                                                        }
                                                    )
                                                    HorizontalDivider(color = extra.borderSoft)
                                                    ModelOptionRow(
                                                        title = MainViewModel.SpeedMode.FAST.label,
                                                        subtitle = null,
                                                        badge = MainViewModel.SpeedMode.FAST.badge,
                                                        selected = speedMode == MainViewModel.SpeedMode.FAST,
                                                        onClick = {
                                                            viewModel.setSpeedMode(MainViewModel.SpeedMode.FAST)
                                                            showModelCard = false
                                                        }
                                                    )
                                                    HorizontalDivider(color = extra.borderSoft)
                                                    ModelOptionRow(
                                                        title = MainViewModel.SpeedMode.EXPERT.label,
                                                        subtitle = null,
                                                        badge = MainViewModel.SpeedMode.EXPERT.badge,
                                                        selected = speedMode == MainViewModel.SpeedMode.EXPERT,
                                                        onClick = {
                                                            viewModel.setSpeedMode(MainViewModel.SpeedMode.EXPERT)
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
                                                "管理角色",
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

                            // 计划模式：自动 / 总是 / 关闭
                            Box {
                                CapabilityPill(
                                    label = "计划",
                                    selected = planMode != MainViewModel.PlanMode.OFF,
                                    icon = Icons.Outlined.Flag,
                                    trailing = planMode.label,
                                    chevron = true,
                                    onClick = { showPlanMenu = true }
                                )
                                DropdownMenu(
                                    expanded = showPlanMenu,
                                    onDismissRequest = { showPlanMenu = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, (-6).dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = extra.cardElevated,
                                    border = BorderStroke(1.dp, extra.borderSubtle),
                                    shadowElevation = 0.dp
                                ) {
                                    Column(modifier = Modifier.width(250.dp)) {
                                        PlanModeRow(
                                            title = "自动",
                                            desc = "检测到多步任务才拆计划",
                                            selected = planMode == MainViewModel.PlanMode.AUTO,
                                            onClick = {
                                                viewModel.setPlanMode(MainViewModel.PlanMode.AUTO)
                                                showPlanMenu = false
                                            }
                                        )
                                        HorizontalDivider(color = extra.borderSoft)
                                        PlanModeRow(
                                            title = "总是",
                                            desc = "每轮都先拆解成步骤",
                                            selected = planMode == MainViewModel.PlanMode.ALWAYS,
                                            onClick = {
                                                viewModel.setPlanMode(MainViewModel.PlanMode.ALWAYS)
                                                showPlanMenu = false
                                            }
                                        )
                                        HorizontalDivider(color = extra.borderSoft)
                                        PlanModeRow(
                                            title = "关闭",
                                            desc = "不鼓励用计划，直接做",
                                            selected = planMode == MainViewModel.PlanMode.OFF,
                                            onClick = {
                                                viewModel.setPlanMode(MainViewModel.PlanMode.OFF)
                                                showPlanMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // 技能胶囊：选择本轮挂载的 skill
                            Box {
                                val skillList by viewModel.skills.collectAsStateWithLifecycle()
                                val pickedSkillIds by viewModel.selectedSkillIds.collectAsStateWithLifecycle()
                                val activeSkills = remember(skillList, pickedSkillIds) {
                                    skillList.filter { it.id in pickedSkillIds && it.enabled }
                                }
                                CapabilityPill(
                                    label = if (activeSkills.isEmpty()) "技能" else activeSkills.first().name,
                                    selected = activeSkills.isNotEmpty(),
                                    icon = Icons.Outlined.AutoAwesome,
                                    trailing = if (activeSkills.size > 1) "+${activeSkills.size - 1}" else null,
                                    chevron = true,
                                    onClick = { showSkillPanel = true }
                                )
                                DropdownMenu(
                                    expanded = showSkillPanel,
                                    onDismissRequest = { showSkillPanel = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, (-6).dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = extra.cardElevated,
                                    border = BorderStroke(1.dp, extra.borderSubtle),
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = "选择本轮要用的技能",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                    val enabledSkills = skillList.filter { it.enabled }
                                    if (enabledSkills.isEmpty()) {
                                        Text(
                                            text = "还没有启用的技能，去「技能」页新建或开启",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                    enabledSkills.forEach { skill ->
                                        val picked = skill.id in pickedSkillIds
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = "${skill.emoji} ${skill.name}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (skill.description.isNotBlank()) {
                                                        Text(
                                                            text = skill.description,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            },
                                            trailingIcon = {
                                                if (picked) {
                                                    Icon(
                                                        Icons.Outlined.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            },
                                            onClick = { viewModel.toggleSkill(skill.id) }
                                        )
                                    }
                                    HorizontalDivider(color = extra.borderSoft)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "管理技能…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showSkillPanel = false
                                            onOpenSkills()
                                        }
                                    )
                                    if (pickedSkillIds.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "清空本轮技能",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            onClick = { viewModel.clearSkills() }
                                        )
                                    }
                                }
                            }

                            // 工具卡片：实用工具 / 手机操控 / 我的工具 / MCP 收进一张面板
                            val utilityEnabled = activeConversation?.enableUtilityTools ?: true
                            val deviceEnabled = activeConversation?.enableDeviceTools ?: false
                            val customEnabled = activeConversation?.enableCustomTools ?: true
                            val mcpEnabled = activeConversation?.enableMcpTools ?: true
                            val enabledToolCount = remember(utilityEnabled, deviceEnabled, customEnabled, mcpEnabled) {
                                listOf(utilityEnabled, deviceEnabled, customEnabled, mcpEnabled).count { it }
                            }
                            Box {
                                CapabilityPill(
                                    label = "工具",
                                    selected = enabledToolCount > 0,
                                    icon = Icons.Outlined.Build,
                                    trailing = "$enabledToolCount/4",
                                    chevron = true,
                                    onClick = { showToolPanel = true }
                                )
                                DropdownMenu(
                                    expanded = showToolPanel,
                                    onDismissRequest = { showToolPanel = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, (-6).dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = extra.cardElevated,
                                    border = BorderStroke(1.dp, extra.borderSubtle),
                                    shadowElevation = 0.dp
                                ) {
                                    ToolsPanel(
                                        utilityEnabled = utilityEnabled,
                                        deviceEnabled = deviceEnabled,
                                        customEnabled = customEnabled,
                                        mcpEnabled = mcpEnabled,
                                        accessibilityConnected = accessibilityConnected,
                                        customToolCount = customToolCount,
                                        mcpServerCount = mcpServerCount,
                                        onToggleUtility = { viewModel.toggleUtilityTools(it) },
                                        onToggleDevice = { next ->
                                            viewModel.toggleDeviceTools(next)
                                            if (next && !accessibilityConnected) {
                                                showToolPanel = false
                                                showAccessibilityDialog = true
                                            }
                                        },
                                        onToggleCustom = { viewModel.toggleCustomTools(it) },
                                        onToggleMcp = { viewModel.toggleMcpTools(it) },
                                        onOpenMcp = {
                                            showToolPanel = false
                                            onOpenMcp()
                                        },
                                        onOpenToolsOverview = {
                                            showToolPanel = false
                                            onOpenToolsOverview()
                                        }
                                    )
                                }
                            }

                            // 上下文用量：胶囊按钮 + 圆环，点击弹出详情卡
                            val ctxTokens = runState.contextTokens
                            val ctxLimit = contextWindowOf(activeProfile?.model.orEmpty())
                            val ctxProgress = if (ctxLimit > 0) {
                                (ctxTokens.toFloat() / ctxLimit).coerceIn(0f, 1f)
                            } else 0f
                            val ctxColor = when {
                                ctxProgress >= 0.9f -> MaterialTheme.colorScheme.error
                                ctxProgress >= 0.7f -> extra.warning
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Box {
                                CapabilityPill(
                                    label = "上下文",
                                    selected = ctxProgress >= 0.7f,
                                    icon = Icons.Outlined.Memory,
                                    trailing = if (ctxLimit > 0) formatContext(ctxLimit) else null,
                                    chevron = true,
                                    ringProgress = ctxProgress,
                                    ringColor = ctxColor,
                                    onClick = { showUsageCard = true }
                                )
                                DropdownMenu(
                                    expanded = showUsageCard,
                                    onDismissRequest = { showUsageCard = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, (-6).dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = extra.cardElevated,
                                    border = BorderStroke(1.dp, extra.borderSubtle),
                                    shadowElevation = 0.dp
                                ) {
                                    UsageDetailCard(
                                        contextTokens = ctxTokens,
                                        contextLimit = ctxLimit,
                                        sessionTokens = runState.sessionTokens,
                                        totalTokens = usageOverview.totalTokens,
                                        quotaTotal = currentQuotaTotal,
                                        requestCount = runState.requestCount,
                                        lastCompletionTokens = runState.lastCompletionTokens,
                                        onOpenUsage = {
                                            showUsageCard = false
                                            onOpenUsage()
                                        }
                                    )
                                }
                            }
                        }

                        // 用量仪表条已收进上方「上下文」胶囊按钮，这里不再重复展示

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
                                // 左：语音 / 拍照入口（点一次开始识别，再点完成，或无声2秒自动完成）
                                val micListening = voiceState.listening
                                val micRecognizing = voiceState.recognizing
                                val micBusy = micListening || micRecognizing
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .then(
                                            when {
                                                micListening -> Modifier.background(extra.coral.copy(alpha = 0.16f))
                                                micRecognizing -> Modifier.background(extra.thinkingBg)
                                                else -> Modifier.background(Color.Transparent)
                                            }
                                        )
                                        .clickable(enabled = !micRecognizing) {
                                            if (micListening) viewModel.stopVoiceInput()
                                            else startVoiceWithPermission()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        micRecognizing -> CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        micListening -> Icon(
                                            Icons.Outlined.Stop,
                                            contentDescription = "点击完成识别",
                                            tint = extra.coral,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        else -> Icon(
                                            Icons.Outlined.Mic,
                                            contentDescription = "点击开始语音输入",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(4.dp))

                                // 中：输入区 / 点击说话
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (micListening) viewModel.stopVoiceInput()
                                                else inputFocus.requestFocus()
                                            },
                                            onLongClick = {
                                                if (!micBusy) startVoiceWithPermission()
                                            }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (inputText.isEmpty() && !micBusy) {
                                        Text(
                                            text = "发消息，或点击左侧麦克风说话",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (micBusy) {
                                        Text(
                                            text = when {
                                                voiceState.partialText.isNotBlank() -> voiceState.partialText
                                                micRecognizing -> "正在识别语音…"
                                                else -> "正在聆听… 再点完成 / 静默2秒自动完成"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (micListening) extra.coral else MaterialTheme.colorScheme.primary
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
                                    // +：更多入口（精简为单一干净入口）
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
    }  // 主内容 Box 收尾（右侧栏打开时它整体左移）

        // 打开后，点一下被推开的主界面即可收起（和左侧抽屉点内容区关闭一致）。
        // 注意必须画在面板“之前”，否则这层全屏点击区会盖住面板，里面的按钮就点不动了。
        if (rightPanelOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { rightPanelOpen = false }
            )
        }
        // 右侧栏：小程序网格（贴右边缘；打开时主界面整体左移，露出面板）
        // 不再铺全屏黑色遮罩 —— 左侧抽屉也没有遮罩，一致性更好。
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(rightPanelWidth)
                .offset {
                    androidx.compose.ui.unit.IntOffset(
                        ((1f - rightPanelProgress) * rightPanelWidthPx).toInt(), 0
                    )
                }
                .background(extra.drawerFill)
                .pointerInput(Unit) {
                    // 打开后直接在面板上右滑即可收起，与左侧抽屉拖动面板一致。
                    // 统一公式：progress -= dragAmount / width
                    //   关闭时向左拖（负值）→ progress 增大 → 展开
                    //   打开时向右拖（正值）→ progress 减小 → 收起
                    detectHorizontalDragGestures(
                        onDragStart = { rightPanelDragging = true },
                        onDragEnd = {
                            rightPanelDragging = false
                            rightPanelOpen = rightPanelProgress > 0.4f
                        },
                        onDragCancel = {
                            rightPanelDragging = false
                            rightPanelOpen = rightPanelProgress > 0.4f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        rightPanelProgress =
                            (rightPanelProgress - dragAmount / rightPanelWidthPx)
                                .coerceIn(0f, 1f)
                    }
                }
        ) {
            MiniAppsSideSheet(
                apps = miniAppList,
                onOpenApp = { app ->
                    rightPanelOpen = false
                    onOpenMiniApp(app.id)
                },
                onOpenAll = {
                    rightPanelOpen = false
                    onOpenMiniApps()
                },
                onOpenTools = {
                    rightPanelOpen = false
                    onOpenMiniAppTools()
                },
                onClose = { rightPanelOpen = false }
            )
        }
        // 收起时的右边缘热区：从这里左滑即可唤出。
        // 宽度必须 > 系统返回手势的 inset（通常 20~24dp）：如果热区正好压在那条 24dp 上，
        // 手指一滑就被系统当成「返回」，我们根本收不到事件 —— 之前「左滑没用」就是这个原因。
        // systemGestureExclusion 在 Android 上每种边缘最多只让排除 200dp 高度，
        // 所以不能只靠它，得把热区放到手势区之外。
        if (!rightPanelOpen) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(56.dp)
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { rightPanelDragging = true },
                        onDragEnd = {
                            rightPanelDragging = false
                            rightPanelOpen = rightPanelProgress > 0.4f
                        },
                        onDragCancel = {
                            rightPanelDragging = false
                            rightPanelOpen = rightPanelProgress > 0.4f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        rightPanelProgress =
                            (rightPanelProgress - dragAmount / rightPanelWidthPx)
                                .coerceIn(0f, 1f)
                    }
                }
        )
        }
    }
}

/** 右侧栏：小程序网格（直角贴右边缘，无圆角）。 */
@Composable
private fun MiniAppsSideSheet(
    apps: List<MiniAppEntity>,
    onOpenApp: (MiniAppEntity) -> Unit,
    onOpenAll: () -> Unit,
    onOpenTools: () -> Unit,
    onClose: () -> Unit
) {
    val extra = LocalPocketColors.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "我的小程序",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "关闭",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = extra.borderSoft)
        if (apps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "还没有小程序\n在对话里说「给我做一个小程序」",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                gridItems(apps, key = { it.id }) { app ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenApp(app) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(extra.accentGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(app.emoji.ifBlank { "🧩" }, fontSize = 22.sp)
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = extra.borderSoft)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = extra.surfaceSoft,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenAll() }
            ) {
                Text(
                    text = "全部小程序",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = extra.surfaceSoft,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenTools() }
            ) {
                Text(
                    text = "小程序工具",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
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
    /** 非 null 时用圆环代替左侧图标（用于上下文占用等比例指标）。 */
    ringProgress: Float? = null,
    ringColor: Color = accentColor,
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
            if (ringProgress != null) {
                TokenRing(
                    progress = ringProgress,
                    size = 16.dp,
                    strokeWidth = 2.dp,
                    ringColor = ringColor,
                    centerText = "${(ringProgress * 100).toInt()}",
                    centerTextSize = 6
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
                )
            }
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

/** 工具面板：把四类工具开关收进一张卡，避免能力行被挤满。 */
@Composable
private fun ToolsPanel(
    utilityEnabled: Boolean,
    deviceEnabled: Boolean,
    customEnabled: Boolean,
    mcpEnabled: Boolean,
    accessibilityConnected: Boolean,
    customToolCount: Int,
    mcpServerCount: Int,
    onToggleUtility: (Boolean) -> Unit,
    onToggleDevice: (Boolean) -> Unit,
    onToggleCustom: (Boolean) -> Unit,
    onToggleMcp: (Boolean) -> Unit,
    onOpenMcp: () -> Unit,
    onOpenToolsOverview: () -> Unit
) {
    val extra = LocalPocketColors.current

    Column(modifier = Modifier.width(300.dp).padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "本次对话可用的工具",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "查看全部",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenToolsOverview)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        HorizontalDivider(color = extra.borderSoft)

        ToolToggleRow(
            icon = Icons.Outlined.Build,
            title = "实用工具",
            subtitle = "卡片、计算、提醒、网页摘要",
            enabled = utilityEnabled,
            onToggle = onToggleUtility
        )
        ToolToggleRow(
            icon = Icons.Outlined.PhoneAndroid,
            title = "手机操控",
            subtitle = if (deviceEnabled && !accessibilityConnected) {
                "需要无障碍授权，点击开启会引导设置"
            } else {
                "读取屏幕、点击、输入、滑动"
            },
            enabled = deviceEnabled,
            warn = deviceEnabled && !accessibilityConnected,
            onToggle = onToggleDevice
        )
        ToolToggleRow(
            icon = Icons.Outlined.Extension,
            title = "我的工具",
            subtitle = if (customToolCount > 0) "$customToolCount 个自定义工具" else "还没有自定义工具",
            enabled = customEnabled,
            onToggle = onToggleCustom
        )
        ToolToggleRow(
            icon = Icons.Outlined.Hub,
            title = "MCP 工具",
            subtitle = if (mcpServerCount > 0) "$mcpServerCount 个服务器已安装" else "未安装，点击去添加",
            enabled = mcpEnabled,
            onToggle = {
                if (mcpServerCount == 0) onOpenMcp() else onToggleMcp(it)
            }
        )
    }
}

@Composable
private fun ToolToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    warn: Boolean = false,
    onToggle: (Boolean) -> Unit
) {
    val extra = LocalPocketColors.current
    val accent = if (warn) extra.warning else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (enabled) accent.copy(alpha = 0.14f) else extra.surfaceSoft
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (warn) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        // 开关：纯视觉，点击整行生效
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 20.dp)
                .clip(CircleShape)
                .background(if (enabled) accent else extra.borderSoft)
        ) {
            Box(
                modifier = Modifier
                    .align(if (enabled) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 2.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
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

/** 上下文 / 本轮 / 累计 / 额度 的详情卡（点击「上下文」胶囊按钮弹出）。 */
@Composable
private fun UsageDetailCard(
    contextTokens: Long,
    contextLimit: Long,
    sessionTokens: Long,
    totalTokens: Long,
    quotaTotal: Long,
    requestCount: Int,
    lastCompletionTokens: Long,
    onOpenUsage: () -> Unit
) {
    val extra = LocalPocketColors.current
    val ctxProgress = if (contextLimit > 0) {
        (contextTokens.toFloat() / contextLimit).coerceIn(0f, 1f)
    } else 0f
    val quotaProgress = if (quotaTotal > 0) {
        (totalTokens.toFloat() / quotaTotal).coerceIn(0f, 1f)
    } else 0f
    val ctxColor = when {
        ctxProgress >= 0.9f -> MaterialTheme.colorScheme.error
        ctxProgress >= 0.7f -> extra.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val quotaColor = when {
        quotaProgress >= 0.9f -> MaterialTheme.colorScheme.error
        quotaProgress >= 0.7f -> extra.warning
        else -> extra.toolAccent
    }

    Column(modifier = Modifier.width(280.dp).padding(16.dp)) {
        Text(
            text = "用量详情",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(14.dp))

        // 上下文占用
        Row(verticalAlignment = Alignment.CenterVertically) {
            TokenRing(
                progress = ctxProgress,
                size = 40.dp,
                strokeWidth = 4.dp,
                ringColor = ctxColor,
                centerText = "${(ctxProgress * 100).toInt()}",
                centerTextSize = 10
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "上下文占用",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (contextLimit > 0) {
                        "${formatTokens(contextTokens)} / ${formatTokens(contextLimit)}"
                    } else {
                        formatTokens(contextTokens)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = extra.borderSoft)
        Spacer(Modifier.height(14.dp))

        UsageDetailRow("本次会话累计", formatTokens(sessionTokens))
        Spacer(Modifier.height(10.dp))
        UsageDetailRow("请求轮次", "$requestCount 次")
        Spacer(Modifier.height(10.dp))
        UsageDetailRow("最近一次输出", formatTokens(lastCompletionTokens))

        if (quotaTotal > 0) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = extra.borderSoft)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TokenRing(
                    progress = quotaProgress,
                    size = 40.dp,
                    strokeWidth = 4.dp,
                    ringColor = quotaColor,
                    centerText = "${(quotaProgress * 100).toInt()}",
                    centerTextSize = 10
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "套餐额度",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatTokens(totalTokens)} / ${formatTokens(quotaTotal)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Spacer(Modifier.height(10.dp))
            UsageDetailRow("历史累计", formatTokens(totalTokens))
        }

        Spacer(Modifier.height(16.dp))
        TextButton(
            onClick = onOpenUsage,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("查看完整统计")
        }
    }
}

@Composable
private fun UsageDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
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

/** 计划模式卡片里的一行。 */
@Composable
private fun PlanModeRow(
    title: String,
    desc: String,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    val shape = RoundedCornerShape(14.dp)
    // 注意：不用 Surface 的 clickable（Surface 自带点击语义，容易吃掉事件）。
    // 直接 Box + background + border + clickable，点击区域稳定。
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) extra.thinkingBg else extra.surfaceSoft)
            .border(
                1.dp,
                if (selected) extra.thinkingAccent.copy(alpha = 0.55f) else extra.borderSubtle,
                shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
    val quickPromptsRaw = activeRole?.quickPromptsJson ?: "[]"
    val rolePrompts = remember(quickPromptsRaw) {
        runCatching {
            markdownJson.decodeFromString<List<String>>(quickPromptsRaw)
        }.getOrDefault(emptyList())
    }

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

        val examples = if (rolePrompts.isNotEmpty()) {
            rolePrompts.map { it to "快捷指令" }
        } else {
            listOf(
                "搜索今日科技热点并总结 3 条重点" to "联网检索 + 摘要",
                "明早 8 点提醒我吃药" to "闹钟提醒",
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

/** RikkaHub 风格：左对齐气泡 + 可折叠 ReAct 过程 + 卡片 + 流式/定稿正文 + 底部操作行。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AssistantBlock(
    turnKey: Long,
    message: MessageEntity,
    steps: List<AgentStep>,
    cards: List<CardPayload>,
    isLast: Boolean,
    canRegenerate: Boolean,
    isStreaming: Boolean = false,
    liveStatus: String = "",
    liveReasoning: String = "",
    liveContent: String = "",
    liveSteps: List<AgentStep> = emptyList(),
    variantCount: Int = 1,
    variantIndex: Int = 1,
    onLongPress: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onVariantSwitch: (Int) -> Unit = {},
    onCardAction: ((String) -> Unit)? = null,
    /** 计划卡：点击某一步直接勾选（goalId, 下标从 0 开始）。 */
    onPlanStepToggle: ((Long, Int) -> Unit)? = null,
    mcpAuthServerId: Long = 0L,
    mcpAuthStatus: String? = null,
    mcpAuthWaiting: Boolean = false,
    onMcpOAuthCallback: ((android.net.Uri, Long?) -> Unit)? = null
) {
    val extra = LocalPocketColors.current
    var expandedStep by remember(turnKey) { mutableIntStateOf(-1) }
    // 执行过程默认折叠：运行时也只显示一行摘要，用户想细看再点开
    var processExpanded by remember(turnKey) { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    // 当下一轮已开始流式正文且当前末条落库回复还带有 toolCallsJson，把它的过渡文字归入过程时间线
    val interimMovedToSteps = isStreaming &&
        !message.toolCallsJson.isNullOrBlank() &&
        message.content.isNotBlank() &&
        liveContent.isNotBlank()

    val displaySteps = remember(steps, liveSteps, isStreaming, interimMovedToSteps, message.content) {
        val base = buildList {
            addAll(steps)
            if (interimMovedToSteps && steps.none { it.kind == StepKind.TEXT && it.title == message.content }) {
                add(AgentStep(kind = StepKind.TEXT, title = message.content, detail = null))
            }
            if (isStreaming && liveSteps.isNotEmpty()) {
                if (isEmpty()) {
                    addAll(liveSteps)
                } else {
                    val tail = liveSteps.last()
                    val recentTitles = takeLast(2).map { it.title }
                    if (tail.title !in recentTitles) {
                        add(tail)
                    }
                }
            }
        }
        base
    }

    val bodyText = when {
        isStreaming && liveContent.isNotBlank() -> liveContent
        interimMovedToSteps -> ""
        else -> message.content
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 头像 + 名字在气泡上方（整个 ReAct 回合始终只有一个头像）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(extra.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (message.isError) "请求异常" else "PocketAgent",
                style = MaterialTheme.typography.labelMedium,
                color = if (message.isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp))
                .background(
                    if (message.isError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                    else extra.assistantSurface
                )
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (isStreaming) {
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
                        text = liveStatus.ifBlank { "PocketAgent 正在执行..." },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (displaySteps.isNotEmpty() || (isStreaming && liveReasoning.isNotBlank())) {
                ProcessCollapsibleSection(
                    stepCount = displaySteps.size,
                    isRunning = isStreaming,
                    expanded = processExpanded,
                    onToggle = { processExpanded = !processExpanded }
                ) {
                    if (displaySteps.isNotEmpty()) {
                        AgentTimeline(
                            steps = displaySteps,
                            expandedIndex = expandedStep.takeIf { it >= 0 },
                            onStepClick = { index ->
                                expandedStep = if (expandedStep == index) -1 else index
                            }
                        )
                    }
                    if (isStreaming && liveReasoning.isNotBlank()) {
                        if (displaySteps.isNotEmpty()) Spacer(Modifier.height(8.dp))
                        ThinkingPreviewCard(reasoning = liveReasoning)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            cards.forEach { card ->
                RichCard(
                    card = card,
                    onAction = { prompt -> onCardAction?.invoke(prompt) },
                    onDismiss = {},
                    onPlanStepToggle = onPlanStepToggle,
                    mcpAuthServerId = mcpAuthServerId,
                    mcpAuthStatus = mcpAuthStatus,
                    mcpAuthWaiting = mcpAuthWaiting,
                    onMcpOAuthCallback = { uri -> onMcpOAuthCallback?.invoke(uri, card.mcpServerId) }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (bodyText.isNotBlank()) {
                com.pocketagent.app.ui.components.MarkdownText(
                    text = bodyText,
                    color = if (message.isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface
                )
            }

            if (!isStreaming) {
                Spacer(Modifier.height(4.dp))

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

    }
}

/** 过程时间线外层折叠条：默认折叠只显示摘要，点击可随时展开看明细。 */
@Composable
private fun ProcessCollapsibleSection(
    stepCount: Int,
    isRunning: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val extra = LocalPocketColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extra.surfaceSoft,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (isRunning) Icons.Outlined.Psychology else Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (isRunning) extra.thinkingAccent else extra.toolAccent
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        isRunning && stepCount > 0 -> "执行过程 · $stepCount 步 · 点击展开"
                        isRunning -> "思考与执行过程 · 点击展开"
                        stepCount > 0 -> "执行过程 · $stepCount 步 · 点击展开"
                        else -> "执行过程 · 点击展开"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "收起过程" else "展开过程",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** 排队中的消息：等当前这一轮结束后自动发送。 */
@Composable
private fun QueuedMessagesBlock(
    messages: List<com.pocketagent.app.agent.QueuedMessage>,
    onRemove: (Long) -> Unit
) {
    val extra = LocalPocketColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(extra.surfaceSoft)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Schedule,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "排队中 ${messages.size} 条（当前这轮结束后自动发送）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        messages.forEach { q ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = q.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onRemove(q.id) },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "移除",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

    }
}

@Composable
private fun StreamingBlock(
    status: String,
    reasoning: String,
    content: String,
    steps: List<AgentStep> = emptyList()
) {
    val extra = LocalPocketColors.current
    var expandedStep by remember { mutableIntStateOf(-1) }
    // 执行过程默认折叠
    var processExpanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        // 头像 + 名字在气泡上方（与 AssistantBlock 一致）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(extra.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "PocketAgent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp))
                .background(extra.assistantSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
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

            if (steps.isNotEmpty() || reasoning.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                ProcessCollapsibleSection(
                    stepCount = steps.size,
                    isRunning = true,
                    expanded = processExpanded,
                    onToggle = { processExpanded = !processExpanded }
                ) {
                    if (steps.isNotEmpty()) {
                        AgentTimeline(
                            steps = steps,
                            expandedIndex = expandedStep.takeIf { it >= 0 },
                            onStepClick = { index ->
                                expandedStep = if (expandedStep == index) -1 else index
                            }
                        )
                    }
                    if (reasoning.isNotBlank()) {
                        if (steps.isNotEmpty()) Spacer(Modifier.height(8.dp))
                        ThinkingPreviewCard(reasoning = reasoning)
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
}

/** 实时推理摘要框：默认收起，点开后可滚动查看。 */
@Composable
private fun ThinkingPreviewCard(reasoning: String) {
    val extra = LocalPocketColors.current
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = reasoning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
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
