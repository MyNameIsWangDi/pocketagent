package com.pocketagent.app.ui.aura

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.pocketagent.app.ui.theme.PocketMotion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.util.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialAccount
import com.pocketagent.app.data.social.SocialDraft
import com.pocketagent.app.data.social.SocialFollowStats
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialFriendSuggestion
import com.pocketagent.app.data.social.SocialHotSummary
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialStory
import com.pocketagent.app.data.social.SocialVisitor
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.VideoPosterCache
import com.pocketagent.app.ui.components.imBadgeText
import com.pocketagent.app.ui.components.imListTime
import com.pocketagent.app.ui.screens.im.ImChoiceDialog
import com.pocketagent.app.ui.screens.im.ImDialogChoice
import com.pocketagent.app.ui.screens.im.ImDropdownMenu
import com.pocketagent.app.ui.screens.im.ImRoute
import com.pocketagent.app.ui.screens.im.SocialPostImageGrid
import com.pocketagent.app.ui.screens.im.SocialMediaImage
import com.pocketagent.app.ui.screens.im.SocialMediaVideo
import com.pocketagent.app.ui.screens.im.SocialPostContent
import com.pocketagent.app.ui.screens.im.SquareColors
import com.pocketagent.app.ui.screens.im.StoryViewerDialog
import com.pocketagent.app.ui.screens.im.rememberMediaUrl
import com.pocketagent.app.ui.screens.im.squareTime
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf

/**
 * 全新 AURA 主框架：4 个核心页面（消息 / 广场 / 探索 / 我的）+ 悬浮胶囊底栏 + 独立 Living AI 星核球。
 */
@Composable
fun AuraHomeScaffold(
    me: SocialProfile?,
    conversations: List<SocialConversation>,
    friends: List<SocialProfile>,
    friendSuggestions: List<SocialFriendSuggestion>,
    requests: List<SocialFriendRequest>,
    stories: List<SocialStory>,
    posts: List<SocialPost>,
    hotSummary: SocialHotSummary,
    notifyUnread: Int,
    unreadTotal: Int,
    favoriteCount: Int,
    favoritePosts: List<SocialPost>,
    likedPosts: List<SocialPost>,
    drafts: List<SocialDraft>,
    visitors: List<SocialVisitor>,
    accounts: List<SocialAccount>,
    loading: Boolean,
    loadError: String? = null,
    onRetryLoad: () -> Unit = {},
    chatDrafts: Map<String, String>,
    selectedChatId: String?,
    feedHasMore: Boolean,
    feedLoadingMore: Boolean,
    feedRefreshing: Boolean,
    onBack: (() -> Unit)?,
    onOpenChat: (String) -> Unit,
    onOpenSingleChat: (uid: String, initialInput: String) -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenMuseChat: () -> Unit = onOpenAiChat,
    onOpenCompanion: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenMiniApp: (Long) -> Unit,
    onOpenMiniApps: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onOpenDiscoverLabel: (String) -> Unit,
    onToggleConvFlag: (String, String) -> Unit,
    onPublishStory: (String, String, String) -> Unit,
    onReactStory: (String, String) -> Unit,
    onReplyStory: (SocialStory) -> Unit,
    onLikePost: (SocialPost) -> Unit,
    onSharePost: (SocialPost) -> Unit,
    onDeletePost: (SocialPost) -> Unit,
    onFeedbackPost: (SocialPost, String) -> Unit,
    onToggleActivityJoin: (SocialPost) -> Unit,
    onCreateActivityGroup: (SocialPost) -> Unit,
    onModuleAction: (SocialPost, String, String) -> Unit,
    onContactAuthor: (String, String, String?) -> Unit,
    onSummarizeCourse: (String) -> Unit,
    onAskFoodAi: (String) -> Unit,
    onToggleFavorite: (SocialPost) -> Unit,
    onRefreshFeed: (Boolean, Boolean) -> Unit,
    onLoadMoreFeed: () -> Unit,
    onSearchFeed: (
        category: String,
        tag: String,
        keyword: String,
        onlyActive: Boolean,
        sort: String,
        campus: String,
        offset: Int,
        onlyAnonymous: Boolean,
        scope: String,
        hasMedia: Boolean,
        done: (List<SocialPost>, Boolean, Boolean) -> Unit
    ) -> Unit,
    onReportPost: (SocialPost, String) -> Unit,
    onRefreshFriends: () -> Unit,
    onOpenNotifications: () -> Unit,
    onRefreshAll: () -> Unit,
    onCopyId: () -> Unit,
    onLoadMyPosts: ((List<SocialPost>) -> Unit) -> Unit,
    onLoadLiked: () -> Unit,
    onLoadDrafts: () -> Unit,
    onLoadVisitors: () -> Unit,
    onLoadFollowStats: ((SocialFollowStats) -> Unit) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: (String, String, (String?) -> Unit) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onTip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    var auraTab by rememberSaveable { mutableIntStateOf(0) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showProfileStory by remember { mutableStateOf(false) }
    var showCanteen by remember { mutableStateOf(false) }
    var showSidePanel by remember { mutableStateOf(false) }
    var miniProgramRevealed by remember { mutableStateOf(false) }
    // 提到 tab 容器这一层，切 tab 再回来不会滚回顶部。
    val messagesListState = rememberLazyListState()
    var lastFriendRefresh by remember { mutableLongStateOf(0L) }
    var lastFeedRefresh by remember { mutableLongStateOf(0L) }
    val tabStateHolder = rememberSaveableStateHolder()

    BackHandler(enabled = auraTab != 0) { auraTab = 0 }
    BackHandler(enabled = showProfileStory) { showProfileStory = false }

    // 切 tab 只做「数据太旧才补一次」的静默刷新，不要每次都拉：
    // 每次切页都请求会在点击后立刻把列表整批换掉，看起来像卡顿，也白费流量。
    LaunchedEffect(auraTab) {
        if (auraTab != 0) miniProgramRevealed = false
        // 广场页不允许打开侧栏：切进广场时把已展开的侧栏收起。
        if (auraTab == 2) showSidePanel = false
        val now = System.currentTimeMillis()
        if (auraTab == 0 || auraTab == 1) {
            if (now - lastFriendRefresh > 5 * 60_000L) {
                lastFriendRefresh = now
                onRefreshFriends()
            }
        }
        if (auraTab == 2) {
            if (now - lastFeedRefresh > 5 * 60_000L) {
                lastFeedRefresh = now
                onRefreshFeed(false, false)
            }
        }
    }

    // 左侧推入式侧栏：整块主页跟着手指右移，面板从左边被推出来。
    AuraLeftPushDrawer(
        open = showSidePanel,
        onOpenChange = { showSidePanel = it },
        modifier = modifier,
        // 广场页有横向翻页，禁用整页右滑开栏，避免和翻页抢手势；
        // 同时隐藏左边缘拖拽带和把手，广场页完全不能打开侧栏。
        contentDragEnabled = auraTab != 2 || showSidePanel,
        edgeDragEnabled = auraTab != 2,
        panel = { closePanel ->
            AuraSidePanel(
                me = me,
                friendCount = friends.size,
                favoriteCount = favoriteCount,
                visitorCount = visitors.size,
                unreadTotal = unreadTotal,
                onClose = closePanel,
                onOpenRoute = onOpenRoute,
                onOpenCanteen = { showCanteen = true },
                onOpenScan = onOpenScan,
                onOpenAiChat = onOpenAiChat
            )
        }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(aura.bg)
    ) {
        AuraPageGlow(Modifier.matchParentSize())
        // 切换 tab 不做整页淡入淡出：消息列表和广场 feed 都是重页面，
        // AnimatedContent 会让两页同帧参与布局与绘制，中间还要插值 alpha，
        // 一帧顶三帧，点击手感就是「卡一下」。直接换页，只保留底栏滑块动画。
        Box(Modifier.fillMaxSize()) {
            val target = auraTab
            tabStateHolder.SaveableStateProvider(target) {
            when (target) {
                2 -> AuraSquarePane(
                    me = me,
                    posts = posts,
                    hotSummary = hotSummary,
                    notifyUnread = notifyUnread,
                    feedHasMore = feedHasMore,
                    feedLoadingMore = feedLoadingMore,
                    loading = loading,
                    refreshing = feedRefreshing,
                    onOpenPost = { onOpenRoute(ImRoute.PostDetail(it)) },
                    onOpenPerson = { author ->
                        if (author.uid.isNotBlank()) {
                            onOpenRoute(ImRoute.Person(author, friends.any { it.uid == author.uid }))
                        }
                    },
                    onCompose = { visibility ->
                        onOpenRoute(
                            ImRoute.Composer(
                                "发帖",
                                if (visibility == "public") {
                                    "发到公共广场，所有学校的同学都能看到…"
                                } else {
                                    "发到本校广场，只有同校同学能看到…"
                                },
                                initialVisibility = visibility
                            )
                        )
                    },
                    onEdit = { onOpenRoute(ImRoute.Composer("编辑帖子", "修改这条动态…", it)) },
                    onOpenNotifications = onOpenNotifications,
                    onLike = onLikePost,
                    onShareToChat = onSharePost,
                    onDelete = onDeletePost,
                    onFeedback = onFeedbackPost,
                    onClickTag = { tag, scope -> onOpenRoute(ImRoute.Topic(tag, scope)) },
                    onToggleActivityJoin = onToggleActivityJoin,
                    onCreateActivityGroup = onCreateActivityGroup,
                    onModuleAction = onModuleAction,
                    onContactAuthor = onContactAuthor,
                    onSummarizeCourse = onSummarizeCourse,
                    onAskFoodAi = onAskFoodAi,
                    onToggleFavorite = onToggleFavorite,
                    onRefresh = { onRefreshFeed(true, true) },
                    onLoadMore = onLoadMoreFeed,
                    onSearchFeed = onSearchFeed,
                    onReportPost = onReportPost,
                    onOpenSchool = { onOpenRoute(ImRoute.SchoolBind) },
                    onOpenMarketOrders = { onOpenRoute(ImRoute.MarketOrders) },
                    onOpenDiscoverLabel = onOpenDiscoverLabel,
                    discoverContent = {
                        AuraDiscoverPane(
                            onOpenDiscoverLabel = onOpenDiscoverLabel,
                   onOpenOrb = { showAiSheet = true },
                   onOpenMyProfile = {
                       val self = me
                       if (self != null) onOpenRoute(ImRoute.Person(self, false))
                       else onTip("请先登录")
                   }
                        )
                    },
                    onTip = onTip
                )

                3 -> {
                    AuraProfilePane(
                    me = me,
                    friendCount = friends.size,
                    notifyUnread = notifyUnread,
                    favoriteCount = favoriteCount,
                    stories = stories,
                    favoritePosts = favoritePosts,
                    likedPosts = likedPosts,
                    drafts = drafts,
                    visitors = visitors,
                    accounts = accounts,
                    onLoadMyPosts = onLoadMyPosts,
                    onLoadLiked = onLoadLiked,
                    onLoadDrafts = onLoadDrafts,
                    onLoadVisitors = onLoadVisitors,
                    onLoadFollowStats = onLoadFollowStats,
                    onSwitchAccount = onSwitchAccount,
                    onAddAccount = onAddAccount,
                    onRemoveAccount = onRemoveAccount,
                    onOpenContacts = { auraTab = 1 },
                    onOpenRoute = onOpenRoute,
                    onEdit = { onOpenRoute(ImRoute.EditProfile) },
                    onOpenScan = onOpenScan,
                    onOpenMyQr = { onOpenRoute(ImRoute.MyQr) },
                    onOpenCompanion = onOpenCompanion,
                    onOpenAiChat = onOpenAiChat,
                    onOpenBots = onOpenBots,
                    onOpenReputation = { onOpenRoute(ImRoute.Reputation) },
                    onOpenNotifications = onOpenNotifications,
                    onOpenMyPosts = { onOpenRoute(ImRoute.MyPosts) },
                    onOpenCollections = { onOpenRoute(ImRoute.ProfileCollections) },
                    onOpenTools = { onOpenRoute(ImRoute.ProfileTools) },
                    onOpenCountdowns = { onOpenRoute(ImRoute.Countdowns) },
                    onOpenSchedule = { onOpenRoute(ImRoute.Schedule) },
                    onOpenWeekly = { onOpenRoute(ImRoute.WeeklyReport) },
                    onOpenInterests = { onOpenRoute(ImRoute.Interests) },
                    onOpenPrivacy = { onOpenRoute(ImRoute.Privacy) },
                    onOpenSettings = { onOpenRoute(ImRoute.Settings) },
                    onCopyId = onCopyId,
                    onPublishStory = { showProfileStory = true },
                    onReactStory = onReactStory,
                    onReplyStory = onReplyStory
                    )
                }

                0, 1 -> AuraMessagesPane(
                    initialFilterTab = if (target == 1) 3 else 0,
                    contactsMode = target == 1,
                    listState = messagesListState,
                    conversations = conversations,
                    friends = friends,
                    suggestions = friendSuggestions,
                    requestsCount = requests.size,
                    unreadTotal = unreadTotal,
                    loading = loading,
                    loadError = loadError,
                    onRetryLoad = onRetryLoad,
                    onRefresh = if (target == 1) onRefreshFriends else onRefreshAll,
                    chatDrafts = chatDrafts,
                    selectedChatId = selectedChatId,
                    onBack = onBack,
                    onOpenChat = onOpenChat,
                    onOpenSingleChat = onOpenSingleChat,
                    onOpenPerson = { p -> onOpenRoute(ImRoute.Person(p, friends.any { it.uid == p.uid })) },
                    onOpenOmniSearch = { query -> onOpenRoute(ImRoute.OmniSearch(query)) },
                    onOpenCreateGroup = { onOpenRoute(ImRoute.CreateGroup) },
                    onOpenAddFriend = { onOpenRoute(ImRoute.AddFriend()) },
                    onOpenBots = onOpenBots,
                    onOpenScan = onOpenScan,
                    onOpenMiniApp = onOpenMiniApp,
                    onOpenMiniApps = onOpenMiniApps,
                    onOpenRequests = { onOpenRoute(ImRoute.Requests) },
                    onOpenGroupList = { onOpenRoute(ImRoute.GroupList) },
                    onOpenGroupInfo = { id -> onOpenRoute(ImRoute.GroupInfo(id)) },
                    onOpenMyQr = { onOpenRoute(ImRoute.MyQr) },
                    onOpenDiscoverLabel = onOpenDiscoverLabel,
                    onOpenOrb = { showAiSheet = true },
                    onOpenMuseChat = onOpenMuseChat,
                    onToggleConvFlag = onToggleConvFlag,
                    onMiniProgramRevealedChange = { miniProgramRevealed = it }
                )
            }
            }
        }

        AnimatedVisibility(
            visible = !miniProgramRevealed,
            enter = fadeIn(tween(PocketMotion.itemFadeMs)) +
                slideInVertically(tween(PocketMotion.expandMs)) { it },
            exit = fadeOut(tween(PocketMotion.quickMs)) +
                slideOutVertically(tween(PocketMotion.quickMs)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AuraFloatingDock(
                currentTab = auraTab,
                unreadCount = unreadTotal,
                onSelectTab = { auraTab = it }
            )
        }

        if (showAiSheet) {
            AuraAiOrbSheet(
                unreadCount = unreadTotal,
                onDismiss = { showAiSheet = false },
                onOpenAiChat = onOpenAiChat,
                onOpenCompanion = onOpenCompanion,
                onOpenOmniSearch = { onOpenRoute(ImRoute.OmniSearch()) }
            )
        }

        if (showProfileStory) {
            AuraStatusComposer(
                onDismiss = { showProfileStory = false },
                onPublish = { emoji, text, bgKey ->
                    onPublishStory(emoji, text, bgKey)
                    showProfileStory = false
                }
            )
        }

        // 广场「食堂美食」分类进入的食堂页，自带一层返回栈，不占用应用路由。
        if (showCanteen) {
            AuraCanteenHost(onClose = { showCanteen = false })
        }

        // 最后注册，返回键优先收起侧栏。
        BackHandler(enabled = showSidePanel) { showSidePanel = false }
    }
    }
}

/**
 * 顶栏图标按钮：视觉保持 36dp 的 AURA 圆角方块，命中区外扩到 48dp。
 * 360dp 窄屏上直接用 48dp 视觉会抢标题空间，用「大热区 + 小视觉」兼顾手感与密度。
 */
@Composable
internal fun AuraTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
    borderColor: Color? = null,
    iconSize: Dp = 18.dp
) {
    val aura = LocalAuraColors.current
    val glassy = borderColor != null
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .auraSquish(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    if (glassy) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (aura.isDark) 0.10f else 0.46f),
                                aura.liquidGlass
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(background, background))
                    }
                )
                .then(
                    if (glassy) {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (aura.isDark) 0.30f else 0.82f),
                                    borderColor ?: aura.liquidGlassBorder
                                )
                            ),
                            shape = RoundedCornerShape(13.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

internal object StorySeenStore {
    private const val PREF = "aura_story_seen"
    private const val KEY = "seen_ids"

    fun seen(context: android.content.Context): Set<String> =
        context.getSharedPreferences(PREF, 0)
            .getStringSet(KEY, emptySet())
            ?.toSet()
            .orEmpty()

    fun mark(context: android.content.Context, id: String): Set<String> {
        val next = seen(context).toMutableSet().apply { add(id) }
        context.getSharedPreferences(PREF, 0)
            .edit()
            .putStringSet(KEY, next)
            .apply()
        return next
    }
}

// =========================================================================
// 2. 广场（Square）· Bento 留白杂志流 + 8粒子点赞 + 评论后私聊徽章
// =========================================================================
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun AuraSquarePane(
    me: SocialProfile?,
    posts: List<SocialPost>,
    hotSummary: SocialHotSummary,
    notifyUnread: Int,
    feedHasMore: Boolean,
    feedLoadingMore: Boolean,
    loading: Boolean,
    refreshing: Boolean,
    onOpenPost: (SocialPost) -> Unit,
    onOpenPerson: (SocialProfile) -> Unit,
    onCompose: (String) -> Unit,
    onEdit: (SocialPost) -> Unit,
    onOpenNotifications: () -> Unit,
    onLike: (SocialPost) -> Unit,
    onShareToChat: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit,
    onFeedback: (SocialPost, String) -> Unit,
    onClickTag: (String, String) -> Unit,
    onToggleActivityJoin: (SocialPost) -> Unit,
    onCreateActivityGroup: (SocialPost) -> Unit,
    onModuleAction: (SocialPost, String, String) -> Unit,
    onContactAuthor: (String, String, String?) -> Unit,
    onSummarizeCourse: (String) -> Unit,
    onAskFoodAi: (String) -> Unit,
    onToggleFavorite: (SocialPost) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSearchFeed: (
        category: String,
        tag: String,
        keyword: String,
        onlyActive: Boolean,
        sort: String,
        campus: String,
        offset: Int,
        onlyAnonymous: Boolean,
        scope: String,
        hasMedia: Boolean,
        done: (List<SocialPost>, Boolean, Boolean) -> Unit
    ) -> Unit,
    onReportPost: (SocialPost, String) -> Unit,
    onOpenSchool: () -> Unit,
    onOpenMarketOrders: () -> Unit,
    onOpenDiscoverLabel: (String) -> Unit,
    discoverContent: @Composable () -> Unit = {},
    onTip: (String) -> Unit
) {
    val aura = LocalAuraColors.current
    val squareBottomPad = 88.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var category by rememberSaveable { mutableStateOf("全部") }
    // 顶部入口：0 动态 / 1 食堂美食 / 2 精选（图文+视频合并，双视图）/ 3 发现
    var section by rememberSaveable { mutableIntStateOf(0) }
    // 公共广场是独立内容池，单独开一屏，不占 pager 页位。
    var publicSquareOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var sortMode by rememberSaveable { mutableStateOf("recommended") }
    var sortOpen by remember { mutableStateOf(false) }
    // 广场默认「本校」；绑定学校变化时重置：已绑定 = school，未绑定 = public。
    // school / public 是两个独立内容池，公共广场不会聚合各校帖子。
    var squareScope by rememberSaveable {
        mutableStateOf(if (me?.schoolId.isNullOrBlank()) "public" else "school")
    }
    LaunchedEffect(me?.schoolId) {
        squareScope = if (me?.schoolId.isNullOrBlank()) "public" else "school"
    }
    // 图文页搜索栏自己维护输入，点「搜索」或键盘搜索才提交到 query。
    var gridDraft by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) { gridDraft = query }
    val schoolName = me?.schoolName.orEmpty()
    val schoolBound = !me?.schoolId.isNullOrBlank()
    val onlySchool = schoolBound && squareScope == "school"
    // 公共广场对所有登录用户开放；未绑定学校时默认落在公共广场。
    val feedScope = if (squareScope == "public") "public" else "school"
    // 0 = 视频流（默认），1 = 网格
    var featuredView by rememberSaveable { mutableIntStateOf(0) }
    val searchFocus = remember { FocusRequester() }
    var remoteResults by remember { mutableStateOf<List<SocialPost>?>(null) }
    // 记录远端结果属于哪个内容池，切换本校/公共时不能把上一池的结果继续铺出来。
    var remoteScope by remember { mutableStateOf<String?>(null) }
    var remoteHasMore by remember { mutableStateOf(false) }
    var remoteLoadingMore by remember { mutableStateOf(false) }
    var searchingServer by remember { mutableStateOf(false) }
    // 远端筛选失败：保留上一批结果，列表顶部给一条可重试的提示，不再当成"没有结果"。
    var searchFailed by remember { mutableStateOf(false) }
    var remoteLoadMoreFailed by remember { mutableStateOf(false) }
    // 搜索 / 筛选态下的下拉刷新：重新请求服务端结果（本地列表刷新对远端结果没影响）。
    var refreshTick by remember { mutableIntStateOf(0) }
    var searchRefreshing by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<SocialPost?>(null) }
    // 搜索历史（本地存，最多 8 条）。
    val searchContext = LocalContext.current
    val searchPrefs = remember {
        searchContext.getSharedPreferences("square_search", android.content.Context.MODE_PRIVATE)
    }
    var searchHistory by remember {
        mutableStateOf(
            searchPrefs.getString("history", "").orEmpty()
                .split("\n").map { it.trim() }.filter { it.isNotBlank() }.take(8)
        )
    }
    val commitSearch: (String) -> Unit = { raw ->
        val word = raw.trim()
        if (word.isNotBlank()) {
            val next = (listOf(word) + searchHistory.filterNot { it.equals(word, ignoreCase = true) }).take(8)
            searchHistory = next
            searchPrefs.edit().putString("history", next.joinToString("\n")).apply()
        }
    }
    val clearSearchHistory: () -> Unit = {
        searchHistory = emptyList()
        searchPrefs.edit().remove("history").apply()
    }
    val categories = remember(squareScope) {
        if (squareScope == "public") {
            // 公共广场是纯内容池，不挂商品，也不开放交易分类。
            listOf("全部", "校园动态", "求助", "组队", "活动", "学习", "匿名")
        } else {
            listOf("全部", "校园动态", "闲置交易", "求助", "组队", "活动", "学习", "匿名")
        }
    }
    LaunchedEffect(squareScope) {
        if (squareScope == "public" && category == "闲置交易") {
            category = "全部"
            onTip("公共广场不支持商品交易，已切回全部")
        }
    }
    val categoryTools = remember {
        mapOf(
            "闲置交易" to listOf("校园拍卖", "二手教材"),
            "求助" to listOf("悬赏问答"),
            "组队" to listOf("找搭子", "空课搭子", "兴趣房间"),
            "活动" to listOf("百团大战", "Citywalk", "共创接龙"),
            "学习" to listOf("AI 刷题自测"),
            "匿名" to listOf("匿名提问", "情绪树洞", "漂流瓶")
        )
    }
    // 「匿名」不是后端分类，走 onlyAnonymous 过滤；分类与排序只在动态流生效，搜索词对三个内容页都生效。
    val onlyAnonymous = category == "匿名"
    val apiCategory = if (category == "全部" || onlyAnonymous) "" else category
    val feedCategory = if (section == 0) apiCategory else ""
    val feedOnlyAnonymous = section == 0 && onlyAnonymous
    val needsServer = when (section) {
        0 -> category != "全部" || query.isNotBlank() || sortMode != "recommended" ||
            squareScope == "public" || category == "闲置交易"
        // 精选页固定只要有图或有视频的帖子：交给服务端按 hasMedia 过滤，
        // 不再靠客户端过滤，避免翻页时整页被过滤掉、列表出现空洞或假空态。
        2 -> true
        else -> false
    }
    val feedHasMedia = section == 2
    // 请求序号：先发的慢请求后到时不会覆盖更新的结果。
    val requestSeq = remember { intArrayOf(0) }
    LaunchedEffect(section, category, query, sortMode, feedScope, refreshTick) {
        val seq = ++requestSeq[0]
        remoteHasMore = false
        remoteLoadingMore = false
        remoteLoadMoreFailed = false
        if (!needsServer) {
            // 只有回到本地列表时才清空远端结果；切筛选期间保留上一批结果，避免闪全量。
            remoteResults = null
            remoteScope = null
            searchingServer = false
            searchFailed = false
            searchRefreshing = false
            return@LaunchedEffect
        }
        searchingServer = true
        searchFailed = false
        val requestScope = feedScope
        kotlinx.coroutines.delay(250)
        onSearchFeed(
            feedCategory, "", query, false, sortMode, "", 0, feedOnlyAnonymous, feedScope, feedHasMedia
        ) { list, hasMore, failed ->
            if (seq != requestSeq[0]) return@onSearchFeed
            searchingServer = false
            searchRefreshing = false
            if (failed) {
                // 失败不当成"没有结果"：上一批结果留着，顶部给重试入口。
                searchFailed = true
                return@onSearchFeed
            }
            searchFailed = false
            remoteResults = list.distinctBy { it.id }
            remoteScope = requestScope
            remoteHasMore = hasMore
        }
    }
    // 兜底：8 秒内没等到回调也要收环，避免刷新指示器卡住。
    LaunchedEffect(searchRefreshing) {
        if (searchRefreshing) {
            kotlinx.coroutines.delay(8000)
            searchRefreshing = false
        }
    }
    // 远端结果与本地点赞/收藏状态合并，避免搜索后看不到自己刚点的赞。
    val scopedRemoteResults = remember(remoteResults, remoteScope, feedScope) {
        remoteResults.takeIf { remoteScope == feedScope }
    }
    val basePosts = remember(posts, scopedRemoteResults, feedScope, onlySchool, searchingServer) {
        // 远端池（公共广场 / 本校筛选）第一次加载时先走骨架屏，
        // 避免把另一内容池的本地缓存铺出来再瞬间替换。
        if ((feedScope == "public" || onlySchool) && scopedRemoteResults == null && searchingServer) {
            emptyList()
        } else {
            val localById = posts.associateBy { it.id }
            scopedRemoteResults?.map { remote ->
                val local = localById[remote.id] ?: return@map remote
                remote.copy(
                    liked = local.liked,
                    likeCount = local.likeCount,
                    favorited = local.favorited,
                    commentCount = maxOf(local.commentCount, remote.commentCount)
                )
            } ?: posts
        }
    }
    // 服务端已按关键词搜过（还会匹配商品 / 活动 / 求购 / 失物标题），客户端不再二次过滤关键词。
    val serverFiltered = scopedRemoteResults != null
    val visiblePosts = remember(basePosts, category, query, serverFiltered) {
        basePosts.filter { post ->
            (
                category == "全部" ||
                    (onlyAnonymous && post.anonymous) ||
                    post.category == category
                ) &&
                (
                    serverFiltered ||
                        query.isBlank() ||
                        post.text.contains(query, ignoreCase = true) ||
                        post.author.nickName.contains(query, ignoreCase = true) ||
                        post.tags.any { it.contains(query, ignoreCase = true) }
                    )
        }
    }
    // 图文 / 视频流不受动态文字分类限制，只按搜索词过滤，避免切到视频页空屏。
    val mediaBasePosts = remember(basePosts, query, serverFiltered) {
        val q = query.trim()
        if (serverFiltered || q.isBlank()) basePosts
        else basePosts.filter { post ->
            post.text.contains(q, ignoreCase = true) ||
                post.author.nickName.contains(q, ignoreCase = true) ||
                post.tags.any { it.contains(q, ignoreCase = true) }
        }
    }
    val listState = rememberLazyListState()
    val gridListState = rememberLazyListState()
    val videoListState = rememberLazyListState()
    val canteenListState = rememberLazyListState()
    val activeListState = when (section) {
        2 -> if (featuredView == 0) videoListState else gridListState
        1 -> canteenListState
        else -> listState
    }
    val squareHeaderProgress by remember(section, activeListState) {
        derivedStateOf {
            if (section == 3) return@derivedStateOf 0f
            val first = activeListState.firstVisibleItemIndex
            val offset = activeListState.firstVisibleItemScrollOffset
            if (first > 0) 1f else (offset / 88f).coerceIn(0f, 1f)
        }
    }

    val pagerState = rememberPagerState(initialPage = section, pageCount = { 4 })

    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        // 极简顶栏：左侧 4 分区直达 + 右侧高频搜索与通知直达（移除多余汉堡菜单与重复下拉箭头）
        // 精选页内容是沉浸黑底，顶栏和里面的图标文字一起换成黑底配色。
        val mediaTop = section == 2
        // 精选页只有深色主题才是沉浸黑底；浅色主题走普通玻璃顶栏。
        AuraLiquidTopBar(scrollProgress = squareHeaderProgress, dark = mediaTop && aura.isDark) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val density = LocalDensity.current
                // 顶栏入口：动态 / 公共广场 / 食堂美食 / 精选 / 发现。
                // 公共广场是独立内容池，点它打开独立页面，不占 pager 页位（页号 -1）。
                val tabItems = remember {
                    listOf(
                        "动态" to 0,
                        "公共广场" to -1,
                        "食堂美食" to 1,
                        "精选" to 2,
                        "发现" to 3
                    )
                }
                // pager 页号 → 顶栏槽位：顶栏顺序与页序不同，指示条要按槽位插值。
                val slotOfPage = remember { intArrayOf(0, 2, 3, 4) }
                // 用可观察数组记录每个 tab 中心点，否则首帧指示条读不到位置会停在最左。
                val tabCenters = remember { mutableStateOf(FloatArray(tabItems.size)) }
                val tabScroll = rememberScrollState()
                val indicatorWidth = 20.dp
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.horizontalScroll(tabScroll),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabItems.forEachIndexed { slot, item ->
                            val label = item.first
                            val page = item.second
                            val selected = if (page < 0) publicSquareOpen else section == page
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(AuraRadius.micro))
                                    .auraSquish(pressedScale = 0.94f) {
                                        if (page < 0) {
                                            publicSquareOpen = true
                                        } else {
                                            section = page
                                        }
                                    }
                                    .onGloballyPositioned { coordinates ->
                                        val center = coordinates.positionInParent().x +
                                            coordinates.size.width / 2f
                                        val centers = tabCenters.value
                                        if (centers[slot] != center) {
                                            val updated = centers.copyOf()
                                            updated[slot] = center
                                            tabCenters.value = updated
                                        }
                                    }
                                    .padding(horizontal = 10.dp)
                            ) {
                                // 加粗文字隐形占位：选中时字重变化不再改变 tab 宽度，
                                // 指示条目标位置不会在重排后再抖一次。
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = Color.Transparent,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = label,
                                        color = when {
                                            !mediaTop -> if (selected) aura.text else aura.sub
                                            selected -> MediaText
                                            else -> MediaSub
                                        },
                                        fontSize = 16.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Spacer(Modifier.size(width = indicatorWidth, height = 3.dp))
                            }
                        }
                    }
                    // 选中项自动滚进可视区（顶栏可横向滑动）。
                    LaunchedEffect(section, publicSquareOpen) {
                        val slot = if (publicSquareOpen) 1 else {
                            slotOfPage.getOrNull(section) ?: 0
                        }
                        val centers = tabCenters.value
                        if (slot in centers.indices) {
                            val viewport = tabScroll.viewportSize.toFloat()
                            if (viewport > 0f) {
                                val target = (centers[slot] - viewport / 2f)
                                    .coerceIn(0f, tabScroll.maxValue.toFloat())
                                tabScroll.animateScrollTo(target.toInt())
                            }
                        }
                    }
                    val halfWidthPx = with(density) { (indicatorWidth / 2).toPx() }
                    val lastPage = 3
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            // 直接按 pager 的滚动进度在相邻 tab 中心点之间插值：
                            // 不再叠加弹簧动画，点击和左右滑动都跟手，没有滞后。
                            .offset {
                                val centers = tabCenters.value
                                val progress = (pagerState.currentPage +
                                    pagerState.currentPageOffsetFraction)
                                    .coerceIn(0f, lastPage.toFloat())
                                val fromPage = progress.toInt().coerceIn(0, lastPage)
                                val toPage = (fromPage + 1).coerceAtMost(lastPage)
                                val from = centers[slotOfPage[fromPage]]
                                val to = centers[slotOfPage[toPage]]
                                val x = from + (to - from) * (progress - fromPage)
                                IntOffset((x - halfWidthPx).roundToInt(), 0)
                            }
                            .width(indicatorWidth)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(aura.brand)
                    )
                }

                // 搜索按钮（图文页自带搜索栏、发现页无内容可搜，都隐藏）
                if (section == 0) {
                    AuraTopIconButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = "搜索广场",
                        background = if (searchOpen) aura.brandSoft else aura.soft,
                        tint = if (searchOpen) aura.brandInk else aura.text,
                        borderColor = aura.border,
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) query = ""
                        }
                    )
                }

                // 互动通知直达按钮 + 精准红点
                Box(contentAlignment = Alignment.Center) {
                    AuraTopIconButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "互动提醒",
                        background = if (mediaTop) MediaCardBg else aura.soft,
                        tint = if (mediaTop) MediaText else aura.text,
                        borderColor = if (mediaTop) null else aura.border,
                        onClick = onOpenNotifications
                    )
                    if (notifyUnread > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(aura.coral)
                                .border(1.5.dp, if (mediaTop) MediaTabBg else aura.bg, CircleShape)
                        )
                    }
                }
            }
            LaunchedEffect(searchOpen) {
                if (searchOpen) {
                    kotlinx.coroutines.delay(80)
                    runCatching { searchFocus.requestFocus() }
                }
            }
            // 搜索框按需展开
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
            if ((searchOpen || query.isNotBlank()) && section == 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        tint = aura.sub,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isBlank()) {
                            Text("搜索帖子、同学、话题标签", color = aura.sub, fontSize = 13.sp)
                        }
                        androidx.compose.foundation.text.BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(aura.brand),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = aura.text,
                                fontSize = 13.sp
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { commitSearch(query) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocus)
                        )
                    }
                    if (searchingServer) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = aura.brand
                        )
                    } else if (query.isNotBlank()) {
                        Text(
                            text = "清除",
                            color = aura.brandInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .auraSquish { query = "" }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        )
                    }
                }
                // 输入框为空时给搜索历史和热门话题，点一下直接搜。
                if (searchOpen && query.isBlank()) {
                    SquareSearchSuggestRow(
                        history = searchHistory,
                        hotTags = hotSummary.tags.map { it.tag }.filter { it.isNotBlank() },
                        dark = false,
                        onPick = { word ->
                            query = word
                            commitSearch(word)
                        },
                        onClearHistory = clearSearchHistory,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                }
            }
            }
        }

        LaunchedEffect(section) {
            if (pagerState.settledPage != section) {
                pagerState.animateScrollToPage(section)
            }
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }.collect { page ->
                if (section != page) section = page
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1
        ) { currentSection ->
        val pageListState = when (currentSection) {
            2 -> if (featuredView == 0) videoListState else gridListState
            1 -> canteenListState
            else -> listState
        }
        Column(modifier = Modifier.fillMaxSize()) {
        if (currentSection == 0 || currentSection == 2) {
        val loadMoreAction: () -> Unit = {
            if (needsServer) {
                if (!remoteLoadingMore) {
                    remoteLoadingMore = true
                    remoteLoadMoreFailed = false
                    // 记住发起时的请求序号：加载期间如果筛选条件变了（主搜索重新发过请求），
                    // 这批旧分页结果不能再追加进来，否则会混入上一组筛选的帖子并覆盖 hasMore。
                    val seq = requestSeq[0]
                    onSearchFeed(
                        feedCategory, "", query, false, sortMode, "",
                        scopedRemoteResults?.size ?: 0, feedOnlyAnonymous,
                        feedScope, feedHasMedia
                    ) { list, more, failed ->
                        if (seq != requestSeq[0]) return@onSearchFeed
                        remoteLoadingMore = false
                        if (failed) {
                            // 加载更多失败：保留重试入口，不直接显示"没有更多了"。
                            remoteLoadMoreFailed = true
                            return@onSearchFeed
                        }
                        remoteResults = (scopedRemoteResults.orEmpty() + list).distinctBy { it.id }
                        remoteScope = feedScope
                        remoteHasMore = more
                    }
                }
            } else {
                // 自动加载与底部按钮共用一个入口：加载中不再重复触发。
                if (!feedLoadingMore) onLoadMore()
            }
        }

        AuraAutoLoadMore(
            listState = pageListState,
            enabled = if (needsServer) remoteHasMore else feedHasMore,
            loading = if (needsServer) remoteLoadingMore else feedLoadingMore,
            onLoadMore = loadMoreAction
        )

        AuraFollowPullRefresh(
            isRefreshing = if (needsServer) searchRefreshing else refreshing,
            onRefresh = {
                if (needsServer) {
                    // 搜索 / 筛选态：重新请求服务端结果；只刷本地列表对远端结果没影响。
                    searchRefreshing = true
                    refreshTick++
                } else {
                    onRefresh()
                }
            },
            listState = pageListState,
            modifier = Modifier.weight(1f),
            indicatorBg = if (currentSection == 0) aura.bg else MediaTabBg
        ) {
        LazyColumn(
            state = pageListState,
            modifier = Modifier
                .fillMaxSize()
                .background(if (currentSection == 0) Color.Transparent else MediaTabBg),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = squareBottomPad + 64.dp
            ),
            verticalArrangement = Arrangement.spacedBy(
                if (currentSection == 2) 4.dp else 6.dp
            )
        ) {
            // 远端筛选进行中：顶部细进度条；列表保留上一批结果，不再闪回全量。
            if (searchingServer) {
                item(key = "square_searching") {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = aura.brand,
                        trackColor = Color.Transparent
                    )
                }
            }

            // 远端筛选失败：不当成"没有结果"，给一条可重试的提示。
            if (searchFailed) {
                item(key = "square_search_failed") {
                    SquareErrorRow(
                        dark = currentSection == 2,
                        onRetry = { refreshTick++ },
                        modifier = Modifier.padding(horizontal = if (currentSection == 2) 8.dp else 16.dp)
                    )
                }
            }

            // 仅「动态」页展示分类与排序吸顶条，实底色 + 细分割线，滚动时内容不透视。
            if (currentSection == 0) {
                stickyHeader(key = "square_sticky_nav") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(aura.bg)
                    ) {
                        AuraSquareCategoryRow(
                            categories = categories,
                            category = category,
                            sortMode = sortMode,
                            sortOpen = sortOpen,
                            onOpenSort = { sortOpen = true },
                            onDismissSort = { sortOpen = false },
                            onSelectSort = {
                                sortMode = it
                                sortOpen = false
                            },
                            onSelectCategory = { picked ->
                                category = picked
                            },
                            scope = squareScope,
                            schoolBound = schoolBound,
                            schoolName = schoolName,
                            onSelectScope = { target ->
                                if (target == "school" && !schoolBound) {
                                    onOpenSchool()
                                } else {
                                    squareScope = target
                                }
                                sortOpen = false
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            // 本校 / 公共广场已提到顶栏，这里不再内嵌范围条。
                            showScopeRow = false
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(aura.border)
                        )
                    }
                }

                // 学校条放在吸顶条之外：切分类时吸顶高度不变，列表不会跳动。
                if (category == "闲置交易" && squareScope == "school") {
                    item(key = "square_market_school") {
                        MarketSchoolBar(
                            me = me,
                            onOpenSchool = onOpenSchool,
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 4.dp
                            )
                        )
                    }
                }

                // 分类相关玩法：单行轻量链接条
                val tools = categoryTools[category].orEmpty()
                if (tools.isNotEmpty()) {
                    item(key = "square_tools|$category") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "快捷玩法",
                                color = aura.sub,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            tools.forEach { label ->
                                Text(
                                    text = "$label ›",
                                    color = aura.brandInk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(aura.brandSoft)
                                        .auraSquish(pressedScale = 0.95f) { onOpenDiscoverLabel(label) }
                                        .padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                            if (category == "闲置交易") {
                                Text(
                                    text = "我的交易 ›",
                                    color = aura.brandInk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(aura.card)
                                        .border(1.dp, aura.border, CircleShape)
                                        .auraSquish(pressedScale = 0.95f) { onOpenMarketOrders() }
                                        .padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 全部流顶部紧凑热议条（无厚重卡片边框）
                if (category == "全部" && query.isBlank() && hotSummary.tags.isNotEmpty()) {
                    item(key = "square_hot_topics") {
                        AuraHotTopicsBanner(
                            tags = hotSummary.tags.map { it.tag },
                            onClickTag = { tag -> onClickTag(tag, squareScope) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            if (currentSection == 2) {
                // 精选：同一份带图/带视频的帖子，两种视图（视频流 / 网格）。
                item(key = "featured_search_bar") {
                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                        SquareGridSearchBar(
                            query = gridDraft,
                            onQueryChange = { gridDraft = it },
                            onSubmit = {
                                query = gridDraft
                                commitSearch(gridDraft)
                            },
                            placeholder = "搜索精选内容"
                        )
                        if (query.isBlank()) {
                            Spacer(Modifier.height(8.dp))
                            SquareSearchSuggestRow(
                                history = searchHistory,
                                hotTags = hotSummary.tags.map { it.tag }.filter { it.isNotBlank() },
                                dark = aura.isDark,
                                onPick = { word ->
                                    gridDraft = word
                                    query = word
                                    commitSearch(word)
                                },
                                onClearHistory = clearSearchHistory
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("视频流", "网格").forEachIndexed { index, label ->
                                val selected = featuredView == index
                                Text(
                                    text = label,
                                    color = if (selected) MediaText else MediaSub,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) MediaCardBg else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (selected) Color.Transparent else MediaSub.copy(alpha = 0.35f),
                                            CircleShape
                                        )
                                        .clickable { featuredView = index }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                val featuredPosts = mediaBasePosts.filter { it.images.isNotEmpty() || it.videos.isNotEmpty() }
                if ((loading || searchingServer) && featuredPosts.isEmpty()) {
                    item(key = "featured_skeleton") {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            AuraPostSkeleton(rows = 2, dark = aura.isDark)
                        }
                    }
                } else if (featuredPosts.isEmpty() && !searchFailed) {
                    item(key = "featured_empty") {
                        val searching = query.isNotBlank()
                        AuraSquareEmptyCard(
                            title = if (searching) "没有找到相关精选" else "还没有精选动态",
                            subtitle = if (searching) {
                                "换个关键词再试试"
                            } else {
                                "发布带图或视频的动态，就会出现在这里"
                            },
                            primaryText = "发布动态",
                            dark = aura.isDark,
                            onPrimary = { onCompose(feedScope) },
                            secondaryText = if (searching) "清除筛选" else "刷新",
                            onSecondary = {
                                if (searching) {
                                    query = ""
                                    gridDraft = ""
                                } else {
                                    // 精选页走服务端过滤：重新请求，而不是只刷本地列表。
                                    searchRefreshing = true
                                    refreshTick++
                                }
                            }
                        )
                    }
                } else if (featuredView == 0) {
                    val hero = featuredPosts.firstOrNull()
                    if (hero != null) {
                        item(key = "featured_hero|" + hero.id) {
                            // 离开本页时销毁播放器，避免相邻页保活期间继续后台播放。
                            // 用 currentPage 而不是 settledPage：翻页中途就切换，不会等页面停稳后再重建一次，
                            // 否则正在播放的视频会在停稳瞬间被打断重播。
                            key(pagerState.currentPage == currentSection) {
                                AuraVideoHeroCard(
                                    post = hero,
                                    highlight = query,
                                    onOpen = { onOpenPost(hero) },
                                    onOpenPerson = {
                                        if (hero.anonymous) Unit else onOpenPerson(hero.author)
                                    },
                                    onLike = { onLike(hero) },
                                    onFeedback = { act -> onFeedback(hero, act) },
                                    onReport = { reportTarget = hero }
                                )
                            }
                        }
                    }
                    val rest = featuredPosts.drop(1).chunked(2)
                    items(rest, key = { row -> "featured_stream|" + row.joinToString("|") { it.id } }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            row.forEach { post ->
                                AuraVideoSmallCard(
                                    post = post,
                                    modifier = Modifier.weight(1f),
                                    highlight = query,
                                    onOpen = { onOpenPost(post) },
                                    onOpenPerson = { if (!post.anonymous) onOpenPerson(post.author) },
                                    onLike = { onLike(post) },
                                    onFeedback = { act -> onFeedback(post, act) },
                                    onReport = { reportTarget = post }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    val rows = featuredPosts.chunked(2)
                    items(rows, key = { row -> "featured_grid|" + row.joinToString("|") { it.id } }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            row.forEach { post ->
                                AuraGridPostCell(
                                    post = post,
                                    modifier = Modifier.weight(1f),
                                    highlight = query,
                                    onOpen = { onOpenPost(post) },
                                    onOpenPerson = { if (!post.anonymous) onOpenPerson(post.author) },
                                    onLike = { onLike(post) },
                                    onFeedback = { act -> onFeedback(post, act) },
                                    onReport = { reportTarget = post }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // 动态单列信息流
                if ((loading || searchingServer) && visiblePosts.isEmpty()) {
                    item(key = "feed_skeleton") {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            AuraPostSkeleton(rows = 3)
                        }
                    }
                } else if (visiblePosts.isEmpty() && !searchFailed) {
                    item(key = "empty_posts") {
                        // 分类 / 关键词 / 排序才算「筛选」；本校范围是默认态，不算筛选。
                        val filtering = category != "全部" || query.isNotBlank() ||
                            sortMode != "recommended"
                        val emptyInCampus = onlySchool && !filtering
                        val emptyInPublic = squareScope == "public" && !filtering
                        AuraSquareEmptyCard(
                            title = when {
                                filtering -> "没有找到相关帖子"
                                emptyInCampus -> "本校还没有动态"
                                emptyInPublic -> "公共广场还空着"
                                else -> "广场暂时空空的"
                            },
                            subtitle = when {
                                filtering -> "换个分类或关键词试试，也可以清除筛选看全部动态"
                                emptyInCampus -> "这里的帖子只有同校同学能看到，也可以去公共广场看看"
                                emptyInPublic -> "公共广场是所有学校共用的独立内容池，发一条动态打个样"
                                else -> "发布一条动态或下拉刷新看看大家在聊什么"
                            },
                            primaryText = if (emptyInPublic) "发到公共广场" else "发布动态",
                            onPrimary = { onCompose(if (emptyInPublic) "public" else feedScope) },
                            secondaryText = when {
                                filtering -> "清除筛选"
                                emptyInCampus -> "去公共广场"
                                else -> "刷新动态"
                            },
                            onSecondary = {
                                when {
                                    filtering -> {
                                        category = "全部"
                                        query = ""
                                        sortMode = "recommended"
                                    }
                                    emptyInCampus -> publicSquareOpen = true
                                    else -> onRefresh()
                                }
                            }
                        )
                    }
                } else {
                    items(visiblePosts, key = { post -> post.id }) { post ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        ) {
                            AuraPostCard(
                                post = post,
                                selfUid = me?.uid.orEmpty(),
                                highlight = query,
                                onOpen = { onOpenPost(post) },
                                onOpenPerson = { if (!post.anonymous) onOpenPerson(post.author) },
                                onLike = { onLike(post) },
                                onComment = { onOpenPost(post) },
                                onShareToChat = { onShareToChat(post) },
                                onEdit = { onEdit(post) },
                                onDelete = { onDelete(post) },
                                onFeedback = { act -> onFeedback(post, act) },
                                onReport = { reportTarget = post },
                                onClickTag = { tag -> onClickTag(tag, squareScope) },
                                onToggleActivityJoin = { onToggleActivityJoin(post) },
                                onCreateActivityGroup = { onCreateActivityGroup(post) },
                                onModuleAction = { m, op -> onModuleAction(post, m, op) },
                                onContactAuthor = { msg ->
                                    if (post.commentToChat && !post.mine && post.author.uid != me?.uid && !post.commentedByMe) {
                                        onTip("该帖开启了「评论后私聊」，请先发表评论即可解锁")
                                        onOpenPost(post)
                                    } else {
                                        onContactAuthor(post.author.uid, msg, post.id)
                                    }
                                },
                                onSummarizeCourse = onSummarizeCourse,
                                onAskFoodAi = onAskFoodAi,
                                onToggleFavorite = { onToggleFavorite(post) }
                            )
                        }
                    }
                }
            }

            val showFooter = when (currentSection) {
                1 -> mediaBasePosts.any { it.images.isNotEmpty() || it.videos.isNotEmpty() }
                else -> visiblePosts.isNotEmpty()
            }
            if (showFooter) {
                item(key = "feed_footer_$currentSection") {
                    val footerLoading = if (needsServer) remoteLoadingMore else feedLoadingMore
                    val footerHasMore = if (needsServer) remoteHasMore else feedHasMore
                    if (currentSection == 0) {
                        AuraListFooter(
                            loading = footerLoading,
                            hasMore = footerHasMore,
                            onLoadMore = loadMoreAction,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else {
                        // 精选页深浅主题共用同一套文字令牌，颜色随主题走。
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = remoteLoadMoreFailed) { loadMoreAction() }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    footerLoading -> "加载中…"
                                    remoteLoadMoreFailed -> "加载失败，点击重试"
                                    footerHasMore -> "上滑加载更多"
                                    else -> "没有更多了"
                                },
                                color = MediaSub,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
        }
        } else {
            if (currentSection == 1) {
                AuraCanteenHost(
                    onClose = { section = 0 },
                    embedded = true,
                    backEnabled = pagerState.currentPage == currentSection,
                    bottomPadding = squareBottomPad + 32.dp,
                    listState = canteenListState
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    discoverContent()
                }
            }
        }
        }
        }
    }

        // 发帖主操作：仅在内容流分区展示，发现页自动隐藏避免遮挡玩法卡片。
        AnimatedVisibility(
            visible = section == 0 || section == 2,
            enter = fadeIn(tween(PocketMotion.itemFadeMs)),
            exit = fadeOut(tween(PocketMotion.quickMs)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = squareBottomPad)
        ) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(aura.brand)
                    .auraSquish(pressedScale = 0.94f) { onCompose(feedScope) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (aura.isDark) aura.bubbleOutText else Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "发帖",
                    color = if (aura.isDark) aura.bubbleOutText else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 公共广场独立页：盖在主界面上，自带顶栏、分类条与独立滚动位置。
        if (publicSquareOpen) {
            AuraPublicSquareScreen(
                me = me,
                onBack = { publicSquareOpen = false },
                onSearchFeed = onSearchFeed,
                onOpenPost = onOpenPost,
                onOpenPerson = onOpenPerson,
                onLike = onLike,
                onShareToChat = onShareToChat,
                onEdit = onEdit,
                onDelete = onDelete,
                onFeedback = onFeedback,
                onRequestReport = { reportTarget = it },
                onClickTag = { tag -> onClickTag(tag, "public") },
                onToggleActivityJoin = onToggleActivityJoin,
                onCreateActivityGroup = onCreateActivityGroup,
                onModuleAction = onModuleAction,
                onContactAuthor = onContactAuthor,
                onSummarizeCourse = onSummarizeCourse,
                onAskFoodAi = onAskFoodAi,
                onToggleFavorite = onToggleFavorite,
                onCompose = { onCompose("public") },
                onTip = onTip
            )
        }

        // 举报弹窗：动态卡和精选卡片共用，提交后进人工审核队列。
        reportTarget?.let { target ->
            val reasons = listOf("垃圾广告", "色情低俗", "人身攻击", "诈骗信息", "其他")
            ImChoiceDialog(
                title = "举报帖子",
                subtitle = "请选择举报原因，提交后会进入人工审核",
                options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
                onSelect = { index ->
                    reportTarget = null
                    onReportPost(target, reasons[index])
                },
                onDismiss = { reportTarget = null }
            )
        }
}
}
