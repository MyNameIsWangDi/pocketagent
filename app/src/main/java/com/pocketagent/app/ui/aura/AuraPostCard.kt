package com.pocketagent.app.ui.aura

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.screens.im.ImDropdownMenu
import com.pocketagent.app.ui.screens.im.SocialPostContent
import com.pocketagent.app.ui.screens.im.SocialPostImageGrid
import com.pocketagent.app.ui.screens.im.SquareColors
import com.pocketagent.app.ui.screens.im.squareTime
import com.pocketagent.app.ui.theme.PocketMotion

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuraPostCard(
    post: SocialPost,
    selfUid: String,
    onOpen: () -> Unit,
    onOpenPerson: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onShareToChat: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFeedback: ((String) -> Unit)?,
    onClickTag: (String) -> Unit,
    onToggleActivityJoin: () -> Unit,
    onCreateActivityGroup: () -> Unit,
    onModuleAction: (String, String) -> Unit,
    onContactAuthor: (String) -> Unit,
    onSummarizeCourse: (String) -> Unit,
    onAskFoodAi: (String) -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    highlight: String = "",
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    val mine = post.mine || (selfUid.isNotBlank() && post.author.uid == selfUid)
    val authorName = if (post.anonymous) post.anonAlias.ifBlank { "匿名同学" } else post.author.displayName.ifBlank { "同学" }
    var menuOpen by remember { mutableStateOf(false) }
    // 编辑后正文长度变化时重置展开状态，避免"收起"留在短帖上或"展开"消失。
    var textExpanded by remember(post.id, post.text.length) { mutableStateOf(false) }
    var textOverflow by remember(post.id, post.text.length) { mutableStateOf(false) }
    // 失物招领 / 跑腿 / 求购卡片自带联系按钮，菜单里不再重复给私聊入口。
    val hasModuleContact = post.lostFound != null || post.errand != null || post.wanted != null
    // 自己的帖子被后台处理过（待审 / 驳回 / 下架）时给个状态条，不然作者只会发现帖子凭空消失。
    val reviewLabel = when (post.reviewStatus) {
        "approved", "" -> ""
        "pending" -> "审核中"
        "rejected" -> "未通过审核"
        "removed" -> "已下架"
        else -> post.reviewStatus
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SquareColors.surface)
            .border(1.dp, SquareColors.line, RoundedCornerShape(8.dp))
            .auraSquish(pressedScale = 0.99f) { onOpen() }
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (mine && reviewLabel.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(aura.coral.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = reviewLabel + post.reviewReason.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty(),
                    color = aura.coral,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .auraSquish(pressedScale = 0.985f, enabled = !post.anonymous) { onOpenPerson() }
            ) {
                ImAvatar(
                    text = authorName,
                    seed = post.author.avatarSeed,
                    size = 32.dp,
                    avatarUrl = if (post.anonymous) "" else post.author.avatarUrl
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = authorName,
                            color = SquareColors.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (post.pinned) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "置顶",
                                color = aura.coral,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(aura.coral.copy(alpha = 0.12f))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                        if (post.featured) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "精选",
                                color = aura.brandInk,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(aura.brandSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (post.visibility == "public") "公共" else "本校",
                            color = if (post.visibility == "public") aura.iris else aura.brandInk,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (post.visibility == "public") aura.irisSoft else aura.brandSoft
                                )
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                        if (!post.anonymous && post.product?.sellerVerified == true) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "已认证",
                                color = aura.brandInk,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(aura.brandSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                        if (!post.anonymous && post.author.creditScore >= 120) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "信誉 ${post.author.creditScore}",
                                color = aura.brandInk,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(aura.brandSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = listOf(
                                squareTime(post.createdAt),
                                post.category.takeIf { it.isNotBlank() }?.let { "发布于$it" }.orEmpty(),
                                post.product?.schoolName?.takeIf { it.isNotBlank() }.orEmpty(),
                                post.schoolName.ifBlank { post.author.schoolName }
                                    .takeIf { post.visibility == "public" && !post.anonymous }
                                    .orEmpty(),
                                post.campus.takeIf { it.isNotBlank() }.orEmpty(),
                                post.recommendReason.takeIf { it.isNotBlank() }.orEmpty()
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            color = SquareColors.muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (post.commentToChat) {
                            val unlocked = mine || post.commentedByMe
                            Spacer(Modifier.width(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (unlocked) aura.brandSoft else aura.irisSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (unlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (unlocked) aura.brandInk else aura.iris,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (unlocked) "已解锁" else "评论后私聊",
                                    color = if (unlocked) aura.brandInk else aura.iris,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .auraSquish(pressedScale = 0.9f) { menuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.MoreHoriz,
                        contentDescription = "更多",
                        tint = SquareColors.sub,
                        modifier = Modifier.size(14.dp)
                    )
                }
                ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("查看详情") }, onClick = { menuOpen = false; onOpen() })
                    if (!mine && post.author.uid.isNotBlank() && !hasModuleContact) {
                        DropdownMenuItem(
                            text = { Text("私聊作者") },
                            onClick = {
                                menuOpen = false
                                onContactAuthor("你好，看到了你在广场发布的「${post.text.take(18)}」～")
                            }
                        )
                    }
                    if (onShareToChat != null) {
                        DropdownMenuItem(text = { Text("转发到聊天") }, onClick = { menuOpen = false; onShareToChat() })
                    }
                    if (mine) {
                        DropdownMenuItem(text = { Text("编辑帖子") }, onClick = { menuOpen = false; onEdit() })
                        DropdownMenuItem(text = { Text("删除", color = aura.coral) }, onClick = { menuOpen = false; onDelete() })
                    } else if (onFeedback != null) {
                        DropdownMenuItem(text = { Text("不感兴趣") }, onClick = { menuOpen = false; onFeedback("less") })
                        DropdownMenuItem(text = { Text("屏蔽作者", color = aura.coral) }, onClick = { menuOpen = false; onFeedback("hide_author") })
                    }
                    if (!mine && onReport != null) {
                        DropdownMenuItem(text = { Text("举报", color = aura.coral) }, onClick = { menuOpen = false; onReport() })
                    }
                }
            }
        }

        if (post.text.isNotBlank()) {
            Column(
                modifier = Modifier.animateContentSize(animationSpec = PocketMotion.move())
            ) {
                Text(
                    text = highlightQuery(post.text, highlight, SquareColors.tagBlue),
                    color = SquareColors.ink,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    maxLines = if (textExpanded) Int.MAX_VALUE else 6,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!textExpanded && result.hasVisualOverflow) textOverflow = true
                    }
                )
                if (textOverflow || textExpanded) {
                    Text(
                        text = if (textExpanded) "收起" else "展开",
                        color = SquareColors.tagBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(AuraRadius.micro))
                            .auraSquish(pressedScale = 0.95f) { textExpanded = !textExpanded }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 1 张按比例铺满，2/4 张两列，3 张及以上三列方形，最多 9 张。
        if (post.images.isNotEmpty()) {
            SocialPostImageGrid(images = post.images, spacing = 4.dp)
        }

        // Product Bento Card if attached
        post.product?.let { prod ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AuraRadius.inner))
                    .background(SquareColors.bg)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(prod.title.ifBlank { "校园闲置" }, color = SquareColors.ink, fontSize = AuraType.body, fontWeight = FontWeight.Bold)
                    Text("${prod.condition} · ${prod.campus.ifBlank { "校内面交" }}", color = SquareColors.sub, fontSize = AuraType.label)
                }
                Text(
                    text = prod.priceText,
                    color = SquareColors.red,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Delegate any extra videos / cards / modules cleanly
        if (post.videos.isNotEmpty() || post.cards.isNotEmpty() || post.activity != null ||
            post.lostFound != null || post.errand != null || post.courseReview != null ||
            post.carpool != null || post.foodReview != null || post.wanted != null
        ) {
            SocialPostContent(
                post = post.copy(text = "", images = emptyList(), product = null, tags = emptyList()),
                maxVideos = 1,
                maxCards = 1,
                selfUid = selfUid,
                onToggleActivityJoin = onToggleActivityJoin,
                onCreateActivityGroup = onCreateActivityGroup,
                onClickTag = onClickTag,
                onModuleAction = onModuleAction,
                onContactAuthor = onContactAuthor,
                onSummarizeCourse = onSummarizeCourse,
                onAskFoodAi = onAskFoodAi
            )
        }

        if (post.tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 话题全部展示（FlowRow 自动换行），不再静默截断到 5 个。
                post.tags.forEach { tag ->
                    Text(
                        text = "#$tag",
                        color = SquareColors.tagBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(AuraRadius.micro))
                            .auraSquish(pressedScale = 0.94f) { onClickTag(tag) }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(SquareColors.line)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PostActionItem(
                    icon = if (post.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    tint = if (post.liked) SquareColors.red else SquareColors.sub,
                    text = if (post.likeCount > 0) post.likeCount.toString() else "赞",
                    onClick = onLike
                )
                Spacer(Modifier.width(14.dp))
                PostActionItem(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    tint = SquareColors.sub,
                    text = if (post.commentCount > 0) post.commentCount.toString() else "评论",
                    onClick = onComment
                )
                if (onShareToChat != null) {
                    Spacer(Modifier.width(14.dp))
                    PostActionItem(
                        icon = Icons.Outlined.Share,
                        tint = SquareColors.sub,
                        text = if (post.shareCount > 0) post.shareCount.toString() else "转发",
                        onClick = onShareToChat
                    )
                }
                Spacer(Modifier.weight(1f))
                if (onToggleFavorite != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .auraSquish(pressedScale = 0.9f, onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (post.favorited) Icons.Filled.Bookmark else Icons.Outlined.Bookmark,
                            contentDescription = if (post.favorited) "取消收藏" else "收藏",
                            tint = if (post.favorited) SquareColors.ink else SquareColors.sub,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 帖子底部操作项：图标 + 数字/文字，无底色。 */
@Composable
private fun PostActionItem(
    icon: ImageVector,
    tint: Color,
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(AuraRadius.micro))
            .auraSquish(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            color = SquareColors.sub,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

