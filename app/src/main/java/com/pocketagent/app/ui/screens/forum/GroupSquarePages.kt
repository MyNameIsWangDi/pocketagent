package com.pocketagent.app.ui.screens.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialClub
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.ui.components.ImAvatar

/** 交付稿里的品牌绿：只在本组小组页面使用，和圈子页的紫色主色区分开。 */
private val GroupGreen = Color(0xFF07C160)

/** 小组插画头像的底色池，按名字哈希取一个，保证同名同色。 */
private val groupAvatarTints = listOf(
    Color(0xFF34C759), Color(0xFF5B8DEF), Color(0xFFF2994A),
    Color(0xFFEB5757), Color(0xFF9B51E0), Color(0xFF2D9CDB)
)

private fun groupTint(seed: String): Color =
    groupAvatarTints[(seed.hashCode() and 0x7FFFFFFF) % groupAvatarTints.size]

/** 344.1w / 1.9k / 770+ 这类紧凑计数。 */
private fun compactCount(value: Int): String = when {
    value >= 10_000 -> String.format("%.1fw", value / 10_000f)
    value >= 1_000 -> String.format("%.1fk", value / 1_000f)
    else -> value.toString()
}

/** 列表副标题：优先用组内最新一条帖子，没有就退回口号 / 分类。 */
private fun clubSubtitle(club: SocialClub, posts: List<SocialPost>): String {
    val hit = posts.firstOrNull { post ->
        post.text.contains(club.name) ||
            (club.category.isNotBlank() && post.category == club.category)
    }
    val text = hit?.text?.replace("\n", " ")?.trim().orEmpty()
    return text.ifBlank { club.slogan.ifBlank { club.category.ifBlank { "一起聊聊校园里的那点事" } } }
}

@Composable
private fun ClubAvatar(club: SocialClub, size: Dp) {
    val tint = groupTint(club.name)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.08f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(club.emoji.ifBlank { "🎪" }, fontSize = (size.value * 0.46f).sp)
    }
}

/**
 * 页面一：跨校小组列表。
 *
 * 版式按交付稿：白底极简列表，无卡片描边；三段分区（热门小组 / 我加入的小组 / 更多小组），
 * 行内左侧 54dp 圆角插画头像，右侧品牌绿「加入」按钮或竖排三点菜单，按钮下方小字显示加入人数。
 */
@Composable
internal fun GroupSquarePage(
    clubs: List<SocialClub>,
    posts: List<SocialPost>,
    loading: Boolean,
    onBack: () -> Unit,
    onJoinClub: (SocialClub) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenDetail: (SocialClub) -> Unit,
    onSearch: () -> Unit
) {
    val c = rememberForumColors()

    val hot = remember(clubs) {
        clubs.filterNot { it.joined }.sortedByDescending { it.memberCount }.take(3)
    }
    val joined = remember(clubs) { clubs.filter { it.joined } }
    val more = remember(clubs, hot, joined) {
        val used = (hot + joined).map { it.id }.toSet()
        clubs.filterNot { it.id in used }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(ForumDimens.topBarHeight + 4.dp)
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "返回",
                tint = c.text,
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "跨校小组",
                    color = c.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                Icons.Outlined.Search,
                contentDescription = "搜索小组",
                tint = c.text,
                modifier = Modifier.size(21.dp).clickable(onClick = onSearch)
            )
        }

        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scroll)
        ) {
            if (clubs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (loading) "正在加载小组…" else "还没有小组，去圈子广场建一个",
                        color = c.weak,
                        fontSize = 13.sp
                    )
                }
            } else {
                GroupSection("热门小组")
                hot.forEach { club ->
                    GroupRowRow(
                        club = club,
                        subtitle = clubSubtitle(club, posts),
                        onOpen = { onOpenDetail(club) },
                        onJoin = { onJoinClub(club) },
                        onOpenChat = onOpenChat
                    )
                }
                if (joined.isNotEmpty()) {
                    GroupSection("我加入的小组")
                    joined.forEach { club ->
                        GroupRowRow(
                            club = club,
                            subtitle = clubSubtitle(club, posts),
                            onOpen = { onOpenDetail(club) },
                            onJoin = { onJoinClub(club) },
                            onOpenChat = onOpenChat
                        )
                    }
                }
                if (more.isNotEmpty()) {
                    GroupSection("更多小组")
                    more.forEach { club ->
                        GroupRowRow(
                            club = club,
                            subtitle = clubSubtitle(club, posts),
                            onOpen = { onOpenDetail(club) },
                            onJoin = { onJoinClub(club) },
                            onOpenChat = onOpenChat
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun GroupSection(title: String) {
    val c = rememberForumColors()
    Text(
        title,
        color = c.weak,
        fontSize = 12.sp,
        modifier = Modifier.padding(
            start = ForumDimens.pagePadding,
            end = ForumDimens.pagePadding,
            top = 14.dp,
            bottom = 2.dp
        )
    )
}

@Composable
private fun GroupRowRow(
    club: SocialClub,
    subtitle: String,
    onOpen: () -> Unit,
    onJoin: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val c = rememberForumColors()
    var menu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = ForumDimens.pagePadding, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ClubAvatar(club, 54.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                club.name,
                color = c.text,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                color = c.sub,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (club.joined) {
                Box {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { menu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = "更多",
                            tint = c.sub,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("进入小组") }, onClick = {
                            menu = false
                            onOpen()
                        })
                        if (club.convId.isNotBlank()) {
                            DropdownMenuItem(text = { Text("进入群聊") }, onClick = {
                                menu = false
                                onOpenChat(club.convId)
                            })
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    compactCount(club.memberCount) + "成员",
                    color = c.weak,
                    fontSize = 11.sp
                )
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(GroupGreen)
                        .clickable(onClick = onJoin)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        "加入",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    compactCount(club.memberCount) + "加入",
                    color = c.weak,
                    fontSize = 11.sp
                )
            }
        }
    }
}

/**
 * 页面二：小组详情。
 *
 * 版式按交付稿：顶栏（返回 / 组名 / 菜单）→ 组头（插画图标 + 组名 + 阅读参与统计 + 搜索分享）
 * → 可展开简介 → 四 tab（新回 / 新帖 / 红包帖 / 热门）+ 本校开关 → 双列瀑布流帖子 → 悬浮「立即参与」。
 *
 * 说明：后端目前没有「小组维度」的帖子索引，这里从全局帖子里按组名 / 分类挑出相关帖，
 * 再按时间补足，避免详情页空窗；统计数字用真实的成员数与相关帖数。
 */
@Composable
internal fun GroupDetailPage(
    club: SocialClub,
    posts: List<SocialPost>,
    loading: Boolean,
    onBack: () -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onJoin: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
    onCompose: () -> Unit
) {
    val c = rememberForumColors()
    var tab by rememberSaveable { mutableStateOf(0) }
    var onlyMine by rememberSaveable { mutableStateOf(false) }
    var introExpanded by rememberSaveable { mutableStateOf(false) }

    val tabs = listOf("新回", "新帖", "红包帖", "热门")

    val related = remember(posts, club) {
        val strict = posts.filter { post ->
            post.text.contains(club.name) ||
                (club.category.isNotBlank() && post.category == club.category)
        }
        val base = if (strict.size >= 6) strict else (strict + posts.filterNot { it.id in strict.map { s -> s.id }.toSet() })
        base.distinctBy { it.id }
    }

    val filtered = remember(related, tab, onlyMine) {
        val schoolFiltered = if (onlyMine && club.members.isEmpty()) {
            related
        } else if (onlyMine) {
            val uids = club.members.map { it.uid }.toSet()
            related.filter { it.author.uid in uids }
        } else {
            related
        }
        when (tab) {
            0 -> schoolFiltered.sortedWith(
                compareByDescending<SocialPost> { it.commentCount }.thenByDescending { it.createdAt }
            )
            1 -> schoolFiltered.sortedByDescending { it.createdAt }
            2 -> schoolFiltered.filter {
                it.text.contains("红包") || it.tags.any { t -> t.contains("红包") }
            }
            else -> schoolFiltered.sortedByDescending { it.likeCount + it.commentCount * 2 }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(ForumDimens.topBarHeight + 4.dp)
                    .padding(horizontal = ForumDimens.pagePadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = c.text,
                    modifier = Modifier.size(22.dp).clickable(onClick = onBack)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        club.name,
                        color = c.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = "更多",
                    tint = c.text,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                GroupHeader(club = club, postCount = related.size, onSearch = onSearch, onShare = onShare)

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = ForumDimens.pagePadding),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        club.slogan.ifBlank { "${club.name}欢迎所有同学，随便聊，慢慢熟。" },
                        color = c.sub,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = if (introExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!introExpanded) {
                        Text(
                            "展开",
                            color = Color(0xFF3B82F6),
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clickable { introExpanded = true }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ForumDimens.pagePadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, label ->
                        val selected = tab == index
                        Column(
                            modifier = Modifier
                                .clickable { tab = index }
                                .padding(end = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (index == 2) {
                                    Text("🧧", fontSize = 11.sp)
                                    Spacer(Modifier.width(2.dp))
                                }
                                Text(
                                    label,
                                    color = if (selected) c.text else c.sub,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .height(2.5.dp)
                                    .width(if (selected) 18.dp else 0.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (selected) GroupGreen else Color.Transparent)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.clickable { onlyMine = !onlyMine },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .border(1.4.dp, if (onlyMine) GroupGreen else c.border, CircleShape)
                                .background(if (onlyMine) GroupGreen else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            if (onlyMine) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("本校", color = if (onlyMine) c.text else c.sub, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(c.border)
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (loading) "正在加载帖子…" else "这里还没有帖子，来发第一条",
                            color = c.weak,
                            fontSize = 12.5.sp
                        )
                    }
                } else {
                    val left = filtered.filterIndexed { index, _ -> index % 2 == 0 }
                    val right = filtered.filterIndexed { index, _ -> index % 2 == 1 }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            left.forEach { post ->
                                GroupPostCard(
                                    post = post,
                                    onOpen = { onOpenPost(post) },
                                    onLike = { onLike(post) }
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            right.forEach { post ->
                                GroupPostCard(
                                    post = post,
                                    onOpen = { onOpenPost(post) },
                                    onLike = { onLike(post) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(96.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(GroupGreen)
                .clickable { if (club.joined) onCompose() else onJoin() }
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text(
                if (club.joined) "✎ 立即参与" else "加入小组",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun GroupHeader(club: SocialClub, postCount: Int, onSearch: () -> Unit, onShare: () -> Unit) {
    val c = rememberForumColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ForumDimens.pagePadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ClubAvatar(club, 60.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                club.name,
                color = c.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
            Text(
                compactCount(club.memberCount) + "人加入 · " + compactCount(postCount) + "条讨论",
                color = c.weak,
                fontSize = 12.sp
            )
        }
        HeaderAction(Icons.Outlined.Search, "搜索", onSearch)
        Spacer(Modifier.width(14.dp))
        HeaderAction(Icons.Outlined.Share, "分享", onShare)
    }
}

@Composable
private fun HeaderAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = rememberForumColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = c.text, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = c.sub, fontSize = 10.5.sp)
    }
}

@Composable
private fun GroupPostCard(post: SocialPost, onOpen: () -> Unit, onLike: () -> Unit) {
    val c = rememberForumColors()
    val raw = post.text.trim().ifBlank { post.category }
    val nl = raw.indexOf('\n')
    val title: String
    val body: String
    if (nl > 0) {
        title = raw.substring(0, nl).take(40)
        body = raw.substring(nl + 1).trim()
    } else {
        title = raw.take(16)
        body = if (raw.length > 16) raw.drop(16) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.cardAlt)
            .clickable(onClick = onOpen)
            .padding(11.dp)
    ) {
        Text(
            title,
            color = c.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (body.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                body,
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ImAvatar(
                text = if (post.anonymous) "匿" else post.author.nickName.ifBlank { "同学" },
                seed = post.author.avatarSeed,
                size = 16.dp,
                avatarUrl = if (post.anonymous) "" else post.author.avatarUrl
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (post.anonymous) (post.anonAlias.ifBlank { "匿名同学" }) else post.author.nickName.ifBlank { "同学" },
                color = c.sub,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Text(
                post.schoolName,
                color = c.weak,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Outlined.FavoriteBorder,
                contentDescription = "点赞",
                tint = if (post.liked) Color(0xFFEF4444) else c.weak,
                modifier = Modifier.size(12.dp).clickable(onClick = onLike)
            )
            Spacer(Modifier.width(3.dp))
            Text("${post.likeCount}", color = c.weak, fontSize = 10.sp)
        }
    }
}