package com.pocketagent.app.ui.screens.im
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.pocketagent.app.ui.theme.PocketMotion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialFriendSuggestion
import com.pocketagent.app.data.social.SocialHotSummary
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialMessageHit
import com.pocketagent.app.data.social.SocialNotification
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialPostDraft
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialSearchUser
import com.pocketagent.app.data.social.SocialStory
import com.pocketagent.app.ui.aura.AuraHomeScaffold
import com.pocketagent.app.ui.screens.forum.ForumRouteHost
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.AuraTip
import com.pocketagent.app.ui.theme.LocalUiStyle
import com.pocketagent.app.ui.theme.UiStyle
import com.pocketagent.app.ui.theme.UiStyleStore
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.ImMotion
import com.pocketagent.app.ui.components.LikeHeartBurstButton
import com.pocketagent.app.ui.components.bouncyClickable
import com.pocketagent.app.ui.components.imBadgeText
import com.pocketagent.app.ui.components.imListTime
import java.util.Locale/** * 社交模块首页，视觉按微信那套来：微信 / 通讯录 / 发现 / 我 四栏， * 会话列表是唯一主界面，未读只出现在头像右上角。 * * 数据全部来自 CloudBase 云函数 social（好友、单聊、群聊、广场动态）， * 未读数由服务端按会话汇总，客户端轮询后弹本地通知。 */
@Composable
fun MessagesScreen(
    onOpenChat: (String) -> Unit,
    onOpenChatWithPrefill: (String, String) -> Unit = { id, _ -> onOpenChat(id) },
    onOpenMessage: (String, String, Long) -> Unit = { id, _, _ -> onOpenChat(id) },
    onOpenAiChat: () -> Unit = {},
    onOpenMuseChat: () -> Unit = onOpenAiChat,
    onOpenCompanion: () -> Unit = {},
    onOpenMiniApps: () -> Unit = {},
    onOpenMiniApp: (Long) -> Unit = { onOpenMiniApps() },
    onBack: (() -> Unit)? = null,
    viewModel: SocialViewModel = viewModel()) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val me by viewModel.me.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val friendSuggestions by viewModel.friendSuggestions.collectAsStateWithLifecycle()
    val requests by viewModel.requests.collectAsStateWithLifecycle()
    val outgoingRequests by viewModel.outgoingRequests.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val notifyUnread by viewModel.notifyUnread.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val favoritePosts by viewModel.favoritePosts.collectAsStateWithLifecycle()
    val likedPosts by viewModel.likedPosts.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val visitors by viewModel.visitors.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val followedTopics by viewModel.followedTopics.collectAsStateWithLifecycle()
    val hotSummary by viewModel.hotSummary.collectAsStateWithLifecycle()
    val schedule by viewModel.schedule.collectAsStateWithLifecycle()
    val bottles by viewModel.bottles.collectAsStateWithLifecycle()
    val reputation by viewModel.reputation.collectAsStateWithLifecycle()
    val studyStatus by viewModel.studyStatus.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val capsules by viewModel.capsules.collectAsStateWithLifecycle()
    val debates by viewModel.debates.collectAsStateWithLifecycle()
    val habitDashboard by viewModel.habitDashboard.collectAsStateWithLifecycle()
    val askFeed by viewModel.askFeed.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val buddies by viewModel.buddies.collectAsStateWithLifecycle()
    val moodLogs by viewModel.moodLogs.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val auctions by viewModel.auctions.collectAsStateWithLifecycle()
    val bounties by viewModel.bounties.collectAsStateWithLifecycle()
    val clubs by viewModel.clubs.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val wishes by viewModel.wishes.collectAsStateWithLifecycle()
    val pawprints by viewModel.pawprints.collectAsStateWithLifecycle()
    val ledgerItems by viewModel.ledgerItems.collectAsStateWithLifecycle()
    val citywalks by viewModel.citywalks.collectAsStateWithLifecycle()
    val cochains by viewModel.cochains.collectAsStateWithLifecycle()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val bots by viewModel.bots.collectAsStateWithLifecycle()
    val botCatalog by viewModel.botCatalog.collectAsStateWithLifecycle()
    LaunchedEffect(me?.uid) {
        if (!me?.uid.isNullOrBlank()) viewModel.loadStories()
    }
    val feedHasMore by viewModel.feedHasMore.collectAsStateWithLifecycle()
    val feedLoadingMore by viewModel.feedLoadingMore.collectAsStateWithLifecycle()
    val feedRefreshing by viewModel.feedRefreshing.collectAsStateWithLifecycle()
    val feedLoaded by viewModel.feedLoaded.collectAsStateWithLifecycle()
    val marketOrders by viewModel.marketOrders.collectAsStateWithLifecycle()
    val marketOrdersLoading by viewModel.marketOrdersLoading.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val unreadTotal by viewModel.unreadTotal.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val mediaUploading by viewModel.mediaUploading.collectAsStateWithLifecycle()
    val identityVerification by viewModel.identityVerification.collectAsStateWithLifecycle()
    val needIdentity by viewModel.needIdentity.collectAsStateWithLifecycle()
    val chatDrafts by viewModel.chatDrafts.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val needLogin by viewModel.needLogin.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminReports.collectAsStateWithLifecycle()
    val adminStats by viewModel.adminStats.collectAsStateWithLifecycle()
    val myReports by viewModel.myReports.collectAsStateWithLifecycle()
    val weeklyReport by viewModel.weeklyReport.collectAsStateWithLifecycle()
    val inviteInfo by viewModel.inviteInfo.collectAsStateWithLifecycle()
    val interestRooms by viewModel.interestRooms.collectAsStateWithLifecycle()
    val courseBooks by viewModel.courseBooks.collectAsStateWithLifecycle()
    // 没有登录态就先登录：不再自动生成临时账号
    if (needLogin) {
        SocialAuthScreen(viewModel = viewModel)
        return
    }
    val configuration = LocalConfiguration.current
    // 平板 / 折叠屏展开：左侧微信式列表，右侧会话或二级页面。
    val wide = configuration.screenWidthDp >= 700
    val railWidth = (configuration.screenWidthDp * 0.32f).coerceIn(300f, 390f).dp
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var wideChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var wideChatOverlay by rememberSaveable { mutableStateOf(false) }
    var wideFocusMessageId by remember { mutableStateOf<String?>(null) }
    var wideFocusAt by remember { mutableLongStateOf(0L) }
    var wideInitialInput by remember { mutableStateOf("") }
    var sharePostTarget by remember { mutableStateOf<SocialPost?>(null) }
    var squareJumpTop by remember { mutableIntStateOf(0) }
    val hiddenPostIds = remember { mutableStateListOf<String>() }
    var pendingDeletePost by remember { mutableStateOf<SocialPost?>(null) }
    var confirmDeletePost by remember { mutableStateOf<SocialPost?>(null) }
    var pendingDeleteJob by remember { mutableStateOf<Job?>(null) }
    val uiScope = rememberCoroutineScope()
    var aiSheetMode by remember { mutableStateOf<String?>(null) }
    var aiSheetQuery by remember { mutableStateOf("") }
    // 二级页面栈：进设置、资料页、帖子详情都靠它进出。用 JSON 持久化，进程回收或旋转后仍能回来。
    val routeJson = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    val stackSaver = remember(routeJson) {
        Saver<List<ImRoute>, String>(
            save = { routes -> routeJson.encodeToString(routes) },
            restore = { raw ->
                runCatching { routeJson.decodeFromString<List<ImRoute>>(raw) }
                    .getOrDefault(emptyList())
            }
        )
    }
    var stack by rememberSaveable(stateSaver = stackSaver) {
        mutableStateOf<List<ImRoute>>(emptyList())
    }
    fun push(route: ImRoute) {
        if (stack.lastOrNull() == route) return
        if (stack.size >= 24) stack = stack.drop(1)
        wideChatOverlay = false
        stack = stack + route
    }
    fun pop() {
        if (stack.isNotEmpty()) stack = stack.dropLast(1)
    }
    fun tip(message: String) {
        AuraTip.show(message)
    }
    fun deletePostWithUndo(post: SocialPost) {
        pendingDeleteJob?.cancel()
        pendingDeletePost?.let { previous ->
            viewModel.deletePost(previous.id)
        }
        if (post.id !in hiddenPostIds) hiddenPostIds.add(post.id)
        pendingDeletePost = post
        pendingDeleteJob = uiScope.launch {
            delay(5000)
            viewModel.deletePost(post.id)
            pendingDeletePost = null
        }
    }
    fun undoDeletePost() {
        pendingDeleteJob?.cancel()
        pendingDeletePost?.let { hiddenPostIds.remove(it.id) }
        pendingDeletePost = null
    }
    fun openConversation(convId: String, initialInput: String = "") {
        if (convId.isBlank()) return
        wideFocusMessageId = null
        wideFocusAt = 0L
        wideInitialInput = initialInput
        if (wide) {
            wideChatId = convId
            wideChatOverlay = true
        } else if (initialInput.isNotBlank()) {
            onOpenChatWithPrefill(convId, initialInput)
        } else {
            onOpenChat(convId)
        }
    }
    fun openMessage(convId: String, messageId: String, createdAt: Long) {
        if (convId.isBlank()) return
        if (wide) {
            wideChatId = convId
            wideChatOverlay = true
            wideFocusMessageId = messageId
            wideFocusAt = createdAt
        } else {
            onOpenMessage(convId, messageId, createdAt)
        }
    }
    fun openSingleChat(uid: String, initialInput: String = "", fromPostId: String = "") {
        if (uid.isBlank()) return
        viewModel.openChatWith(uid, fromPostId) { convId -> openConversation(convId, initialInput) }
    }
    // 服务端用 NEED_IDENTITY 拦截发布时，直接引导到身份认证页。
    LaunchedEffect(needIdentity) {
        if (!needIdentity) return@LaunchedEffect
        viewModel.consumeNeedIdentity()
        tip("完成身份认证后才能发布信息")
        if (stack.lastOrNull() != ImRoute.IdentityVerify) push(ImRoute.IdentityVerify)
    }
    // 冷启动兴趣选择：每个账号只主动弹一次，之后可从设置里再次进入。
    LaunchedEffect(me?.uid, me?.interests?.size) {
        val profile = me ?: return@LaunchedEffect
        if (profile.uid.isBlank() || profile.interests.isNotEmpty()) return@LaunchedEffect
        val prefs = context.getSharedPreferences("social_ui_prefs", android.content.Context.MODE_PRIVATE)
        val key = "interest_prompted_" + profile.uid
        if (prefs.getBoolean(key, false)) return@LaunchedEffect
        prefs.edit().putBoolean(key, true).apply()
        if (stack.none { it == ImRoute.Interests }) stack = stack + ImRoute.Interests
    }
    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        tip(message)
        viewModel.consumeToast()
    }
    // 切 Tab 时立刻同步一次；进出二级页不再触发全量同步，避免返回时列表重排。
    LaunchedEffect(tab) {
        viewModel.syncNow()
    }
    // 进通讯录 / 广场时顺手确认数据是否过期，本地缓存新鲜就不发请求
    LaunchedEffect(tab) {
        if (tab == 1) {
            viewModel.refreshFriends()
            viewModel.refreshFriendSuggestions()
        }
        if (tab == 2) {
            viewModel.refreshFeed()
            viewModel.refreshFeedHot()
        }
    }
    // App 前后台切换：后台停轮询，回前台立刻补一次
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.setForeground(false)
                    viewModel.flushCache()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 系统返回键：聊天浮层 → 二级栈 → 根 Tab，逐层回退。
    val current = stack.lastOrNull()
    BackHandler(
        enabled = current != null || (wide && (wideChatOverlay || wideChatId != null)) || tab != 0
    ) {
        when {
            wide && wideChatOverlay -> {
                wideChatOverlay = false
                wideChatId = null
            }
            current != null -> pop()
            tab != 0 -> tab = 0
        }
    }
    fun openDiscoverEntry(label: String) {
        when (label) {
            "学校论坛" -> push(ImRoute.SchoolForum)
            "圈子广场" -> push(ImRoute.CircleSquare)
            "AI 极搜" -> push(ImRoute.OmniSearch())
            "课表与空课搭子" -> push(ImRoute.Schedule)
            "空课搭子" -> push(ImRoute.Schedule)
            "专注自习室" -> push(ImRoute.StudyRoom)
            "辩论擂台" -> push(ImRoute.Debates)
            "时光胶囊" -> push(ImRoute.Capsules)
            "21天习惯打卡" -> push(ImRoute.Habits)
            "习惯打卡" -> push(ImRoute.Habits)
            "闪约搭子" -> push(ImRoute.BuddyBoard)
            "找搭子" -> push(ImRoute.BuddyBoard)
            "匿名提问箱" -> push(ImRoute.AskBox)
            "匿名提问" -> push(ImRoute.AskBox)
            "情绪树洞" -> push(ImRoute.MoodJournal)
            "校园漂流瓶" -> push(ImRoute.Bottle)
            "漂流瓶" -> push(ImRoute.Bottle)
            "看一看" -> push(ImRoute.Look)
            "扫一扫" -> push(ImRoute.Scan)
            "附近" -> push(ImRoute.Nearby)
            "附近的人" -> push(ImRoute.Nearby)
            "灵魂匹配" -> push(ImRoute.SoulMatch)
            "校园周报" -> push(ImRoute.WeeklyReport)
            "兴趣房间" -> push(ImRoute.InterestRooms)
            "二手教材" -> push(ImRoute.CourseBooks)
            "校园拍卖" -> push(ImRoute.Auctions)
            "悬赏问答" -> push(ImRoute.Bounties)
            "百团大战" -> push(ImRoute.Clubs)
            "毕业回忆墙" -> push(ImRoute.Memories)
            "回忆墙" -> push(ImRoute.Memories)
            "心愿助力墙" -> push(ImRoute.WishWall)
            "心愿墙" -> push(ImRoute.WishWall)
            "AI 面试口语陪练" -> push(ImRoute.AiCoach)
            "AI 面试陪练" -> push(ImRoute.AiCoach)
            "每日情报早报" -> push(ImRoute.DailyBrief)
            "卡片模板市场" -> push(ImRoute.TemplateMarket)
            "卡片模板" -> push(ImRoute.TemplateMarket)
            "AI 刷题自测" -> push(ImRoute.AiQuiz())
            "消费账本" -> push(ImRoute.Ledger)
            "Citywalk 路线" -> push(ImRoute.Citywalk)
            "Citywalk" -> push(ImRoute.Citywalk)
            "共创接龙" -> push(ImRoute.CoCreation)
            "连载专栏" -> push(ImRoute.Columns)
            "伙伴串门爪印" -> push(ImRoute.Pawprints)
            "邀请同学" -> push(ImRoute.Invite)
            else -> tip("$label 还在做")
        }
    }
    val routeContent: @Composable (ImRoute) -> Unit = routeContent@ { route ->
        // 校园核心页单独成函数，避免整个路由 when 触达 JVM 64KB 方法上限。
        if (
            CampusCoreRouteContent(
                route = route,
                viewModel = viewModel,
                friends = friends,
                push = { push(it) },
                pop = { pop() },
                openConversation = { openConversation(it) },
                openSingleChat = { uid, prefill -> openSingleChat(uid, prefill.orEmpty()) }
            )
        ) {
            return@routeContent
        }
        when (route) {
            is ImRoute.AddFriend -> AddFriendPage(
                initial = route.initial,
                me = me,
                onBack = { pop() },
                onSearch = { keyword, callback -> viewModel.searchUsers(keyword, callback) },
                onRequest = { uid, note, done -> viewModel.requestFriend(uid, note, onDone = done) },
                onOpenMyQr = { push(ImRoute.MyQr) },
                onOpenPerson = { profile, friend -> push(ImRoute.Person(profile, friend)) }
            )
            ImRoute.Requests -> FriendRequestsPage(
                requests = requests,
                outgoingRequests = outgoingRequests,
                onBack = { pop() },
                onAccept = { id -> viewModel.acceptRequest(id) { tip(it) } },
                onReject = { id -> viewModel.rejectRequest(id) },
                onOpenPerson = { profile, friend -> push(ImRoute.Person(profile, friend)) }
            )
            ImRoute.CreateGroup -> ContactsPickerPage(
                title = "发起群聊",
                friends = friends,
                askName = true,
                confirmLabel = "创建",
                onBack = { pop() },
                onConfirm = { name, uids ->
                    viewModel.createGroup(name, uids) { convId ->
                        pop()
                        openConversation(convId)
                    }
                }
            )
            ImRoute.GroupList -> GroupListPage(
                conversations = conversations,
                onBack = { pop() },
                onOpenChat = { id -> openConversation(id) },
                onCreateGroup = { push(ImRoute.CreateGroup) },
                onJoinByCode = { code ->
                    viewModel.joinGroup(code) { convId ->
                        pop()
                        openConversation(convId)
                    }
                }
            )
            ImRoute.MessageSearch -> ImMessageSearchPage(
                conversations = conversations,
                cachedMessages = messages,
                onBack = { pop() },
                onOpenMessage = { hit ->
                    pop()
                    openMessage(hit.convId, hit.messageId, hit.createdAt)
                },
                onOpenConversation = { convId ->
                    pop()
                    openConversation(convId)
                },
                search = { keyword, sender, kind, since, done ->
                    viewModel.searchMessages(
                        keyword = keyword,
                        sender = sender,
                        kind = kind,
                        since = since,
                        onDone = done
                    )
                }
            )
            is ImRoute.GroupInfo -> GroupChatInfoPage(
                conversation = conversations.firstOrNull { it.id == route.convId },
                selfUid = me?.uid.orEmpty(),
                selfIsAdmin = me?.isAdmin == true,
                friends = friends,
                blockedUids = blockedUsers.map { it.uid }.toSet(),
                onBack = { pop() },
                onLoadMembers = { callback ->
                    viewModel.groupMembersWithOwner(route.convId) { list, _ -> callback(list) }
                },
                onAddMembers = { uids -> viewModel.addGroupMembers(route.convId, uids) },
                onRenameGroup = { newName -> viewModel.renameGroup(route.convId, newName) },
                onUpdateAnnouncement = { text -> viewModel.setGroupAnnouncement(route.convId, text) },
                onKickMember = { uid -> viewModel.kickGroupMember(route.convId, uid) },
                onOpenSingleChat = { uid ->
                    pop()
                    openSingleChat(uid)
                },
                onRequestFriend = { uid, note ->
                    viewModel.requestFriend(uid, note) { msg -> tip(msg) }
                },
                onBlockUser = { uid -> viewModel.blockUser(uid) },
                onUnblockUser = { uid -> viewModel.unblockUser(uid) },
                onDeleteFriend = { uid -> viewModel.removeFriend(uid) },
                onReportUser = { uid, reason -> viewModel.report("user", uid, reason) },
                onSetFriendPermission = { uid, chatOnly, hideTimeline ->
                    viewModel.setFriendPermission(uid, chatOnly, hideTimeline)
                },
                onToggleFlag = { flag -> viewModel.toggleFlag(route.convId, flag) },
                onTransferOwner = { targetUid -> viewModel.transferGroupOwner(route.convId, targetUid) },
                onDismissGroup = {
                    viewModel.dismissGroup(route.convId) {
                        pop()
                    }
                },
                onUpdateVisibility = { discoverable, desc, tags ->
                    viewModel.updateGroupVisibility(route.convId, discoverable, desc, tags)
                },
                onSuggestDiscovery = { cb ->
                    val name = conversations.firstOrNull { it.id == route.convId }?.name.orEmpty()
                    viewModel.suggestGroupDiscovery(route.convId, name, cb)
                },
                onOpenMediaGallery = {
                    val name = conversations.firstOrNull { it.id == route.convId }?.name.orEmpty()
                    push(ImRoute.ChatMedia(route.convId, name))
                },
                onOpenAlbum = {
                    val name = conversations.firstOrNull { it.id == route.convId }?.name.orEmpty()
                    push(ImRoute.ChatMedia(route.convId, name, 0))
                },
                onOpenFiles = {
                    val name = conversations.firstOrNull { it.id == route.convId }?.name.orEmpty()
                    push(ImRoute.ChatMedia(route.convId, name, 1))
                },
                onOpenEssence = { push(ImRoute.GroupEssence(route.convId)) },
                onSetSlowMode = { seconds -> viewModel.setGroupSlowMode(route.convId, seconds) },
                onPinMessage = { messageId -> viewModel.pinGroupMessage(route.convId, messageId) },
                onUpdateButler = { butler -> viewModel.updateGroupButler(route.convId, butler) },
                onGenerateDigest = { done -> viewModel.generateGroupDailyDigest(route.convId, done) },
                onClearLocal = { viewModel.clearLocalMessages(route.convId) },
                onReportGroup = { reason -> viewModel.report("group", route.convId, reason) },
                onLeave = {
                    viewModel.leaveGroup(route.convId) {
                        pop()
                        tip("已退出群聊")
                    }
                }
            )
            is ImRoute.Topic -> TopicDetailPage(
                tag = route.tag,
                scope = route.scope,
                me = me,
                followedTopics = followedTopics,
                onBack = { pop() },
                onLoadTopic = { tag, sort, scope, done ->
                    viewModel.loadTopic(tag, sort, scope, done)
                },
                onComposeWithTag = { t -> push(ImRoute.Composer("发帖", "参与 #$t 话题…", initialTag = t)) },
                onOpenGroup = { convId, joined ->
                    if (joined) openConversation(convId)
                    else viewModel.joinGroup(convId) { cid -> if (cid.isNotBlank()) openConversation(cid) }
                },
                onOpenPost = { push(ImRoute.PostDetail(it)) },
                onOpenPerson = { author ->
                    if (author.uid.isNotBlank()) {
                        push(ImRoute.Person(author, friends.any { f -> f.uid == author.uid }))
                    }
                },
                onClickTag = { t -> if (t != route.tag) push(ImRoute.Topic(t, route.scope)) },
                onModuleAction = { post, mod, op ->
                    viewModel.postModuleAction(post.id, mod, op) { convId ->
                        if (convId.isNotBlank()) openConversation(convId)
                    }
                },
                onContactAuthor = { uid, msg ->
                    if (uid.isNotBlank() && uid != me?.uid) openSingleChat(uid, msg)
                },
                onSummarizeCourse = { q ->
                    aiSheetQuery = q
                    aiSheetMode = "course"
                },
                onAskFoodAi = { q ->
                    aiSheetQuery = q
                    aiSheetMode = "food"
                },
                onToggleActivityJoin = { post -> viewModel.togglePostActivity(post.id, "toggle") },
                onCreateActivityGroup = { post ->
                    viewModel.togglePostActivity(post.id, "create_group") { convId ->
                        if (convId.isNotBlank()) openConversation(convId)
                    }
                },
                onLike = { viewModel.toggleLike(it) },
                onComment = { push(ImRoute.PostDetail(it)) },
                onEdit = { push(ImRoute.Composer("编辑帖子", "修改这条动态…", it)) },
                onDelete = { confirmDeletePost = it },
                onToggleFollow = { follow ->
                    viewModel.followTopic(route.tag, follow)
                },
                onShareToChat = { sharePostTarget = it },
                onFeedback = { post, action -> viewModel.feedFeedback(post, action) },
                onToggleFavorite = { viewModel.toggleFavorite(it) }
            )
            is ImRoute.PostDetail -> PostDetailRouteContent(
                routePost = route.post,
                posts = posts,
                favoritePosts = favoritePosts,
                me = me,
                friends = friends,
                viewModel = viewModel,
                onBack = { pop() },
                onPush = { push(it) },
                onConversation = { openConversation(it) },
                onSingleChat = { uid, prefill, fromPostId ->
                    openSingleChat(uid, prefill, fromPostId)
                },
                onShare = { sharePostTarget = it },
                onTip = { tip(it) },
                onAiSheet = { query, mode ->
                    aiSheetQuery = query
                    aiSheetMode = mode
                }
            )
            is ImRoute.Composer -> ComposerRouteContent(
                route = route,
                me = me,
                mediaUploading = mediaUploading,
                viewModel = viewModel,
                onBack = { pop() },
                onOpenSchool = { push(ImRoute.SchoolBind) },
                onPublished = { draft ->
                    pop()
                    tab = 2
                    squareJumpTop += 1
                    viewModel.refreshFeed(force = true)
                    tip(
                        when {
                            draft.product != null -> "商品已发到本校广场"
                            draft.visibility == "public" -> "已发到公共广场"
                            else -> "已发到本校广场"
                        }
                    )
                },
                onUpdated = {
                    pop()
                    tab = 2
                    squareJumpTop += 1
                    viewModel.refreshFeed(force = true)
                    tip("帖子已更新")
                }
            )
            ImRoute.EditProfile -> EditProfilePage(
                me = me,
                uploading = mediaUploading > 0,
                onBack = { pop() },
                onOpenSchool = { push(ImRoute.SchoolBind) },
                onUploadAvatar = { uri, done -> viewModel.uploadAvatar(uri, done) },
                onSave = { nick, seed, signature, avatarUrl, campus, department, grade, nudgeSuffix, mbti, socialManual ->
                    viewModel.updateProfile(
                        nickName = nick,
                        seed = seed,
                        signature = signature,
                        avatarUrl = avatarUrl,
                        campus = campus,
                        department = department,
                        grade = grade,
                        nudgeSuffix = nudgeSuffix,
                        mbti = mbti,
                        socialManual = socialManual
                    ) {
                        pop()
                        tip("资料已更新")
                    }
                }
            )
            ImRoute.SchoolBind -> SchoolBindPage(
                me = me,
                onBack = { pop() },
                onLoadSchools = { keyword, done -> viewModel.loadSchools(keyword, done) },
                onBind = { schoolId, done -> viewModel.bindSchool(schoolId, done) },
                onUnbind = { done -> viewModel.unbindSchool(done) },
                onRequestSchool = { name, city, note, done ->
                    viewModel.requestSchool(name, city, note, done)
                },
                onSendVerify = { email, done -> viewModel.sendSchoolVerifyCode(email, done) },
                onConfirmVerify = { code, done -> viewModel.confirmSchoolVerifyCode(code, done) }
            )
            ImRoute.IdentityVerify -> IdentityVerifyPage(
                me = me,
                verification = identityVerification,
                uploading = mediaUploading > 0,
                onBack = { pop() },
                onLoad = { viewModel.loadIdentityVerification() },
                onOpenSchool = { push(ImRoute.SchoolBind) },
                onPickPhoto = { uri, done -> viewModel.uploadIdentityPhoto(uri, done) },
                onSubmit = { realName, gender, studentNo, department, campusRole, enrollYear, note, photoFileId, done ->
                    viewModel.submitIdentityVerification(
                        realName = realName,
                        gender = gender,
                        studentNo = studentNo,
                        department = department,
                        campusRole = campusRole,
                        enrollYear = enrollYear,
                        note = note,
                        photoFileId = photoFileId,
                        onDone = done
                    )
                }
            )
            ImRoute.Capsules -> CampusCapsulePage(
                me = me,
                friends = friends,
                capsules = capsules,
                onBack = { pop() },
                onLoad = { viewModel.loadCapsules() },
                onCreate = { title, text, toUid, days -> viewModel.createCapsule(title, text, toUid, days) },
                onOpen = { cid, onOpened -> viewModel.openCapsule(cid, onOpened) }
            )
            ImRoute.Debates -> CampusDebatePage(
                me = me,
                debates = debates,
                onBack = { pop() },
                onLoad = { viewModel.loadDebates() },
                onCreate = { title, pro, con -> viewModel.createDebate(title, pro, con) },
                onVote = { did, side -> viewModel.voteDebate(did, side) },
                onComment = { did, side, text -> viewModel.commentDebate(did, side, text) },
                onAiJudge = { debate, cb -> viewModel.judgeDebateWithAi(debate, cb) }
            )
            ImRoute.Habits -> CampusHabitPage(
                dashboard = habitDashboard,
                onBack = { pop() },
                onLoad = { viewModel.loadHabits() },
                onCreate = { title, icon, days -> viewModel.createHabit(title, icon, days) },
                onCheckin = { hid -> viewModel.checkinHabit(hid) },
                onShareCard = { card, summaryText ->
                    push(
                        ImRoute.Composer(
                            title = "晒习惯打卡",
                            hint = "记录 21 天坚持日常…",
                            initialTag = "自律打卡",
                            initialText = summaryText,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.AskBox -> CampusAskBoxPage(
                feed = askFeed,
                onBack = { pop() },
                onLoad = { viewModel.loadAskBox() },
                onAnswer = { askId, ans -> viewModel.answerAskQuestion(askId, ans) },
                onShareCard = { card, summaryText ->
                    push(
                        ImRoute.Composer(
                            title = "回答匿名提问",
                            hint = "聊聊这个问题…",
                            initialTag = "AskMe",
                            initialText = summaryText,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.Bookmarks -> ChatBookmarksPage(
                bookmarks = bookmarks,
                onBack = { pop() },
                onLoad = { viewModel.loadBookmarks() },
                onRemove = { id -> viewModel.removeBookmark(id) },
                onAiSummarize = { items, cb -> viewModel.summarizeBookmarksWithAi(items, cb) }
            )
            ImRoute.BuddyBoard -> CampusBuddyBoardPage(
                selfUid = me?.uid.orEmpty(),
                buddies = buddies,
                onBack = { pop() },
                onLoad = { cat -> viewModel.loadBuddies(cat) },
                onCreate = { cat, title, time, place, maxCount ->
                    viewModel.createBuddy(cat, title, time, place, maxCount) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onJoin = { bid ->
                    viewModel.joinBuddy(bid) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onOpenConv = { convId ->
                    pop()
                    openConversation(convId)
                }
            )
            ImRoute.MoodJournal -> CampusMoodJournalPage(
                logs = moodLogs,
                onBack = { pop() },
                onLoad = { viewModel.loadMoodLogs() },
                onLog = { mood, emoji, score, note -> viewModel.logMood(mood, emoji, score, note) },
                onAiComfort = { mood, note, cb -> viewModel.comfortMoodWithAi(mood, note, cb) }
            )
            ImRoute.Countdowns -> CampusCountdownPage(
                countdowns = countdowns,
                onBack = { pop() },
                onLoad = { viewModel.loadCountdowns() },
                onSave = { title, targetDate, emoji, pinned, note ->
                    viewModel.saveCountdown(title, targetDate, emoji, pinned, note)
                },
                onDelete = { id -> viewModel.deleteCountdown(id) },
                onShareCard = { card, summaryText ->
                    push(
                        ImRoute.Composer(
                            title = "分享倒计时",
                            hint = "一起冲刺倒计时…",
                            initialTag = "目标倒计时",
                            initialText = summaryText,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.Auctions -> CampusAuctionPage(
                selfUid = me?.uid.orEmpty(),
                auctions = auctions,
                onBack = { pop() },
                onLoad = { viewModel.loadAuctions() },
                onCreate = { title, desc, cat, startCents, stepCents, hours ->
                    viewModel.createAuction(title, desc, cat, startCents, stepCents, hours)
                },
                onBid = { auctionId, priceCents ->
                    viewModel.bidAuction(auctionId, priceCents)
                },
                onContactSeller = { sellerUid, prefill ->
                    if (sellerUid.isNotBlank() && sellerUid != me?.uid) {
                        openSingleChat(sellerUid, prefill)
                    }
                }
            )
            ImRoute.Bounties -> CampusBountyPage(
                selfUid = me?.uid.orEmpty(),
                bounties = bounties,
                onBack = { pop() },
                onLoad = { subj -> viewModel.loadBounties(subj) },
                onCreate = { title, detail, subj, rewardPts ->
                    viewModel.createBounty(title, detail, subj, rewardPts)
                },
                onReply = { bountyId, text ->
                    viewModel.replyBounty(bountyId, text)
                },
                onAccept = { bountyId, replyId ->
                    viewModel.acceptBountyReply(bountyId, replyId)
                }
            )
            ImRoute.Clubs -> CampusClubsPage(
                clubs = clubs,
                onBack = { pop() },
                onLoad = { viewModel.loadClubs() },
                onCreate = { name, cat, slogan, emoji ->
                    viewModel.createClub(name, cat, slogan, emoji) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onJoin = { clubId ->
                    viewModel.joinClub(clubId) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onOpenConv = { convId ->
                    pop()
                    openConversation(convId)
                }
            )
            ImRoute.Memories -> CampusMemoriesPage(
                memories = memories,
                onBack = { pop() },
                onLoad = { viewModel.loadMemories() },
                onCreate = { tag, yearLabel, title, text ->
                    viewModel.createMemory(tag, yearLabel, title, text)
                },
                onLike = { memoryId -> viewModel.toggleMemoryLike(memoryId) }
            )
            ImRoute.WishWall -> CampusWishWallPage(
                wishes = wishes,
                onBack = { pop() },
                onLoad = { viewModel.loadWishes() },
                onCreate = { title, emoji, note, targetPoints ->
                    viewModel.createWish(title, emoji, note, targetPoints)
                },
                onSupport = { wishId -> viewModel.supportWish(wishId) }
            )
            ImRoute.AiCoach -> CampusAiCoachPage(
                onBack = { pop() },
                onPracticeTurn = { mode, history, userReply, cb ->
                    viewModel.practiceAiCoachTurn(mode, history, userReply, cb)
                },
                onSummarize = { mode, history, cb ->
                    viewModel.summarizeAiCoachSession(mode, history, cb)
                },
                onShareCard = { card, summaryText ->
                    push(
                        ImRoute.Composer(
                            title = "晒晒 AI 陪练评分卡",
                            hint = "记录今天的一次模拟实战…",
                            initialTag = "AI陪练",
                            initialText = summaryText,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.Pawprints -> CompanionPawprintsPage(
                selfUid = me?.uid.orEmpty(),
                pawprints = pawprints,
                onBack = { pop() },
                onLoad = { viewModel.loadPawprints() }
            )
            ImRoute.DailyBrief -> DailyBriefPage(
                onBack = { pop() },
                onGenerate = { cb -> viewModel.generateDailyBriefWithAi(cb) },
                onShareToSquare = { card, plain ->
                    push(
                        ImRoute.Composer(
                            title = "分享每日情报早报",
                            hint = "聊聊今天的早报看点…",
                            initialTag = "每日早报",
                            initialText = plain,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.TemplateMarket -> CardTemplateMarketPage(
                onBack = { pop() },
                onUseTemplate = { title, _, tag, text, card ->
                    pop()
                    push(
                        ImRoute.Composer(
                            title = title,
                            hint = "写下你想分享的内容…",
                            initialTag = tag,
                            initialText = text,
                            initialCard = card
                        )
                    )
                }
            )
            is ImRoute.AiQuiz -> AiQuizRoomPage(
                initialSeed = route.seedText,
                onBack = { pop() },
                onGenerateQuiz = { seed, cb -> viewModel.generateQuizWithAi(seed, cb) },
                onShareScoreCard = { card, summary ->
                    push(
                        ImRoute.Composer(
                            title = "晒晒 AI 刷题战绩",
                            hint = "分享你的自测成绩与复习心得…",
                            initialTag = "刷题打卡",
                            initialText = summary,
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.Ledger -> PersonalLedgerPage(
                items = ledgerItems,
                onBack = { pop() },
                onLoad = { viewModel.loadLedger() },
                onAdd = { title, cat, cents, exp, note ->
                    viewModel.addLedgerItem(title, cat, cents, exp, note)
                },
                onDelete = { id -> viewModel.deleteLedgerItem(id) },
                onAiReview = { items, cb -> viewModel.reviewLedgerWithAi(items, cb) }
            )
            ImRoute.Citywalk -> CitywalkRoutesPage(
                citywalks = citywalks,
                onBack = { pop() },
                onLoad = { viewModel.loadCitywalks() },
                onCreate = { title, area, dur, budget, summary, stops ->
                    viewModel.createCitywalk(title, area, dur, budget, summary, stops)
                },
                onLike = { id -> viewModel.toggleCitywalkLike(id) },
                onAiPlan = { area, budget, style, cb -> viewModel.planCitywalkWithAi(area, budget, style, cb) },
                onCopyToPost = { walk ->
                    val card = com.pocketagent.app.data.model.CardPayload(
                        type = "steps",
                        title = "🗺️ ${walk.title}",
                        subtitle = "${walk.area} · ${walk.durationLabel} · ${walk.budgetLabel}",
                        emoji = "🚶",
                        accent = "#10B981",
                        items = walk.stops.mapIndexed { idx, s ->
                            com.pocketagent.app.data.model.CardItem(
                                label = "${idx + 1}. ${s.name}",
                                hint = s.tip
                            )
                        }
                    )
                    push(
                        ImRoute.Composer(
                            title = "抄作业发 Citywalk 攻略",
                            hint = "附上你的探店打卡体验…",
                            initialTag = "Citywalk",
                            initialText = walk.summary.ifBlank { "准备按这条「${walk.title}」路线逛逛，有没有同路搭子？" },
                            initialCard = card
                        )
                    )
                }
            )
            ImRoute.CoCreation -> CoCreationWallPage(
                cochains = cochains,
                onBack = { pop() },
                onLoad = { viewModel.loadCochains() },
                onCreate = { mode, title, firstEntry ->
                    viewModel.createCochain(mode, title, firstEntry)
                },
                onAppend = { id, content -> viewModel.appendCochain(id, content) }
            )
            ImRoute.Columns -> CreatorColumnsPage(
                selfUid = me?.uid.orEmpty(),
                columns = columns,
                onBack = { pop() },
                onLoad = { viewModel.loadColumns() },
                onCreate = { title, intro, cat -> viewModel.createColumn(title, intro, cat) },
                onAddChapter = { colId, title, content -> viewModel.addColumnChapter(colId, title, content) },
                onSubscribe = { colId -> viewModel.toggleColumnSubscribe(colId) }
            )
            ImRoute.MyQr -> MyQrPage(me = me, onBack = { pop() })
            is ImRoute.Person -> {
                val latestFriend = friends.firstOrNull { it.uid == route.profile.uid }
                // 列表里的作者资料是快照；进入主页时重新拉一次，头像/昵称/签名才会跟着更新。
                var liveProfile by remember(route.profile.uid) {
                    mutableStateOf<com.pocketagent.app.data.social.SocialProfile?>(null)
                }
                LaunchedEffect(route.profile.uid) {
                    if (route.profile.uid.isNotBlank() && route.profile.uid != me?.uid) {
                        viewModel.refreshUserProfile(route.profile.uid) { fresh ->
                            if (fresh != null) liveProfile = fresh
                        }
                    }
                }
                val shownProfile = liveProfile ?: latestFriend ?: route.profile
            LaunchedEffect(shownProfile.uid) {
                if (shownProfile.uid.isNotBlank() && shownProfile.uid != me?.uid) {
                    viewModel.recordVisit(shownProfile.uid)
                }
            }
                PersonProfilePage(
                profile = shownProfile,
                isFriend = latestFriend != null || route.friend,
                isBlocked = blockedUsers.any { it.uid == shownProfile.uid },
                isSelf = shownProfile.uid == me?.uid,
                onBack = { pop() },
                onSendMessage = { openSingleChat(shownProfile.uid) },
                onAddFriend = { note ->
                    viewModel.requestFriend(shownProfile.uid, note) { message -> tip(message) }
                },
                onDeleteFriend = {
                    viewModel.removeFriend(shownProfile.uid)
                    pop()
                    tip("已删除好友")
                },
                onSetRemark = { remark ->
                    viewModel.setFriendRemark(shownProfile.uid, remark)
                },
                onLoadPosts = { done -> viewModel.loadUserPosts(shownProfile.uid, done) },
                onOpenPost = { post -> push(ImRoute.PostDetail(post)) },
                onToggleBlock = {
                    val blocked = blockedUsers.any { it.uid == shownProfile.uid }
                    if (blocked) viewModel.unblockUser(shownProfile.uid)
                    else viewModel.blockUser(shownProfile.uid)
                },
                onReportUser = { reason ->
                    viewModel.report("user", shownProfile.uid, reason)
                },
                isStarred = shownProfile.starred,
                onToggleStar = {
                    viewModel.setFriendStar(shownProfile.uid, !shownProfile.starred)
                },
                onLoadMutual = { callback ->
                    viewModel.loadMutualFriends(shownProfile.uid) { mutual ->
                        callback(mutual.count, mutual.users)
                    }
                },
                onLoadFollowStats = { callback ->
                    viewModel.loadFollowStats(shownProfile.uid, callback)
                },
                onToggleFollow = { follow ->
                    viewModel.setUserFollow(shownProfile.uid, follow)
                },
                onGenerateIcebreakers = { target, cb ->
                    viewModel.generateIcebreakers(target, cb)
                },
                onOpenChatWithPrefill = { line ->
                    pop()
                    openSingleChat(shownProfile.uid, line)
                },
                onSubmitAsk = { q, alias ->
                    viewModel.submitAskQuestion(shownProfile.uid, q, alias)
                },
                onSendPawprint = { target ->
                    viewModel.visitWithPawprint(target)
                },
                onSetPermission = { chatOnly, hideTimeline ->
                    viewModel.setFriendPermission(shownProfile.uid, chatOnly, hideTimeline)
                },
                onEditProfile = { push(ImRoute.EditProfile) },
                onOpenMyPosts = { push(ImRoute.MyPosts) },
                onOpenMyFavorites = { push(ImRoute.Favorites) },
                onOpenSettings = { push(ImRoute.Settings) }
                )
            }
            ImRoute.Interests -> InterestOnboardingPage(
                me = me,
                onBack = { pop() },
                onSave = { interests ->
                    viewModel.saveInterests(interests) { pop() }
                }
            )
            ImRoute.Privacy -> SocialPrivacyPage(
                me = me,
                onBack = { pop() },
                onSave = { privacy ->
                    viewModel.updatePrivacy(privacy) { pop() }
                }
            )
            ImRoute.Moderation -> AdminModerationPage(
                reports = adminReports,
                stats = adminStats,
                onBack = { pop() },
                onLoad = { status -> viewModel.loadAdminReports(status) },
                onResolve = { id, action -> viewModel.resolveAdminReport(id, action) }
            )
            ImRoute.MyReports -> MyReportsPage(
                reports = myReports,
                onBack = { pop() },
                onLoad = { viewModel.loadMyReports() }
            )
            ImRoute.Bots -> BotsPage(
                bots = bots,
            catalog = botCatalog,
                onBack = { pop() },
            onRefresh = {
                viewModel.loadBots()
                viewModel.loadBotCatalog()
            },
            onClaim = { bot, cb -> viewModel.claimBot(bot, cb) },
            onRelease = { bot, cb -> viewModel.releaseBot(bot, cb) },
                onUpdate = { bot -> viewModel.updateBot(bot) },
                onOpenChat = { bot ->
                    viewModel.openBotCompanion(bot) { convId ->
                        if (!convId.isNullOrBlank()) openConversation(convId)
                    }
                },
                onNudge = { bot -> viewModel.nudgeBot(bot) },
                onLoadMemories = { botId, peerUid, cb ->
                    viewModel.loadBotMemories(botId, peerUid, onDone = cb)
                },
                onAddMemory = { botId, peerUid, content, cb ->
                    viewModel.addBotMemory(botId, content, peerUid = peerUid, onDone = cb)
                },
                onDeleteMemory = { botId, memoryId ->
                    viewModel.deleteBotMemory(botId, memoryId)
                }
            )
            ImRoute.Settings -> SettingsPage(
                me = me,
                blockedCount = blockedUsers.size,
                onBack = { pop() },
                onOpenRemoteControl = { push(ImRoute.RemoteControl) },
                onOpenInterests = { push(ImRoute.Interests) },
                onOpenPrivacy = { push(ImRoute.Privacy) },
                onOpenIdentity = { push(ImRoute.IdentityVerify) },
                onOpenModeration = { push(ImRoute.Moderation) },
                onOpenMyReports = { push(ImRoute.MyReports) },
                onOpenBlacklist = {
                    viewModel.refreshBlockedUsers()
                    push(ImRoute.Blacklist)
                },
                onChangePassword = { oldPwd, newPwd, onDone ->
                    viewModel.changePassword(oldPwd, newPwd, onDone)
                },
                onUpdateAutoReply = { enabled, rule ->
                    viewModel.setAutoReply(enabled, rule)
                },
                onDeleteAccount = { pwd, cb ->
                    viewModel.deleteAccount(pwd, cb)
                },
                onSubmitFeedback = { content, contact, done ->
                    viewModel.submitFeedback(content, contact, done)
                },
                onRefresh = {
                    viewModel.refreshAll()
                    tip("正在刷新…")
                },
                onLogout = {
                    viewModel.logout()
                    stack = emptyList()
                    wideChatId = null
                    wideChatOverlay = false
                }
            )
            ImRoute.RemoteControl -> com.pocketagent.app.ui.screens.RemoteControlPage(
                onBack = { pop() }
            )
            ImRoute.MyPosts -> MyPostsPage(
                me = me,
                onBack = { pop() },
                onLoad = { done ->
                    val uid = me?.uid.orEmpty()
                    if (uid.isNotBlank()) viewModel.loadUserPosts(uid, done) else done(emptyList())
                },
                onOpenPost = { push(ImRoute.PostDetail(it)) },
                onLike = { viewModel.toggleLike(it) },
                onEdit = { push(ImRoute.Composer("编辑帖子", "修改这条动态…", it)) },
                onDelete = { confirmDeletePost = it }
            )
            ImRoute.Favorites -> FavoritesPage(
                posts = favoritePosts,
                me = me,
                onBack = { pop() },
                onRefresh = { viewModel.refreshFavorites() },
                onOpenPost = { push(ImRoute.PostDetail(it)) },
                onLike = { viewModel.toggleLike(it) },
                onEdit = { push(ImRoute.Composer("编辑帖子", "修改这条动态…", it)) },
                onDelete = { confirmDeletePost = it }
            )
            ImRoute.MarketOrders -> {
                LaunchedEffect(Unit) { viewModel.loadMarketOrders() }
                MarketOrdersPage(
                    me = me,
                    orders = marketOrders,
                    loading = marketOrdersLoading,
                    onBack = { pop() },
                    onRefresh = { viewModel.loadMarketOrders() },
                    onUpdate = { orderId, op, reason, detail ->
                        viewModel.updateMarketOrder(orderId, op, reason, detail)
                    }
                )
            }
            ImRoute.Drafts -> DraftsRouteContent(
                drafts = drafts,
                onBack = { pop() },
                onRefresh = { viewModel.loadDrafts() },
                onOpenDraft = { draft ->
                    push(
                        ImRoute.Composer(
                            title = "编辑草稿",
                            hint = "把草稿发出去…",
                            draftId = draft.id,
                            initialDraft = draft.draft
                        )
                    )
                },
                onDeleteDraft = { viewModel.deleteDraft(it) }
            )
            ImRoute.Visitors -> VisitorsRouteContent(
                visitors = visitors,
                onBack = { pop() },
                onRefresh = { viewModel.loadVisitors() },
                onOpenPerson = { profile ->
                    push(ImRoute.Person(profile, friends.any { it.uid == profile.uid }))
                }
            )
            ImRoute.ProfileTools -> MyToolsPage(
                onBack = { pop() },
                onOpen = { push(it) }
            )
            ImRoute.ProfileCollections -> MyCollectionsPage(
                favoriteCount = favoritePosts.size,
                bookmarkCount = bookmarks.size,
                onBack = { pop() },
                onOpen = { push(it) }
            )
            ImRoute.Notifications -> NotificationsPage(
                items = notifications,
                unreadCount = notifications.count { !it.read },
                onBack = { pop() },
                onRefresh = { viewModel.loadNotifications() },
                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                onMarkRead = { id -> viewModel.markNotificationRead(id) },
                onOpenPostId = { postId ->
                    val hit = (posts + favoritePosts).firstOrNull { it.id == postId }
                    if (hit != null) {
                        push(ImRoute.PostDetail(hit))
                    } else {
                        viewModel.loadPostDetail(postId) { loaded ->
                            push(ImRoute.PostDetail(loaded))
                        }
                    }
                },
                onOpenGroupId = { groupId ->
                    viewModel.joinGroup(groupId) { convId ->
                        if (!wide) pop()
                        openConversation(convId)
                    }
                }
            )
            ImRoute.Blacklist -> BlacklistPage(
                users = blockedUsers,
                onBack = { pop() },
                onUnblock = { uid -> viewModel.unblockUser(uid) }
            )
            ImRoute.Look -> LookPage(
                posts = posts,
                me = me,
                onBack = { pop() },
                onOpenPost = { push(ImRoute.PostDetail(it)) },
                onLike = { viewModel.toggleLike(it) },
                onComment = { push(ImRoute.PostDetail(it)) },
                onEdit = { push(ImRoute.Composer("编辑帖子", "修改这条动态…", it)) },
                onDelete = { confirmDeletePost = it }
            )
            ImRoute.Scan -> ScanPageV2(
                onBack = { pop() },
                onScanned = { value ->
                    pop()
                    push(ImRoute.AddFriend(value))
                },
                onJoinGroup = { groupId ->
                    viewModel.joinGroup(groupId) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onOpenMyQr = {
                    pop()
                    push(ImRoute.MyQr)
                }
            )
            is ImRoute.OmniSearch -> OmniSearchPage(
                initialQuery = route.initialQuery,
                viewModel = viewModel,
                onBack = { pop() },
                onJoinGroup = { groupId ->
                    viewModel.joinGroup(groupId) { convId ->
                        pop()
                        openConversation(convId)
                    }
                },
                onOpenGroup = { convId ->
                    pop()
                    openConversation(convId)
                },
                onOpenPost = { postId ->
                    viewModel.loadPostDetail(postId) { post ->
                        push(ImRoute.PostDetail(post))
                    }
                },
                onOpenUser = { profile ->
                    push(
                        ImRoute.Person(
                            profile = profile,
                            friend = friends.any { it.uid == profile.uid }
                        )
                    )
                }
            )
            is ImRoute.ChatMedia -> ChatMediaGalleryPage(
                convId = route.convId,
                title = route.title,
                initialTab = route.initialTab,
                viewModel = viewModel,
                onBack = { pop() },
                onJumpToMessage = { msg ->
                    pop()
                    openMessage(route.convId, msg.id, msg.createdAt)
                },
                onOpenPostId = { postId ->
                    viewModel.loadPostDetail(postId) { post ->
                        push(ImRoute.PostDetail(post))
                    }
                }
            )
            ImRoute.Nearby -> NearbyPage(
                viewModel = viewModel,
                onBack = { pop() },
                onOpenChat = { id -> openConversation(id) },
                onTip = { tip(it) }
            )
            ImRoute.SoulMatch -> SoulMatchPage(
                viewModel = viewModel,
                onBack = { pop() },
                onOpenChat = { convId ->
                    pop()
                    openConversation(convId)
                }
            )
            ImRoute.WeeklyReport -> WeeklyReportPage(
                report = weeklyReport,
                onBack = { pop() },
                onRefresh = { viewModel.loadWeeklyReport() },
                onOpenPost = { push(ImRoute.PostDetail(it)) }
            )
            ImRoute.Invite -> InvitePage(
                info = inviteInfo,
                onBack = { pop() },
                onLoad = { viewModel.loadInviteInfo() },
                onRedeem = { code, done -> viewModel.redeemInvite(code, done) }
            )
            ImRoute.InterestRooms -> InterestRoomsPage(
                rooms = interestRooms,
                onBack = { pop() },
                onRefresh = { keyword -> viewModel.loadInterestRooms(keyword) },
                onOpenRoom = { room ->
                    if (room.joined) {
                        openConversation(room.id)
                    } else {
                        viewModel.joinGroup(room.id) { convId ->
                            if (convId.isNotBlank()) openConversation(convId)
                        }
                    }
                }
            )
            ImRoute.CourseBooks -> CourseBooksPage(
                data = courseBooks,
                onBack = { pop() },
                onRefresh = { query -> viewModel.loadCourseBooks(query) },
                onOpenPost = { push(ImRoute.PostDetail(it)) }
            )
            ImRoute.ChatDetailSpec -> ChatDetailSpecScreen(onBack = { pop() })
            is ImRoute.GroupEssence -> {
                val conv = conversations.firstOrNull { it.id == route.convId }
                val canManage = me?.isAdmin == true ||
                    (conv?.owner?.isNotBlank() == true && conv.owner == me?.uid)
                GroupEssencePage(
                    convId = route.convId,
                    canManage = canManage,
                    onBack = { pop() },
                    load = { done -> viewModel.loadGroupEssence(route.convId, done) },
                    remove = { messageId, done ->
                        viewModel.removeGroupEssence(route.convId, messageId, done)
                    },
                    onJumpToMessage = { messageId, createdAt ->
                        pop()
                        openMessage(route.convId, messageId, createdAt)
                    }
                )
            }
            // 这两页由 forumRouteContent 在外层接管，这里只保证 when 穷举。
            ImRoute.SchoolForum, ImRoute.CircleSquare -> Unit
            else -> Unit
        }
    }
    // 论坛两页放到独立 Host，避免 routeContent 的 when 超过 JVM 方法体上限。
    val forumRouteContent: @Composable (ImRoute) -> Unit = { route ->
        ForumRouteHost(
            route = route,
            me = me,
            posts = posts.filterNot { it.id in hiddenPostIds },
            friendUids = friends.map { it.uid }.toSet(),
            notifyUnread = notifyUnread,
            loading = loading || feedRefreshing,
            clubs = clubs,
            viewModel = viewModel,
            onBack = { pop() },
            onOpenRoute = { push(it) },
            onOpenConversation = { openConversation(it) },
            onExit = { stack = emptyList() },
            fallback = { routeContent(route) }
        )
    }
    val rootStateHolder = rememberSaveableStateHolder()
    val rootContent: @Composable () -> Unit = {
        rootStateHolder.SaveableStateProvider("im_root") {
            Box(
                modifier = if (wide) {
                    Modifier.fillMaxHeight().width(railWidth)
                } else {
                    Modifier.fillMaxSize()
                }
            ) {
            AuraHomeScaffold(
                me = me,
                conversations = conversations,
                friends = friends,
                friendSuggestions = friendSuggestions,
                requests = requests,
                stories = stories,
                posts = posts.filterNot { it.id in hiddenPostIds },
                hotSummary = hotSummary,
                notifyUnread = notifyUnread,
                unreadTotal = unreadTotal,
                favoriteCount = favoritePosts.size,
                favoritePosts = favoritePosts,
                likedPosts = likedPosts,
                drafts = drafts,
                visitors = visitors,
                accounts = accounts,
                loading = loading,
                loadError = loadError,
                onRetryLoad = { viewModel.retryBootstrap() },
                chatDrafts = chatDrafts,
                selectedChatId = if (wide) wideChatId else null,
                feedHasMore = feedHasMore,
                feedLoadingMore = feedLoadingMore,
                feedRefreshing = feedRefreshing,
                onBack = onBack,
                onOpenChat = { id -> openConversation(id) },
                onOpenSingleChat = { uid, prefill -> openSingleChat(uid, prefill) },
                onOpenAiChat = onOpenAiChat,
                onOpenMuseChat = onOpenMuseChat,
                onOpenCompanion = onOpenCompanion,
                onOpenBots = {
                    viewModel.loadBots()
                  viewModel.loadBotCatalog()
                    push(ImRoute.Bots)
                },
                onOpenScan = { push(ImRoute.Scan) },
                onOpenMiniApp = onOpenMiniApp,
                onOpenMiniApps = onOpenMiniApps,
                onOpenRoute = { push(it) },
                onOpenDiscoverLabel = { openDiscoverEntry(it) },
                onToggleConvFlag = { id, flag -> viewModel.toggleFlag(id, flag) },
                onPublishStory = { e, t, bg -> viewModel.publishStory(e, t, bg) },
                onReactStory = { sid, e -> viewModel.reactStory(sid, e) },
                onReplyStory = { st -> openSingleChat(st.uid, "回应你的状态「${st.emoji} ${st.text.take(18)}」：") },
                onLikePost = { viewModel.toggleLike(it) },
                onSharePost = { sharePostTarget = it },
                onDeletePost = { deletePostWithUndo(it) },
                onFeedbackPost = { post, action -> viewModel.feedFeedback(post, action) },
                onToggleActivityJoin = { post -> viewModel.togglePostActivity(post.id, "toggle") },
                onCreateActivityGroup = { post ->
                    viewModel.togglePostActivity(post.id, "create_group") { convId ->
                        if (convId.isNotBlank()) openConversation(convId)
                    }
                },
                onModuleAction = { post, mod, op ->
                    viewModel.postModuleAction(post.id, mod, op) { convId ->
                        if (convId.isNotBlank()) openConversation(convId)
                    }
                },
                onContactAuthor = { uid, msg, postId ->
                    if (uid.isNotBlank() && uid != me?.uid) {
                        openSingleChat(uid, msg, postId.orEmpty())
                    }
                },
                onSummarizeCourse = { q ->
                    aiSheetQuery = q
                    aiSheetMode = "course"
                },
                onAskFoodAi = { q ->
                    aiSheetQuery = q
                    aiSheetMode = "food"
                },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onRefreshFeed = { force, showIndicator ->
                    viewModel.refreshFeed(force = force, showIndicator = showIndicator)
                    viewModel.refreshFeedHot()
                },
                onLoadMoreFeed = { viewModel.loadMoreFeed() },
                onSearchFeed = { category, tag, keyword, onlyActive, sort, campus, offset, onlyAnonymous, scope, hasMedia, done ->
                    viewModel.searchFeed(
                        category = category,
                        tag = tag,
                        keyword = keyword,
                        onlyActiveProduct = onlyActive,
                        sort = sort,
                        campus = campus,
                        offset = offset,
                        onlyAnonymous = onlyAnonymous,
                        scope = scope,
                        hasMedia = hasMedia,
                        onResult = { posts, more -> done(posts, more, false) },
                        onError = { done(emptyList(), false, true) }
                    )
                },
                onReportPost = { post, reason ->
                    viewModel.report(targetType = "post", targetId = post.id, reason = reason)
                },
                onRefreshFriends = {
                    viewModel.refreshFriends()
                    viewModel.refreshFriendSuggestions()
                },
                onOpenNotifications = {
                    viewModel.loadNotifications()
                    push(ImRoute.Notifications)
                },
                onRefreshAll = { viewModel.refreshAll() },
                onCopyId = {
                    val id = me?.uid.orEmpty()
                    if (id.isNotBlank()) {
                        clipboard.setText(AnnotatedString(id))
                        tip("ID 已复制")
                    }
                },
                onLoadMyPosts = { done ->
                    val uid = me?.uid.orEmpty()
                    if (uid.isBlank()) done(emptyList()) else viewModel.loadUserPosts(uid, done)
                },
                onLoadLiked = { viewModel.loadLikedPosts() },
                onLoadDrafts = { viewModel.loadDrafts() },
                onLoadVisitors = { viewModel.loadVisitors() },
                onLoadFollowStats = { done ->
                    val uid = me?.uid.orEmpty()
                    if (uid.isBlank()) done(com.pocketagent.app.data.social.SocialFollowStats())
                    else viewModel.loadFollowStats(uid, done)
                },
                onSwitchAccount = { viewModel.switchAccount(it) },
                onAddAccount = { account, password, onResult ->
                    viewModel.addAccountResult(account, password, onResult)
                },
                onRemoveAccount = { viewModel.removeAccount(it) },
                onTip = { tip(it) },
                modifier = Modifier.fillMaxSize()
            )
                pendingDeletePost?.let { post ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ImColors.surface)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已删除「${post.text.take(12).ifBlank { "这条动态" }}」",
                            color = ImColors.textSub,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "撤销",
                            color = ImColors.link,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .heightIn(min = 36.dp)
                                .clickable(onClick = ::undoDeletePost)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
    if (!wide) {
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                val forward = targetState != null &&
                    (initialState == null || stack.any { it == initialState })
                if (forward) {
                    (slideInHorizontally(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing)) { it / 2 } +
                        fadeIn(tween(ImMotion.pageDurationMs)))
                        .togetherWith(
                            slideOutHorizontally(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing)) { -it / 5 } +
                                fadeOut(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing))
                        )
                } else {
                    (slideInHorizontally(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing)) { -it / 5 } +
                        fadeIn(tween(ImMotion.pageDurationMs)))
                        .togetherWith(
                            slideOutHorizontally(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing)) { it / 2 } +
                                fadeOut(tween(ImMotion.pageDurationMs, easing = ImMotion.decelEasing))
                        )
                }
            },
            label = "imRouteSlide"
        ) { target ->
            if (target != null) forumRouteContent(target) else rootContent()
        }
    } else {
        Row(modifier = Modifier.fillMaxSize()) {
            rootContent()
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(ImColors.hairline)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(ImColors.bg)
            ) {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        fadeIn(tween(PocketMotion.imageFadeMs))
                            .togetherWith(fadeOut(tween(PocketMotion.quickMs)))
                    },
                    label = "wideDetailSlide"
                ) { target ->
                    when {
                        wideChatOverlay && wideChatId != null -> ChatThreadScreen(
                            conversationId = wideChatId.orEmpty(),
                            onBack = {
                                wideChatOverlay = false
                                wideChatId = null
                            },
                            viewModel = viewModel,
                            showBack = false,
                            onOpenCompanion = onOpenCompanion,
                            onOpenMiniApps = onOpenMiniApps,
                            onOpenMiniAppById = onOpenMiniApp,
                            focusMessageId = wideFocusMessageId,
                            focusCreatedAt = wideFocusAt,
                            initialInput = wideInitialInput
                        )
                        target != null -> forumRouteContent(target)
                        tab == 0 && wideChatId != null -> ChatThreadScreen(
                            conversationId = wideChatId.orEmpty(),
                            onBack = { wideChatId = null },
                            viewModel = viewModel,
                            showBack = false,
                            onOpenCompanion = onOpenCompanion,
                            onOpenMiniApps = onOpenMiniApps,
                            onOpenMiniAppById = onOpenMiniApp,
                            focusMessageId = wideFocusMessageId,
                            focusCreatedAt = wideFocusAt,
                            initialInput = wideInitialInput
                        )
                        else -> WideEmptyPane(tab)
                    }
                }
            }
        }
    }
    aiSheetMode?.let { mode ->
        CampusAiSheetDialog(
            mode = mode,
            initialQuery = aiSheetQuery,
            onRunAi = { q, cb ->
                if (mode == "course") viewModel.summarizeCourseReviews(q, cb)
                else viewModel.recommendCampusFood(q, cb)
            },
            onDismiss = { aiSheetMode = null }
        )
    }
    sharePostTarget?.let { post ->
        val targets = conversations.filter { !it.isPublic }
        ImForwardPickerDialog(
            title = "转发动态到聊天",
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
            onPick = { target ->
                viewModel.sharePostToChat(target.id, post) {
                    sharePostTarget = null
                }
            }
        )
    }
    confirmDeletePost?.let { post ->
        ImActionDialog(
            title = "删除动态",
            message = "删除后不可恢复，也不会再从广场或收藏里出现。",
            icon = Icons.Outlined.Delete,
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.deletePost(post.id)
                confirmDeletePost = null
            },
            onDismiss = { confirmDeletePost = null }
        )
    }
}/** 平板右侧未选中会话时的空状态。 */
@Composable
private fun WideEmptyPane(tab: Int) {
    val icon = when (tab) {
        1 -> Icons.Outlined.Person
        2 -> Icons.Outlined.Public
        3 -> Icons.Outlined.Person
        else -> Icons.Outlined.ChatBubbleOutline
    }
    val hint = when (tab) {
        1 -> "选择一位联系人"
        2 -> "选择一条帖子查看详情"
        3 -> "完善你的校园名片"
        else -> "选择一个会话开始聊天"
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.fieldFill),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                tint = ImColors.textMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(76.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = hint,
                color = ImColors.textMuted,
                fontSize = 14.sp
            )
        }
    }}// ------------------------------------------------------------------ 顶栏
@Composable
internal fun ImTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    tint: Color? = null,
    /** 紧凑版：高度与内边距收窄，给正文腾地方（帖子详情这类沉浸内容页用）。 */
    compact: Boolean = false,
    /** true 时用纯色背景（跟正文同色），不再走半透明玻璃渐变。 */
    solid: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Column(modifier = if (solid) Modifier.background(tint ?: ImColors.surface) else Modifier.imGlassSurface(tint)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = if (compact) 40.dp else 48.dp)
                .padding(horizontal = 4.dp, vertical = if (compact) 0.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(if (compact) 40.dp else 48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = ImColors.text,
                        modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = ImColors.text,
                    fontSize = if (compact) 16.sp else 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = ImColors.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 2.dp)
            ) {
                trailing()
            }
        }
        ImGlassHairline()
    }}
@Composable
internal fun TopBarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ImColors.text,
            modifier = Modifier.size(22.dp)
        )
    }}// ------------------------------------------------------------------ 微信（会话列表）
@Composable
private fun ChatsPane(
    conversations: List<SocialConversation>,
    query: String,
    onQueryChange: (String) -> Unit,
    loading: Boolean,
    selectedId: String? = null,
    onOpenChat: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleUnread: (String) -> Unit = {},
    onHideChat: (String) -> Unit = {},
    chatDrafts: Map<String, String> = emptyMap(),
    onOpenInfo: (String) -> Unit,
    onAddFriend: () -> Unit,
    onOpenOmniSearch: (String) -> Unit = {},
    onOpenBots: () -> Unit = {},
    me: SocialProfile? = null,
    stories: List<SocialStory> = emptyList(),
    onPublishStory: (String, String, String) -> Unit = { _, _, _ -> },
    onReactStory: (String, String) -> Unit = { _, _ -> },
    onReplyStory: (SocialStory) -> Unit = {},
    cachedMessages: Map<String, List<SocialMessage>> = emptyMap(),
    onSearchMessages: (String, (List<SocialMessageHit>, String?) -> Unit) -> Unit = { _, done -> done(emptyList(), null) },
    onOpenMessageHit: (SocialMessageHit) -> Unit = {}) {
    var showPublishStory by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<SocialStory?>(null) }
    val syncedViewingStory = viewingStory?.let { cur -> stories.firstOrNull { it.id == cur.id } ?: cur }
    val keyword = query.trim()
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.lastText.contains(query, ignoreCase = true)
        }
    }
    // 本地缓存先出结果，服务端再补充很久以前的记录。扫描放到后台线程，
    // 避免聊天记录较多时每输入一个字符都卡住主线程。
    var localHits by remember { mutableStateOf<List<SocialMessageHit>>(emptyList()) }
    LaunchedEffect(keyword, cachedMessages, conversations) {
        if (keyword.isBlank()) {
            localHits = emptyList()
            return@LaunchedEffect
        }
        localHits = withContext(Dispatchers.Default) {
            val convMap = conversations.associateBy { it.id }
            cachedMessages.flatMap { (convId, list) ->
                val conv = convMap[convId] ?: return@flatMap emptyList()
                list.asReversed().asSequence()
                    .filter { !it.recalled && it.text.contains(keyword, ignoreCase = true) }
                    .take(10)
                    .map { message ->
                        SocialMessageHit(
                            convId = convId,
                            convName = conv.name,
                            convType = conv.type,
                            avatarSeed = conv.avatarSeed,
                            avatarText = conv.avatarText,
                            peerUid = conv.peerUid,
                            messageId = message.id,
                            fromMe = message.fromMe,
                            senderName = message.senderName,
                            kind = message.kind,
                            text = message.text,
                            createdAt = message.createdAt
                        )
                    }
                    .toList()
            }
        }
    }
    var serverHits by remember { mutableStateOf<List<SocialMessageHit>>(emptyList()) }
    var historySearching by remember { mutableStateOf(false) }
    var activeHistoryKeyword by remember { mutableStateOf("") }
    LaunchedEffect(keyword) {
        activeHistoryKeyword = keyword
        serverHits = emptyList()
        if (keyword.length < 2) {
            historySearching = false
            return@LaunchedEffect
        }
        historySearching = true
        delay(350)
        onSearchMessages(keyword) { hits, _ ->
            if (activeHistoryKeyword == keyword) {
                serverHits = hits
                historySearching = false
            }
        }
    }
    val historyHits = remember(keyword, localHits, serverHits) {
        (localHits + serverHits)
            .distinctBy { it.messageId }
            .sortedByDescending { it.createdAt }
            .take(12)
    }
    val showPinnedOmniBot = query.isBlank() || "ai极搜".contains(query.trim(), ignoreCase = true)
    Column(modifier = Modifier.fillMaxSize()) {
        ImSearchField(
            value = query,
            placeholder = "搜索聊天 / 输词点下方直达 AI 极搜",
            onValueChange = onQueryChange
        )
        if (query.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.aiBubble)
                    .clickable { onOpenOmniSearch(query.trim()) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = ImColors.aiAccent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "用 AI 极搜 查找「${query.trim()}」（群聊 / 动态 / 好物 / 全网）",
                    color = ImColors.aiAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        }
        when {
            loading && conversations.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }
            filtered.isEmpty() && historyHits.isEmpty() && !historySearching && !showPinnedOmniBot -> ImEmptyState(
                title = "还没有匹配聊天",
                subtitle = "可以点击上方用 AI 极搜查公开群与动态",
                action = "AI 极搜" to { onOpenOmniSearch(query.trim()) }
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (keyword.isNotBlank() && (historyHits.isNotEmpty() || historySearching)) {
                    item(key = "history_search_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "聊天记录",
                                color = ImColors.textSub,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (historySearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.5.dp,
                                    color = ImColors.green
                                )
                            } else {
                                Text(
                                    text = "${historyHits.size} 条",
                                    color = ImColors.textSub,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    items(historyHits, key = { "hit_${it.messageId}" }) { hit ->
                        ImHistoryHitRow(hit = hit, onOpen = { onOpenMessageHit(hit) })
                    }
                    item(key = "history_divider") {
                        HorizontalDivider(
                            color = ImColors.hairline,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
                if (query.isBlank()) {
                    item(key = "story_ring_bar") {
                        StoryRingBar(
                            me = me,
                            stories = stories,
                            onPublishClick = { showPublishStory = true },
                            onOpenStory = { viewingStory = it }
                        )
                    }
                    item(key = "my_bots_pinned") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ImColors.aiBubble)
                                .clickable(onClick = onOpenBots)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ImColors.aiAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.SmartToy,
                                    contentDescription = null,
                                    tint = ImColors.aiAccent,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "我的机器人",
                                    color = ImColors.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "创建陪伴型 AI，让它主动找你聊天",
                                    color = ImColors.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "创建",
                                color = ImColors.aiAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = ImColors.aiAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        ImDivider(start = 72)
                    }
                }
                if (showPinnedOmniBot) {
                    item(key = "omni_search_pinned") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ImColors.inputBar)
                                .clickable { onOpenOmniSearch("") }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ImColors.link.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = ImColors.link,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "AI 极搜",
                                        color = ImColors.text,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "置顶 · 机器人",
                                        color = ImColors.link,
                                        fontSize = 10.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(ImColors.link.copy(alpha = 0.1f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "秒搜公开群、动态、好物、文件，支持 AI 筛查与联网找",
                                    color = ImColors.textMuted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        ImDivider(start = 76)
                    }
                }
                if (keyword.isNotBlank() && filtered.isNotEmpty()) {
                    item(key = "conv_search_header") {
                        Text(
                            text = "聊天",
                            color = ImColors.textSub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
                        )
                    }
                }
                items(filtered, key = { it.id }) { conv ->
                    Box(modifier = Modifier.animateItem().fillMaxWidth()) {
                    ConversationRow(
                        conversation = conv,
                        selected = conv.id == selectedId,
                        draft = chatDrafts[conv.id].orEmpty(),
                        onClick = { onOpenChat(conv.id) },
                        onTogglePin = { onTogglePin(conv.id) },
                        onToggleMute = { onToggleMute(conv.id) },
                        onToggleUnread = { onToggleUnread(conv.id) },
                        onHide = { onHideChat(conv.id) },
                        onOpenInfo = { onOpenInfo(conv.id) }
                    )
                    }
                }
            }
        }
    }
    if (showPublishStory) {
        PublishStoryDialog(
            onDismiss = { showPublishStory = false },
            onPublish = { emoji, text, bgKey ->
                onPublishStory(emoji, text, bgKey)
                showPublishStory = false
            }
        )
    }
    syncedViewingStory?.let { story ->
        StoryViewerDialog(
            story = story,
            selfUid = me?.uid.orEmpty(),
            onDismiss = { viewingStory = null },
            onReact = { em -> onReactStory(story.id, em) },
            onReplyChat = { st ->
                viewingStory = null
                onReplyStory(st)
            }
        )
    }}/** * 会话列表搜索结果里的一行聊天记录。 * 点开后走 openMessage，进入会话并定位到具体那条消息。 */
@Composable
private fun ImHistoryHitRow(hit: SocialMessageHit, onOpen: () -> Unit) {
    val preview = if (hit.text.isNotBlank()) {
        hit.text.replace('\n', ' ')
    } else {
        when (hit.kind) {
            "image" -> "[图片]"
            "video" -> "[视频]"
            "voice" -> "[语音]"
            "file" -> "[文件]"
            "location" -> "[位置]"
            "post_card" -> "[帖子]"
            else -> "[消息]"
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ImAvatar(
            text = hit.avatarText.ifBlank { hit.convName.take(1) },
            seed = hit.avatarSeed,
            size = 40.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hit.convName.ifBlank { "会话" },
                    color = ImColors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hit.isGroup) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "群",
                        color = ImColors.textSub,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ImColors.fieldFill)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = (if (hit.fromMe) "我：" else hit.senderName.takeIf { it.isNotBlank() }?.plus("：").orEmpty()) +
                    preview,
                color = ImColors.textMuted,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = imListTime(hit.createdAt),
            color = ImColors.textMuted,
            fontSize = 11.sp
        )
    }}
@Composable
private fun ImSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.surface)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(ImColors.fieldFill)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = ImColors.textMuted
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = ImColors.textMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(color = ImColors.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(ImColors.green),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "清空",
                        modifier = Modifier.size(16.dp),
                        tint = ImColors.textMuted
                    )
                }
            }
        }
    }}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: SocialConversation,
    selected: Boolean,
    draft: String = "",
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleUnread: () -> Unit = {},
    onHide: () -> Unit = {},
    onOpenInfo: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Column {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            selected -> ImColors.press
                            conversation.pinned -> ImColors.press
                            else -> ImColors.surface
                        }
                    )
                    .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    ImAvatar(
                        text = conversation.avatarText.ifBlank { conversation.name },
                        seed = conversation.avatarSeed,
                        size = 48.dp,
                        group = conversation.isGroup,
                        avatarUrl = conversation.avatarUrl
                    )
                    if (conversation.unread > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                                .height(18.dp)
                                .widthIn(min = 18.dp)
                                .background(ImColors.unread, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = imBadgeText(conversation.unread),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = conversation.name,
                            color = ImColors.text,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!conversation.isGroup && conversation.streakDays >= 1) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "🔥${conversation.streakDays}",
                                color = ImColors.iconOrange,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (conversation.muted) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Outlined.NotificationsOff,
                                contentDescription = "消息免打扰",
                                modifier = Modifier.size(13.dp),
                                tint = ImColors.textMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (draft.isNotBlank()) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = ImColors.unread, fontWeight = FontWeight.Medium)) {
                                        append("[草稿] ")
                                    }
                                    append(draft.replace('\n', ' '))
                                },
                                color = ImColors.textMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            if (conversation.hasMention && conversation.unread > 0) {
                                Text(
                                    text = "[有人@我] ",
                                    color = ImColors.unread,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = conversation.lastText.ifBlank { "还没有消息，打个招呼吧" },
                                color = ImColors.textMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = imListTime(conversation.lastAt),
                        color = ImColors.textMuted,
                        fontSize = 12.sp
                    )
                    if (conversation.pinned) {
                        Spacer(Modifier.height(3.dp))
                        Icon(
                            Icons.Outlined.PushPin,
                            contentDescription = "已置顶",
                            modifier = Modifier.size(12.dp),
                            tint = ImColors.textMuted
                        )
                    }
                }
            }
            ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (conversation.isGroup && !conversation.isPublic) {
                    DropdownMenuItem(
                        text = { Text("聊天信息") },
                        onClick = {
                            menuOpen = false
                            onOpenInfo()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (conversation.pinned) "取消置顶" else "置顶该聊天") },
                    onClick = {
                        menuOpen = false
                        onTogglePin()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (conversation.muted) "开启新消息提醒" else "消息免打扰") },
                    onClick = {
                        menuOpen = false
                        onToggleMute()
                    }
                )
                if (!conversation.isPublic) {
                    DropdownMenuItem(
                        text = { Text(if (conversation.unread > 0) "标为已读" else "标为未读") },
                        onClick = {
                            menuOpen = false
                            onToggleUnread()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除该聊天", color = ImColors.iconRed) },
                        onClick = {
                            menuOpen = false
                            onHide()
                        }
                    )
                }
            }
        }
        // 微信的分隔线从文字那一列开始，不切到头像
        HorizontalDivider(
            color = ImColors.hairline,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 76.dp)
        )
    }}// ------------------------------------------------------------------ 通讯录
private data class EntrySpec(
    val label: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun DiscoverPane(onOpenFeed: () -> Unit, onOpen: (String) -> Unit) {
    val sections = remember {
        listOf(
            "🏫 学校论坛" to listOf(
                EntrySpec("学校论坛", Icons.Outlined.Forum, ImColors.iconBlue),
                EntrySpec("圈子广场", Icons.Outlined.Groups, ImColors.iconPurple)
            ),
            "✨ AI 智能工坊" to listOf(
                EntrySpec("AI 极搜", Icons.Outlined.Search, ImColors.iconBlue),
                EntrySpec("每日情报早报", Icons.Outlined.Newspaper, ImColors.iconBlue),
                EntrySpec("AI 面试口语陪练", Icons.Outlined.RecordVoiceOver, ImColors.iconGreen),
                EntrySpec("AI 刷题自测", Icons.Outlined.Quiz, ImColors.iconPurple),
                EntrySpec("卡片模板市场", Icons.Outlined.Style, ImColors.iconOrange),
                EntrySpec("校园周报", Icons.Outlined.Insights, ImColors.iconPurple)
            ),
            "🎓 学习与成长" to listOf(
                EntrySpec("课表与空课搭子", Icons.Outlined.Schedule, ImColors.iconOrange),
                EntrySpec("专注自习室", Icons.Outlined.Timer, ImColors.iconGreen),
                EntrySpec("21天习惯打卡", Icons.Outlined.EventAvailable, ImColors.iconPurple),
                EntrySpec("悬赏问答", Icons.Outlined.Quiz, ImColors.iconPurple),
                EntrySpec("二手教材", Icons.Outlined.MenuBook, ImColors.iconOrange),
                EntrySpec("连载专栏", Icons.Outlined.LibraryBooks, ImColors.iconBlue)
            ),
            "🔥 校园社区与玩法" to listOf(
                EntrySpec("灵魂匹配", Icons.Outlined.AutoAwesome, ImColors.iconPurple),
                EntrySpec("校园漂流瓶", Icons.Outlined.Explore, ImColors.iconTeal),
                EntrySpec("辩论擂台", Icons.Outlined.Forum, ImColors.iconRed),
                EntrySpec("闪约搭子", Icons.Outlined.LocalFireDepartment, ImColors.iconOrange),
                EntrySpec("兴趣房间", Icons.Outlined.Groups, ImColors.iconTeal),
                EntrySpec("百团大战", Icons.Outlined.Celebration, ImColors.iconRed),
                EntrySpec("匿名提问箱", Icons.Outlined.HelpOutline, ImColors.iconPurple),
                EntrySpec("情绪树洞", Icons.Outlined.Mood, ImColors.iconTeal),
                EntrySpec("时光胶囊", Icons.Outlined.MailOutline, ImColors.iconBlue),
                EntrySpec("毕业回忆墙", Icons.Outlined.AutoStories, ImColors.iconBlue),
                EntrySpec("心愿助力墙", Icons.Outlined.VolunteerActivism, ImColors.iconTeal),
                EntrySpec("共创接龙", Icons.Outlined.AutoStories, ImColors.iconPurple),
                EntrySpec("伙伴串门爪印", Icons.Outlined.Pets, ImColors.iconOrange)
            ),
            "🗺️ 生活交易与同城" to listOf(
                EntrySpec("校园拍卖", Icons.Outlined.Gavel, ImColors.iconOrange),
                EntrySpec("消费账本", Icons.Outlined.AccountBalanceWallet, ImColors.iconGreen),
                EntrySpec("Citywalk 路线", Icons.Outlined.Map, ImColors.iconTeal),
                EntrySpec("附近", Icons.Outlined.Place, ImColors.iconTeal),
                EntrySpec("看一看", Icons.Outlined.ThumbUp, ImColors.iconYellow),
                EntrySpec("扫一扫", Icons.Outlined.QrCodeScanner, ImColors.iconBlue),
                EntrySpec("邀请同学", Icons.Outlined.CardGiftcard, ImColors.iconRed)
            )
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        sections.forEach { (sectionTitle, items) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ImColors.surface)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = sectionTitle,
                    color = ImColors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                items.chunked(4).forEach { rowSpecs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowSpecs.forEach { spec ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .bouncyClickable(pressedScale = 0.94f) {
                                        if (spec.label == "广场") onOpenFeed() else onOpen(spec.label)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(spec.tint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = spec.icon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = spec.label,
                                    color = ImColors.text,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat((4 - rowSpecs.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }}// ------------------------------------------------------------------ 广场
@Composable
private fun MePane(
    me: SocialProfile?,
    friendCount: Int,
    notifyUnread: Int = 0,
    favoriteCount: Int = 0,
    onEdit: () -> Unit,
    onOpenSchedule: () -> Unit = {},
    onOpenReputation: () -> Unit = {},
    onOpenWeekly: () -> Unit = {},
    onOpenInvite: () -> Unit = {},
    onOpenMyQr: () -> Unit,
    onOpenMyPosts: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenCountdowns: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenInterests: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenChatDetailSpec: () -> Unit = {},
    onOpenBots: () -> Unit = {},
    onOpenAiChat: () -> Unit,
    onRefresh: () -> Unit,
    onCopyId: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImAvatar(
                    text = me?.nickName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 62.dp,
                    avatarUrl = me?.avatarUrl.orEmpty()
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                        color = ImColors.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "账号 ID：${me?.uid.orEmpty().ifBlank { "-" }}",
                        color = ImColors.textSub,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "PocketAgent v" + com.pocketagent.app.BuildConfig.VERSION_NAME,
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!me?.signature.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = me?.signature.orEmpty(),
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onOpenMyQr,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Outlined.QrCodeScanner,
                        contentDescription = "我的二维码",
                        modifier = Modifier.size(22.dp),
                        tint = ImColors.textMuted
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = ImColors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ProfileRow(
                Icons.Outlined.AutoAwesome,
                "AI 助手 · PocketAgent",
                onOpenAiChat,
                value = "对话"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.SmartToy,
                "我的机器人",
                onOpenBots
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Public, "我的动态", onOpenMyPosts)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.BookmarkBorder,
                "我的收藏",
                onOpenFavorites,
                value = if (favoriteCount > 0) "$favoriteCount 篇" else null
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.BookmarkBorder,
                "消息收藏夹",
                onOpenBookmarks,
                value = "聊天摘录"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.Today,
                "倒数与纪念日",
                onOpenCountdowns,
                value = "考试/纪念"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.Notifications,
                "互动消息",
                onOpenNotifications,
                value = if (notifyUnread > 0) "$notifyUnread 条未读" else null
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.Schedule,
                "课表与 DDL 管家",
                onOpenSchedule
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.Verified,
                "校园信用与徽章",
                onOpenReputation,
                value = me?.let { "${it.creditScore}分 · ${it.creditLevel.ifBlank { "查看" }}" }
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Insights, "校园周报", onOpenWeekly, value = "本周")
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.CardGiftcard, "邀请同学", onOpenInvite, value = "赚信用分")
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.AutoAwesome,
                "兴趣偏好",
                onOpenInterests,
                value = me?.interests?.size?.takeIf { it > 0 }?.let { "$it 个" } ?: "未选择"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Shield, "隐私设置", onOpenPrivacy)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Edit, "编辑资料", onEdit)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Person, "复制我的 ID", onCopyId)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(
                Icons.Outlined.Group,
                "刷新云端数据",
                onRefresh,
                value = "$friendCount 位好友"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            if (com.pocketagent.app.BuildConfig.DEBUG) {
                ProfileRow(
                    Icons.Outlined.ChatBubbleOutline,
                    "聊天详情 UI 预览",
                    onOpenChatDetailSpec,
                    value = "Mock"
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ProfileRow(Icons.Outlined.Settings, "设置", onOpenSettings)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "把账号 ID 发给朋友，对方就能在「添加朋友」里搜到你。",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }}
@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    value: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = ImColors.textSub
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            color = ImColors.text,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        if (!value.isNullOrBlank()) {
            Text(text = value, color = ImColors.textMuted, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = ImColors.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }}
@Composable
internal fun ImEmptyState(title: String, subtitle: String, action: Pair<String, () -> Unit>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 90.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = ImColors.textSub, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = ImColors.textMuted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Button(onClick = action.second) { Text(action.first) }
    }}/** 通讯录的字母分组：中文按拼音首字母（用 ICU 排序规则取区间），英文取大写首字母，其余归到 #。 */
private val initialBoundaries = listOf(
    'A' to "阿", 'B' to "八", 'C' to "擦", 'D' to "搭", 'E' to "蛾", 'F' to "发",
    'G' to "噶", 'H' to "哈", 'J' to "击", 'K' to "喀", 'L' to "垃", 'M' to "妈",
    'N' to "拿", 'O' to "哦", 'P' to "啪", 'Q' to "期", 'R' to "然", 'S' to "撒",
    'T' to "塌", 'W' to "挖", 'X' to "昔", 'Y' to "压", 'Z' to "匝")
internal val zhCollator: java.text.Collator = java.text.Collator.getInstance(Locale.CHINA)
internal fun pinyinInitial(name: String): String {
    val first = name.trim().firstOrNull() ?: return "#"
    if (first in 'A'..'Z' || first in 'a'..'z') {
        return first.uppercase(Locale.getDefault())
    }
    if (first.code < 0x4E00 || first.code > 0x9FFF) return "#"
    var hit = "#"
    var low = 0
    var high = initialBoundaries.size - 1
    while (low <= high) {
        val mid = (low + high) / 2
        val (letter, boundary) = initialBoundaries[mid]
        val cmp = zhCollator.compare(boundary, first.toString())
        if (cmp <= 0) {
            hit = letter.toString()
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return hit}

@Composable
private fun PostDetailRouteContent(
    routePost: SocialPost,
    posts: List<SocialPost>,
    favoritePosts: List<SocialPost>,
    me: SocialProfile?,
    friends: List<SocialProfile>,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onPush: (ImRoute) -> Unit,
    onConversation: (String) -> Unit,
    onSingleChat: (String, String, String) -> Unit,
    onShare: (SocialPost) -> Unit,
    onTip: (String) -> Unit,
    onAiSheet: (String, String) -> Unit
) {
    val post = (posts + favoritePosts).firstOrNull { it.id == routePost.id } ?: routePost
    // 热门话题：按当前已加载动态里的话题标签出现次数排行，取前 8。
    val hotTopics = remember(posts, post.id) {
        val ranked = posts.asSequence()
            .flatMap { it.tags.asSequence() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(8)
            .map { it.key to it.value }
        ranked.ifEmpty { post.tags.take(8).map { it to 0 } }
    }
    PostDetailPage(
        post = post,
        hotTopics = hotTopics,
        me = me,
        onBack = onBack,
        onLike = { viewModel.toggleLike(post) },
        onToggleFavorite = { viewModel.toggleFavorite(post) },
        onOpenPerson = { author ->
            if (author.uid.isNotBlank()) {
                onPush(ImRoute.Person(author, friends.any { f -> f.uid == author.uid }))
            }
        },
        onToggleActivityJoin = { viewModel.togglePostActivity(post.id, "toggle") },
        onCreateActivityGroup = {
            viewModel.togglePostActivity(post.id, "create_group") { convId ->
                if (convId.isNotBlank()) onConversation(convId)
            }
        },
        onClickTag = { t -> onPush(ImRoute.Topic(t)) },
        onModuleAction = { mod, op ->
            viewModel.postModuleAction(post.id, mod, op) { convId ->
                if (convId.isNotBlank()) onConversation(convId)
            }
        },
        onAcceptComment = { cid, done -> viewModel.acceptComment(post.id, cid, done) },
        onMakeOffer = { offerCents, note ->
            if (post.author.uid.isNotBlank() && post.author.uid != me?.uid) {
                viewModel.sendOfferCard(post.author.uid, post, offerCents, note) { convId ->
                    onConversation(convId)
                }
            }
        },
        onSummarizeCourse = { q -> onAiSheet(q, "course") },
        onAskFoodAi = { q -> onAiSheet(q, "food") },
        onEdit = { onPush(ImRoute.Composer("编辑帖子", "修改这条动态…", post)) },
        onDelete = {
            viewModel.deletePost(post.id)
            onBack()
            onTip("已删除帖子")
        },
        onLoad = { callback -> viewModel.loadComments(post.id, callback) },
        onFeedback = { action -> viewModel.feedFeedback(post, action) },
        onLoadMore = { before, callback -> viewModel.loadMoreComments(post.id, before, callback) },
        onSend = { text, replyToId, anonymous, done ->
            viewModel.comment(post.id, text, replyToId, anonymous, done)
        },
        onDeleteComment = { commentId, done -> viewModel.deleteComment(post.id, commentId, done) },
        onLikeComment = { commentId, onResult, onFailure ->
            viewModel.toggleCommentLike(post.id, commentId, onResult, onFailure)
        },
        onReportComment = { commentId, reason -> viewModel.report("comment", commentId, reason) },
        onReport = { reason -> viewModel.report("post", post.id, reason) },
        onContactSeller = { prefill ->
            if (post.author.uid.isNotBlank() && post.author.uid != me?.uid) {
                onSingleChat(post.author.uid, prefill, post.id)
            }
        },
        onToggleProductSold = {
            post.product?.let { viewModel.setPostProductSold(post.id, !it.sold) }
        },
        onRecordTrade = { note -> viewModel.createMarketOrder(post.id, note) },
        onOpenMarketOrders = { onPush(ImRoute.MarketOrders) },
        onShareToChat = { onShare(post) },
        onAuditSafety = { done -> viewModel.auditPostSafetyWithAi(post, done) },
        onOpenQuiz = { seed -> onPush(ImRoute.AiQuiz(seed)) }
    )
}

@Composable
private fun ComposerRouteContent(
    route: ImRoute.Composer,
    me: SocialProfile?,
    mediaUploading: Int,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenSchool: () -> Unit,
    onPublished: (SocialPostDraft) -> Unit,
    onUpdated: () -> Unit
) {
    PostComposerPage(
        title = route.title,
        hint = route.hint,
        me = me,
        existing = route.post,
        initialTag = route.initialTag,
        initialText = route.initialText,
        initialCard = route.initialCard,
        draftId = route.draftId,
        initialDraft = route.initialDraft,
        initialVisibility = route.initialVisibility,
        uploading = mediaUploading > 0,
        onBack = onBack,
        onOpenSchool = onOpenSchool,
        onUploadMedia = { uri, kind, done -> viewModel.uploadPostMedia(uri, kind, done) },
        onPolish = { text, done -> viewModel.polishPost(text, done) },
        onRewriteStyles = { draft, done -> viewModel.rewritePostStyles(draft, done) },
        onAiGenerateCard = { prompt, done -> viewModel.generatePostCard(prompt, done) },
        onSaveDraft = { draft, id -> viewModel.saveDraft(draft, id) },
        onPublish = { draft, onPublishedAction ->
            val editing = route.post
            if (editing == null) {
                viewModel.publishPost(draft) {
                    if (route.draftId.isNotBlank()) viewModel.deleteDraft(route.draftId)
                    onPublishedAction()
                    onPublished(draft)
                }
            } else {
                viewModel.updatePost(editing.id, draft) {
                    onPublishedAction()
                    onUpdated()
                }
            }
        }
    )
}

/**
 * 校园核心路由：食堂、课表、信誉、漂流瓶、自习室。
 * 单独拆出以控制 [MessagesScreen] 路由 when 生成方法的字节码体积。
 *
 * @return true 表示该 route 已被处理；false 交给主路由继续匹配。
 */
@Composable
private fun CampusCoreRouteContent(
    route: ImRoute,
    viewModel: SocialViewModel,
    friends: List<SocialProfile>,
    push: (ImRoute) -> Unit,
    pop: () -> Unit,
    openConversation: (String) -> Unit,
    openSingleChat: (String, String?) -> Unit
): Boolean {
    val schedule by viewModel.schedule.collectAsStateWithLifecycle()
    val bottles by viewModel.bottles.collectAsStateWithLifecycle()
    val reputation by viewModel.reputation.collectAsStateWithLifecycle()
    val studyStatus by viewModel.studyStatus.collectAsStateWithLifecycle()
    when (route) {
        ImRoute.Schedule -> CampusSchedulePage(
            schedule = schedule,
            onBack = { pop() },
            onLoad = { viewModel.loadSchedule() },
            onSave = { updated -> viewModel.saveSchedule(updated) },
            onFindBuddies = { day, slot, done -> viewModel.findFreeBuddies(day, slot, done) },
            onAiPlan = { done -> viewModel.planScheduleWithAi(done) },
            onPostFreeBuddy = { text ->
                push(
                    ImRoute.Composer(
                        title = "发空课约人",
                        hint = "约同学一起自习或运动…",
                        initialTag = "约饭",
                        initialText = text
                    )
                )
            },
            onChatBuddy = { buddy, prefill -> openSingleChat(buddy.uid, prefill) }
        )
        ImRoute.Reputation -> CampusReputationPage(
            summary = reputation,
            onBack = { pop() },
            onLoad = { viewModel.loadReputation() },
            onOpenPerson = { user ->
                push(ImRoute.Person(user, friends.any { it.uid == user.uid }))
            }
        )
        ImRoute.Bottle -> CampusBottlePage(
            bottles = bottles,
            onBack = { pop() },
            onLoad = { viewModel.loadBottles() },
            onThrow = { text, mood, card, done -> viewModel.throwBottle(text, mood, card, done) },
            onPick = { done -> viewModel.pickBottle(done) },
            onReply = { bid, text, done -> viewModel.replyBottle(bid, text, done) },
            onUnlock = { bid, done -> viewModel.unlockBottle(bid, done) },
            onDiscard = { bid, done -> viewModel.discardBottle(bid, done) },
            onOpenChat = { convId ->
                pop()
                openConversation(convId)
            },
            onAiGenerateCard = { prompt, done -> viewModel.generatePostCard(prompt, done) }
        )
        ImRoute.StudyRoom -> CampusStudyRoomPage(
            status = studyStatus,
            onBack = { pop() },
            onLoad = { viewModel.loadStudyStatus() },
            onStart = { zone, goal, min -> viewModel.startStudy(zone, goal, min) },
            onFinish = { completedMin -> viewModel.finishStudy(completedMin) },
            onShareCard = { card, summaryText ->
                push(
                    ImRoute.Composer(
                        title = "晒专注战报",
                        hint = "记录今天的自习打卡心得…",
                        initialTag = "专注自习",
                        initialText = summaryText,
                        initialCard = card
                    )
                )
            }
        )
        else -> return false
    }
    return true
}
