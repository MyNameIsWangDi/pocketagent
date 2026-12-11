package com.pocketagent.app.ui.aura

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile

/**
 * 公共广场：所有学校共用的独立内容池，独立成屏、独立分页与滚动位置。
 * 与「动态」页（本校池）互不干扰：各自持有请求结果，滑动不会串数据。
 */
@Composable
internal fun AuraPublicSquareScreen(
    me: SocialProfile?,
    onBack: () -> Unit,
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
    onOpenPost: (SocialPost) -> Unit,
    onOpenPerson: (SocialProfile) -> Unit,
    onLike: (SocialPost) -> Unit,
    onShareToChat: (SocialPost) -> Unit,
    onEdit: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit,
    onFeedback: (SocialPost, String) -> Unit,
    onRequestReport: (SocialPost) -> Unit,
    onClickTag: (String) -> Unit,
    onToggleActivityJoin: (SocialPost) -> Unit,
    onCreateActivityGroup: (SocialPost) -> Unit,
    onModuleAction: (SocialPost, String, String) -> Unit,
    onContactAuthor: (String, String, String?) -> Unit,
    onSummarizeCourse: (String) -> Unit,
    onAskFoodAi: (String) -> Unit,
    onToggleFavorite: (SocialPost) -> Unit,
    onCompose: () -> Unit,
    onTip: (String) -> Unit
) {
    val aura = LocalAuraColors.current
    BackHandler { onBack() }

    var category by rememberSaveable { mutableStateOf("全部") }
    var sortMode by rememberSaveable { mutableStateOf("recommended") }
    var sortOpen by rememberSaveable { mutableStateOf(false) }
    val categories = remember { listOf("全部", "校园动态", "求助", "组队", "活动", "学习", "匿名") }

    var posts by remember { mutableStateOf<List<SocialPost>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadMoreFailed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    // 请求序号：先发的慢请求后到时不能覆盖更新的结果。
    val requestSeq = remember { intArrayOf(0) }

    val onlyAnonymous = category == "匿名"
    val apiCategory = if (category == "全部" || onlyAnonymous) "" else category

    LaunchedEffect(category, sortMode, refreshTick) {
        val seq = ++requestSeq[0]
        loading = posts.isEmpty()
        failed = false
        loadMoreFailed = false
        onSearchFeed(
            apiCategory, "", "", false, sortMode, "", 0, onlyAnonymous, "public", false
        ) { list, more, bad ->
            if (seq != requestSeq[0]) return@onSearchFeed
            loading = false
            refreshing = false
            if (bad) {
                failed = true
            } else {
                posts = list
                hasMore = more
            }
        }
    }

    val loadMore: () -> Unit = {
        if (!loadingMore && hasMore) {
            loadingMore = true
            loadMoreFailed = false
            val seq = requestSeq[0]
            onSearchFeed(
                apiCategory, "", "", false, sortMode, "", posts.size, onlyAnonymous, "public", false
            ) { list, more, bad ->
                if (seq != requestSeq[0]) return@onSearchFeed
                loadingMore = false
                if (bad) {
                    loadMoreFailed = true
                } else {
                    posts = (posts + list).distinctBy { it.id }
                    hasMore = more
                }
            }
        }
    }

    AuraAutoLoadMore(
        listState = listState,
        enabled = hasMore && !loading,
        loading = loadingMore,
        onLoadMore = loadMore
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(aura.bg)
            .statusBarsPadding()
    ) {
        // 顶栏：返回 + 标题 + 发帖
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(aura.soft)
                    .auraSquish(pressedScale = 0.92f) { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = aura.text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "公共广场",
                    color = aura.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "所有学校可见 · 独立内容池",
                    color = aura.sub,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(aura.brandSoft)
                    .auraSquish(pressedScale = 0.92f) { onCompose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "发到公共广场",
                    tint = aura.brandInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 分类 + 排序吸顶条（公共广场不开放闲置交易）
        Column(modifier = Modifier.fillMaxWidth().background(aura.bg)) {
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
                onSelectCategory = { picked -> category = picked },
                scope = "public",
                schoolBound = false,
                schoolName = "",
                onSelectScope = {},
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                showScopeRow = false
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(aura.border)
            )
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            AuraFollowPullRefresh(
                isRefreshing = refreshing,
                onRefresh = {
                    refreshing = true
                    refreshTick++
                },
                listState = listState,
                modifier = Modifier.fillMaxSize(),
                indicatorBg = aura.bg
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (loading || refreshing) {
                        item(key = "public_square_progress") {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                                color = aura.brand,
                                trackColor = Color.Transparent
                            )
                        }
                    }
                    when {
                        failed && posts.isEmpty() -> item(key = "public_square_failed") {
                            SquareErrorRow(
                                dark = false,
                                onRetry = { refreshTick++ },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        posts.isEmpty() && !loading -> item(key = "public_square_empty") {
                            AuraSquareEmptyCard(
                                title = "公共广场还空着",
                                subtitle = "这里汇总所有学校的公开动态，发一条打个样",
                                primaryText = "发到公共广场",
                                onPrimary = onCompose,
                                secondaryText = "刷新一下",
                                onSecondary = { refreshTick++ }
                            )
                        }

                        else -> items(posts, key = { post -> post.id }) { post ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                            ) {
                                AuraPostCard(
                                    post = post,
                                    selfUid = me?.uid.orEmpty(),
                                    onOpen = { onOpenPost(post) },
                                    onOpenPerson = { if (!post.anonymous) onOpenPerson(post.author) },
                                    onLike = { onLike(post) },
                                    onComment = { onOpenPost(post) },
                                    onShareToChat = { onShareToChat(post) },
                                    onEdit = { onEdit(post) },
                                    onDelete = { onDelete(post) },
                                    onFeedback = { act -> onFeedback(post, act) },
                                    onClickTag = { tag -> onClickTag(tag) },
                                    onToggleActivityJoin = { onToggleActivityJoin(post) },
                                    onCreateActivityGroup = { onCreateActivityGroup(post) },
                                    onModuleAction = { m, op -> onModuleAction(post, m, op) },
                                    onContactAuthor = { msg ->
                                        if (post.commentToChat && !post.mine &&
                                            post.author.uid != me?.uid && !post.commentedByMe
                                        ) {
                                            onTip("该帖开启了「评论后私聊」，请先发表评论即可解锁")
                                            onOpenPost(post)
                                        } else {
                                            onContactAuthor(post.author.uid, msg, post.id)
                                        }
                                    },
                                    onSummarizeCourse = onSummarizeCourse,
                                    onAskFoodAi = onAskFoodAi,
                                    onToggleFavorite = { onToggleFavorite(post) },
                                    onReport = { onRequestReport(post) }
                                )
                            }
                        }
                    }

                    if (posts.isNotEmpty()) {
                        item(key = "public_square_footer") {
                            AuraListFooter(
                                loading = loadingMore,
                                hasMore = hasMore,
                                onLoadMore = loadMore,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
            if (loadMoreFailed) {
                Text(
                    text = "加载失败，点击重试",
                    color = aura.sub,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                        .clip(CircleShape)
                        .background(aura.card)
                        .auraSquish(pressedScale = 0.95f) { loadMore() }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}