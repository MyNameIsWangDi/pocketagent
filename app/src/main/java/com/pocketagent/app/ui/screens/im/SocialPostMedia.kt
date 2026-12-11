package com.pocketagent.app.ui.screens.im

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.pocketagent.app.ui.aura.auraSquish
import com.pocketagent.app.ui.aura.AuraRadius
import com.pocketagent.app.ui.theme.PocketMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialPostActivity
import com.pocketagent.app.data.social.SocialPostProduct
import com.pocketagent.app.data.social.SocialRepository
import com.pocketagent.app.ui.components.DismissableFullscreenImageOverlay
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.InlineVideoCard
import com.pocketagent.app.ui.components.RemoteImage
import com.pocketagent.app.ui.components.RichCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun SocialPostActivity.displayTime(): String {
    if (timeText.isNotBlank()) return timeText
    if (startAt <= 0L) return ""
    return SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()).format(Date(startAt))
}

@Composable
internal fun rememberMediaUrl(fileId: String, sign: Boolean = false): Pair<String?, Boolean> {
    val context = LocalContext.current
    var url by remember(fileId, sign) {
        mutableStateOf(
            fileId.takeIf {
                !sign && (it.startsWith("http://") || it.startsWith("https://"))
            }
        )
    }
    var failed by remember(fileId, sign) { mutableStateOf(false) }
    LaunchedEffect(fileId, sign) {
        if (!url.isNullOrBlank()) return@LaunchedEffect
        if (fileId.isBlank()) {
            failed = true
            return@LaunchedEffect
        }
        if (!sign && !fileId.startsWith("cloud://")) {
            url = fileId
            return@LaunchedEffect
        }
        SocialRepository.get(context).mediaUrl(fileId)
            .onSuccess {
                url = it
                failed = false
            }
            .onFailure { failed = true }
    }
    return url to failed
}

@Composable
internal fun SocialMediaImage(
    fileId: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    height: Dp? = null,
    contentScale: ContentScale = ContentScale.Crop,
    previewList: List<String> = emptyList(),
    previewIndex: Int = 0,
    enablePreview: Boolean = true,
    onIntrinsicSize: ((Int, Int) -> Unit)? = null,
    fillBounds: Boolean = false,
    /** 聊天里的媒体需要服务端签发临时地址；广场/头像等公开媒体可直接用原地址。 */
    privateMedia: Boolean = false,
    /** 圆角半径；广场帖子图片传 0.dp 显示直角 */
    cornerRadius: Dp = 12.dp
) {
    val (url, failed) = rememberMediaUrl(fileId, privateMedia)
    var showPreview by remember(fileId) { mutableStateOf(false) }
    val clickMod = if (enablePreview && url != null) {
        Modifier.auraSquish(pressedScale = 0.97f) { showPreview = true }
    } else {
        Modifier
    }
    if (url != null) {
        RemoteImage(
            url = url,
            modifier = modifier.then(clickMod),
            contentDescription = contentDescription,
            height = height,
            contentScale = contentScale,
            onIntrinsicSize = onIntrinsicSize,
            fillBounds = fillBounds,
            cornerRadius = cornerRadius
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(ImColors.press),
            contentAlignment = Alignment.Center
        ) {
            if (failed) {
                Text("图片加载失败", color = ImColors.textMuted, fontSize = 11.sp)
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }
        }
    }
    if (showPreview) {
        val list = previewList.ifEmpty { listOf(fileId) }
        com.pocketagent.app.ui.components.ImageViewerDialog(
            fileIds = list,
            initialIndex = previewIndex.coerceIn(0, list.lastIndex),
            privateMedia = privateMedia,
            onDismiss = { showPreview = false }
        )
    }
}

@Composable
internal fun SocialMediaVideo(
    fileId: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    privateMedia: Boolean = false
) {
    val (url, failed) = rememberMediaUrl(fileId, privateMedia)
    val placeholderH = minOf(190f, LocalConfiguration.current.screenHeightDp * 0.32f).dp
    when {
        url != null -> InlineVideoCard(
            url = url,
            title = title,
            muted = true,
            modifier = modifier
        )
        else -> Box(
            modifier = modifier
                .fillMaxWidth()
                .height(placeholderH)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (failed) {
                Text("视频加载失败", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            }
        }
    }
}

/** 单图帖的真实宽高比缓存：卡片滑出视口后 remember 状态会丢，再进来又会从 4:3 跳一次。 */
private val postImageRatioCache = object : LinkedHashMap<String, Float>(96, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>) = size > 300
}

/**
 * 帖子图片布局：
 * - 1 张按真实比例铺满宽度，限制在 4:3 ~ 16:9 之间；
 * - 2 / 4 张两列方形；
 * - 3 张及以上三列方形，最多展示 9 张。
 */
@Composable
internal fun SocialPostImageGrid(
    images: List<String>,
    modifier: Modifier = Modifier,
    maxImages: Int = 9,
    spacing: Dp = 6.dp
) {
    if (images.isEmpty()) return
    val list = images.take(maxImages)
    if (list.size == 1) {
        val firstId = list.first()
        var ratio by remember(firstId) { mutableStateOf(postImageRatioCache[firstId] ?: (4f / 3f)) }
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val safeRatio = ratio.coerceIn(0.45f, 1.78f)
            val maxHeight = maxWidth * 1.15f
            val rawHeight = maxWidth / safeRatio
            val tallClamped = rawHeight > maxHeight
            val imageHeight = rawHeight.coerceIn(140.dp, maxHeight)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
                    .clip(RoundedCornerShape(0.dp))
                    .background(ImColors.press),
                contentAlignment = Alignment.Center
            ) {
                SocialMediaImage(
                    fileId = firstId,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = if (tallClamped) ContentScale.Fit else ContentScale.Crop,
                    height = imageHeight,
                    fillBounds = true,
                    cornerRadius = 0.dp,
                    previewList = images,
                    previewIndex = 0,
                    onIntrinsicSize = { width, height ->
                        if (width > 0 && height > 0) {
                            val measured = width.toFloat() / height.toFloat()
                            postImageRatioCache[firstId] = measured
                            ratio = measured
                        }
                    }
                )
                if (tallClamped) {
                    Text(
                        text = "长图",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
        return
    }

    val columns = if (list.size == 2 || list.size == 4) 2 else 3
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cell = ((maxWidth - spacing * (columns - 1)) / columns).coerceAtLeast(1.dp)
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            list.chunked(columns).forEachIndexed { rowIndex, rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    rowItems.forEachIndexed { columnIndex, fileId ->
                        val absoluteIndex = rowIndex * columns + columnIndex
                        val remaining = images.size - list.size
                        Box(modifier = Modifier.size(cell)) {
                            SocialMediaImage(
                                fileId = fileId,
                                modifier = Modifier.size(cell),
                                height = cell,
                                previewList = images,
                                previewIndex = absoluteIndex,
                                cornerRadius = 0.dp
                            )
                            if (remaining > 0 && absoluteIndex == list.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clip(RoundedCornerShape(0.dp))
                                        .background(Color.Black.copy(alpha = 0.42f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+$remaining",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.size(cell))
                    }
                }
            }
        }
    }
}

/** 帖子正文 + 图片 + 视频 + AI 富卡片 + 组队卡，列表和详情共用。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SocialPostContent(
    post: SocialPost,
    modifier: Modifier = Modifier,
    showText: Boolean = true,
    showTags: Boolean = true,
    maxVideos: Int = Int.MAX_VALUE,
    maxCards: Int = Int.MAX_VALUE,
    selfUid: String = "",
    onToggleActivityJoin: (() -> Unit)? = null,
    onCreateActivityGroup: (() -> Unit)? = null,
    onCardAction: ((String) -> Unit)? = null,
    onClickTag: ((String) -> Unit)? = null,
    onModuleAction: ((module: String, op: String) -> Unit)? = null,
    onContactAuthor: ((String) -> Unit)? = null,
    onSummarizeCourse: ((String) -> Unit)? = null,
    onAskFoodAi: ((String) -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showText && post.text.isNotBlank()) {
            Text(
                text = post.text,
                color = Color(0xFF263129),
                fontSize = 14.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.1.sp
            )
        }

        if (post.images.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            SocialPostImageGrid(images = post.images)
        }

        post.videos.take(maxVideos).forEachIndexed { index, video ->
            Spacer(Modifier.height(8.dp))
            SocialMediaVideo(
                fileId = video,
                title = if (post.videos.size > 1) "视频 ${index + 1}" else "视频"
            )
        }
        if (post.videos.size > maxVideos) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "还有 ${post.videos.size - maxVideos} 个视频，点进帖子查看",
                color = ImColors.textMuted,
                fontSize = 12.sp
            )
        }

        post.cards.take(maxCards).forEach { card ->
            Spacer(Modifier.height(8.dp))
            RichCard(card = card, onAction = onCardAction)
        }
        if (post.cards.size > maxCards) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "还有 ${post.cards.size - maxCards} 张卡片",
                color = ImColors.textMuted,
                fontSize = 12.sp
            )
        }

        post.product?.let { product ->
            Spacer(Modifier.height(10.dp))
            PostProductCard(
                product = product,
                sellerCreditScore = if (post.anonymous) 0 else post.author.creditScore,
                sellerBadges = if (post.anonymous) emptyList() else post.author.badges
            )
        }

        post.activity?.let { activity ->
            Spacer(Modifier.height(10.dp))
            PostActivityCard(
                activity = activity,
                selfUid = selfUid,
                isOwner = post.mine || (selfUid.isNotBlank() && post.author.uid == selfUid),
                onToggleJoin = onToggleActivityJoin,
                onCreateGroup = onCreateActivityGroup
            )
        }

        val isOwner = post.mine || (selfUid.isNotBlank() && post.author.uid == selfUid)
        post.lostFound?.let { lf ->
            Spacer(Modifier.height(10.dp))
            PostLostFoundCard(
                lf = lf,
                isOwner = isOwner,
                onToggleResolve = onModuleAction?.let { act ->
                    { act("lostFound", if (lf.resolved) "reopen" else "resolve") }
                },
                onContact = if (!post.anonymous) onContactAuthor else null
            )
        }

        post.errand?.let { errand ->
            Spacer(Modifier.height(10.dp))
            PostErrandCard(
                errand = errand,
                selfUid = selfUid,
                isOwner = isOwner,
                onAction = onModuleAction?.let { act -> { op -> act("errand", op) } },
                onContact = if (!post.anonymous) onContactAuthor else null
            )
        }

        post.courseReview?.let { cr ->
            Spacer(Modifier.height(10.dp))
            PostCourseReviewCard(
                cr = cr,
                onSummarize = onSummarizeCourse
            )
        }

        post.carpool?.let { cp ->
            Spacer(Modifier.height(10.dp))
            PostCarpoolCard(
                cp = cp,
                selfUid = selfUid,
                isOwner = isOwner,
                onToggleJoin = onModuleAction?.let { act -> { act("carpool", "toggle") } },
                onCreateGroup = onModuleAction?.let { act -> { act("carpool", "create_group") } }
            )
        }

        post.foodReview?.let { food ->
            Spacer(Modifier.height(10.dp))
            PostFoodReviewCard(
                food = food,
                onAskFoodAi = onAskFoodAi
            )
        }

        post.wanted?.let { wanted ->
            Spacer(Modifier.height(10.dp))
            PostWantedCard(
                wanted = wanted,
                isOwner = isOwner,
                onToggleClose = onModuleAction?.let { act ->
                    { act("wanted", if (wanted.closed) "reopen" else "close") }
                },
                onContact = if (!post.anonymous) onContactAuthor else null
            )
        }

        if (showTags && post.tags.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                post.tags.take(5).forEach { tag ->
                    Text(
                        text = "#$tag",
                        color = SquareColors.tagBlue,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = if (onClickTag != null) {
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .auraSquish(pressedScale = 0.94f) { onClickTag(tag) }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        } else Modifier
                    )
                }
            }
        }
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostActivityCard(
    activity: SocialPostActivity,
    selfUid: String,
    isOwner: Boolean,
    onToggleJoin: (() -> Unit)? = null,
    onCreateGroup: (() -> Unit)? = null
) {
    val joined = selfUid.isNotBlank() && selfUid in activity.members
    val full = activity.members.size >= activity.maxMembers
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SquareColors.brandSoft)
            .border(1.dp, SquareColors.brand.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "组队/活动",
                color = SquareColors.brandDeep,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${activity.members.size}/${activity.maxMembers} 人",
                color = if (full) SquareColors.orangeDeep else SquareColors.brandDeep,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = activity.title,
            color = SquareColors.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
        val meta = listOf(activity.displayTime(), activity.place)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(text = meta, color = SquareColors.sub, fontSize = 12.sp)
        }
        if (activity.memberNames.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                activity.memberNames.take(8).forEach { name ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.85f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(name, color = SquareColors.sub, fontSize = 10.sp)
                    }
                }
            }
        }
        if (onToggleJoin != null || onCreateGroup != null) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onToggleJoin != null && !isOwner) {
                    val enabled = joined || !full
                    // 报名状态底色连续插值，不再硬切。
                    val joinAmount by animateFloatAsState(
                        targetValue = if (joined) 1f else 0f,
                        animationSpec = PocketMotion.move(),
                        label = "activityJoinState"
                    )
                    val joinBg = lerp(
                        if (enabled) SquareColors.brand else SquareColors.line,
                        Color.White,
                        joinAmount
                    )
                    val joinFg = lerp(
                        if (enabled) Color.White else SquareColors.muted,
                        SquareColors.sub,
                        joinAmount
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(joinBg)
                            .auraSquish(pressedScale = 0.96f, enabled = enabled) { onToggleJoin() }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                joined -> "取消报名"
                                full -> "人数已满"
                                else -> "立即报名"
                            },
                            color = joinFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onCreateGroup != null && (isOwner || joined)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SquareColors.surface)
                            .border(1.dp, SquareColors.brand.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .auraSquish(pressedScale = 0.96f) { onCreateGroup() }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activity.groupConvId.isNotBlank()) "进入活动群" else "一键拉群开聊",
                            color = SquareColors.brandDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PostMetaChip(text: String, highlight: Boolean = false) {
    val warm = text.contains("闲置") || text.contains("出售")
    Text(
        text = text,
        color = when {
            !highlight -> SquareColors.sub
            warm -> SquareColors.orangeDeep
            else -> SquareColors.brandDeep
        },
        fontSize = 10.sp,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .widthIn(max = 120.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                when {
                    !highlight -> SquareColors.bg
                    warm -> SquareColors.orangeSoft
                    else -> SquareColors.brandSoft
                }
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

/** 帖子里的商品卡：广场列表、帖子详情、看一看共用。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostProductCard(
    product: SocialPostProduct,
    sellerCreditScore: Int = 0,
    sellerBadges: List<String> = emptyList()
) {
    val cardBrush = if (product.sold) {
        Brush.linearGradient(listOf(SquareColors.bg, SquareColors.bg))
    } else {
        Brush.linearGradient(listOf(Color(0xFFFFF9F2), Color(0xFFFFF1E2)))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBrush)
            .border(1.dp, Color(0xFFE08433).copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "闲置",
                        color = SquareColors.orangeDeep,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = " · ",
                        color = SquareColors.muted,
                        fontSize = 10.sp
                    )
                    Text(
                        text = if (product.sold) "已售" else "在售",
                        color = if (product.sold) SquareColors.muted else SquareColors.brandDeep,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (sellerCreditScore >= 100) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "🛡️ 信用 $sellerCreditScore" +
                                (if ("靠谱卖家" in sellerBadges) " · 靠谱卖家" else ""),
                            color = SquareColors.brandDeep,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = product.title,
                    color = if (product.sold) SquareColors.muted else SquareColors.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOf(
                        product.condition,
                        product.category,
                        product.schoolName.takeIf { it.isNotBlank() }?.let {
                            if (product.sellerVerified) "$it · 已认证" else it
                        }.orEmpty(),
                        product.campus
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = Color(0xFFA07A5D),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = product.priceText,
                color = if (product.sold) SquareColors.muted else SquareColors.orange,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
