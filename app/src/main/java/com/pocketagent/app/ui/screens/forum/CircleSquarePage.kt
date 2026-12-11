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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialClub
import com.pocketagent.app.ui.components.ImAvatar

private val circleCategories = listOf("全部", "兴趣爱好", "学术科技", "生活休闲")

/**
 * 页面二：圈子广场。
 *
 * 结构：标题栏 → 我的圈子横滑 → 分类标签 → 推荐圈子 → 热门榜单。
 * 无权限态按交付包要求落到「完成认证解锁圈子」，点击直达身份认证。
 */
@Composable
internal fun CircleSquarePage(
    clubs: List<SocialClub>,
    identityVerified: Boolean,
    loading: Boolean,
    stateOverride: ForumContentState? = null,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onCreate: () -> Unit,
    onOpenClub: (SocialClub) -> Unit,
    onJoinClub: (SocialClub) -> Unit,
    onOpenAllClubs: () -> Unit,
    onOpenGroups: () -> Unit = {},
    onNeedIdentity: () -> Unit,
    onOpenHome: () -> Unit,
    onCompose: () -> Unit,
    onExit: () -> Unit
) {
    val c = rememberForumColors()
    var category by rememberSaveable { mutableStateOf("全部") }

    val autoState = when {
        loading && clubs.isEmpty() -> ForumContentState.Loading
        clubs.isEmpty() -> ForumContentState.Empty
        else -> ForumContentState.Ready
    }
    val state = stateOverride ?: autoState
    val joined = remember(clubs) { clubs.filter { it.joined } }
    val recommended = remember(clubs, category) {
        clubs.filterNot { it.joined }.filter { club ->
            category == "全部" || normalizeCategory(club.category) == category
        }
    }
    val hot = remember(clubs) { clubs.sortedByDescending { it.memberCount }.take(3) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "返回",
                tint = c.text,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack)
            )
            Text(
                "圈子",
                color = c.text,
                fontSize = ForumType.pageTitle,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(start = 12.dp)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.primarySoft)
                    .clickable(onClick = onOpenGroups)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text("跨校小组", color = c.primary, fontSize = 11.sp)
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                Icons.Outlined.Search,
                contentDescription = "搜索圈子",
                tint = c.text,
                modifier = Modifier.size(22.dp).clickable(onClick = onSearch)
            )
            Spacer(Modifier.width(16.dp))
            Icon(
                Icons.Outlined.Add,
                contentDescription = "创建圈子",
                tint = c.text,
                modifier = Modifier.size(24.dp).clickable(onClick = onCreate)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when (state) {
                ForumContentState.Loading -> ForumSkeletonList(showHero = false, modifier = Modifier.padding(top = 8.dp))
                ForumContentState.Empty -> ForumStateView(
                    state = state,
                    titleOverride = "还没有加入任何圈子",
                    bodyOverride = "去推荐里挑一个感兴趣的圈子，认识同频的同学",
                    actionOverride = "发现圈子",
                    onAction = onOpenAllClubs
                )
                ForumContentState.Error -> ForumStateView(
                    state = state,
                    titleOverride = "圈子加载失败",
                    bodyOverride = "网络开小差了，请稍后再试",
                    actionOverride = "重新加载",
                    onAction = onBack
                )
                ForumContentState.NoPermission -> ForumStateView(
                    state = state,
                    titleOverride = "完成认证解锁圈子",
                    bodyOverride = "完成身份认证后即可查看和加入圈子",
                    actionOverride = "去认证",
                    onAction = onNeedIdentity
                )
                ForumContentState.Ready -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 20.dp)
                ) {
                    MyCirclesSection(
                        clubs = joined,
                        total = clubs.size,
                        colors = c,
                        onOpenAll = onOpenAllClubs,
                        onOpenClub = onOpenClub,
                        onJoinFirst = onOpenAllClubs
                    )
                    CategoryChips(
                        selected = category,
                        colors = c,
                        onSelect = { category = it }
                    )
                    RecommendedCircles(
                        clubs = recommended,
                        colors = c,
                        onOpenClub = onOpenClub,
                        onJoinClub = onJoinClub,
                        onOpenAll = onOpenAllClubs
                    )
                    HotRanking(
                        clubs = hot,
                        colors = c,
                        onOpenClub = onOpenClub
                    )
                }
            }
        }

        ForumBottomBar(active = 1, colors = c, onSelect = { index ->
            when (index) {
                0 -> onOpenHome()
                1 -> Unit
                2 -> onCompose()
                else -> onExit()
            }
        })
    }
}

@Composable
private fun MyCirclesSection(
    clubs: List<SocialClub>,
    total: Int,
    colors: ForumColors,
    onOpenAll: () -> Unit,
    onOpenClub: (SocialClub) -> Unit,
    onJoinFirst: () -> Unit
) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("我的圈子", color = colors.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                "全部 $total ›",
                color = colors.weak,
                fontSize = ForumType.micro,
                modifier = Modifier.clickable(onClick = onOpenAll)
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = ForumDimens.pagePadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (clubs.isEmpty()) {
                item(key = "join") {
                    Column(
                        modifier = Modifier.width(52.dp).clickable(onClick = onJoinFirst),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(ForumDimens.circleAvatar)
                                .clip(CircleShape)
                                .background(colors.card)
                                .border(1.dp, colors.border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.weak, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("加入圈子", color = colors.sub, fontSize = ForumType.micro)
                    }
                }
            } else {
                items(clubs.take(8), key = { it.id }) { club ->
                    Column(
                        modifier = Modifier.width(52.dp).clickable { onOpenClub(club) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(ForumDimens.circleAvatar)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(colors.primary, colors.heroEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(club.emoji.ifBlank { "圈" }, fontSize = 20.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            club.name,
                            color = colors.sub,
                            fontSize = ForumType.micro,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChips(
    selected: String,
    colors: ForumColors,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ForumDimens.pagePadding, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        circleCategories.forEach { label ->
            val active = label == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(ForumDimens.chipRadius))
                    .background(if (active) colors.primary else colors.card)
                    .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(ForumDimens.chipRadius))
                    .clickable { onSelect(label) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    label,
                    color = if (active) Color.White else colors.sub,
                    fontSize = ForumType.micro,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun RecommendedCircles(
    clubs: List<SocialClub>,
    colors: ForumColors,
    onOpenClub: (SocialClub) -> Unit,
    onJoinClub: (SocialClub) -> Unit,
    onOpenAll: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("推荐圈子", color = colors.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                "更多 ›",
                color = colors.weak,
                fontSize = ForumType.micro,
                modifier = Modifier.clickable(onClick = onOpenAll)
            )
        }
        Spacer(Modifier.height(8.dp))
        if (clubs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ForumDimens.pagePadding, vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("这个分类下暂时没有推荐圈子", color = colors.weak, fontSize = ForumType.body)
            }
        } else {
            clubs.take(3).forEach { club ->
                CircleCard(
                    club = club,
                    colors = colors,
                    onOpen = { onOpenClub(club) },
                    onJoin = { onJoinClub(club) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CircleCard(
    club: SocialClub,
    colors: ForumColors,
    onOpen: () -> Unit,
    onJoin: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ForumDimens.pagePadding, vertical = 4.dp)
            .clip(RoundedCornerShape(ForumDimens.cardRadius))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(ForumDimens.cardRadius))
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ForumDimens.circleAvatar)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(colors.primary, colors.heroEnd))),
            contentAlignment = Alignment.Center
        ) {
            Text(club.emoji.ifBlank { "圈" }, fontSize = 20.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    club.name,
                    color = colors.text,
                    fontSize = ForumType.cardTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                if (club.joined) {
                    ForumTag("已加入", colors, tint = colors.success, background = colors.success.copy(alpha = 0.10f))
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                club.slogan.ifBlank { "分享校园里的同好与日常" },
                color = colors.sub,
                fontSize = ForumType.micro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text("${formatCount(club.memberCount)} 成员", color = colors.weak, fontSize = 10.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .height(ForumDimens.actionHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(if (club.joined) colors.cardAlt else colors.primary)
                .clickable(enabled = !club.joined, onClick = onJoin)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (club.joined) "已加入" else "加入",
                color = if (club.joined) colors.weak else Color.White,
                fontSize = ForumType.micro,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun HotRanking(
    clubs: List<SocialClub>,
    colors: ForumColors,
    onOpenClub: (SocialClub) -> Unit
) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForumDimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("热门榜单", color = colors.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("本周", color = colors.weak, fontSize = ForumType.micro)
        }
        Spacer(Modifier.height(6.dp))
        ForumCard(
            colors = colors,
            modifier = Modifier.padding(horizontal = ForumDimens.pagePadding)
        ) {
            if (clubs.isEmpty()) {
                Text(
                    "榜单还在统计中",
                    color = colors.weak,
                    fontSize = ForumType.body,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                clubs.forEachIndexed { index, club ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .padding(start = 46.dp)
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(colors.border)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenClub(club) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${index + 1}",
                            color = when (index) {
                                0 -> colors.danger
                                1 -> colors.warning
                                else -> colors.weak
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(
                            club.name,
                            color = colors.text,
                            fontSize = ForumType.body,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${formatCount(club.memberCount)} 成员", color = colors.weak, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

private fun normalizeCategory(raw: String): String = when {
    raw.contains("学术") || raw.contains("科技") || raw.contains("学习") -> "学术科技"
    raw.contains("兴趣") || raw.contains("运动") || raw.contains("艺术") -> "兴趣爱好"
    else -> "生活休闲"
}

private fun formatCount(value: Int): String = when {
    value >= 10000 -> String.format("%.1f万", value / 10000f)
    else -> value.toString()
}
