package com.pocketagent.app.ui.aura

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.screens.im.ImRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 左侧推入式侧栏：主页整体跟着手指右移，左侧面板从屏幕外被推出来。
 *
 * - 页面上任意位置往右横滑都能把侧栏拉出来（对齐聊天页那套抽屉），
 *   竖向滚动和左滑不会被打断：先看初始方向，横向明显才接管。
 * - 关闭态左边缘还留一条 40dp 的拖拽带，兼顾从系统手势区边缘拉起。
 * - 拖拽过程中进度直接由手指位移驱动（无动画层），松手按位移与速度决定开合，
 *   收尾用 tween 而不是 spring，避免回弹。
 */
@Composable
fun AuraLeftPushDrawer(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    panelWidthFraction: Float = 0.8f,
    panel: @Composable (close: () -> Unit) -> Unit,
    content: @Composable () -> Unit
) {
    val aura = LocalAuraColors.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fullWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val panelPx = fullWidth * panelWidthFraction
        val density = LocalDensity.current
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
                        durationMillis = if (want) 250 else 200,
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
                        durationMillis = if (open) 250 else 200,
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

        // 主页内容在上层：跟手右移，抬一层阴影做出“被推开”的层次。
        // 手势挂在整块内容上：页面上任何位置往右横滑都能拉出侧栏。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = panelPx * progress
                    shadowElevation = 20.dp.toPx() * progress
                    shape = RoundedCornerShape(0.dp)
                    clip = false
                }
                .auraDrawerDrag(
                    panelPx = panelPx,
                    readProgress = { progress },
                    onDrag = onDrag,
                    onDragging = { dragging = it },
                    onSettle = settle,
                    horizontalOnly = true
                )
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
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(topEnd = 15.dp, bottomEnd = 15.dp),
                                clip = false
                            )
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

        // 打开后右侧是遮罩：点击关闭，横拖也跟随收回去。
        if (open) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(1f - panelWidthFraction)
                    .auraDrawerDrag(panelPx, { progress }, onDrag, { dragging = it }, settle)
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
    onSettle: (Boolean) -> Unit,
    // 铺在整块内容上时必须先判定方向：竖向滚动交给页面，关闭态的左滑也交给页面（翻页用）。
    horizontalOnly: Boolean = false
): Modifier = pointerInput(panelPx, horizontalOnly) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        var accumX = 0f
        var accumY = 0f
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
            val dy = change.position.y - change.previousPosition.y
            if (!active) {
                accumX += dx
                accumY += dy
                if (horizontalOnly) {
                    // 竖向先过阈值：判为滚动，直接放手。
                    if (abs(accumY) >= slop && abs(accumY) > abs(accumX)) break
                    if (abs(accumX) < slop || abs(accumX) <= abs(accumY) * 1.2f) continue
                    // 已经收起的状态下往左滑是页面自己的横滑，不抢。
                    if (latest <= 0.001f && accumX < 0f) break
                } else {
                    if (abs(accumX) < slop) continue
                }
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
                    vx >= 650f -> true
                    vx <= -650f -> false
                    else -> latest > 0.45f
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