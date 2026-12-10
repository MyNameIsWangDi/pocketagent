package com.pocketagent.app.ui.aura

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.screens.im.ImRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * 首页左侧栏，手感对齐聊天页那套 DismissibleNavigationDrawer：
 *
 * - 面板固定 304dp、直角贴左边，不铺圆角也不做投影，避免和屏幕边缘留缝；
 * - 整块主页跟着手指一起右移被「推」到一边，不是盖一层浮层；
 * - 露出的区域随进度加深一层遮罩（0 → 32% 黑），点遮罩收起；
 * - 松手按 M3 抽屉的规则吸附：位移过半或往右甩超过 400dp/s 就开，
 *   反向同理；收尾用 tween 不用 spring，不回弹。
 * - 关闭态只有左边缘 40dp 的拖拽带可拉起，不抢页面内的横滑手势。
 */
@Composable
fun AuraLeftPushDrawer(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    panelWidth: Dp = 304.dp,
    panel: @Composable (close: () -> Unit) -> Unit,
    content: @Composable () -> Unit
) {
    val aura = LocalAuraColors.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fullWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current
        // 窄屏（<360dp）时按 92% 收一点，避免内容只剩一条缝。
        val panelPx = min(with(density) { panelWidth.toPx() }, fullWidth * 0.92f)
        val scope = rememberCoroutineScope()
        var progress by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val jobRef = remember { arrayOfNulls<Job>(1) }

        val settle: (Boolean) -> Unit = { want ->
            jobRef[0]?.cancel()
            jobRef[0] = scope.launch {
                animate(
                    initialValue = progress,
                    targetValue = if (want) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (want) 260 else 210,
                        easing = FastOutSlowInEasing
                    )
                ) { value, _ -> progress = value }
                onOpenChange(want)
            }
        }

        // 手势直接改 progress，动画只负责收尾，保证跟手没有滞后。
        val onDrag: (Float) -> Unit = { value ->
            jobRef[0]?.cancel()
            progress = value
        }

        // 外部改了 open（返回键、代码调用）时同步动画；拖拽中不打断手指。
        LaunchedEffect(open) {
            val target = if (open) 1f else 0f
            if (!dragging && abs(progress - target) > 0.005f) {
                jobRef[0]?.cancel()
                animate(
                    initialValue = progress,
                    targetValue = target,
                    animationSpec = tween(
                        durationMillis = if (open) 260 else 210,
                        easing = FastOutSlowInEasing
                    )
                ) { value, _ -> progress = value }
            }
        }

        // 面板在下层：内容右移后左侧露出它。面板上也能往左拖收回。
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(with(density) { panelPx.toDp() })
                .graphicsLayer { translationX = -panelPx * (1f - progress) }
                .auraDrawerDrag(panelPx, { progress }, onDrag, { dragging = it }, settle)
        ) {
            panel { settle(false) }
        }

        // 主页内容在上层：跟手右移，被推到一边。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = panelPx * progress }
        ) {
            content()

            if (!open) {
                // 40dp 的拖拽带跨越系统边缘手势区，点一下把手也能直接展开。
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(40.dp)
                        .auraDrawerDrag(panelPx, { progress }, onDrag, { dragging = it }, settle),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 120.dp)
                            .width(26.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(topEnd = 15.dp, bottomEnd = 15.dp))
                            .background(aura.card)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null
                            ) { settle(true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            repeat(3) {
                                Box(
                                    Modifier
                                        .size(3.dp)
                                        .clip(CircleShape)
                                        .background(aura.sub.copy(alpha = 0.5f))
                                )
                                if (it < 2) Spacer(Modifier.height(3.dp))
                            }
                        }
                    }
                }
            }
        }

        // 遮罩：只盖住被推开的区域，随进度加深；不接手势（点击交给下面的关闭层）。
        Canvas(Modifier.fillMaxSize()) {
            if (progress > 0.001f) {
                val left = panelPx * progress
                drawRect(
                    color = Color.Black.copy(alpha = 0.32f * progress),
                    topLeft = Offset(left, 0f),
                    size = Size((size.width - left).coerceAtLeast(0f), size.height)
                )
            }
        }

        // 打开后点空白处收起。
        if (open) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(with(density) { (fullWidth - panelPx).toDp() })
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { settle(false) }
            )
        }
    }
}

private fun Modifier.auraDrawerDrag(
    panelPx: Float,
    readProgress: () -> Float,
    onDrag: (Float) -> Unit,
    onDragging: (Boolean) -> Unit,
    onSettle: (Boolean) -> Unit
): Modifier = pointerInput(panelPx) {
    // 对齐 M3 AnchoredDraggable：位移过半、或速度超过 400dp/s 就吸附。
    val velocityThreshold = 400.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var accum = 0f
        var active = false
        var latest = readProgress()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) break
            val dx = change.position.x - change.previousPosition.x
            if (!active) {
                accum += dx
                if (abs(accum) < viewConfiguration.touchSlop) continue
                active = true
                onDragging(true)
            }
            change.consume()
            // 往右拖是展开，往左拖是收回。
            latest = (latest + dx / panelPx).coerceIn(0f, 1f)
            onDrag(latest)
        }
        if (active) {
            onDragging(false)
            val vx = tracker.calculateVelocity().x
            onSettle(
                when {
                    vx >= velocityThreshold -> true
                    vx <= -velocityThreshold -> false
                    else -> latest > 0.5f
                }
            )
        }
    }
}

/**
 * 左侧面板内容：个人卡片 + 八个快捷入口 + 三组常用设置。
 */
@Composable
internal fun AuraSidePanel(
    me: SocialProfile?,
    friendCount: Int,
    favoriteCount: Int,
    visitorCount: Int,
    unreadTotal: Int,
    onClose: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onOpenCanteen: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenAiChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    // 先收起面板再跳转，避免返回时还停在打开状态。
    val go: (() -> Unit) -> Unit = { action ->
        onClose()
        action()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(aura.brandSoft, aura.bg, aura.bg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "快捷面板",
                color = aura.text,
                fontSize = AuraType.title,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(aura.soft)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "收起",
                    tint = aura.sub,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // ---------------- 个人卡片 ----------------
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AuraRadius.card))
                .background(aura.card)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {
                    val self = me
                    if (self != null) go { onOpenRoute(ImRoute.Person(self, false)) }
                }
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImAvatar(
                    text = me?.displayName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 52.dp,
                    avatarUrl = me?.avatarUrl.orEmpty()
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = me?.displayName.orEmpty().ifBlank { "未登录" },
                        color = aura.text,
                        fontSize = AuraType.titleSm,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = listOf(
                            me?.schoolName.orEmpty(),
                            me?.campusBadge.orEmpty()
                        ).firstOrNull { it.isNotBlank() } ?: "还没有绑定学校",
                        color = aura.sub,
                        fontSize = AuraType.label,
                        maxLines = 1
                    )
                }
                Icon(
                    Icons.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = aura.sub.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AuraRadius.control))
                    .background(aura.soft.copy(alpha = 0.55f))
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SideStat("好友", friendCount, Modifier.weight(1f))
                SideStat("收藏", favoriteCount, Modifier.weight(1f))
                SideStat("访客", visitorCount, Modifier.weight(1f))
            }
        }

        // ---------------- 快捷入口 ----------------
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AuraRadius.card))
                .background(aura.card)
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            val tiles = listOf(
                SideTile("AI 助手", aura.iris) { go { onOpenAiChat() } }
                    .withIcon(Icons.Outlined.AutoAwesome),
                SideTile("扫一扫", aura.brandInk) { go { onOpenScan() } }
                    .withIcon(Icons.Outlined.QrCodeScanner),
                SideTile("我的码", aura.brandInk) { go { onOpenRoute(ImRoute.MyQr) } }
                    .withIcon(Icons.Outlined.QrCode2),
                SideTile("全局搜索", aura.sub) { go { onOpenRoute(ImRoute.OmniSearch()) } }
                    .withIcon(Icons.Outlined.Search),
                SideTile("食堂美食", aura.amber) { go { onOpenCanteen() } }
                    .withAuraIcon(AuraIconKey.CITYWALK),
                SideTile("通知", aura.coral) {
                    go { onOpenRoute(ImRoute.Notifications) }
                }.withIcon(Icons.Outlined.Notifications).withBadge(unreadTotal),
                SideTile("我的收藏", aura.brandInk) { go { onOpenRoute(ImRoute.ProfileCollections) } }
                    .withIcon(Icons.Outlined.Bookmark),
                SideTile("设置", aura.sub) { go { onOpenRoute(ImRoute.Settings) } }
                    .withIcon(Icons.Outlined.Settings)
            )
            tiles.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { tile ->
                        SideTileView(tile, Modifier.weight(1f))
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // ---------------- 分组列表 ----------------
        SideGroup(title = "内容") {
            SideRow("我的动态", Icons.Outlined.ChatBubbleOutline, aura.brandInk) {
                go { onOpenRoute(ImRoute.MyPosts) }
            }
            SideRow("我的收藏", Icons.Outlined.FavoriteBorder, aura.coral) {
                go { onOpenRoute(ImRoute.ProfileCollections) }
            }
            SideRow("编辑资料", Icons.Outlined.Edit, aura.iris) {
                go { onOpenRoute(ImRoute.EditProfile) }
            }
        }

        SideGroup(title = "校园") {
            SideRow("学校认证", Icons.Outlined.School, aura.brandInk) {
                go { onOpenRoute(ImRoute.SchoolBind) }
            }
            SideRow("课表", Icons.Outlined.Menu, aura.sub) {
                go { onOpenRoute(ImRoute.Schedule) }
            }
            SideRow("倒数日", Icons.Outlined.LocalFireDepartment, aura.amber) {
                go { onOpenRoute(ImRoute.Countdowns) }
            }
            SideRow("成长周报", Icons.Outlined.EmojiEvents, aura.amber) {
                go { onOpenRoute(ImRoute.WeeklyReport) }
            }
        }

        SideGroup(title = "安全与偏好") {
            SideRow("隐私设置", Icons.Outlined.Lock, aura.sub) {
                go { onOpenRoute(ImRoute.Privacy) }
            }
            SideRow("设置", Icons.Outlined.Settings, aura.sub) {
                go { onOpenRoute(ImRoute.Settings) }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SideStat(label: String, value: Int, modifier: Modifier = Modifier) {
    val aura = LocalAuraColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (value > 999) "999+" else value.toString(),
            color = aura.text,
            fontSize = AuraType.titleSm,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
        Text(text = label, color = aura.sub, fontSize = AuraType.caption)
    }
}

private data class SideTile(
    val label: String,
    val tint: Color,
    val icon: ImageVector? = null,
    val auraIcon: AuraIconKey? = null,
    val badge: Int = 0,
    val onClick: () -> Unit
) {
    fun withIcon(vector: ImageVector) = copy(icon = vector)
    fun withAuraIcon(key: AuraIconKey) = copy(auraIcon = key)
    fun withBadge(count: Int) = copy(badge = count)
}

@Composable
private fun SideTileView(tile: SideTile, modifier: Modifier = Modifier) {
    val aura = LocalAuraColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AuraRadius.squircle))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = tile.onClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tile.tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                val vector = tile.icon
                if (vector != null) {
                    Icon(
                        imageVector = vector,
                        contentDescription = null,
                        tint = tile.tint,
                        modifier = Modifier.size(21.dp)
                    )
                } else {
                    AuraIcon(
                        key = tile.auraIcon ?: AuraIconKey.SPARK,
                        tint = tile.tint,
                        size = 21.dp
                    )
                }
            }
            if (tile.badge > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(aura.coral)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = tile.label,
            color = aura.sub,
            fontSize = AuraType.caption,
            maxLines = 1
        )
    }
}

@Composable
private fun SideGroup(title: String, content: @Composable () -> Unit) {
    val aura = LocalAuraColors.current
    Spacer(Modifier.height(16.dp))
    Text(
        text = title,
        color = aura.sub,
        fontSize = AuraType.caption,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AuraRadius.card))
            .background(aura.card)
    ) {
        content()
    }
}

@Composable
private fun SideRow(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val aura = LocalAuraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = aura.text,
            fontSize = AuraType.bodySm,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = aura.sub.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
    }
}