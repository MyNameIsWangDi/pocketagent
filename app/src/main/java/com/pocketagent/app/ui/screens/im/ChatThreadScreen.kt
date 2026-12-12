package com.pocketagent.app.ui.screens.im

import androidx.activity.compose.BackHandler
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.dedupeCards
import com.pocketagent.app.data.social.SocialTtsHelper
import com.pocketagent.app.data.social.SocialAiStep
import com.pocketagent.app.data.social.SocialBot
import com.pocketagent.app.data.social.SocialChain
import com.pocketagent.app.data.social.SocialCheckinCard
import com.pocketagent.app.data.social.SocialPostDraft
import com.pocketagent.app.data.social.SocialScheduledMsg
import com.pocketagent.app.data.social.SocialSurveyCard
import com.pocketagent.app.data.social.SocialVoiceFx
import com.pocketagent.app.ui.theme.PocketMotion
import com.pocketagent.app.data.social.SocialChatBundle
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialMiniAppCard
import com.pocketagent.app.data.social.SocialFileBundle
import com.pocketagent.app.data.social.SocialFileItem
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.data.social.SocialPoll
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialPostCard
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialReplyRef
import com.pocketagent.app.data.social.SocialSearchCard
import com.pocketagent.app.data.social.formatPriceCents
import com.pocketagent.app.ui.aura.AuraIcon
import com.pocketagent.app.ui.aura.AuraIconKey
import com.pocketagent.app.ui.aura.LocalAuraColors
import com.pocketagent.app.ui.aura.auraBubbleShape
import com.pocketagent.app.ui.aura.auraSquish
import com.pocketagent.app.ui.components.AgentProcessSection
import com.pocketagent.app.ui.theme.LocalUiStyle
import com.pocketagent.app.ui.components.AgentStep
import com.pocketagent.app.ui.components.AgentTimeline
import com.pocketagent.app.ui.screens.im.file.FilePreviewDialog
import com.pocketagent.app.ui.components.AiThinkingPill
import com.pocketagent.app.ui.components.AuraTip
import com.pocketagent.app.ui.components.CompanionAvatar
import com.pocketagent.app.ui.components.DismissableFullscreenImageOverlay
import com.pocketagent.app.ui.components.FileKindIcon
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.ImmersiveDialogBars
import com.pocketagent.app.ui.components.lightIconsOn
import com.pocketagent.app.ui.components.rememberScreenActive
import com.pocketagent.app.ui.components.ImMotion
import com.pocketagent.app.ui.components.FullscreenVideoDialog
import com.pocketagent.app.ui.components.ImageViewerDialog
import com.pocketagent.app.ui.components.MarkdownText
import com.pocketagent.app.ui.components.RichCard
import com.pocketagent.app.ui.components.StepKind
import com.pocketagent.app.ui.components.bouncyClickable
import com.pocketagent.app.ui.components.imBubbleShape
import com.pocketagent.app.ui.components.imDayLabel
import com.pocketagent.app.ui.components.imEmojiCatalog
import com.pocketagent.app.ui.components.imShouldShowTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** @ai 必须是独立词，避免把 @aim、x@ai.com 误当成内置小助手。 */
private val aiMentionRegex = Regex("(?i)(^|[^\\p{L}\\p{N}_])@ai(?=$|[^\\p{L}\\p{N}_])")

/**
 * 单聊 / 群聊会话页，视觉按微信来：灰底、白与浅绿两种气泡、输入栏贴底。
 *
 * 打开时拉最近 40 条并清未读，页面停留期间每 4 秒同步一次新消息；
 * 群里别人的消息显示昵称，长按气泡复制文本，自己的消息可在菜单里撤回。
 */
@Composable
fun ChatThreadScreen(
    conversationId: String,
    onBack: () -> Unit,
    viewModel: SocialViewModel = viewModel(),
    showBack: Boolean = true,
    onOpenCompanion: () -> Unit = {},
    onOpenMiniApps: () -> Unit = {},
    onOpenMiniAppById: (Long) -> Unit = {},
    focusMessageId: String? = null,
    focusCreatedAt: Long = 0L,
    initialInput: String = ""
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val composerFocusRequester = remember { FocusRequester() }

    val uiStyle = LocalUiStyle.current
    val isAura = uiStyle.isAura
    val isMarket = uiStyle.isMarket
    val aura = LocalAuraColors.current

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val cache by viewModel.messages.collectAsStateWithLifecycle()
    val messageHasMore by viewModel.messageHasMore.collectAsStateWithLifecycle()
    val loadingConversations by viewModel.messageLoading.collectAsStateWithLifecycle()
    val messageErrors by viewModel.messageError.collectAsStateWithLifecycle()
    val loadingOlder by viewModel.loadingOlder.collectAsStateWithLifecycle()
    val me by viewModel.me.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val aiThinking by viewModel.aiThinking.collectAsStateWithLifecycle()
    val aiTrace by viewModel.aiTrace.collectAsStateWithLifecycle()
    val bots by viewModel.bots.collectAsStateWithLifecycle()
    val botWorld by viewModel.botWorld.collectAsStateWithLifecycle()
    val botWorldLoading by viewModel.botWorldLoading.collectAsStateWithLifecycle()
    val appContext = context.applicationContext
    val miniAppRepository = remember(appContext) {
        (appContext as? PocketAgentApp)?.miniAppRepository
    }
    val miniApps by remember(appContext) {
        miniAppRepository?.observeAppsByRecentUse() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList<MiniAppEntity>())
    val screenActive = rememberScreenActive()
    var showMiniAppPicker by remember { mutableStateOf(false) }
    LaunchedEffect(me?.uid) {
        if (!me?.uid.isNullOrBlank()) viewModel.loadBots()
    }
    val companion by viewModel.companion.collectAsStateWithLifecycle()
    val companionStage = com.pocketagent.app.data.repository.CompanionGrowth.stageOf(companion.level)

    var activeConvId by remember(conversationId) { mutableStateOf(conversationId) }
    val conversation = remember(conversations, activeConvId) {
        conversations.firstOrNull { it.id == activeConvId }
    }
    val companionBot = remember(conversation?.id, conversation?.peerUid, bots) {
        if (
            conversation != null &&
            !conversation.isGroup &&
            conversation.peerUid.startsWith(SocialConfig.BOT_UID_PREFIX)
        ) {
            bots.firstOrNull { it.enabled && it.id == conversation.peerUid }
        } else {
            null
        }
    }
    var showBotWorld by remember { mutableStateOf(false) }
    var botWorldTarget by remember { mutableStateOf<SocialBot?>(null) }
    LaunchedEffect(companionBot?.id) {
        companionBot?.id?.takeIf { it.isNotBlank() }?.let { viewModel.loadBotWorld(it) }
    }
    LaunchedEffect(showBotWorld) {
        if (showBotWorld) {
            (botWorldTarget ?: companionBot)?.id?.takeIf { it.isNotBlank() }
                ?.let { viewModel.loadBotWorld(it) }
        }
    }
    // 机器人可能在聊天里改变自己的状态，顶栏那行状态和世界页每分钟同步一次。
    LaunchedEffect(companionBot?.id, screenActive) {
        val botId = companionBot?.id?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (!screenActive) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            if (!showBotWorld) viewModel.loadBotWorld(botId)
        }
    }
    val botWorldBot = botWorldTarget ?: companionBot
    if (showBotWorld && botWorldBot != null) {
        Dialog(
            onDismissRequest = { showBotWorld = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            ImmersiveDialogBars(lightIcons = lightIconsOn(ImColors.bg))
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.bg)
            ) {
                BotWorldPage(
                    world = botWorld?.takeIf { it.botId == botWorldBot.id },
                    botName = botWorldBot.name,
                    loading = botWorldLoading,
                    onBack = { showBotWorld = false },
                    onRefresh = { viewModel.loadBotWorld(botWorldBot.id) },
                    onRegenerate = { viewModel.regenerateBotWorld(botWorldBot.id) }
                )
            }
        }
    }
    val messages = cache[activeConvId].orEmpty()
    val typingPeers by viewModel.typingPeers.collectAsStateWithLifecycle()
    val typingNames = remember(typingPeers, activeConvId, messages.size) {
        typingPeers[activeConvId].orEmpty()
            .filter { System.currentTimeMillis() - it.at < 6000L }
            .map { it.name.ifBlank { "对方" } }
            .distinct()
    }

    var input by remember(activeConvId, initialInput) {
        mutableStateOf(initialInput.ifBlank { viewModel.chatDrafts.value[activeConvId].orEmpty() })
    }
    var panel by remember { mutableStateOf(0) } // 0 无 · 1 表情 · 2 更多
    var showImagePicker by remember { mutableStateOf(false) }
    var voiceMode by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var showMembers by remember { mutableStateOf(false) }
    var showMemory by remember { mutableStateOf(false) }
    var memoryInitialTab by remember { mutableIntStateOf(0) }
    var showChatTools by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<SocialMessage?>(null) }
    var replyTarget by remember(activeConvId) { mutableStateOf<SocialMessage?>(null) }
    var forwardTarget by remember { mutableStateOf<SocialMessage?>(null) }
    var previewImageMessage by remember { mutableStateOf<SocialMessage?>(null) }
    var previewVideoMessage by remember { mutableStateOf<SocialMessage?>(null) }
    var previewFileMessage by remember { mutableStateOf<SocialMessage?>(null) }
    var locationDraft by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationLabel by remember { mutableStateOf("") }
    var dismissedAnnouncement by remember(activeConvId) { mutableStateOf("") }

    LaunchedEffect(activeConvId, screenActive) {
        if (!screenActive) return@LaunchedEffect
        viewModel.clearTyping(activeConvId)
        while (true) {
            viewModel.pollTyping(activeConvId)
            delay(3000)
        }
    }
    LaunchedEffect(activeConvId) {
        snapshotFlow { input.isNotBlank() }
            .distinctUntilChanged()
            .collect { active -> viewModel.noteTyping(activeConvId, active) }
    }
    var groupMembersList by remember(activeConvId) { mutableStateOf<List<SocialProfile>>(emptyList()) }
    var replySuggestions by remember(activeConvId) { mutableStateOf<List<String>>(emptyList()) }
    var coachReplies by remember(activeConvId) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var suggestingReplies by remember(activeConvId) { mutableStateOf(false) }
    var showSplitBillDialog by remember { mutableStateOf(false) }
    var showTimeVoteDialog by remember { mutableStateOf(false) }
    var showMeetingSummary by remember { mutableStateOf(false) }
    var meetingSummaryLoading by remember { mutableStateOf(false) }
    var meetingSummaryCard by remember { mutableStateOf<CardPayload?>(null) }
    var meetingSummaryPlain by remember { mutableStateOf("") }
    var showBurnDialog by remember { mutableStateOf(false) }
    var showDiceDialog by remember { mutableStateOf(false) }
    var showChecklistDialog by remember { mutableStateOf(false) }
    var showRelReport by remember { mutableStateOf(false) }
    var relReportLoading by remember { mutableStateOf(false) }
    var relReportCard by remember { mutableStateOf<CardPayload?>(null) }
    var relReportPlain by remember { mutableStateOf("") }
    var showRedPacketDialog by remember { mutableStateOf(false) }
    var redPacketTargetMsgId by remember { mutableStateOf<String?>(null) }
    var showWordGameDialog by remember { mutableStateOf(false) }
    var wordGameTargetMsgId by remember { mutableStateOf<String?>(null) }
    var showVoiceFxDialog by remember { mutableStateOf(false) }
    var showCheckinDialog by remember { mutableStateOf(false) }
    var checkinSecretTargetMsgId by remember { mutableStateOf<String?>(null) }
    var showMemoryPoster by remember { mutableStateOf(false) }
    var memoryPosterLoading by remember { mutableStateOf(false) }
    var memoryPosterCard by remember { mutableStateOf<CardPayload?>(null) }
    var memoryPosterPlain by remember { mutableStateOf("") }
    var chatSkin by remember(activeConvId) { mutableStateOf(viewModel.getChatSkin(activeConvId)) }
    var showSkinPicker by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var scheduledList by remember(activeConvId) { mutableStateOf<List<SocialScheduledMsg>>(emptyList()) }
    var showSurveyDialog by remember { mutableStateOf(false) }
    var surveyTargetMsgId by remember { mutableStateOf<String?>(null) }
    var showAiWriterDialog by remember { mutableStateOf(false) }
    var aiInspectTarget by remember { mutableStateOf<Pair<String, SocialMessage>?>(null) }
    var aiInspectLoading by remember { mutableStateOf(false) }
    var aiInspectResult by remember { mutableStateOf("") }
    var confirmClearLocal by remember { mutableStateOf(false) }
    var confirmRecallTarget by remember { mutableStateOf<SocialMessage?>(null) }
    var confirmDeleteSelection by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showChainDialog by remember { mutableStateOf(false) }
    var joinChainTarget by remember { mutableStateOf<SocialMessage?>(null) }
    var viewingPost by remember { mutableStateOf<SocialPost?>(null) }
    var sharePostTarget by remember { mutableStateOf<SocialPost?>(null) }
    val entryUnread = remember(activeConvId) { conversation?.unread ?: 0 }
    var dismissedCatchUp by remember(activeConvId) { mutableStateOf(false) }
    var catchUpSummary by remember(activeConvId) { mutableStateOf<String?>(null) }
    var summarizingUnread by remember(activeConvId) { mutableStateOf(false) }
    var showMediaGallery by remember { mutableStateOf(false) }
    var mediaInitialTab by remember { mutableIntStateOf(0) }
    var showEssence by remember { mutableStateOf(false) }
    var translateTarget by remember { mutableStateOf<SocialMessage?>(null) }
    var translatedText by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var selectMode by remember(activeConvId) { mutableStateOf(false) }
    val selectedIds = remember(activeConvId) { mutableStateListOf<String>() }
    var bundleForwardOpen by remember { mutableStateOf(false) }
    var viewingBundle by remember { mutableStateOf<SocialChatBundle?>(null) }
    var viewingFileBundle by remember { mutableStateOf<SocialFileBundle?>(null) }
    var previewBundleFile by remember { mutableStateOf<SocialFileItem?>(null) }
    var readDetailMessage by remember { mutableStateOf<SocialMessage?>(null) }
    var showSingleInfo by remember { mutableStateOf(false) }
    var showSingleCreateGroup by remember { mutableStateOf(false) }
    var viewingPerson by remember { mutableStateOf<SocialProfile?>(null) }
    val pendingMentions = remember(activeConvId) { mutableStateListOf<String>() }

    // 返回优先级：多选 > 面板 > 回复态 > 页面，避免一按返回直接退出会话。
    BackHandler(enabled = panel != 0 || replyTarget != null || showImagePicker || selectMode) {
        when {
            showImagePicker -> showImagePicker = false
            selectMode -> {
                selectedIds.clear()
                selectMode = false
            }
            panel != 0 -> panel = 0
            replyTarget != null -> replyTarget = null
        }
    }

    LaunchedEffect(activeConvId) {
        snapshotFlow { input }
            .distinctUntilChanged()
            .collect { draft ->
                if (initialInput.isBlank() || draft != initialInput) {
                    viewModel.setChatDraft(activeConvId, draft)
                }
            }
    }
    var playingId by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var didInitialScroll by remember(activeConvId) { mutableStateOf(false) }
    var focusResolved by remember(activeConvId, focusMessageId) { mutableStateOf(false) }
    var focusLoads by remember(activeConvId, focusMessageId) { mutableIntStateOf(0) }
    var flashMessageId by remember(activeConvId, focusMessageId) { mutableStateOf<String?>(null) }
    var localFocusId by remember(activeConvId) { mutableStateOf<String?>(null) }
    var localFocusAt by remember(activeConvId) { mutableStateOf(0L) }

    val recorder = remember { VoiceRecorder(context) }
    val player = remember { MediaPlayer() }
    var voiceGranted by remember { mutableStateOf(false) }
    var showMicSettings by remember { mutableStateOf(false) }

    fun tip(message: String) {
        AuraTip.show(message)
    }

    fun finishVoiceRecording(cancelled: Boolean = false) {
        if (!recording) return
        recording = false
        val result = recorder.stop()
        if (cancelled) return
        if (result == null) {
            tip("说话时间太短")
            return
        }
        val (bytes, seconds) = result
        if (seconds < 1) {
            tip("说话时间太短")
        } else {
            viewModel.sendVoice(activeConvId, bytes, seconds)
        }
    }

    LaunchedEffect(recording) {
        if (!recording) {
            recordSeconds = 0
            return@LaunchedEffect
        }
        while (recording) {
            delay(1000)
            if (!recording) break
            recordSeconds += 1
            if (recordSeconds >= 60) {
                finishVoiceRecording()
                break
            }
        }
    }

    fun keepComposerFocused() {
        composerFocusRequester.requestFocus()
        keyboard?.show()
    }

    // 发消息：文本里带 @小助手 就顺手把它叫起来，回答会作为「小助手」的消息落到会话里
    fun submitInput() {
        val text = input.trim()
        if (text.isEmpty()) return
        if (text.startsWith("/搜") || text.startsWith("@极搜")) {
            val kw = text.removePrefix("/搜").removePrefix("@极搜").trim()
            if (kw.isBlank()) {
                tip("请在指令后加上关键词，例如：/搜 考研")
            } else {
                viewModel.sendSearchCard(activeConvId, kw)
                input = ""
                replyTarget = null
                pendingMentions.clear()
                panel = 0
                keepComposerFocused()
            }
            return
        }
        val groupMode = conversation?.isGroup == true
        val mention = SocialConfig.AI_MENTION
        // 1:1 机器人聊天统一由服务端引擎接管（多气泡 + 主动开口），本地不再重复回答。
        // 群聊里 @机器人 也交给服务端按群上下文回复；本地只处理内置小助手。
        val builtInMentioned = text.contains(mention) || aiMentionRegex.containsMatchIn(text)
        // 群聊里的机器人交给服务端按群上下文回复，避免本地工具链和服务端同时各回一遍。
        val prompt = when {
            builtInMentioned -> aiMentionRegex.replace(text.replace(mention, ""), "$1").trim()
                .ifBlank { "总结一下我们刚才在聊什么" }
            else -> null
        }
        val botMentionIds = if (groupMode) {
            bots.filter { it.enabled && text.contains(it.mention) }.map { it.id }
        } else {
            emptyList()
        }
        val activeMentions = (pendingMentions + botMentionIds).distinct().filter { uid ->
            val name = groupMembersList.firstOrNull { it.uid == uid }?.nickName
                ?: bots.firstOrNull { it.id == uid }?.name.orEmpty()
            name.isNotBlank() && text.contains("@$name")
        }
        viewModel.sendText(
            convId = activeConvId,
            text = text,
            aiPrompt = prompt,
            replyTo = replyTarget,
            mentions = activeMentions,
            bot = null
        )
        input = ""
        replyTarget = null
        pendingMentions.clear()
        panel = 0
        keepComposerFocused()
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                input = if (input.isBlank()) spoken else "${input.trimEnd()} $spoken"
            }
        }
    }

    fun launchSpeechToText() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请说话，识别后自动填入输入框")
        }
        runCatching { speechLauncher.launch(intent) }
            .onFailure { tip("当前设备未安装系统语音识别服务") }
    }

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var showCameraSettings by remember { mutableStateOf(false) }
    var showLocationSettings by remember { mutableStateOf(false) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingPhotoUri
        val file = pendingPhotoFile
        pendingPhotoUri = null
        pendingPhotoFile = null
        if (ok && uri != null && file != null && file.isFile && file.length() > 0L) {
            viewModel.sendImage(activeConvId, uri, replyTarget)
            replyTarget = null
            panel = 0
        } else if (ok) {
            file?.delete()
            tip("拍摄失败，没有生成照片，请换一个相机应用再试")
        } else {
            file?.delete()
        }
    }

    val openCameraCapture: () -> Unit = {
        pendingPhotoUri = null
        pendingPhotoFile = null
        runCatching {
            val dir = File(context.cacheDir, "im_camera")
            if (!dir.exists() && !dir.mkdirs()) error("无法创建拍摄缓存目录")
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            if (!file.createNewFile()) error("无法创建拍摄文件")
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                file
            )
            pendingPhotoUri = uri
            pendingPhotoFile = file
            cameraLauncher.launch(uri)
        }.onFailure { error ->
            pendingPhotoUri = null
            pendingPhotoFile?.delete()
            pendingPhotoFile = null
            tip(
                if (error is android.content.ActivityNotFoundException) {
                    "这台设备没有可用的相机应用"
                } else {
                    "相机打开失败，请稍后重试"
                }
            )
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openCameraCapture()
        } else {
            val activity = context.findHostActivity()
            if (activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                showCameraSettings = true
            } else {
                tip("需要相机权限才能拍摄照片")
            }
        }
    }

    fun launchCameraCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) openCameraCapture()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.sendFiles(activeConvId, uris, replyTarget)
            replyTarget = null
            panel = 0
        }
    }

    val videoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendVideo(activeConvId, uri, replyTarget)
            replyTarget = null
            panel = 0
        }
    }

    fun pickCurrentLocation() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            tip("这台设备没有定位服务")
            return
        }
        val best = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
        if (best == null) {
            tip("还没拿到定位，先打开定位开关再试")
        } else {
            locationDraft = best.latitude to best.longitude
            locationLabel = "我的位置（%.4f, %.4f）".format(best.latitude, best.longitude)
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            pickCurrentLocation()
        } else {
            val activity = context.findHostActivity()
            val canAskAgain = activity?.shouldShowRequestPermissionRationale(
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == true || activity?.shouldShowRequestPermissionRationale(
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == true
            if (activity != null && !canAskAgain) {
                showLocationSettings = true
            } else {
                tip("没有定位权限，无法发送位置")
            }
        }
    }

    fun startSendLocation() {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            pickCurrentLocation()
        } else {
            locationPermLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val askVoice = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        voiceGranted = granted
        if (granted) {
            voiceMode = true
            tip("按住说话，松开发送")
        } else {
            val activity = context.findHostActivity()
            if (activity != null && !activity.shouldShowRequestPermissionRationale(
                    android.Manifest.permission.RECORD_AUDIO
                )
            ) {
                showMicSettings = true
            } else {
                tip("需要麦克风权限才能发送语音")
            }
        }
    }

    if (showMicSettings) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showMicSettings = false },
            title = { Text("开启麦克风权限") },
            text = { Text("发送语音消息需要麦克风权限。你已拒绝过该权限，请到系统设置里手动开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showMicSettings = false
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + context.packageName)
                            )
                        )
                    }
                }) { Text("去设置") }
            },
            dismissButton = {
                TextButton(onClick = { showMicSettings = false }) { Text("取消") }
            }
        )
    }

    if (showCameraSettings) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCameraSettings = false },
            title = { Text("开启相机权限") },
            text = { Text("拍摄照片需要相机权限。你已拒绝过该权限，请到系统设置里手动开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showCameraSettings = false
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + context.packageName)
                            )
                        )
                    }.onFailure { tip("无法打开系统设置") }
                }) { Text("去设置") }
            },
            dismissButton = {
                TextButton(onClick = { showCameraSettings = false }) { Text("取消") }
            }
        )
    }

    if (showLocationSettings) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLocationSettings = false },
            title = { Text("开启定位权限") },
            text = { Text("发送位置需要附近位置权限。你已拒绝过该权限，请到系统设置里手动开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showLocationSettings = false
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + context.packageName)
                            )
                        )
                    }.onFailure { tip("无法打开系统设置") }
                }) { Text("去设置") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationSettings = false }) { Text("取消") }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            runCatching { player.release() }
        }
    }

    LaunchedEffect(activeConvId) {
        viewModel.enterConversation(activeConvId)
        if (conversation?.isGroup == true && conversation.isPublic.not()) {
            viewModel.groupMembers(activeConvId) { members ->
                groupMembersList = members
            }
        }
    }
    DisposableEffect(activeConvId) {
        com.pocketagent.app.data.social.SocialPresence.enterConversation(activeConvId)
        onDispose {
            com.pocketagent.app.data.social.SocialPresence.leaveConversation(activeConvId)
            viewModel.leaveConversation()
        }
    }
    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        tip(message)
        viewModel.consumeToast()
    }
    LaunchedEffect(activeConvId, messages.size, messages.lastOrNull()?.id, aiThinking) {
        val hasContent = messages.isNotEmpty() || activeConvId in aiThinking
        if (!hasContent) return@LaunchedEffect
        // 反向列表里 0 就是最新一条，也就是底部。
        if (!didInitialScroll) {
            if (!focusMessageId.isNullOrBlank() && !focusResolved) return@LaunchedEffect
            // 进入会话时直接落在底部，不播放滚动动画。
            runCatching { listState.scrollToItem(0) }
            didInitialScroll = true
            return@LaunchedEffect
        }
        val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: 0
        val mine = messages.lastOrNull()?.fromMe == true
        // 自己刚发完消息，或用户本来就停在底部附近时，才跟随新消息。
        if (mine || firstVisible <= 2) {
            runCatching { listState.animateScrollToItem(0) }
        }
    }

    // 从全局搜索点进来：先翻历史找到目标消息，再定位并闪一下，避免只停在最新消息。
    LaunchedEffect(activeConvId, focusMessageId, messages.size, focusResolved) {
        val target = focusMessageId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (focusResolved) return@LaunchedEffect
        val index = messages.indexOfFirst { it.id == target }
        if (index >= 0) {
            focusResolved = true
            didInitialScroll = true
            flashMessageId = target
            val extra = if (activeConvId in aiThinking) 1 else 0
            runCatching {
                listState.scrollToItem((messages.lastIndex - index + extra).coerceAtLeast(0))
            }
            return@LaunchedEffect
        }
        if (messages.isNotEmpty()) {
            val oldest = messages.first().createdAt
            if (focusCreatedAt > 0 && oldest > focusCreatedAt && focusLoads < 6) {
                focusLoads++
                viewModel.loadOlder(activeConvId, oldest)
            } else {
                focusResolved = true
                if (!didInitialScroll) {
                    runCatching { listState.scrollToItem(0) }
                    didInitialScroll = true
                }
            }
        }
    }

    LaunchedEffect(flashMessageId) {
        if (flashMessageId != null) {
            delay(2600)
            flashMessageId = null
        }
    }

    // 从记忆面板或引用块点跳时，在当前页面内定位并高亮原消息。
    LaunchedEffect(localFocusId, localFocusAt, messages.size) {
        val target = localFocusId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val index = messages.indexOfFirst { it.id == target }
        if (index >= 0) {
            didInitialScroll = true
            flashMessageId = target
            val extra = if (activeConvId in aiThinking) 1 else 0
            runCatching {
                listState.scrollToItem((messages.lastIndex - index + extra).coerceAtLeast(0))
            }
            localFocusId = null
            localFocusAt = 0L
        } else if (localFocusAt > 0) {
            val oldest = messages.firstOrNull()?.createdAt ?: 0L
            if (oldest > localFocusAt) {
                viewModel.loadOlder(activeConvId, oldest)
            }
        }
    }

    fun toggleVoice(target: SocialMessage) {        if (playingId == target.id) {
            runCatching { player.stop() }
            playingId = ""
            return
        }
        viewModel.voiceUrl(
            target.imageUrl,
            onUrl = { url ->
                runCatching {
                    player.reset()
                    player.setDataSource(url)
                    player.setOnCompletionListener { playingId = "" }
                    player.setOnErrorListener { _, _, _ ->
                        playingId = ""
                        tip("这条语音播不了")
                        true
                    }
                    player.prepare()
                    player.start()
                    playingId = target.id
                }.onFailure {
                    playingId = ""
                    tip("这条语音播不了")
                }
            },
            onFail = { playingId = "" }
        )
    }

    // 群聊信息是整页：盖在聊天页上，返回键回来，不是弹窗
    if (showMembers) {
        GroupChatInfoPage(
            conversation = conversation,
            selfUid = me?.uid.orEmpty(),
            friends = friends,
            botContacts = bots
                .filter { it.enabled }
                .map {
                    SocialProfile(
                        uid = it.id,
                        nickName = it.name,
                        avatarSeed = it.avatarSeed,
                        signature = it.tagline
                    )
                },
            blockedUids = blockedUsers.map { it.uid }.toSet(),
            onBack = { showMembers = false },
            onLoadMembers = { callback ->
                viewModel.groupMembersWithOwner(activeConvId) { list, _ -> callback(list) }
            },
            onAddMembers = { uids -> viewModel.addGroupMembers(activeConvId, uids) },
            onRenameGroup = { newName -> viewModel.renameGroup(activeConvId, newName) },
            onUpdateAnnouncement = { text -> viewModel.setGroupAnnouncement(activeConvId, text) },
            onKickMember = { uid -> viewModel.kickGroupMember(activeConvId, uid) },
            onOpenSingleChat = { uid ->
                viewModel.openChatWith(uid) { targetConvId ->
                    showMembers = false
                    activeConvId = targetConvId
                }
            },
            onRequestFriend = { uid, note ->
                viewModel.requestFriend(uid, note, source = "group") { msg -> tip(msg) }
            },
            onBlockUser = { uid -> viewModel.blockUser(uid) },
            onUnblockUser = { uid -> viewModel.unblockUser(uid) },
            onDeleteFriend = { uid -> viewModel.removeFriend(uid) },
            onReportUser = { uid, reason -> viewModel.report("user", uid, reason) },
            onSetFriendPermission = { uid, chatOnly, hideTimeline ->
                viewModel.setFriendPermission(uid, chatOnly, hideTimeline)
            },
            onToggleFlag = { flag -> viewModel.toggleFlag(activeConvId, flag) },
            onTransferOwner = { targetUid -> viewModel.transferGroupOwner(activeConvId, targetUid) },
            onDismissGroup = {
                viewModel.dismissGroup(activeConvId) {
                    showMembers = false
                    onBack()
                }
            },
            onUpdateVisibility = { discoverable, desc, tags ->
                viewModel.updateGroupVisibility(activeConvId, discoverable, desc, tags)
            },
            onSuggestDiscovery = { cb ->
                viewModel.suggestGroupDiscovery(activeConvId, conversation?.name.orEmpty(), cb)
            },
            onOpenMediaGallery = {
                showMembers = false
                mediaInitialTab = 0
                showMediaGallery = true
            },
            onOpenAlbum = {
                showMembers = false
                mediaInitialTab = 0
                showMediaGallery = true
            },
            onOpenFiles = {
                showMembers = false
                mediaInitialTab = 1
                showMediaGallery = true
            },
            onOpenEssence = {
                showMembers = false
                showEssence = true
            },
            onClearLocal = { viewModel.clearLocalMessages(activeConvId) },
            onReportGroup = { reason -> viewModel.report("group", activeConvId, reason) },
            onOpenToolbox = {
                showMembers = false
                showChatTools = true
            },
            onLeave = { viewModel.leaveGroup(activeConvId) { onBack() } }
        )
        return
    }

    if (showEssence) {
        GroupEssencePage(
            convId = activeConvId,
            canManage = me?.isAdmin == true ||
                (conversation?.owner?.isNotBlank() == true && conversation.owner == me?.uid),
            onBack = { showEssence = false },
            load = { done -> viewModel.loadGroupEssence(activeConvId, done) },
            remove = { messageId, done ->
                viewModel.removeGroupEssence(activeConvId, messageId, done)
            },
            onJumpToMessage = { messageId, createdAt ->
                showEssence = false
                localFocusId = messageId
                localFocusAt = createdAt
            }
        )
        return
    }

    if (showMediaGallery) {
        ChatMediaGalleryPage(
            convId = activeConvId,
            title = conversation?.name.orEmpty(),
            initialTab = mediaInitialTab,
            viewModel = viewModel,
            onBack = { showMediaGallery = false },
            onJumpToMessage = { msg ->
                showMediaGallery = false
                localFocusId = msg.id
                localFocusAt = msg.createdAt
            },
            onOpenPostId = { postId ->
                viewModel.loadPostDetail(postId) { loaded ->
                    showMediaGallery = false
                    viewingPost = loaded
                }
            }
        )
        return
    }

    viewingPerson?.let { person ->
        val blockedUids = blockedUsers.map { it.uid }.toSet()
        PersonProfilePage(
            profile = person,
            isFriend = friends.any { it.uid == person.uid },
            isBlocked = person.uid in blockedUids,
            isSelf = person.uid == me?.uid,
            onBack = { viewingPerson = null },
            onSendMessage = {
                viewModel.openChatWith(person.uid) { targetConvId ->
                    viewingPerson = null
                    showSingleInfo = false
                    activeConvId = targetConvId
                }
            },
            onAddFriend = { note ->
                viewModel.requestFriend(person.uid, note) { msg -> tip(msg) }
            },
            onDeleteFriend = {
                viewModel.removeFriend(person.uid)
                viewingPerson = null
                tip("已删除好友")
            },
            onToggleBlock = {
                if (person.uid in blockedUids) viewModel.unblockUser(person.uid)
                else viewModel.blockUser(person.uid)
            },
            onReportUser = { reason -> viewModel.report("user", person.uid, reason) },
            onSetPermission = { chatOnly, hideTimeline ->
                viewModel.setFriendPermission(person.uid, chatOnly, hideTimeline)
            }
        )
        return
    }

    if (showSingleCreateGroup && conversation != null && conversation.peerUid.isNotBlank()) {
        ContactsPickerPage(
            title = "发起群聊",
            friends = friends,
            preselected = listOf(conversation.peerUid),
            askName = true,
            onBack = { showSingleCreateGroup = false },
            onConfirm = { name, uids ->
                showSingleCreateGroup = false
                showSingleInfo = false
                viewModel.createGroup(name, (uids + conversation.peerUid).distinct()) { newConvId ->
                    activeConvId = newConvId
                }
            }
        )
        return
    }

    if (showSingleInfo && conversation != null && !conversation.isGroup && !conversation.isPublic) {
        val peerProfile = friends.firstOrNull { it.uid == conversation.peerUid } ?: SocialProfile(
            uid = conversation.peerUid,
            nickName = conversation.name,
            avatarSeed = conversation.avatarSeed,
            avatarUrl = conversation.avatarUrl,
            signature = conversation.signature
        )
        val isBlocked = conversation.peerUid in blockedUsers.map { it.uid }.toSet()
        SingleChatInfoPage(
            conversation = conversation,
            peerProfile = peerProfile,
            isBlocked = isBlocked,
            onBack = { showSingleInfo = false },
            onOpenProfile = { viewingPerson = peerProfile },
            onCreateGroupWithPeer = { showSingleCreateGroup = true },
            onOpenMediaGallery = {
                showSingleInfo = false
                showMediaGallery = true
            },
            onToggleFlag = { flag -> viewModel.toggleFlag(activeConvId, flag) },
            onClearLocal = {
                viewModel.clearLocalMessages(activeConvId)
                showSingleInfo = false
            },
            onToggleBlock = {
                if (isBlocked) viewModel.unblockUser(conversation.peerUid)
                else viewModel.blockUser(conversation.peerUid)
            },
            onReportUser = { reason -> viewModel.report("user", conversation.peerUid, reason) }
        )
        return
    }

    if (showChatTools) {
        val conv = conversation
        val sections = buildList {
            add(
                ChatToolSection(
                    title = "聊天",
                    actions = buildList {
                        if (conv != null && !conv.isPublic) {
                            add(
                                ChatToolAction(
                                    title = "聊天设置与成员",
                                    subtitle = if (conv.isGroup) {
                                        "群成员、公告与群设置"
                                    } else {
                                        "头像、置顶、免打扰与聊天设置"
                                    },
                                    icon = Icons.Outlined.Groups
                                ) {
                                    showChatTools = false
                                    if (conv.isGroup) showMembers = true else showSingleInfo = true
                                }
                            )
                        }
                        add(
                            ChatToolAction(
                                title = "查找聊天内容",
                                icon = Icons.Outlined.Image
                            ) {
                                showChatTools = false
                                mediaInitialTab = 0
                                showMediaGallery = true
                            }
                        )
                        if (conv != null && conv.type == "single" && conv.peerUid.isNotBlank()) {
                            add(
                                ChatToolAction(
                                    title = "复制对方 ID",
                                    subtitle = conv.peerUid,
                                    icon = Icons.Outlined.ContentCopy,
                                    navigates = false
                                ) {
                                    showChatTools = false
                                    clipboard.setText(AnnotatedString(conv.peerUid))
                                    tip("微信号已复制")
                                }
                            )
                        }
                    }
                )
            )

            add(
                ChatToolSection(
                    title = "AI 助手",
                    actions = buildList {
                        val bot = companionBot
                        if (bot != null) {
                            add(
                                ChatToolAction(
                                    title = "机器人记忆",
                                    subtitle = "只属于你和 ${bot.name}",
                                    icon = Icons.Outlined.Memory
                                ) {
                                    showChatTools = false
                                    memoryInitialTab = 0
                                    showMemory = true
                                }
                            )
                        } else {
                            add(
                                ChatToolAction(
                                    title = "对话记忆",
                                    subtitle = "只在这个聊天生效",
                                    icon = Icons.Outlined.Memory
                                ) {
                                    showChatTools = false
                                    memoryInitialTab = 0
                                    showMemory = true
                                }
                            )
                            if (conv?.isGroup != true) {
                                add(
                                    ChatToolAction(
                                        title = "主记忆",
                                        subtitle = "所有私聊共享，群聊不读取",
                                        icon = Icons.Outlined.StarBorder
                                    ) {
                                        showChatTools = false
                                        memoryInitialTab = 1
                                        showMemory = true
                                    }
                                )
                            }
                        }
                        add(
                            ChatToolAction(
                                title = "总结未读消息",
                                icon = Icons.Outlined.Summarize
                            ) {
                                showChatTools = false
                                summarizingUnread = true
                                viewModel.summarizeUnread(
                                    activeConvId,
                                    maxOf(entryUnread, 25)
                                ) { summary ->
                                    summarizingUnread = false
                                    if (summary.isNotBlank()) catchUpSummary = summary
                                }
                            }
                        )
                        add(
                            ChatToolAction(
                                title = "总结全部聊天",
                                icon = Icons.Outlined.Article
                            ) {
                                showChatTools = false
                                viewModel.askAi(
                                    activeConvId,
                                    "请帮我总结一下我们刚才在聊的重点和待办事项"
                                )
                            }
                        )
                        add(
                            ChatToolAction(
                                title = "AI 帮我回复",
                                icon = Icons.Outlined.Reply
                            ) {
                                showChatTools = false
                                suggestingReplies = true
                                coachReplies = emptyList()
                                replySuggestions = emptyList()
                                viewModel.coachReplies(activeConvId) { list ->
                                    suggestingReplies = false
                                    coachReplies = list
                                }
                            }
                        )
                        if (conv?.isPublic != true) {
                            add(
                                ChatToolAction(
                                    title = "AI 关系 / 气氛体检",
                                    icon = Icons.Outlined.MonitorHeart
                                ) {
                                    showChatTools = false
                                    showRelReport = true
                                    relReportLoading = true
                                    relReportCard = null
                                    relReportPlain = ""
                                    viewModel.analyzeChatRelationship(
                                        convId = activeConvId,
                                        convName = conv?.name ?: "会话",
                                        isGroup = conv?.isGroup == true
                                    ) { card, plain ->
                                        relReportLoading = false
                                        relReportCard = card
                                        relReportPlain = plain
                                    }
                                }
                            )
                            add(
                                ChatToolAction(
                                    title = "生成聊天回忆海报",
                                    icon = Icons.Outlined.Photo
                                ) {
                                    showChatTools = false
                                    showMemoryPoster = true
                                    memoryPosterLoading = true
                                    memoryPosterCard = null
                                    memoryPosterPlain = ""
                                    viewModel.generateChatMemoryCard(
                                        convId = activeConvId,
                                        convName = conv?.name ?: "好友",
                                        streakDays = conv?.streakDays ?: 0
                                    ) { card, plain ->
                                        memoryPosterLoading = false
                                        memoryPosterCard = card
                                        memoryPosterPlain = plain
                                    }
                                }
                            )
                        }
                    }
                )
            )

            val settingActions = buildList {
                if (conv != null && conv.type == "single" && conv.peerUid.isNotBlank()) {
                    add(
                        ChatToolAction(
                            title = "拍一拍对方",
                            icon = Icons.Outlined.PanTool,
                            navigates = false
                        ) {
                            showChatTools = false
                            viewModel.nudgeMember(activeConvId, conv.peerUid)
                        }
                    )
                }
                add(
                    ChatToolAction(
                        title = "聊天主题皮肤",
                        icon = Icons.Outlined.Style
                    ) {
                        showChatTools = false
                        showSkinPicker = true
                    }
                )
                if (conv?.isPublic != true) {
                    add(
                        ChatToolAction(
                            title = "定时发送消息",
                            icon = Icons.Outlined.Schedule
                        ) {
                            showChatTools = false
                            showScheduleDialog = true
                        }
                    )
                }
                add(
                    ChatToolAction(
                        title = "恢复完整聊天记录",
                        subtitle = "仅清除本机清空标记，重新拉取服务端历史",
                        icon = Icons.Outlined.Refresh,
                        navigates = false
                    ) {
                        showChatTools = false
                        viewModel.restoreMessageHistory(activeConvId)
                    }
                )
                add(
                    ChatToolAction(
                        title = "清空本机记录",
                        subtitle = "只删除当前设备缓存，不影响对方",
                        icon = Icons.Outlined.Delete,
                        danger = true,
                        navigates = false
                    ) {
                        showChatTools = false
                        confirmClearLocal = true
                    }
                )
            }
            if (settingActions.isNotEmpty()) {
                add(ChatToolSection(title = "个性化与存储", actions = settingActions))
            }
        }

        ChatToolboxPage(
            pageTitle = when {
                conv?.isPublic == true -> "公共消息设置"
                conv?.isGroup == true -> "群聊工具箱"
                else -> "聊天工具箱"
            },
            sections = sections,
            onBack = { showChatTools = false }
        )
        return
    }

    viewingPost?.let { openedPost ->
        PostDetailPage(
            post = openedPost,
            me = me,
            onBack = { viewingPost = null },
            onLike = {
                viewModel.toggleLike(openedPost)
                val nextLiked = !openedPost.liked
                viewingPost = openedPost.copy(
                    liked = nextLiked,
                    likeCount = (openedPost.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
                )
            },
            onToggleFavorite = {
                viewModel.toggleFavorite(openedPost)
                viewingPost = openedPost.copy(favorited = !openedPost.favorited)
            },
            onToggleActivityJoin = {
                viewModel.togglePostActivity(openedPost.id, "toggle") {
                    viewModel.loadPostDetail(openedPost.id) { refreshed -> viewingPost = refreshed }
                }
            },
            onCreateActivityGroup = {
                viewModel.togglePostActivity(openedPost.id, "create_group") { newConvId ->
                    if (newConvId.isNotBlank()) {
                        viewingPost = null
                        activeConvId = newConvId
                    }
                }
            },
            onEdit = { tip("请前往广场或我的动态编辑") },
            onDelete = {
                viewModel.deletePost(openedPost.id)
                viewingPost = null
            },
            onLoad = { cb -> viewModel.loadComments(openedPost.id, cb) },
            onLoadMore = { before, cb -> viewModel.loadMoreComments(openedPost.id, before, cb) },
            onSend = { text, replyToId, anonymous, done ->
                viewModel.comment(openedPost.id, text, replyToId, anonymous, done)
            },
            onDeleteComment = { commentId, done -> viewModel.deleteComment(openedPost.id, commentId, done) },
            onLikeComment = { commentId, onResult, onFailure ->
                viewModel.toggleCommentLike(openedPost.id, commentId, onResult, onFailure)
            },
            onReportComment = { commentId, reason -> viewModel.report("comment", commentId, reason) },
            onReport = { reason -> viewModel.report("post", openedPost.id, reason) },
            onFeedback = { action -> viewModel.feedFeedback(openedPost, action) },
            onContactSeller = { prefill ->
                if (openedPost.author.uid.isNotBlank() && openedPost.author.uid != me?.uid) {
                    viewModel.openChatWith(openedPost.author.uid, openedPost.id) { targetConvId ->
                        viewingPost = null
                        activeConvId = targetConvId
                        if (prefill.isNotBlank()) input = prefill
                    }
                }
            },
            onToggleProductSold = {
                openedPost.product?.let { prod ->
                    viewModel.setPostProductSold(openedPost.id, !prod.sold)
                    viewModel.loadPostDetail(openedPost.id) { refreshed -> viewingPost = refreshed }
                }
            },
            onShareToChat = { sharePostTarget = openedPost }
        )
        return
    }

    @Composable
    fun ChatThreadContentUi() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                when {
                    isMarket && chatSkin == "default" -> Color(0xFFF5F6F8)
                    isAura && chatSkin == "default" -> aura.bg
                    else -> chatSkinBackgroundColor(chatSkin, uiStyle.isDarkAura)
                }
            )
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .imePadding()
    ) {
        // ------------------------------------------------ 顶部
        Column(
            modifier = when {
                isMarket -> Modifier.fillMaxWidth().background(Color.White)
                isAura -> Modifier.fillMaxWidth().background(aura.card)
                else -> Modifier.imGlassSurface()
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = if (isAura) 54.dp else 48.dp)
                    .padding(horizontal = if (isAura) 12.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraChatTopBarLeadAndTitle(
                    isAura = isAura,
                    showBack = showBack,
                    conversation = conversation,
                    onBack = onBack,
                    botWorldStatus = if (companionBot != null && botWorld?.botId == companionBot.id) {
                        botWorld?.now?.shortStatus.orEmpty()
                    } else {
                        ""
                    },
                    botAffinity = botWorld?.takeIf { it.botId == companionBot?.id }?.affinity,
                    onOpenBotWorld = companionBot?.let { bot ->
                        {
                            botWorldTarget = bot
                            showBotWorld = true
                        }
                    },
                    onAiGuardClick = {
                        val mention = SocialConfig.AI_MENTION + " "
                        if (!input.contains(SocialConfig.AI_MENTION)) input = mention + input
                        panel = 0
                    },
                    modifier = Modifier.weight(1f)
                )
                if (isAura) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(48.dp)
                            .auraSquish { onOpenMiniApps() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(aura.soft)
                                .border(1.dp, aura.border, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.GridView,
                                contentDescription = "小程序",
                                tint = aura.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    IconButton(onClick = onOpenMiniApps, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Outlined.GridView,
                            contentDescription = "小程序",
                            tint = ImColors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box {
                    if (isAura) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .auraSquish {
                                    if (conversation?.isGroup == true) showMembers = true
                                    else showChatTools = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(aura.soft)
                                    .border(1.dp, aura.border, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.MoreHoriz,
                                    contentDescription = "更多",
                                    tint = aura.text,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (conversation?.isGroup == true) showMembers = true
                                else showChatTools = true
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                Icons.Outlined.MoreHoriz,
                                contentDescription = "更多",
                                tint = ImColors.text,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
            ImGlassHairline()
        }

        val announcement = conversation?.announcement?.trim().orEmpty()
        if (conversation?.isGroup == true && !conversation.isPublic &&
            announcement.isNotBlank() && dismissedAnnouncement != announcement
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.iconOrange.copy(alpha = 0.14f))
                    .clickable { showMembers = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Campaign,
                    contentDescription = null,
                    tint = ImColors.iconOrange,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "群公告：$announcement",
                    color = ImColors.text,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { dismissedAnnouncement = announcement },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "关闭公告提示",
                        tint = ImColors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        }

        val pinnedMessage = conversation?.pinnedMessage
        if (conversation?.isGroup == true && pinnedMessage != null &&
            pinnedMessage.text.isNotBlank()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.aiBubble)
                    .clickable { showMembers = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = ImColors.greenText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "置顶 · ${pinnedMessage.senderName}：${pinnedMessage.text}",
                    color = ImColors.text,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        }

        if (entryUnread >= 5 && !dismissedCatchUp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.aiBubble)
                    .clickable(enabled = !summarizingUnread) {
                        summarizingUnread = true
                        viewModel.summarizeUnread(activeConvId, entryUnread) { summary ->
                            summarizingUnread = false
                            if (summary.isNotBlank()) catchUpSummary = summary
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = ImColors.aiAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                if (summarizingUnread) {
                    Box(modifier = Modifier.weight(1f)) {
                        AiThinkingPill("AI 正在提炼 ${entryUnread} 条未读重点…")
                    }
                } else {
                    Text(
                        text = "你有 $entryUnread 条未读 · 点击 AI 30 秒爬楼总结",
                        color = ImColors.aiAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = ImColors.textMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { dismissedCatchUp = true }
                )
            }
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        }

        // ------------------------------------------------ 消息列表
        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    activeConvId in loadingConversations -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = ImColors.green
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("正在加载聊天记录…", color = ImColors.textMuted, fontSize = 13.sp)
                    }
                    messageErrors[activeConvId] != null -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("聊天记录加载失败", color = ImColors.text, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = messageErrors[activeConvId].orEmpty(),
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "点击重试",
                            color = ImColors.link,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.retryLoadMessages(activeConvId) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    else -> Text("还没有消息，说点什么吧", color = ImColors.textMuted, fontSize = 13.sp)
                }
            }
        } else {
            val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
            val showScrollToBottom by remember {
                androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex > 1 }
            }
            var seenCountAtBottom by remember(activeConvId) { mutableIntStateOf(messages.size) }
            LaunchedEffect(showScrollToBottom, messages.size) {
                if (!showScrollToBottom) {
                    seenCountAtBottom = messages.size
                }
            }
            val unseenWhileScrolledUp = (messages.size - seenCountAtBottom).coerceAtLeast(0)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                reverseLayout = true,
                contentPadding = PaddingValues(
                    horizontal = 12.dp,
                    vertical = 8.dp
                )
            ) {
                if (activeConvId in aiThinking) {
                    item(key = "ai_thinking") {
                        Column {
                            AiTypingRow(
                                text = aiThinking[activeConvId] ?: "正在输入…",
                                trace = aiTrace[activeConvId].orEmpty(),
                                name = companionBot?.name ?: companion.name,
                                stage = companionStage,
                                theme = companion.theme,
                                useCompanionAvatar = companionBot == null,
                                seed = companionBot?.avatarSeed ?: 0,
                                onOpenCompanion = onOpenCompanion,
                                onOpenAvatar = {
                                    companionBot?.let {
                                        botWorldTarget = it
                                        showBotWorld = true
                                    }
                                },
                                onCancel = { viewModel.cancelAi(activeConvId) }
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                val reversed = messages.asReversed()
                itemsIndexed(
                    reversed,
                    key = { _, m -> m.id },
                    contentType = { _, _ -> "message" }
                ) { index, message ->
                    val older = reversed.getOrNull(index + 1)
                    val mergeWithPrev = older != null &&
                        older.fromUid == message.fromUid &&
                        message.createdAt - older.createdAt in 0..60_000 &&
                        !message.recalled &&
                        !older.recalled &&
                        older.kind != "system" &&
                        message.kind != "system"
                    Column(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = tween(PocketMotion.itemFadeMs),
                                placementSpec = spring(stiffness = 420f, dampingRatio = 0.9f)
                            )
                            .fillMaxWidth()
                            .background(
                                if (message.id == flashMessageId) ImColors.greenSoft else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 2.dp)
                    ) {
                        if (imShouldShowTime(older?.createdAt, message.createdAt)) {
                            Text(
                                text = imDayLabel(message.createdAt),
                                color = ImColors.textMuted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        MessageRow(
                            message = message,
                            mergeWithPrev = mergeWithPrev,
                            fallbackBotStage = companionStage,
                            fallbackBotTheme = companion.theme,
                            me = me,
                            conversation = conversation,
                            playing = playingId == message.id,
                            onOpenCompanion = onOpenCompanion,
                            onOpenBotWorld = { botId ->
                                val target = bots.firstOrNull { it.id == botId && it.enabled }
                                    ?: companionBot
                                if (target != null) {
                                    botWorldTarget = target
                                    showBotWorld = true
                                }
                            },
                            onRecall = { confirmRecallTarget = message },
                            onRetry = { viewModel.retryMessage(activeConvId, message.id) },
                            onReply = { replyTarget = message },
                            onForward = { forwardTarget = message },
                            onReport = { reportTarget = message },
                            onCopy = { text ->
                                clipboard.setText(AnnotatedString(text))
                                tip("已复制")
                            },
                            onPlayVoice = { target -> toggleVoice(target) },
                            onPreviewImage = { target -> previewImageMessage = target },
                            onPreviewVideo = { target -> previewVideoMessage = target },
                            onOpenFile = { target -> previewFileMessage = target },
                            onOpenLocation = { target ->
                                val label = Uri.encode(target.text.ifBlank { "位置" })
                                val geo = Uri.parse("geo:${target.lat},${target.lng}?q=${target.lat},${target.lng}($label)")
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, geo).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }.onFailure {
                                    clipboard.setText(AnnotatedString("${target.text} (${target.lat}, ${target.lng})"))
                                    tip("未找到地图应用，坐标已复制")
                                }
                            },
                            onJumpToReply = { ref ->
                                if (ref.id.isNotBlank()) {
                                    localFocusId = ref.id
                                    localFocusAt = 0L
                                }
                            },
                            onCardAction = { mention, prompt ->
                                viewModel.sendText(
                                    activeConvId,
                                    "$mention $prompt",
                                    prompt
                                )
                            },
                            onVotePoll = { msg, idx ->
                                viewModel.votePoll(activeConvId, msg.id, idx)
                            },
                            onJoinChain = { msg -> joinChainTarget = msg },
                            onOpenPostCard = { postId ->
                                viewModel.loadPostDetail(postId) { loaded ->
                                    viewingPost = loaded
                                }
                            },
                            onOpenMiniAppById = onOpenMiniAppById,
                            selectMode = selectMode,
                            selected = message.id in selectedIds,
                            onToggleSelect = {
                                if (message.id in selectedIds) selectedIds.remove(message.id)
                                else if (selectedIds.size < 20) selectedIds.add(message.id)
                                else tip("最多多选 20 条消息")
                            },
                            onEnterSelectMode = {
                                selectMode = true
                                selectedIds.clear()
                                selectedIds.add(message.id)
                            },
                            groupMembersList = groupMembersList,
                            onShowReadDetail = { target -> readDetailMessage = target },
                            onOpenBundle = { b -> viewingBundle = b },
                            onOpenFileBundle = { b -> viewingFileBundle = b },
                            onRespondOffer = { msg, decision, markSold ->
                                viewModel.respondOfferCard(activeConvId, msg.id, decision, markSold)
                            },
                            onJoinSearchGroup = { groupId ->
                                viewModel.joinGroup(groupId) { joinedConvId ->
                                    if (joinedConvId.isNotBlank()) activeConvId = joinedConvId
                                }
                            },
                            onClickAvatar = { msg ->
                                if (msg.fromUid.isNotBlank() && !msg.fromMe && !SocialConfig.isBotUid(msg.fromUid)) {
                                    val found = friends.firstOrNull { it.uid == msg.fromUid }
                                        ?: groupMembersList.firstOrNull { it.uid == msg.fromUid }
                                        ?: SocialProfile(
                                            uid = msg.fromUid,
                                            nickName = msg.senderName.ifBlank { conversation?.name.orEmpty() },
                                            avatarSeed = msg.senderSeed,
                                            avatarUrl = msg.senderAvatarUrl
                                        )
                                    viewingPerson = found
                                }
                            },
                            onLongClickAvatar = { msg ->
                                if (conversation?.isGroup == true && !msg.fromMe &&
                                    msg.fromUid.isNotBlank() && !SocialConfig.isBotUid(msg.fromUid)
                                ) {
                                    val name = msg.senderName.ifBlank { "群友" }
                                    input = "$input@$name "
                                    if (msg.fromUid !in pendingMentions) pendingMentions.add(msg.fromUid)
                                }
                            },
                            onDeleteSingle = {
                                viewModel.deleteLocalMessages(activeConvId, setOf(message.id))
                            },
                            onPin = {
                                viewModel.pinGroupMessage(activeConvId, message.id) {
                                    tip("已置顶这条消息")
                                }
                            },
                            onEssence = {
                                viewModel.addGroupEssence(activeConvId, message.id)
                            },
                            onTranslate = {
                                translateTarget = message
                                translatedText = ""
                                translating = true
                                viewModel.translateMessage(message.text) { result ->
                                    translatedText = result.orEmpty()
                                    translating = false
                                }
                            },
                            onOpenUrl = { url ->
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }.onFailure {
                                    clipboard.setText(AnnotatedString(url))
                                    tip("已复制链接")
                                }
                            },
                            onReact = { emoji -> viewModel.reactMessage(activeConvId, message.id, emoji) },
                            onSpeak = { text -> SocialTtsHelper.speak(context, text) },
                            onBillAction = { op, targetUid -> viewModel.actOnSplitBill(activeConvId, message.id, op, targetUid) },
                            onTimeVoteAction = { op, idx -> viewModel.actOnTimeVote(activeConvId, message.id, op, idx) },
                            onBurnRead = { viewModel.markBurnRead(activeConvId, message.id) },
                            onChecklistAction = { op, itemId, itemText ->
                                viewModel.actOnChecklist(activeConvId, message.id, op, itemId, itemText)
                            },
                            onNudge = {
                                val target = if (message.fromMe) me?.uid.orEmpty() else message.fromUid
                                if (target.isNotBlank()) viewModel.nudgeMember(activeConvId, target)
                            },
                            onOpenRedPacket = { redPacketTargetMsgId = message.id },
                            onOpenWordGame = { wordGameTargetMsgId = message.id },
                            onOpenVoiceFx = { fx -> SocialTtsHelper.speakWithEffect(context, fx.text, fx.effect) },
                            onSignCheckin = { hasSecret ->
                                if (hasSecret) {
                                    checkinSecretTargetMsgId = message.id
                                } else {
                                    viewModel.signCheckinCard(activeConvId, message.id)
                                }
                            },
                            onBookmark = {
                                viewModel.addBookmark(message, conversation?.name.orEmpty())
                            },
                            onOpenSurvey = { surveyTargetMsgId = message.id },
                            onAiInspect = { mode ->
                                aiInspectTarget = mode to message
                                aiInspectLoading = true
                                aiInspectResult = ""
                                if (mode == "bilingual") {
                                    viewModel.translateMessageWithAi(message.text) {
                                        aiInspectLoading = false
                                        aiInspectResult = it
                                    }
                                } else {
                                    viewModel.factCheckMessageWithAi(message.text) {
                                        aiInspectLoading = false
                                        aiInspectResult = it
                                    }
                                }
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
                if (messageHasMore[activeConvId] == true) {
                    item(key = "older_messages") {
                        val oldest = messages.firstOrNull()?.createdAt ?: 0L
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    enabled = activeConvId !in loadingOlder && oldest > 0L
                                ) {
                                    viewModel.loadOlder(activeConvId, oldest)
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeConvId in loadingOlder) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = ImColors.green
                                )
                } else {
                                Text(
                                    "查看更早的消息",
                                    color = ImColors.link,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 往上翻历史消息时，右下角浮出「回到最新消息 / N 条新消息」胶囊
            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ImColors.surface)
                        .border(0.8.dp, ImColors.hairline, CircleShape)
                        .clickable {
                            seenCountAtBottom = messages.size
                            scrollScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (unseenWhileScrolledUp > 0) "↓ $unseenWhileScrolledUp 条新消息" else "↓ 回到最新",
                        color = if (unseenWhileScrolledUp > 0) ImColors.greenText else ImColors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            }
        }

        // ------------------------------------------------ @成员选择条（群聊输入 @ 时弹出）
        val showMentionPicker = conversation?.isGroup == true &&
            !conversation.isPublic &&
            input.endsWith("@") &&
            !voiceMode
        if (showMentionPicker) {
            val memberIDs = groupMembersList.map { it.uid }.toSet()
            val groupBots = bots.filter { it.enabled && it.id in memberIDs }
            val others = groupMembersList.filter { it.uid != me?.uid && bots.none { bot -> bot.id == it.uid } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "mention_ai") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(ImColors.aiBubble)
                                .clickable {
                                    input = input.dropLast(1) + SocialConfig.AI_MENTION + " "
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "@${SocialConfig.AI_NAME}",
                                color = ImColors.aiAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    items(groupBots, key = { "b_${it.id}" }) { bot ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(ImColors.aiBubble)
                                .clickable {
                                    input = input.dropLast(1) + bot.mention + " "
                                    if (bot.id !in pendingMentions) pendingMentions.add(bot.id)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                bot.mention,
                                color = ImColors.aiAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    items(others, key = { "m_${it.uid}" }) { member ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(ImColors.fieldFill)
                                .clickable {
                                    val name = member.nickName.ifBlank { "群友" }
                                    input = input.dropLast(1) + "@$name "
                                    if (member.uid !in pendingMentions) pendingMentions.add(member.uid)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ImAvatar(
                                text = member.nickName.ifBlank { "?" },
                                seed = member.avatarSeed,
                                size = 18.dp
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                member.nickName.ifBlank { "群友" },
                                color = ImColors.text,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ AI 帮回建议条（教练多风格 + 普通建议）
        if (suggestingReplies || coachReplies.isNotEmpty() || replySuggestions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (suggestingReplies) {
                        Box(modifier = Modifier.weight(1f)) {
                            AiThinkingPill("AI 教练正在构思 3 种高情商回复…")
                        }
                    } else {
                        Text(
                            text = if (coachReplies.isNotEmpty()) "AI 回复教练（点击填入）" else "AI 帮回（点击填入）",
                            color = ImColors.aiAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!suggestingReplies) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    coachReplies = emptyList()
                                    replySuggestions = emptyList()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "关闭建议",
                                tint = ImColors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (coachReplies.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(coachReplies) { (style, replyText) ->
                            val badge = when {
                                style.contains("幽默") -> "😄 幽默"
                                style.contains("礼貌") -> "🤝 礼貌"
                                else -> "🌿 $style"
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ImColors.aiBubble)
                                    .bouncyClickable {
                                        input = replyText
                                        coachReplies = emptyList()
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = badge,
                                    color = ImColors.aiAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = replyText,
                                    color = ImColors.text,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else if (replySuggestions.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(replySuggestions) { suggestion ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ImColors.aiBubble)
                                    .bouncyClickable {
                                        input = suggestion
                                        replySuggestions = emptyList()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = suggestion,
                                    color = ImColors.aiAccent,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ 引用回复预览条
        replyTarget?.let { target ->
            val targetName = when {
                target.fromMe -> me?.nickName?.ifBlank { "我" } ?: "我"
                SocialConfig.isBotUid(target.fromUid) ->
                    target.aiName.ifBlank { target.senderName }.ifBlank { SocialConfig.AI_NAME }
                else -> target.senderName.ifBlank { "对方" }
            }
            val targetPreview = when (target.kind) {
                "image" -> "[图片]"
                "voice" -> "[语音] ${target.voiceSeconds}″"
                "file" -> "[文件] ${target.text}"
                "location" -> "[位置] ${target.text}"
                else -> target.text
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.inputBar)
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "回复 $targetName：$targetPreview",
                        color = ImColors.textSub,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { replyTarget = null },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "取消回复",
                            tint = ImColors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // ------------------------------------------------ 输入栏 / 多选批处理栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isAura) aura.bg else ImColors.inputBar
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            ) {
                if (typingNames.isNotEmpty() && !selectMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = typingNames.joinToString("、") + " 正在输入…",
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(
                color = if (isAura) aura.border else ImColors.hairline,
                thickness = if (isAura) 1.dp else 0.5.dp
            )
            if (selectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (panel == 0) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "已选 ${selectedIds.size} 条",
                        color = ImColors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            val picked = messages.filter { it.id in selectedIds }
                            showMeetingSummary = true
                            meetingSummaryLoading = true
                            meetingSummaryCard = null
                            meetingSummaryPlain = ""
                            viewModel.extractTodoCardFromMessages(picked) { card, plain ->
                                meetingSummaryLoading = false
                                meetingSummaryCard = card
                                meetingSummaryPlain = plain
                            }
                        }
                    ) { Text("✨ 提纪要", color = ImColors.aiAccent) }
                    TextButton(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = { bundleForwardOpen = true }
                    ) { Text("合并转发") }
                    TextButton(
                        enabled = selectedIds.isNotEmpty(),
                            onClick = { confirmDeleteSelection = true }
                    ) { Text("删除", color = ImColors.iconRed) }
                    TextButton(onClick = {
                        selectedIds.clear()
                        selectMode = false
                    }) { Text("取消", color = ImColors.textSub) }
                }
            } else if (isAura) {
                AuraChatComposerBar(
                    input = input,
                    onInputChange = { input = it },
                    focusRequester = composerFocusRequester,
                    panel = panel,
                    voiceMode = voiceMode,
                    voiceGranted = voiceGranted,
                    recording = recording,
                    recordSeconds = recordSeconds,
                    onTogglePlus = {
                        val next = if (panel == 2) 0 else 2
                        panel = next
                        if (next != 0) keyboard?.hide()
                    },
                    onToggleEmoji = {
                        val next = if (panel == 1) 0 else 1
                        panel = next
                        if (next != 0) keyboard?.hide()
                    },
                    onToggleVoiceMode = {
                        if (voiceMode) {
                            voiceMode = false
                            panel = 0
                        } else if (voiceGranted) {
                            voiceMode = true
                            panel = 0
                            keyboard?.hide()
                        } else {
                            askVoice.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onStartVoiceRecord = {
                        val started = recorder.start()
                        recording = started
                        recordSeconds = 0
                        if (!started) tip("麦克风被占用，稍后再试")
                        started
                    },
                    onStopVoiceRecord = { finishVoiceRecording() },
                    onCancelVoiceRecord = { finishVoiceRecording(cancelled = true) },
                    onSubmit = {
                        submitInput()
                        keepComposerFocused()
                    },
                    onTapAiWrite = {
                        panel = 0
                        showAiWriterDialog = true
                    }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (panel == 0) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                IconButton(
                    onClick = {
                        if (voiceMode) {
                            voiceMode = false
                            panel = 0
                        } else if (voiceGranted) {
                            voiceMode = true
                            panel = 0
                            keyboard?.hide()
                } else {
                            askVoice.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (voiceMode) Icons.Outlined.Keyboard else Icons.Outlined.Mic,
                        contentDescription = if (voiceMode) "键盘" else "语音",
                        tint = ImColors.text,
                        modifier = Modifier.size(23.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))

                if (voiceMode) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (recording) ImColors.press else ImColors.surface)
                            .pointerInput(voiceGranted) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val started = recorder.start()
                                    recording = started
                                    recordSeconds = 0
                                    if (!started) {
                                        tip("麦克风被占用，稍后再试")
                                        waitForUpOrCancellation()
                                        return@awaitEachGesture
                                    }
                                    var cancelled = false
                                    var pressed = true
                                    while (pressed) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (change.position.y < down.position.y - 56.dp.toPx()) {
                                            cancelled = true
                                        }
                                        pressed = change.pressed
                                        if (!pressed) change.consume()
                                    }
                                    finishVoiceRecording(cancelled = cancelled)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (recording) "松开发送 · ${recordSeconds}s" else "按住 说话",
                            color = if (recording) ImColors.greenText else ImColors.text,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ImColors.surface)
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        if (input.isEmpty()) {
                            Text("发消息或 /搜 关键词…", color = ImColors.textMuted, fontSize = 15.sp)
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { if (it.length <= 2000) input = it },
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp),
                            cursorBrush = SolidColor(ImColors.green),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Default
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(composerFocusRequester)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))

                if (!voiceMode) {
                    // 一键召唤小助手：往输入框塞一个 @小助手，接着写问题就行
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClickLabel = "召唤小助手") {
                                val mention = SocialConfig.AI_MENTION + " "
                                if (!input.contains(SocialConfig.AI_MENTION)) {
                                    input = mention + input
                                }
                                panel = 0
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "AI",
                            color = ImColors.aiAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    IconButton(
                        onClick = {
                            val next = if (panel == 1) 0 else 1
                            panel = next
                            if (next != 0) keyboard?.hide()
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Outlined.EmojiEmotions,
                            contentDescription = "表情",
                            tint = ImColors.text,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    if (input.isNotBlank()) {
                        IconButton(
                            onClick = {
                                submitInput()
                                keepComposerFocused()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .focusProperties { canFocus = false }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "发送",
                                tint = ImColors.green,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val next = if (panel == 2) 0 else 2
                                panel = next
                                if (next != 0) keyboard?.hide()
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "更多",
                                tint = ImColors.text,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
            }
        }

        // ------------------------------------------------ 表情面板
        AnimatedVisibility(
            visible = panel == 1,
            enter = expandVertically(
                tween(PocketMotion.mediumMs, easing = ImMotion.decelEasing)
            ) + fadeIn(tween(PocketMotion.itemFadeMs)),
            exit = shrinkVertically(tween(PocketMotion.imageFadeMs)) +
                fadeOut(tween(PocketMotion.quickMs))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 232.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    itemsIndexed(imEmojiCatalog.chunked(8)) { _, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            row.forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { input += emoji },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ImColors.press)
                                    .clickable {
                                        if (input.isNotEmpty()) {
                                            val last = input.codePointBefore(input.length)
                                            input = input.substring(
                                                0,
                                                input.length - Character.charCount(last)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text("⌫ 删除", color = ImColors.text, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ 更多面板（Classic 5行 / AURA 3分类 Bento 抽屉）
        val handlePlusAction: (String) -> Unit = { label ->
            runCatching {
                when (label) {
                    "相册" -> {
                        panel = 0
                        showImagePicker = true
                    }
                    "拍摄" -> {
                        panel = 0
                        launchCameraCapture()
                    }
                    "视频" -> {
                        panel = 0
                        videoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    "文件" -> {
                        panel = 0
                        fileLauncher.launch(arrayOf("*/*"))
                    }
                    "位置" -> {
                        panel = 0
                        startSendLocation()
                    }
                    "小程序" -> { panel = 0; showMiniAppPicker = true }
                    "投票" -> { panel = 0; showPollDialog = true }
                    "接龙" -> { panel = 0; showChainDialog = true }
                    "语音转字" -> { panel = 0; launchSpeechToText() }
                    "AA 记账" -> { panel = 0; showSplitBillDialog = true }
                    "对时间" -> { panel = 0; showTimeVoteDialog = true }
                    "阅后即焚" -> { panel = 0; showBurnDialog = true }
                    "抽签转盘" -> { panel = 0; showDiceDialog = true }
                    "共享清单" -> { panel = 0; showChecklistDialog = true }
                    "发红包" -> { panel = 0; showRedPacketDialog = true }
                    "猜词游戏" -> { panel = 0; showWordGameDialog = true }
                    "趣味变声" -> { panel = 0; showVoiceFxDialog = true }
                    "暗号签到" -> { panel = 0; showCheckinDialog = true }
                    "问卷表单" -> { panel = 0; showSurveyDialog = true }
                    "AI 帮写" -> { panel = 0; showAiWriterDialog = true }
                    "@AI 助手" -> {
                        panel = 0
                        val mention = SocialConfig.AI_MENTION + " "
                        if (!input.contains(SocialConfig.AI_MENTION)) input = mention + input
                    }
                }
            }.onFailure {
                tip("$label 暂时不可用，请稍后重试")
            }
        }

        AnimatedVisibility(
            visible = panel == 2,
            enter = expandVertically(
                tween(PocketMotion.mediumMs, easing = ImMotion.decelEasing)
            ) + fadeIn(tween(PocketMotion.itemFadeMs)),
            exit = shrinkVertically(tween(PocketMotion.imageFadeMs)) +
                fadeOut(tween(PocketMotion.quickMs))
        ) {
            if (isAura) {
                AuraChatBentoDrawer(onAction = handlePlusAction)
            } else {
                ClassicChatPlusDrawer(onAction = handlePlusAction)
            }
        }
    }
    }

    @Composable
    fun ChatThreadDialogsUi() {

    previewImageMessage?.let { target ->
        val targetKey = target.imageUrl.ifBlank { target.localPath }
        val gallery = remember(messages, target.id) {
            messages
                .filter { it.kind == "image" }
                .map { it.imageUrl.ifBlank { it.localPath } }
                .filter { it.isNotBlank() }
        }
        val safeGallery = gallery.ifEmpty { listOf(targetKey) }
        val startIndex = safeGallery.indexOf(targetKey).let { if (it >= 0) it else 0 }
        ImageViewerDialog(
            fileIds = safeGallery,
            initialIndex = startIndex,
            privateMedia = true,
            onDismiss = { previewImageMessage = null }
        )
    }

    previewVideoMessage?.let { target ->
        val fileId = target.imageUrl.ifBlank { target.localPath }
        val (videoUrl, _) = rememberMediaUrl(fileId, sign = target.imageUrl.isNotBlank())
        if (videoUrl != null) {
            FullscreenVideoDialog(
                url = videoUrl,
                onDismiss = { previewVideoMessage = null }
            )
        }
    }

    previewFileMessage?.let { target ->
        FilePreviewDialog(
            fileId = target.imageUrl.ifBlank { target.localPath },
            name = target.text,
            size = target.fileSize,
            onDismiss = { previewFileMessage = null }
        )
    }

    locationDraft?.let { (lat, lng) ->
        ImFormDialog(
            title = "发送位置",
            subtitle = "补充一个地点描述，对方更容易找到你",
            onDismiss = { locationDraft = null },
            primaryText = "发送位置",
            onPrimary = {
                val label = locationLabel.trim()
                locationDraft = null
                viewModel.sendLocation(activeConvId, lat, lng, label, replyTarget)
                replyTarget = null
                panel = 0
            }
        ) {
            Text(
                "经纬度：%.5f, %.5f".format(lat, lng),
                color = ImColors.textSub,
                fontSize = 12.sp
            )
            ImTextField(
                value = locationLabel,
                onValueChange = { if (it.length <= 80) locationLabel = it },
                label = "位置描述",
                placeholder = "例如：三食堂南门 / 图书馆一楼大厅"
            )
        }
    }

    forwardTarget?.let { target ->
        ImForwardPickerDialog(
            title = "转发到会话",
            targets = conversations.map { conv ->
                ImPickerTarget(
                    id = conv.id,
                    title = conv.name.ifBlank { "会话" },
                    subtitle = conv.lastText,
                    avatarText = conv.avatarText.ifBlank { conv.name },
                    avatarSeed = conv.avatarSeed,
                    avatarUrl = conv.avatarUrl,
                    group = conv.isGroup
                )
            },
            onDismiss = { forwardTarget = null },
            onPick = { picked ->
                forwardTarget = null
                viewModel.forwardMessage(picked.id, target)
            }
        )
    }

    if (confirmClearLocal) {
        ImActionDialog(
            title = "清空本机记录",
            message = "只清除当前设备缓存里的消息，云端和对方记录不受影响。",
            icon = Icons.Outlined.Delete,
            confirmText = "清空记录",
            danger = true,
            onConfirm = {
                confirmClearLocal = false
                viewModel.clearLocalMessages(activeConvId)
            },
            onDismiss = { confirmClearLocal = false }
        )
    }

    confirmRecallTarget?.let { target ->
        ImActionDialog(
            title = "撤回这条消息？",
            message = "撤回后对方将看不到原文，且无法恢复。",
            icon = Icons.Outlined.Delete,
            confirmText = "撤回",
            danger = true,
            onConfirm = {
                confirmRecallTarget = null
                if (target.kind == "text" && target.text.isNotBlank()) {
                    input = target.text
                    keepComposerFocused()
                }
                viewModel.recall(activeConvId, target.id)
                tip("已撤回")
            },
            onDismiss = { confirmRecallTarget = null }
        )
    }

    if (confirmDeleteSelection) {
        val count = selectedIds.size
        ImActionDialog(
            title = "删除选中的消息？",
            message = "将从本机删除 $count 条消息，云端和对方记录不受影响。",
            icon = Icons.Outlined.Delete,
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.deleteLocalMessages(activeConvId, selectedIds.toSet())
                selectedIds.clear()
                selectMode = false
                confirmDeleteSelection = false
            },
            onDismiss = { confirmDeleteSelection = false }
        )
    }

    reportTarget?.let { target ->
        val reasons = listOf("垃圾广告", "色情低俗", "人身攻击", "诈骗信息", "其他")
        ImChoiceDialog(
            title = "举报消息",
            subtitle = "举报内容：${target.text.take(40).ifBlank { "该消息" }}",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportTarget = null
                viewModel.report("message", target.id, reasons[index])
            },
            onDismiss = { reportTarget = null }
        )
    }

    translateTarget?.let { target ->
        val retryTranslate: () -> Unit = {
            translating = true
            translatedText = ""
            viewModel.translateMessage(target.text) { result ->
                translatedText = result.orEmpty()
                translating = false
            }
        }
        AlertDialog(
            onDismissRequest = { if (!translating) translateTarget = null },
            title = { Text("翻译") },
            text = {
                Column {
                    Text(
                        text = target.text,
                        color = ImColors.textSub,
                        fontSize = 13.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(ImColors.hairline)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when {
                            translating -> "正在翻译…"
                            translatedText.isBlank() -> "翻译失败 · 点击重试"
                            else -> translatedText
                        },
                        modifier = if (!translating && translatedText.isBlank()) {
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = retryTranslate)
                                .padding(vertical = 4.dp)
                        } else {
                            Modifier
                        },
                        color = ImColors.text,
                        fontSize = 15.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (!translating) translateTarget = null }
                ) {
                    Text("关闭", color = ImColors.greenText)
                }
            }
        )
    }

    if (showImagePicker) {
        ImImagePickerDialog(
            title = "选择聊天图片",
            maxSelection = 9,
            onDismiss = { showImagePicker = false },
            onPicked = { uris ->
                uris.take(9).forEachIndexed { index, uri ->
                    viewModel.sendImage(activeConvId, uri, if (index == 0) replyTarget else null)
                }
                replyTarget = null
                panel = 0
            }
        )
    }

    if (showPollDialog) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onConfirm = { title, options, multiple ->
                viewModel.sendPoll(activeConvId, title, options, multiple) {
                    showPollDialog = false
                }
            }
        )
    }

    if (showMiniAppPicker) {
        AlertDialog(
            onDismissRequest = { showMiniAppPicker = false },
            title = {
                Text("发送小程序", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                if (miniApps.isEmpty()) {
                    Text(
                        "还没有小程序。先去聊天页顶部的小程序入口创建或添加一个。",
                        color = ImColors.textMuted,
                        fontSize = 13.sp
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(miniApps, key = { it.id }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        showMiniAppPicker = false
                                        viewModel.sendMiniAppCard(
                                            activeConvId,
                                            SocialMiniAppCard(
                                                appId = app.id,
                                                name = app.name,
                                                emoji = app.emoji,
                                                description = app.description
                                            )
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(ImColors.aiBubble),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(app.emoji.ifBlank { "🧩" }, fontSize = 20.sp)
                                }
                                Spacer(Modifier.width(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        app.name,
                                        color = ImColors.text,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        app.description.ifBlank { "小程序" },
                                        color = ImColors.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("发送", color = ImColors.link, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMiniAppPicker = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showChainDialog) {
        CreateChainDialog(
            onDismiss = { showChainDialog = false },
            onConfirm = { title, firstEntry ->
                viewModel.sendChain(activeConvId, title, firstEntry) {
                    showChainDialog = false
                }
            }
        )
    }

    if (showSplitBillDialog) {
        CreateSplitBillDialog(
            me = me,
            members = groupMembersList,
            onDismiss = { showSplitBillDialog = false },
            onCreate = { bill ->
                viewModel.sendSplitBill(activeConvId, bill) {
                    showSplitBillDialog = false
                }
            }
        )
    }

    if (showTimeVoteDialog) {
        CreateTimeVoteDialog(
            creatorUid = me?.uid.orEmpty(),
            onDismiss = { showTimeVoteDialog = false },
            onCreate = { vote ->
                viewModel.sendTimeVote(activeConvId, vote) {
                    showTimeVoteDialog = false
                }
            }
        )
    }

    if (showMeetingSummary) {
        AiMeetingSummaryDialog(
            loading = meetingSummaryLoading,
            card = meetingSummaryCard,
            plainText = meetingSummaryPlain,
            onDismiss = { showMeetingSummary = false },
            onSendPlainToChat = { text ->
                viewModel.sendText(activeConvId, text)
                showMeetingSummary = false
                selectedIds.clear()
                selectMode = false
            }
        )
    }

    if (showBurnDialog) {
        CreateBurnMessageDialog(
            onDismiss = { showBurnDialog = false },
            onSend = { text, seconds ->
                viewModel.sendBurnText(activeConvId, text, seconds) {
                    showBurnDialog = false
                }
            }
        )
    }

    if (showDiceDialog) {
        CreateDiceDialog(
            onDismiss = { showDiceDialog = false },
            onCreate = { mode, title, options ->
                viewModel.sendDice(activeConvId, mode, title, options) {
                    showDiceDialog = false
                }
            }
        )
    }

    if (showChecklistDialog) {
        CreateChecklistDialog(
            onDismiss = { showChecklistDialog = false },
            onCreate = { title, items ->
                viewModel.sendChecklist(activeConvId, title, items) {
                    showChecklistDialog = false
                }
            }
        )
    }

    if (showRelReport) {
        AiRelationshipReportDialog(
            loading = relReportLoading,
            card = relReportCard,
            plainText = relReportPlain,
            onDismiss = { showRelReport = false },
            onSendToChat = { text ->
                viewModel.sendText(activeConvId, text)
                showRelReport = false
            }
        )
    }

    if (showRedPacketDialog) {
        CreateRedPacketDialog(
            onDismiss = { showRedPacketDialog = false },
            onCreate = { greeting, totalCoins, count, lucky ->
                viewModel.sendRedPacket(activeConvId, greeting, totalCoins, count, lucky) {
                    showRedPacketDialog = false
                }
            }
        )
    }

    redPacketTargetMsgId?.let { msgId ->
        val pkt = messages.firstOrNull { it.id == msgId }?.redPacket
        if (pkt != null) {
            RedPacketDetailDialog(
                packet = pkt,
                selfUid = me?.uid.orEmpty(),
                onDismiss = { redPacketTargetMsgId = null },
                onClaim = { viewModel.claimRedPacket(activeConvId, msgId) }
            )
        }
    }

    if (showWordGameDialog) {
        CreateWordGameDialog(
            onDismiss = { showWordGameDialog = false },
            onCreate = { category, hint, answer ->
                viewModel.sendWordGame(activeConvId, category, hint, answer) {
                    showWordGameDialog = false
                }
            }
        )
    }

    wordGameTargetMsgId?.let { msgId ->
        val wg = messages.firstOrNull { it.id == msgId }?.wordGame
        if (wg != null) {
            WordGameGuessDialog(
                game = wg,
                onDismiss = { wordGameTargetMsgId = null },
                onSubmit = { guess ->
                    viewModel.guessWordGame(activeConvId, msgId, guess) { _, _ ->
                        wordGameTargetMsgId = null
                    }
                }
            )
        }
    }

    if (showVoiceFxDialog) {
        CreateVoiceFxDialog(
            onDismiss = { showVoiceFxDialog = false },
            onSend = { effect, label, text ->
                viewModel.sendVoiceFx(activeConvId, effect, label, text) {
                    showVoiceFxDialog = false
                }
            }
        )
    }

    if (showCheckinDialog) {
        CreateCheckinDialog(
            onDismiss = { showCheckinDialog = false },
            onCreate = { title, locationHint, secretCode ->
                viewModel.sendCheckinCard(activeConvId, title, locationHint, secretCode) {
                    showCheckinDialog = false
                }
            }
        )
    }

    checkinSecretTargetMsgId?.let { msgId ->
        val ck = messages.firstOrNull { it.id == msgId }?.checkin
        if (ck != null) {
            CheckinSignDialog(
                title = ck.title,
                onDismiss = { checkinSecretTargetMsgId = null },
                onSubmit = { secret ->
                    viewModel.signCheckinCard(activeConvId, msgId, secret) {
                        checkinSecretTargetMsgId = null
                    }
                }
            )
        }
    }

    if (showMemoryPoster) {
        AiChatMemoryPosterDialog(
            loading = memoryPosterLoading,
            card = memoryPosterCard,
            plainText = memoryPosterPlain,
            onDismiss = { showMemoryPoster = false },
            onSendToChat = { text ->
                viewModel.sendText(convId = activeConvId, text = text)
                showMemoryPoster = false
                tip("回忆海报已发送到当前会话")
            },
            onShareToSquare = { card, plain ->
                viewModel.publishPost(
                    SocialPostDraft(
                        text = plain,
                        cards = listOf(card),
                        category = "校园动态",
                        tags = listOf("回忆海报")
                    )
                ) {
                    showMemoryPoster = false
                    tip("回忆海报已晒到广场 ✨")
                }
            }
        )
    }

    if (showSurveyDialog) {
        CreateSurveyDialog(
            onDismiss = { showSurveyDialog = false },
            onCreate = { title, options, allowNote ->
                viewModel.sendSurveyCard(activeConvId, title, options, allowNote) {
                    showSurveyDialog = false
                }
            }
        )
    }

    surveyTargetMsgId?.let { msgId ->
        val sv = messages.firstOrNull { it.id == msgId }?.survey
        if (sv != null) {
            SurveySubmitDialog(
                survey = sv,
                onDismiss = { surveyTargetMsgId = null },
                onSubmit = { idx, note ->
                    viewModel.submitSurveyCard(activeConvId, msgId, idx, note) {
                        surveyTargetMsgId = null
                    }
                }
            )
        }
    }

    if (showAiWriterDialog) {
        AiWriterDialog(
            onDismiss = { showAiWriterDialog = false },
            onDraft = { scene, points, cb -> viewModel.draftMessageWithAi(scene, points, cb) },
            onFillInput = { txt ->
                input = txt
                showAiWriterDialog = false
            },
            onDirectSend = { txt ->
                viewModel.sendText(convId = activeConvId, text = txt)
                showAiWriterDialog = false
            }
        )
    }

    if (showScheduleDialog) {
        ScheduleMessageDialog(
            convName = conversation?.name ?: "对方",
            pendingItems = scheduledList,
            onLoadPending = {
                viewModel.loadScheduledMessages(activeConvId) { scheduledList = it }
            },
            onDismiss = { showScheduleDialog = false },
            onSchedule = { txt, delayMins ->
                viewModel.scheduleMessage(activeConvId, txt, delayMins) {
                    viewModel.loadScheduledMessages(activeConvId) { scheduledList = it }
                }
            }
        )
    }

    if (showSkinPicker) {
        ChatSkinPickerDialog(
            currentSkin = chatSkin,
            onSelect = { skinId ->
                chatSkin = skinId
                viewModel.setChatSkin(activeConvId, skinId)
            },
            onDismiss = { showSkinPicker = false }
        )
    }

    aiInspectTarget?.let { (mode, msg) ->
        AlertDialog(
            onDismissRequest = { if (!aiInspectLoading) aiInspectTarget = null },
            title = {
                Text(
                    if (mode == "bilingual") "🌐 AI 双语翻译与解析" else "🔍 AI 事实核查结论",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("原文：${msg.text}", fontSize = 12.sp, color = ImColors.textSub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                    if (aiInspectLoading) {
                        AiThinkingPill(if (mode == "bilingual") "正在精译与拆解短语…" else "核查官正在比对事实与常识…")
                    } else {
                        MarkdownText(text = aiInspectResult, color = ImColors.text)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { aiInspectTarget = null }, enabled = !aiInspectLoading) {
                    Text("关闭")
                }
            },
            dismissButton = {
                if (!aiInspectLoading && aiInspectResult.isNotBlank()) {
                    Row {
                        TextButton(onClick = { SocialTtsHelper.speak(context, aiInspectResult) }) { Text("🔊 朗读") }
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(aiInspectResult))
                            tip("已复制结果")
                        }) { Text("复制") }
                    }
                }
            }
        )
    }

    joinChainTarget?.let { targetMsg ->
        JoinChainDialog(
            message = targetMsg,
            selfUid = me?.uid.orEmpty(),
            onDismiss = { joinChainTarget = null },
            onSubmit = { content ->
                viewModel.joinChain(activeConvId, targetMsg.id, content) {
                    joinChainTarget = null
                }
            }
        )
    }

    sharePostTarget?.let { post ->
        val targets = conversations.filter { !it.isPublic }
        ImForwardPickerDialog(
            title = "分享动态到聊天",
            targets = targets.map { conv ->
                ImPickerTarget(
                    id = conv.id,
                    title = conv.name.ifBlank { "会话" },
                    subtitle = conv.lastText,
                    avatarText = conv.avatarText.ifBlank { conv.name },
                    avatarSeed = conv.avatarSeed,
                    avatarUrl = conv.avatarUrl,
                    group = conv.isGroup
                )
            },
            onDismiss = { sharePostTarget = null },
            onPick = { picked ->
                viewModel.sharePostToChat(picked.id, post) {
                    sharePostTarget = null
                }
            }
        )
    }

    catchUpSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { catchUpSummary = null },
            title = { Text("✨ AI 爬楼总结") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    MarkdownText(text = summary, color = ImColors.text)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(summary))
                    tip("已复制总结")
                    catchUpSummary = null
                    dismissedCatchUp = true
                }) { Text("复制并收起") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { SocialTtsHelper.speak(context, summary) }) {
                        Text("🔊 朗读", color = ImColors.aiAccent)
                    }
                    TextButton(onClick = {
                        catchUpSummary = null
                        dismissedCatchUp = true
                    }) { Text("关闭") }
                }
            }
        )
    }

    if (bundleForwardOpen) {
        val picked = messages.filter { it.id in selectedIds }
        val targets = conversations.filter { !it.isPublic }
        val defaultTitle = if (conversation?.isGroup == true) "${conversation.name} 的聊天记录" else "单聊的聊天记录"
        ImForwardPickerDialog(
            title = "合并转发 ${picked.size} 条消息到",
            targets = targets.map { conv ->
                ImPickerTarget(
                    id = conv.id,
                    title = conv.name.ifBlank { "会话" },
                    subtitle = conv.lastText,
                    avatarText = conv.avatarText.ifBlank { conv.name },
                    avatarSeed = conv.avatarSeed,
                    avatarUrl = conv.avatarUrl,
                    group = conv.isGroup
                )
            },
            onDismiss = { bundleForwardOpen = false },
            onPick = { target ->
                viewModel.sendChatBundle(target.id, defaultTitle, picked) {
                    bundleForwardOpen = false
                    selectedIds.clear()
                    selectMode = false
                }
            }
        )
    }

    viewingBundle?.let { bundle ->
        AlertDialog(
            onDismissRequest = { viewingBundle = null },
            title = { Text(bundle.title.ifBlank { "聊天记录" }) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bundle.items) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ImColors.fieldFill)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.senderName.ifBlank { "校友" },
                                    color = ImColors.link,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (item.createdAt > 0L) {
                                    Text(
                                        text = imDayLabel(item.createdAt),
                                        color = ImColors.textMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(text = item.text, color = ImColors.text, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingBundle = null }) { Text("关闭") }
            }
        )
    }

    viewingFileBundle?.let { bundle ->
        AlertDialog(
            onDismissRequest = { viewingFileBundle = null },
            title = { Text(bundle.title.ifBlank { "${bundle.items.size} 个文件" }) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(bundle.items) { item ->
                        val kind = com.pocketagent.app.data.file.FileKinds.detect(
                            mime = item.mime,
                            name = item.name,
                            fileId = item.fileId
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ImColors.fieldFill)
                                .clickable(enabled = item.fileId.isNotBlank()) {
                                    previewBundleFile = item
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileKindIcon(
                                kind = kind,
                                size = 34.dp
                            )
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = ImColors.text,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${kind.label} · ${formatFileBytes(item.size)}",
                                    color = ImColors.textMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Text("›", color = ImColors.textMuted, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingFileBundle = null }) { Text("关闭") }
            }
        )
    }

    previewBundleFile?.let { item ->
        FilePreviewDialog(
            fileId = item.fileId,
            name = item.name,
            size = item.size,
            onDismiss = { previewBundleFile = null }
        )
    }

    readDetailMessage?.let { msg ->
        val reads = conversation?.reads.orEmpty()
        val others = groupMembersList.filter {
            it.uid != me?.uid && !SocialConfig.isBotUid(it.uid)
        }
        val readMembers = others.filter { (reads[it.uid] ?: 0L) >= msg.createdAt }
        val unreadMembers = others.filter { (reads[it.uid] ?: 0L) < msg.createdAt }
        AlertDialog(
            onDismissRequest = { readDetailMessage = null },
            title = { Text("消息阅读详情") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "已读 (${readMembers.size})",
                            color = ImColors.greenText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (readMembers.isEmpty()) {
                        item { Text("暂无成员已读", color = ImColors.textMuted, fontSize = 12.sp) }
                    } else {
                        items(readMembers, key = { "r_${it.uid}" }) { m ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                ImAvatar(text = m.nickName.ifBlank { "?" }, seed = m.avatarSeed, size = 26.dp, avatarUrl = m.avatarUrl)
                                Spacer(Modifier.width(8.dp))
                                Text(text = m.nickName.ifBlank { m.uid }, color = ImColors.text, fontSize = 13.sp)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "未读 (${unreadMembers.size})",
                            color = ImColors.textSub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (unreadMembers.isEmpty()) {
                        item { Text("全员已读", color = ImColors.textMuted, fontSize = 12.sp) }
                    } else {
                        items(unreadMembers, key = { "u_${it.uid}" }) { m ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                ImAvatar(text = m.nickName.ifBlank { "?" }, seed = m.avatarSeed, size = 26.dp, avatarUrl = m.avatarUrl)
                                Spacer(Modifier.width(8.dp))
                                Text(text = m.nickName.ifBlank { m.uid }, color = ImColors.textSub, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { readDetailMessage = null }) { Text("关闭") }
            }
        )
    }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ChatThreadContentUi()
        if (showMemory) {
            val bot = companionBot
            if (bot != null) {
                BotMemoryPage(
                    bot = bot,
                    peerUid = me?.uid.orEmpty(),
                    onBack = { showMemory = false },
                    onLoad = { peerUid, cb ->
                        viewModel.loadBotMemories(bot.id, peerUid, onDone = cb)
                    },
                    onAdd = { peerUid, content, cb ->
                        viewModel.addBotMemory(
                            botId = bot.id,
                            content = content,
                            peerUid = peerUid,
                            onDone = cb
                        )
                    },
                    onDelete = { _, memoryId ->
                        viewModel.deleteBotMemory(bot.id, memoryId)
                    }
                )
            } else {
                AiMemoryPage(
                    convId = activeConvId,
                    chatTitle = conversation?.name.orEmpty(),
                    isGroup = conversation?.isGroup == true,
                    initialTab = memoryInitialTab,
                    viewModel = viewModel,
                    onBack = { showMemory = false },
                    onOpenSource = { messageId, createdAt ->
                        if (messageId.isNotBlank()) {
                            showMemory = false
                            localFocusId = messageId
                            localFocusAt = createdAt
                        }
                    }
                )
            }
        }
    }
    ChatThreadDialogsUi()
}

/**
 * 聊天里的「卡片类」消息（文件、文件包、广场分享、小程序、位置、投票、接龙、搜索卡片、
 * 聊天记录、小刀出价）不再套聊天气泡，统一成微信那种白底、大圆角、细描边的独立卡片。
 * 发消息的人是谁都用同一套底色，避免自己的卡片变成整块绿色。
 */
private fun Modifier.chatCardSurface(): Modifier = this
    .clip(RoundedCornerShape(14.dp))
    .background(ImColors.surface)
    .border(0.5.dp, ImColors.hairline, RoundedCornerShape(14.dp))

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageRow(
    message: SocialMessage,
    mergeWithPrev: Boolean = false,
    fallbackBotStage: Int = 2,
    fallbackBotTheme: String = "violet",
    me: SocialProfile?,
    conversation: SocialConversation?,
    playing: Boolean,
    onOpenCompanion: () -> Unit,
    onOpenBotWorld: (String) -> Unit = {},
    onRecall: () -> Unit,
    onRetry: () -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onReport: () -> Unit,
    onCopy: (String) -> Unit,
    onPlayVoice: (SocialMessage) -> Unit,
    onPreviewImage: (SocialMessage) -> Unit,
    onPreviewVideo: (SocialMessage) -> Unit = {},
    onOpenFile: (SocialMessage) -> Unit,
    onOpenLocation: (SocialMessage) -> Unit,
    onJumpToReply: (SocialReplyRef) -> Unit,
    onCardAction: (mention: String, prompt: String) -> Unit,
    onVotePoll: (SocialMessage, Int) -> Unit = { _, _ -> },
    onJoinChain: (SocialMessage) -> Unit = {},
    onOpenPostCard: (String) -> Unit = {},
    onOpenMiniAppById: (Long) -> Unit = {},
    selectMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onEnterSelectMode: () -> Unit = {},
    groupMembersList: List<SocialProfile> = emptyList(),
    onShowReadDetail: (SocialMessage) -> Unit = {},
    onOpenBundle: (SocialChatBundle) -> Unit = {},
    onOpenFileBundle: (SocialFileBundle) -> Unit = {},
    onRespondOffer: (SocialMessage, String, Boolean) -> Unit = { _, _, _ -> },
    onJoinSearchGroup: (String) -> Unit = {},
    onClickAvatar: (SocialMessage) -> Unit = {},
    onLongClickAvatar: (SocialMessage) -> Unit = {},
    onDeleteSingle: () -> Unit = {},
    onPin: () -> Unit = {},
    onEssence: () -> Unit = {},
    onTranslate: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onReact: (String) -> Unit = {},
    onSpeak: (String) -> Unit = {},
    onBillAction: (String, String) -> Unit = { _, _ -> },
    onTimeVoteAction: (String, Int) -> Unit = { _, _ -> },
    onBurnRead: () -> Unit = {},
    onChecklistAction: (String, String, String) -> Unit = { _, _, _ -> },
    onNudge: () -> Unit = {},
    onOpenRedPacket: () -> Unit = {},
    onOpenWordGame: () -> Unit = {},
    onOpenVoiceFx: (SocialVoiceFx) -> Unit = {},
    onSignCheckin: (Boolean) -> Unit = {},
    onBookmark: () -> Unit = {},
    onOpenSurvey: () -> Unit = {},
    onAiInspect: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val bubbleMaxWidth = (LocalConfiguration.current.screenWidthDp * 0.70f).dp
    var menuOpen by remember { mutableStateOf(false) }
    val canPin = conversation != null &&
        conversation.type != "single" &&
        message.sendState.isBlank() &&
        (
            (conversation.type == "public" && me?.isAdmin == true) ||
                (conversation.type == "group" &&
                    (me?.isAdmin == true || conversation.owner == me?.uid))
            )

    if (message.kind == "system" || message.recalled) {
        val recallText = if (message.fromMe) {
            "你撤回了一条消息"
        } else {
            "${message.senderName.ifBlank { "对方" }}撤回了一条消息"
        }
        Text(
            text = if (message.recalled) recallText else message.text,
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            textAlign = TextAlign.Center
        )
        return
    }

    val fromMe = message.fromMe
    val isBot = SocialConfig.isBotUid(message.fromUid)
    val isCustomBot = message.fromUid.startsWith(SocialConfig.BOT_UID_PREFIX)
    val richBot = isBot && (message.trace.isNotEmpty() || message.cards.isNotEmpty())
    val activeBubbleShape = chatBubbleShape(fromMe)
    val activeBubbleBg = chatBubbleBg(fromMe, isBot)
    val activeBubbleText = chatBubbleTextColor(fromMe)
    val activeBubbleBorderMod = chatBubbleBorderModifier(fromMe, isBot)
    val botAccent = chatBotAccent()
    val botMuted = chatBotMuted()
    // AI 形象跟着消息走：新消息用落库快照；旧消息没有快照时统一用默认形象，
    // 共享伙伴是全局状态，所以旧消息可以安全地回退到当前伙伴阶段。
    val botStage = message.aiStage.takeIf { it > 0 } ?: fallbackBotStage.coerceAtLeast(1)
    val botTheme = message.aiTheme.takeIf { it in setOf("violet", "blue", "coral", "mint") }
        ?: fallbackBotTheme.takeIf { it in setOf("violet", "blue", "coral", "mint") }
        ?: "violet"
    val botName = message.aiName.ifBlank {
        if (isCustomBot) message.senderName else SocialConfig.AI_NAME
    }
    val botLevel = message.aiLevel
    // 自建机器人卡片按钮必须回到它自己，不能一律 @小助手。
    val cardMention = if (isCustomBot) "@${botName.trim()}" else SocialConfig.AI_MENTION
    val cardAction: (String) -> Unit = if (isCustomBot && botName.isBlank()) {
        {}
    } else {
        { prompt -> onCardAction(cardMention, prompt) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (selectMode) it.clickable { onToggleSelect() } else it }
            .padding(
                top = if (mergeWithPrev) {
                    0.dp
                } else {
                    2.dp
                }
            ),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (selectMode) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() },
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        if (!fromMe) {
            if (mergeWithPrev) {
                Spacer(Modifier.width(48.dp))
            } else {
                // 只有内置小助手用伙伴形象；自建机器人必须用自己的头像。
                if (isBot && !isCustomBot) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClickLabel = "查看小助手", onClick = onOpenCompanion)
                    ) {
                        CompanionAvatar(
                            stage = botStage,
                            size = 40.dp,
                            animate = false,
                            theme = botTheme
                        )
                    }
                } else if (isCustomBot) {
                    ImAvatar(
                        text = botName.ifBlank { "?" },
                        seed = message.senderSeed,
                        size = 40.dp,
                        avatarUrl = message.senderAvatarUrl,
                        modifier = Modifier.combinedClickable(
                            onClickLabel = "查看机器人",
                            onClick = { onOpenBotWorld(message.fromUid) },
                            onLongClick = { menuOpen = true },
                            onDoubleClick = { onNudge() }
                        )
                    )
                } else {
                    var avatarSpin by remember { mutableIntStateOf(0) }
                    val avatarRot = remember { Animatable(0f) }
                    LaunchedEffect(avatarSpin) {
                        if (avatarSpin == 0) return@LaunchedEffect
                        avatarRot.snapTo(0f)
                        avatarRot.animateTo(-8f, tween(PocketMotion.instantMs))
                        avatarRot.animateTo(6f, tween(PocketMotion.instantMs))
                        avatarRot.animateTo(-3f, tween(PocketMotion.instantMs))
                        avatarRot.animateTo(0f, tween(PocketMotion.instantMs))
                    }
                    ImAvatar(
                        text = message.senderName.ifBlank { "?" },
                        seed = message.senderSeed,
                        size = 40.dp,
                        avatarUrl = message.senderAvatarUrl,
                        modifier = Modifier
                            .graphicsLayer { rotationZ = avatarRot.value }
                            .combinedClickable(
                                onClickLabel = "查看资料",
                                onClick = { onClickAvatar(message) },
                                onLongClick = { onLongClickAvatar(message) },
                                onDoubleClick = {
                                    avatarSpin++
                                    onNudge()
                                }
                            )
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
        }
        Column(
            horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
            modifier = if (richBot && message.cards.isNotEmpty()) {
                Modifier.weight(1f)
            } else {
                Modifier.widthIn(max = bubbleMaxWidth)
            }
        ) {
            if (!fromMe && !mergeWithPrev && conversation?.isGroup == true && !isBot) {
                Text(
                    text = message.senderName.ifBlank { "群友" },
                    color = ImColors.textSub,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                )
            }
            if (!fromMe && !mergeWithPrev && isBot) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .let {
                            if (isCustomBot) {
                                it.clickable { onOpenBotWorld(message.fromUid) }
                            } else {
                                it.clickable(onClick = onOpenCompanion)
                            }
                        }
                        .padding(bottom = 4.dp, start = 2.dp, end = 4.dp)
                ) {
                    Text(
                        text = if (isCustomBot) "$botName · 机器人 · AI 生成"
                        else "$botName · 在线 · AI 生成",
                        color = botAccent,
                        fontSize = 11.sp
                    )
                    if (!isCustomBot && botLevel > 0) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Lv.$botLevel",
                            color = botMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
            ) {
                if (richBot && message.kind == "text") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(activeBubbleShape)
                            .background(activeBubbleBg)
                            .then(activeBubbleBorderMod)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (message.text.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(message.text))
                                    }
                                    menuOpen = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Column {
                            if (message.isAutoReply) {
                                Text(
                                    text = "🤖 AI 分身代回",
                                    color = botAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            message.replyTo?.let { ref ->
                                ReplyQuoteBlock(
                                    ref = ref,
                                    fromMe = fromMe,
                                    onClick = { onJumpToReply(ref) }
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            AiRichMessageContent(
                                message = message,
                                onCardAction = cardAction,
                                contentColor = activeBubbleText
                            )
                        }
                    }
                } else if (message.kind == "voice") {
                    // 微信的语音条：宽度跟时长走，点一下播，正在播时图标换成实心
                    val seconds = message.voiceSeconds.coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .clip(activeBubbleShape)
                            .background(activeBubbleBg)
                            .then(activeBubbleBorderMod)
                            .combinedClickable(
                                onClick = { onPlayVoice(message) },
                                onLongClick = { menuOpen = true }
                            )
                            .height(38.dp)
                            .width((90 + min(seconds, 30) * 3).dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start
                    ) {
                        if (!fromMe) {
                            VoiceGlyph(playing)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = "$seconds″",
                            color = activeBubbleText,
                            fontSize = 15.sp
                        )
                        if (fromMe) {
                            Spacer(Modifier.width(6.dp))
                            VoiceGlyph(playing)
                        }
                    }
                } else if (message.kind == "image") {
                    Column {
                        message.replyTo?.let { ref ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ImColors.surface)
                            ) {
                                ReplyQuoteBlock(
                                    ref = ref,
                                    fromMe = fromMe,
                                    onClick = { onJumpToReply(ref) },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        ChatImageBubble(
                            message = message,
                            onPreview = { onPreviewImage(message) },
                            onLongPress = { menuOpen = true },
                            onRetry = onRetry
                        )
                    }
                } else if (message.kind == "file" && message.fileBundle != null) {
                    val bundle = message.fileBundle!!
                    val bundleKind = bundle.items.firstOrNull()?.let {
                        com.pocketagent.app.data.file.FileKinds.detect(it.mime, it.name, it.fileId)
                    } ?: com.pocketagent.app.data.file.FileKind.UNKNOWN
                    Column(
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 264.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = { onOpenFileBundle(bundle) },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(11.dp)
                    ) {
                        message.replyTo?.let { ref ->
                            ReplyQuoteBlock(ref = ref, fromMe = fromMe, onClick = { onJumpToReply(ref) })
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileKindIcon(kind = bundleKind, size = 38.dp)
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${bundle.items.size} 个文件",
                                    color = ImColors.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append(formatFileBytes(bundle.items.sumOf { it.size }))
                                        if (message.sendState == "sending") {
                                            append(" · 上传中")
                                            if (message.uploadProgress in 0f..1f) {
                                                append(" ${(message.uploadProgress * 100).toInt()}%")
                                            }
                                        }
                                    },
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text("查看 ›", color = ImColors.link, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        bundle.items.take(2).forEach { item ->
                            Text(
                                text = "· ${item.name}",
                                color = ImColors.textSub,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 1.dp)
                            )
                        }
                        if (bundle.items.size > 2) {
                            Text(
                                text = "还有 ${bundle.items.size - 2} 个文件",
                                color = ImColors.textMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                } else if (message.kind == "file") {
                    val fileKind = com.pocketagent.app.data.file.FileKinds.detect(
                        mime = message.mime,
                        name = message.text,
                        fileId = message.imageUrl
                    )
                    Column(
                        modifier = Modifier
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {
                                    if (message.imageUrl.isNotBlank()) {
                                        onOpenFile(message)
                                    } else {
                                        AuraTip.show("文件还在上传或已失效")
                                    }
                                },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        message.replyTo?.let { ref ->
                            ReplyQuoteBlock(ref = ref, fromMe = fromMe, onClick = { onJumpToReply(ref) })
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileKindIcon(kind = fileKind, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = message.text.ifBlank { "文件" },
                                    color = ImColors.text,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(fileKind.label)
                                        if (message.fileSize > 0L) {
                                            append(" · ").append(formatFileBytes(message.fileSize))
                                        }
                                        if (message.sendState == "sending") {
                                            append(" · 上传中")
                                            if (message.uploadProgress in 0f..1f) {
                                                append(" ${(message.uploadProgress * 100).toInt()}%")
                                            }
                                        } else if (message.sendState == "failed") {
                                            append(" · 发送失败，点击重试")
                                        }
                                    },
                                    color = if (message.sendState == "failed") ImColors.iconRed else ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                } else if (message.kind == "location") {
                    Column(
                        modifier = Modifier
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = { onOpenLocation(message) },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        message.replyTo?.let { ref ->
                            ReplyQuoteBlock(ref = ref, fromMe = fromMe, onClick = { onJumpToReply(ref) })
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Place,
                                contentDescription = null,
                                tint = ImColors.iconRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = message.text.ifBlank { "位置" },
                                    color = ImColors.text,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "%.5f, %.5f · 点击查看地图".format(message.lat, message.lng),
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                } else if (message.kind == "miniapp") {
                    val card = message.miniApp ?: SocialMiniAppCard(name = message.text)
                    Column(
                        modifier = Modifier
                            .width(224.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {
                                    if (card.appId > 0L) {
                                        onOpenMiniAppById(card.appId)
                                    } else {
                                        AuraTip.show("这个小程序已失效或尚未同步")
                                    }
                                },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(12.dp)
                    ) {
                        message.replyTo?.let { ref ->
                            ReplyQuoteBlock(ref = ref, fromMe = fromMe, onClick = { onJumpToReply(ref) })
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ImColors.aiBubble),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(card.emoji.ifBlank { "🧩" }, fontSize = 22.sp)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = card.name.ifBlank { "小程序" },
                                    color = ImColors.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = card.description.ifBlank { "点击打开小程序" },
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "小程序",
                                color = ImColors.link,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ImColors.link.copy(alpha = 0.1f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            Text("打开 ›", color = ImColors.textSub, fontSize = 11.sp)
                        }
                    }
                } else if (message.kind == "post_card") {
                    val card = message.postCard ?: SocialPostCard(text = message.text)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 224.dp, max = 280.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {
                                    if (card.postId.isNotBlank()) onOpenPostCard(card.postId)
                                },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val badge = when {
                                card.productTitle.isNotBlank() -> "闲置好物"
                                card.activityTitle.isNotBlank() -> "活动"
                                card.category.isNotBlank() -> card.category
                                else -> "广场动态"
                            }
                            Text(
                                text = badge,
                                color = ImColors.link,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ImColors.link.copy(alpha = 0.1f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            Text(
                                text = card.authorName.ifBlank { "校友" },
                                color = ImColors.textSub,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (card.coverImage.isNotBlank()) {
                            SocialMediaImage(
                                fileId = card.coverImage,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                privateMedia = true,
                                decodeMaxDim = 360
                            )
                        }
                        if (card.productTitle.isNotBlank()) {
                            Text(
                                text = "${card.productTitle} ${card.productPrice}".trim(),
                                color = ImColors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (card.activityTitle.isNotBlank()) {
                            Text(
                                text = card.activityTitle,
                                color = ImColors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (card.activityTime.isNotBlank()) {
                                Text(
                                    text = card.activityTime,
                                    color = ImColors.textSub,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (card.text.isNotBlank()) {
                            Text(
                                text = card.text,
                                color = ImColors.textSub,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                        Text(
                            text = "点击查看详情",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                } else if (message.kind == "poll") {
                    val poll = message.poll ?: SocialPoll(title = message.text)
                    val selfUid = me?.uid.orEmpty()
                    val totalVoters = poll.options.flatMap { it.voters }.distinct().size
                    val maxVotes = poll.options.maxOfOrNull { it.voters.size }?.coerceAtLeast(1) ?: 1
                    Column(
                        modifier = Modifier
                            .widthIn(min = 224.dp, max = 276.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { menuOpen = true }
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "📊 群投票",
                                color = ImColors.link,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = (if (poll.multiple) "多选" else "单选") + " · ${totalVoters}人参与",
                                color = ImColors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = poll.title,
                            color = ImColors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        poll.options.forEachIndexed { idx, opt ->
                            val picked = selfUid.isNotBlank() && selfUid in opt.voters
                            val ratio = if (totalVoters == 0) 0f else opt.voters.size.toFloat() / maxVotes.toFloat()
                            val animRatio by animateFloatAsState(
                                targetValue = ratio.coerceIn(0f, 1f),
                                animationSpec = com.pocketagent.app.ui.theme.PocketMotion.press(),
                                label = "pollRatio"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(
                                        width = 0.8.dp,
                                        color = if (picked) ImColors.green else ImColors.hairline,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .background(ImColors.bg)
                                    .clickable(enabled = !poll.closed) { onVotePoll(message, idx) }
                            ) {
                                if (animRatio > 0f) {
                                    Box(modifier = Modifier.matchParentSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(animRatio)
                                                .background(
                                                    (if (picked) ImColors.green else ImColors.link).copy(alpha = 0.12f)
                                                )
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (picked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (picked) ImColors.green else ImColors.textMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = opt.text,
                                        color = ImColors.text,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${opt.voters.size}票",
                                        color = ImColors.textSub,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                } else if (message.kind == "chain") {
                    val chain = message.chain ?: SocialChain(title = message.text)
                    val selfUid = me?.uid.orEmpty()
                    val joined = selfUid.isNotBlank() && chain.entries.any { it.uid == selfUid }
                    Column(
                        modifier = Modifier
                            .widthIn(min = 224.dp, max = 276.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = { onJoinChain(message) },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#接龙",
                                color = ImColors.green,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${chain.entries.size}人",
                                color = ImColors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = chain.title,
                            color = ImColors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (chain.entries.isEmpty()) {
                            Text(
                                text = "还没有人接龙，点击抢沙发 +1",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        } else {
                            chain.entries.take(8).forEachIndexed { idx, entry ->
                                Text(
                                    text = "${idx + 1}. ${entry.nickName.ifBlank { "群友" }}：${entry.content}",
                                    color = ImColors.textSub,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (chain.entries.size > 8) {
                                Text(
                                    text = "还有 ${chain.entries.size - 8} 条…",
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                        Text(
                            text = if (joined) "修改 / 退出我的接龙" else "参与接龙 +1",
                            color = ImColors.link,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else if (message.kind == "video") {
                    ChatVideoBubble(
                        message = message,
                        onOpen = { onPreviewVideo(message) },
                        onLongPress = { menuOpen = true },
                        onRetry = onRetry
                    )
                } else if (message.kind == "search_card") {
                    val sc = message.searchCard ?: SocialSearchCard(query = message.text)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 224.dp, max = 276.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { menuOpen = true }
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔍 极搜：${sc.query}",
                                color = ImColors.link,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "共 ${sc.total} 条",
                                color = ImColors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                        if (sc.items.isEmpty()) {
                            Text(
                                text = "未找到公开匹配的群或动态",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        } else {
                            sc.items.take(6).forEachIndexed { idx, item ->
                                if (idx > 0) HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            when (item.kind) {
                                                "group" -> onJoinSearchGroup(item.refId)
                                                "post", "product", "activity" -> onOpenPostCard(item.refId)
                                            }
                                        }
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = ImColors.text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                color = ImColors.textSub,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    val actText = when (item.kind) {
                                        "group" -> if (item.extra == "joined") "已加" else "加群"
                                        "post", "product", "activity" -> "查看"
                                        else -> item.badge
                                    }
                                    if (actText.isNotBlank()) {
                                        Text(
                                            text = actText,
                                            color = ImColors.link,
                                            fontSize = 11.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(ImColors.link.copy(alpha = 0.1f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (message.kind == "chat_bundle") {
                    val bundle = message.bundle ?: SocialChatBundle(title = message.text)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 264.dp)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = { onOpenBundle(bundle) },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "📋 ${bundle.title.ifBlank { "聊天记录" }}",
                            color = ImColors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        bundle.items.take(3).forEach { item ->
                            Text(
                                text = "${item.senderName}：${item.text}",
                                color = ImColors.textSub,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                        Text(
                            text = "共 ${bundle.items.size} 条聊天记录 · 点击查看",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                } else if (message.kind == "offer_card") {
                    val offer = message.offer
                    Column(
                        modifier = Modifier
                            .widthIn(min = 220.dp, max = bubbleMaxWidth)
                            .chatCardSurface()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { menuOpen = true }
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "🏷️ 闲置小刀出价",
                                color = ImColors.iconOrange,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            val st = offer?.status ?: "pending"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when (st) {
                                            "accepted" -> ImColors.greenSoft
                                            "rejected" -> ImColors.fieldFill
                                            else -> ImColors.iconOrange.copy(alpha = 0.14f)
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = when (st) {
                                        "accepted" -> "✅ 已同意"
                                        "rejected" -> "已婉拒"
                                        else -> "待回应"
                                    },
                                    color = when (st) {
                                        "accepted" -> ImColors.greenText
                                        "rejected" -> ImColors.textMuted
                                        else -> ImColors.iconOrange
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = offer?.productTitle?.ifBlank { message.text } ?: message.text,
                            color = ImColors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (offer != null) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatPriceCents(offer.offerPriceCents),
                                    color = ImColors.iconRed,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (offer.originalPriceCents > 0L) {
                                    Text(
                                        text = "原价 ${formatPriceCents(offer.originalPriceCents)}",
                                        color = ImColors.textMuted,
                                        fontSize = 12.sp,
                                        textDecoration = TextDecoration.LineThrough
                                    )
                                }
                            }
                            if (offer.note.isNotBlank()) {
                                Text(
                                    text = "附言：${offer.note}",
                                    color = ImColors.textSub,
                                    fontSize = 12.sp
                                )
                            }
                            if (!fromMe && offer.status == "pending") {
                                Spacer(Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ImColors.fieldFill)
                                            .clickable { onRespondOffer(message, "rejected", false) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("婉拒", color = ImColors.textSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ImColors.green)
                                            .clickable { onRespondOffer(message, "accepted", true) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("同意并标已售", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else if (isSpecialInteractiveMessage(message)) {
                    SpecialMessageBubble(
                        message = message,
                        me = me,
                        conversation = conversation,
                        fromMe = fromMe,
                        onLongClick = { menuOpen = true },
                        onBillAction = onBillAction,
                        onTimeVoteAction = onTimeVoteAction,
                        onBurnRead = onBurnRead,
                        onChecklistAction = onChecklistAction,
                        onOpenRedPacket = onOpenRedPacket,
                        onOpenWordGame = onOpenWordGame,
                        onOpenVoiceFx = onOpenVoiceFx,
                        onSignCheckin = onSignCheckin,
                        onOpenSurvey = onOpenSurvey
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(activeBubbleShape)
                            .background(activeBubbleBg)
                            .then(activeBubbleBorderMod)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (message.text.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(message.text))
                                    }
                                    menuOpen = true
                                }
                            )
                            .padding(
                                horizontal = 13.dp,
                                vertical = 10.dp
                            )
                    ) {
                        val textColor = activeBubbleText
                        Column {
                            if (message.isAutoReply) {
                                Text(
                                    text = "🤖 AI 分身代回",
                                    color = ImColors.aiAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            message.replyTo?.let { ref ->
                                ReplyQuoteBlock(ref = ref, fromMe = fromMe, onClick = { onJumpToReply(ref) })
                                Spacer(Modifier.height(6.dp))
                            }
                            when (message.kind) {
                                "transfer" -> Text(
                                    text = "💰 转账 ${message.amount}",
                                    color = textColor,
                                    fontSize = 15.sp
                                )

                                else -> {
                                    val urls = remember(message.text) {
                                        Regex("""https?://[^\s\u4e00-\u9fa5<>"]+""")
                                            .findAll(message.text)
                                            .map { it.value.trimEnd('.', ',', ';', ')', ']', '>', '。', '，') }
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .toList()
                                    }
                                    if (urls.isEmpty()) {
                                        if (isBot) {
                                            MarkdownText(text = message.text, color = textColor)
                                        } else {
                                            Text(text = message.text, color = textColor, fontSize = 16.sp)
                                        }
                                    } else {
                                        val annotated = remember(message.text, urls) {
                                            buildAnnotatedString {
                                                var cursor = 0
                                                val src = message.text
                                                Regex("""https?://[^\s\u4e00-\u9fa5<>"]+""")
                                                    .findAll(src)
                                                    .forEach { m ->
                                                        if (m.range.first > cursor) {
                                                            append(src.substring(cursor, m.range.first))
                                                        }
                                                        withStyle(
                                                            SpanStyle(
                                                                color = ImColors.link,
                                                                textDecoration = TextDecoration.Underline
                                                            )
                                                        ) {
                                                            append(m.value)
                                                        }
                                                        addStringAnnotation(
                                                            tag = "URL",
                                                            annotation = m.value,
                                                            start = m.range.first,
                                                            end = m.range.last + 1
                                                        )
                                                        cursor = m.range.last + 1
                                                    }
                                                if (cursor < src.length) append(src.substring(cursor))
                                            }
                                        }
                                        if (isBot) {
                                            MarkdownText(text = message.text, color = textColor)
                                        } else {
                                            ClickableText(
                                                text = annotated,
                                                style = TextStyle(color = textColor, fontSize = 16.sp),
                                                onClick = { offset ->
                                                    annotated.getStringAnnotations(
                                                        tag = "URL",
                                                        start = offset,
                                                        end = offset
                                                    ).firstOrNull()?.let { onOpenUrl(it.item) }
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        urls.forEach { url ->
                                            val host = remember(url) {
                                                runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
                                                    .ifBlank { url.take(28) }
                                            }
                                            Text(
                                                text = "🔗 打开网页 · $host",
                                                color = ImColors.link,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(ImColors.link.copy(alpha = 0.09f))
                                                    .clickable { onOpenUrl(url) }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("👍", "❤️", "😂", "🔥", "🎉", "👏").forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 18.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        menuOpen = false
                                        onReact(emoji)
                                    }
                                    .padding(4.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                    DropdownMenuItem(
                        text = { Text("回复") },
                        onClick = {
                            menuOpen = false
                            onReply()
                        }
                    )
                    if (fromMe && message.sendState.isBlank()) {
                        DropdownMenuItem(
                            text = { Text("撤回", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                onRecall()
                            }
                        )
                    } else if (!fromMe && !isBot) {
                        DropdownMenuItem(
                            text = { Text("举报", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                onReport()
                            }
                        )
                    }
                    if (message.text.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("🔊 朗读") },
                            onClick = {
                                menuOpen = false
                                onSpeak(message.text)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("🌐 AI 双语精讲") },
                            onClick = {
                                menuOpen = false
                                onAiInspect("bilingual")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("🔍 AI 核查真伪") },
                            onClick = {
                                menuOpen = false
                                onAiInspect("factcheck")
                            }
                        )
                    }
                    if (message.kind !in setOf("voice", "poll", "chain", "search_card", "offer_card", "split_bill", "time_vote", "dice", "checklist", "red_packet", "word_game", "voice_fx", "checkin_card", "survey_card") && message.burnAfterSec <= 0) {
                        DropdownMenuItem(
                            text = { Text("转发") },
                            onClick = {
                                menuOpen = false
                                onForward()
                            }
                        )
                    }
                    if (!isBot && !fromMe && message.fromUid.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("👋 拍一拍") },
                            onClick = {
                                menuOpen = false
                                onNudge()
                            }
                        )
                    }
                    if (message.text.isNotBlank() || message.imageUrl.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("⭐ 收藏消息") },
                            onClick = {
                                menuOpen = false
                                onBookmark()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("多选") },
                        onClick = {
                            menuOpen = false
                            onEnterSelectMode()
                        }
                    )
                    if (canPin) {
                        DropdownMenuItem(
                            text = { Text("置顶消息") },
                            onClick = {
                                menuOpen = false
                                onPin()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("设为群精华") },
                            onClick = {
                                menuOpen = false
                                onEssence()
                            }
                        )
                    }
                    if (message.kind == "text" && message.text.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("翻译") },
                            onClick = {
                                menuOpen = false
                                onTranslate()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("从本机删除", color = ImColors.iconRed) },
                        onClick = {
                            menuOpen = false
                            onDeleteSingle()
                        }
                    )
                    if (message.kind == "text" && message.text.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制") },
                            onClick = {
                                menuOpen = false
                                onCopy(message.text)
                            }
                        )
                    }
                }
            }
            if (message.reactions.isNotEmpty()) {
                val selfUid = me?.uid.orEmpty()
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    message.reactions.forEach { (emoji, uids) ->
                        if (uids.isNotEmpty()) {
                            val reactedByMe = selfUid.isNotBlank() && selfUid in uids
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (reactedByMe) ImColors.greenSoft else ImColors.surface)
                                    .border(
                                        0.7.dp,
                                        if (reactedByMe) ImColors.green else ImColors.hairline,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .bouncyClickable { onReact(emoji) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(emoji, fontSize = 12.sp)
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${uids.size}",
                                    color = if (reactedByMe) ImColors.greenText else ImColors.textSub,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
            if (fromMe && message.sendState == "failed") {
                Text(
                    text = "发送失败 · 点击重试",
                    color = ImColors.iconRed,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRetry)
                        .heightIn(min = 32.dp)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            } else if (fromMe && message.sendState == "sending") {
                Text(
                    text = if (message.uploadProgress in 0f..1f) {
                        "上传中 ${(message.uploadProgress * 100).toInt()}%"
                    } else {
                        "发送中…"
                    },
                    color = ImColors.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp, end = 2.dp)
                )
            } else if (fromMe && conversation?.type == "single") {
                val readByPeer = message.read || (conversation.peerReadAt > 0L && conversation.peerReadAt >= message.createdAt)
                Text(
                    text = if (readByPeer) "已读" else "未读",
                    color = if (readByPeer) ImColors.textMuted else ImColors.link,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp, end = 2.dp)
                )
            } else if (fromMe && conversation?.type == "group") {
                val othersCount = if (groupMembersList.isNotEmpty()) {
                    groupMembersList.count {
                        it.uid != me?.uid && !SocialConfig.isBotUid(it.uid)
                    }
                } else {
                    (conversation.memberCount - 1).coerceAtLeast(0)
                }
                val readCount = conversation.reads.count { (uid, ts) ->
                    uid != me?.uid && !SocialConfig.isBotUid(uid) && ts >= message.createdAt
                }
                val label = when {
                    othersCount <= 0 -> "已读 0"
                    readCount >= othersCount -> "全部已读"
                    else -> "已读 $readCount/$othersCount"
                }
                Text(
                    text = label,
                    color = if (readCount > 0) ImColors.textMuted else ImColors.link,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onShowReadDetail(message) }
                        .padding(vertical = 3.dp, horizontal = 4.dp)
                )
            }
        }

        if (fromMe) {
            Spacer(Modifier.width(8.dp))
            ImAvatar(
                text = me?.nickName.orEmpty().ifBlank { "我" },
                seed = me?.avatarSeed ?: 0,
                size = 40.dp,
                avatarUrl = me?.avatarUrl.orEmpty()
            )
        }
    }
}
