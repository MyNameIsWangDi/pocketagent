package com.pocketagent.app.ui.screens.forum

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.imListTime
import com.pocketagent.app.ui.screens.im.SocialMediaImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val forumChannels = listOf("推荐", "关注", "最新", "圈子", "二手", "兼职")
private val forumPostFilters = listOf("推荐", "最新", "最热")

private data class QuickEntry(val label: String, val icon: ImageVector)

private fun quickEntries(): List<QuickEntry> = listOf(
    QuickEntry("校园通知", Icons.Outlined.Notifications),
    QuickEntry("二手市场", Icons.Outlined.ShoppingBag),
    QuickEntry("失物招领", Icons.Outlined.Search),
    QuickEntry("校园墙", Icons.Outlined.Forum),
    QuickEntry("课程表", Icons.Outlined.Schedule),
    QuickEntry("更多", Icons.Outlined.MoreHoriz)
)

/**
 * 页面一：学校论坛主页。
 *
 * 版式严格按交付包：260dp 折叠头图 + 44dp 吸顶频道 + 6 宫格快捷入口 +
 * 校园快讯 + Banner 轮播 + 热门帖子流 + 五栏底导。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SchoolForumHomePage(
    me: SocialProfile?,
    posts: List<SocialPost>,
    friendUids: Set<String>,
    notifyUnread: Int,
    loading: Boolean,
    stateOverride: ForumContentState? = null,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onCompose: () -> Unit,
    onOpenCircles: () -> Unit,
    onQuickEntry: (String) -> Unit,
    onExit: () -> Unit
) {
    val c = rememberForumColors()
    val listState = rememberLazyListState()
    var channel by rememberSaveable { mutableStateOf("推荐") }
    var filter by rememberSaveable { mutableStateOf("推荐") }
    var following by rememberSaveable { mutableStateOf(false) }

    val autoState = when {
        loading && posts.isEmpty() -> ForumContentState.Loading
        posts.isEmpty() -> ForumContentState.Empty
        else -> ForumContentState.Ready
    }
    val state = stateOverride ?: autoState

    val collapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80
        }
    }
    val navTint by animateColorAsState(
        targetValue = if (collapsed) c.text else Color.White,
        label = "forumNavTint"
    )
    val channelPosts = remember(posts, channel, friendUids) {
        when (channel) {
            "关注" -> posts.filter { it.author.uid.isNotBlank() && it.author.uid in friendUids }
            "最新" -> posts.sortedByDescending { it.createdAt }
            "圈子" -> posts.filter { it.category == "组队" || it.category == "活动" }
            "二手" -> posts.filter { it.product != null || it.category == "闲置交易" }
            "兼职" -> posts.filter { post ->
                post.text.contains("兼职") || post.text.contains("招聘") || post.tags.any { it.contains("兼职") }
            }
            else -> posts
        }
    }
    val feedPosts = remember(channelPosts, filter) {
        when (filter) {
            "最新" -> channelPosts.sortedByDescending { it.createdAt }
            "最热" -> channelPosts.sortedByDescending { it.likeCount + it.commentCount * 2 }
            else -> channelPosts
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // 底色要盖住状态栏那条，否则状态栏露出的是页面底色，和顶栏主色接出一条色差。
                .background(if (collapsed) c.card else c.heroStart)
                .statusBarsPadding()
                .height(ForumDimens.topBarHeight)
                .border(
                    width = if (collapsed) 0.5.dp else 0.dp,
                    color = if (collapsed) c.border else Color.Transparent
                )
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "返回",
                tint = navTint,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack)
            )
            Text(
                "校园论坛",
                color = navTint,
                fontSize = ForumType.pageTitle,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(start = 12.dp)
            )
            Icon(
                Icons.Outlined.Search,
                contentDescription = "搜索",
                tint = navTint,
                modifier = Modifier.size(22.dp).clickable(onClick = onSearch)
            )
            Spacer(Modifier.width(16.dp))
            Box {
                Icon(
                    Icons.Outlined.Notifications,
                    contentDescription = "通知",
                    tint = navTint,
                    modifier = Modifier.size(22.dp).clickable(onClick = onNotifications)
                )
                if (notifyUnread > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (collapsed) c.danger else Color(0xFFFFD166))
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            when (state) {
                // 顶栏已在上面的 Row 里画过并消费了状态栏 inset；这里只放内容，
                // 再画一条顶栏会在非就绪态叠出两条标题栏和一条状态栏高度的空白。
                ForumContentState.Loading -> ForumSkeletonList(Modifier.padding(top = 8.dp))

                ForumContentState.Empty,
                ForumContentState.Error,
                ForumContentState.NoPermission -> ForumStateView(
                    state = state,
                    onAction = when (state) {
                        ForumContentState.Empty -> onCompose
                        else -> onBack
                    }
                )

                ForumContentState.Ready -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        item(key = "hero") {
                            ForumHero(
                                schoolName = me?.schoolName.orEmpty().ifBlank { "校园论坛" },
                                subtitle = buildString {
                                    append(me?.campus.orEmpty().ifBlank { "全校" })
                                    append(" · ")
                                    append(posts.size)
                                    append(" 条新动态 · ")
                                    append(posts.map { it.author.uid }.distinct().size)
                                    append(" 位同学")
                                },
                                following = following,
                                onToggleFollow = { following = !following },
                                colors = c
                            )
                        }
                        stickyHeader(key = "channels") {
                            ForumChannelBar(
                                channel = channel,
                                colors = c,
                                onSelect = { channel = it }
                            )
                        }
                        item(key = "quick") {
                            ForumQuickEntries(entries = quickEntries(), colors = c, onOpen = onQuickEntry)
                        }
                        item(key = "news") {
                            ForumCampusNews(
                                posts = posts.sortedByDescending { it.createdAt }.take(3),
                                colors = c,
                                onOpen = onOpenPost
                            )
                        }
                        item(key = "banner") {
                            ForumBannerCarousel(
                                posts = posts.filter { it.images.isNotEmpty() || it.videos.isNotEmpty() },
                                colors = c,
                                onOpen = onOpenPost
                            )
                        }
                        item(key = "feed_title") {
                            ForumFeedHeader(
                                filter = filter,
                                colors = c,
                                onSelect = { filter = it }
                            )
                        }
                        if (feedPosts.isEmpty()) {
                            item(key = "feed_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = ForumDimens.pagePadding, vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "这个频道还没有动态",
                                        color = c.sub,
                                        fontSize = ForumType.body
                                    )
                                }
                            }
                        } else {
                            items(feedPosts.take(12), key = { "post_${it.id}" }) { post ->
                                ForumPostItem(
                                    post = post,
                                    colors = c,
                                    onOpen = { onOpenPost(post) },
                                    onLike = { onLike(post) }
                                )
                            }
                        }
                    }

                }
            }
        }
        ForumBottomBar(active = 0, colors = c, onSelect = { index ->
            when (index) {
                0 -> Unit
                1 -> onOpenCircles()
                2 -> onCompose()
                else -> onExit()
            }
        })
    }
}

@Composable
private fun ForumHero(
    schoolName: String,
    subtitle: String,
    following: Boolean,
    onToggleFollow: () -> Unit,
    colors: ForumColors
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ForumDimens.heroHeight)
            .background(forumHeroBrush(colors))
    ) {
        // 设计稿的头图是校园风光；没有真实素材时用两组柔光圆 + 网格纹理撑住层次。
        Box(
            modifier = Modifier
                .size(220.dp)
                .align(Alignment.TopEnd)
                .offset(x = 70.dp, y = (-50).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        )
        Box(
            modifier = Modifier
                .size(150.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-58).dp, y = 46.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.28f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = ForumDimens.pagePadding,
                    end = ForumDimens.pagePadding,
                    bottom = 16.dp,
                    top = ForumDimens.topBarHeight
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    schoolName,
                    color = Color.White,
                    fontSize = ForumType.heroTitle,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (following) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = Color(0xFF7CF0D0),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = ForumType.heroSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (following) Color.White.copy(alpha = 0.22f) else Color.White)
                    .clickable(onClick = onToggleFollow)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (following) "已关注" else "+ 关注",
                    color = if (following) Color.White else colors.primary,
                    fontSize = ForumType.label,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ForumChannelBar(
    channel: String,
    colors: ForumColors,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ForumDimens.channelHeight)
            .background(colors.card)
            .border(width = 0.5.dp, color = colors.border)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        forumChannels.forEach { label ->
            val selected = label == channel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable { onSelect(label) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    label,
                    color = if (selected) colors.text else colors.sub,
                    fontSize = if (selected) 14.sp else 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(if (selected) 20.dp else 0.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (selected) colors.primary else Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun ForumQuickEntries(
    entries: List<QuickEntry>,
    colors: ForumColors,
    onOpen: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ForumDimens.pagePadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        entries.forEach { entry ->
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .clickable { onOpen(entry.label) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(ForumDimens.iconTile)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        entry.icon,
                        contentDescription = entry.label,
                        tint = colors.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    entry.label,
                    color = colors.text,
                    fontSize = ForumType.micro,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ForumCampusNews(
    posts: List<SocialPost>,
    colors: ForumColors,
    onOpen: (SocialPost) -> Unit
) {
    ForumCard(
        colors = colors,
        modifier = Modifier.padding(horizontal = ForumDimens.pagePadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.primary)
            )
            Spacer(Modifier.width(8.dp))
            Text("校园快讯", color = colors.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("全部 ›", color = colors.weak, fontSize = ForumType.micro)
        }
        if (posts.isEmpty()) {
            Text(
                "暂无校园通知",
                color = colors.weak,
                fontSize = ForumType.body,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
            )
        } else {
            posts.forEachIndexed { index, post ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .padding(start = 14.dp)
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colors.border)
                    )
                }
                val tag = when (index) {
                    0 -> "置顶" to colors.danger
                    1 -> "活动" to colors.warning
                    else -> "通知" to colors.primary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(post) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ForumTag(tag.first, colors, tint = tag.second, background = tag.second.copy(alpha = 0.10f))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        firstLine(post.text).ifBlank { post.category },
                        color = colors.text,
                        fontSize = ForumType.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(imListTime(post.createdAt), color = colors.weak, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private data class BannerItem(
    val title: String,
    val caption: String,
    val post: SocialPost?,
    val colors: List<Color>
)

@Composable
private fun ForumBannerCarousel(
    posts: List<SocialPost>,
    colors: ForumColors,
    onOpen: (SocialPost) -> Unit
) {
    val banners = remember(posts, colors) {
        val real = posts.take(3).map { post ->
            BannerItem(
                title = firstLine(post.text).ifBlank { post.category },
                caption = post.author.nickName.ifBlank { "校园动态" },
                post = post,
                colors = listOf(colors.primary, colors.heroEnd)
            )
        }
        val fallback = listOf(
            BannerItem("2026 迎新季 · 社团招新进行中", "社团招新", null, listOf(Color(0xFF5046E5), Color(0xFF7C6CFF))),
            BannerItem("校园歌手大赛 · 开始报名", "校园活动", null, listOf(Color(0xFF0F766E), Color(0xFF10B981))),
            BannerItem("图书馆开放时间调整", "校园通知", null, listOf(Color(0xFFB45309), Color(0xFFF59E0B)))
        )
        (real + fallback).take(3)
    }
    val pager = rememberPagerState(pageCount = { banners.size })
    val scope = rememberCoroutineScope()
    LaunchedEffect(banners.size) {
        if (banners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4000)
            scope.launch { pager.animateScrollToPage((pager.currentPage + 1) % banners.size) }
        }
    }

    Column(modifier = Modifier.padding(horizontal = ForumDimens.pagePadding, vertical = 12.dp)) {
        HorizontalPager(
            state = pager,
            pageSpacing = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) { page ->
            val item = banners[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(ForumDimens.cardRadius))
                    .background(Brush.linearGradient(item.colors))
                    .clickable { item.post?.let(onOpen) }
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 46.dp, y = (-46).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        item.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.caption,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = ForumType.micro
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            banners.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (index == pager.currentPage) 14.dp else 5.dp, 5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (index == pager.currentPage) colors.primary else colors.border)
                )
            }
        }
    }
}

@Composable
private fun ForumFeedHeader(
    filter: String,
    colors: ForumColors,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ForumDimens.pagePadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("热门帖子", color = colors.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        forumPostFilters.forEach { label ->
            val selected = label == filter
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.primarySoft else Color.Transparent)
                    .clickable { onSelect(label) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    label,
                    color = if (selected) colors.primary else colors.sub,
                    fontSize = ForumType.micro,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun ForumPostItem(
    post: SocialPost,
    colors: ForumColors,
    onOpen: () -> Unit,
    onLike: () -> Unit
) {
    ForumCard(
        colors = colors,
        modifier = Modifier.padding(horizontal = ForumDimens.pagePadding, vertical = 4.dp),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImAvatar(
                    text = post.author.nickName.ifBlank { "同学" },
                    seed = post.author.avatarSeed,
                    size = ForumDimens.avatar,
                    avatarUrl = post.author.avatarUrl
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        post.author.nickName.ifBlank { "匿名同学" },
                        color = colors.text,
                        fontSize = ForumType.label,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(imListTime(post.createdAt), color = colors.weak, fontSize = 10.sp)
                }
                ForumTag(
                    post.category,
                    colors,
                    tint = colors.primary,
                    background = colors.primarySoft
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                firstLine(post.text).ifBlank { post.category },
                color = colors.text,
                fontSize = ForumType.cardTitle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
            val body = bodyText(post.text)
            if (body.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    body,
                    color = colors.sub,
                    fontSize = ForumType.body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
            }
            val media = post.images.ifEmpty { post.videos }
            if (media.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                when {
                    media.size == 1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.cardAlt)
                        ) {
                            SocialMediaImage(
                                fileId = media.first(),
                                modifier = Modifier.fillMaxSize(),
                                fillBounds = true
                            )
                        }
                    }
                    media.size == 2 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            media.take(2).forEach { fileId ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.05f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.cardAlt)
                                ) {
                                    SocialMediaImage(
                                        fileId = fileId,
                                        modifier = Modifier.fillMaxSize(),
                                        fillBounds = true
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            media.take(3).forEach { fileId ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(colors.cardAlt)
                                ) {
                                    SocialMediaImage(
                                        fileId = fileId,
                                        modifier = Modifier.fillMaxSize(),
                                        fillBounds = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.FavoriteBorder,
                    contentDescription = "点赞",
                    tint = if (post.liked) colors.danger else colors.weak,
                    modifier = Modifier.size(16.dp).clickable(onClick = onLike)
                )
                Spacer(Modifier.width(4.dp))
                Text("${post.likeCount}", color = colors.weak, fontSize = ForumType.micro)
                Spacer(Modifier.width(18.dp))
                Icon(
                    Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "评论",
                    tint = colors.weak,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("${post.commentCount}", color = colors.weak, fontSize = ForumType.micro)
                Spacer(Modifier.weight(1f))
                Text(post.tags.firstOrNull().orEmpty(), color = colors.weak, fontSize = 10.sp)
            }
        }
    }
}

private fun firstLine(text: String): String =
    text.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }.orEmpty().take(40)

private fun bodyText(text: String): String {
    val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
    return if (lines.size > 1) lines.drop(1).joinToString(" ").take(80) else ""
}
