package com.pocketagent.app.ui.aura

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.ui.components.rememberActiveLoop
import com.pocketagent.app.ui.theme.PocketMotion
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/** 统一下拉刷新容器：AURA 圆角与配色下也能保持一致的刷新手感。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraPullRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
        content = content
    )
}

/**
 * 跟随式下拉刷新（校园集市样式）：指示器夹在顶部栏和列表之间，高度跟着手指
 * 下拉一起变长，列表整体被推着往下走；过阈值松手触发刷新，指示器停在 52dp
 * 显示转圈，刷新结束回弹收起。
 *
 * 阈值 64dp、最大拉出 110dp、阻尼 0.55、刷新停留 52dp 均与演示稿一致；
 * 拖动时 1:1 跟手，只有松手后的收起 / 停留才走 200ms 缓动。
 */
@Composable
fun AuraFollowPullRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    indicatorBg: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val aura = LocalAuraColors.current
    val pullBg = indicatorBg ?: aura.bg
    val density = LocalDensity.current
    val thresholdPx = with(density) { 64.dp.toPx() }
    val holdPx = with(density) { 52.dp.toPx() }
    val maxPx = with(density) { 110.dp.toPx() }
    val fadePx = with(density) { 24.dp.toPx() }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableFloatStateOf(0f) }
    val shownPx by animateFloatAsState(
        targetValue = if (settling) settleTarget else dragPx,
        animationSpec = if (settling) tween(200, easing = FastOutSlowInEasing) else snap(),
        label = "followPull"
    )
    // 回调放进 remember 里会拿到旧闭包，这里用 rememberUpdatedState 兜住。
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) {
            // 刷新结束：指示器回弹收起。
            settling = true
            settleTarget = 0f
        }
    }
    val connection = remember(thresholdPx, holdPx, maxPx, isRefreshing, listState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && available.y > 0f && atTop && !isRefreshing) {
                    if (settling) {
                        settling = false
                        dragPx = shownPx
                    }
                    dragPx = (dragPx + available.y * 0.55f).coerceAtMost(maxPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragPx > 0f) {
                    val take = (-available.y).coerceAtMost(dragPx)
                    dragPx -= take
                    return Offset(0f, -take)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                // settling 首次组合和每次刷新结束都会置 true，不能拿它当判断依据：
                // 一旦返回 available，Scrollable 会用 velocity - 预消费 得到 0，列表彻底没有惯性。
                if (dragPx <= 0f) return Velocity.Zero
                val trigger = dragPx >= thresholdPx && !isRefreshing
                settling = true
                settleTarget = if (trigger || isRefreshing) holdPx else 0f
                dragPx = 0f
                if (trigger) currentOnRefresh()
                return available
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(connection)
    ) {
        val shownDp = with(density) { shownPx.toDp() }
        val past = shownPx >= thresholdPx
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(shownDp)
                .background(pullBg)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    alpha = (shownPx / fadePx).coerceIn(0f, 1f)
                }
            ) {
                if (isRefreshing) {
                    AuraPullSpinner(tint = aura.brand, track = aura.border)
                } else {
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (past) 180f else 0f,
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "pullArrow"
                    )
                    AuraPullArrow(tint = aura.sub, rotation = arrowRotation)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isRefreshing -> "正在刷新…"
                        past -> "释放刷新"
                        else -> "下拉刷新"
                    },
                    color = aura.sub,
                    fontSize = 13.sp
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** 下拉箭头：14dp 的 V 形折线，过阈值翻转 180°。 */
@Composable
private fun AuraPullArrow(tint: Color, rotation: Float) {
    Canvas(
        modifier = Modifier
            .size(14.dp)
            .rotate(rotation)
    ) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.375f)
            lineTo(w * 0.5f, h * 0.625f)
            lineTo(w * 0.75f, h * 0.375f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** 刷新中的转圈：16dp 圆环，轨道色打底，顶端 1/4 用强调色，0.8s 一圈。 */
@Composable
private fun AuraPullSpinner(tint: Color, track: Color) {
    val spin = rememberActiveLoop(from = 0f, to = 360f, durationMillis = 800)
    Canvas(
        modifier = Modifier
            .size(16.dp)
            .rotate(spin)
    ) {
        val stroke = 2.dp.toPx()
        val r = size.minDimension / 2f - stroke / 2f
        drawCircle(color = track, radius = r, style = Stroke(width = stroke))
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width / 2f - r, size.height / 2f - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = stroke)
        )
    }
}

/** 骨架块：用 AURA 的 soft/card 色做一条缓慢流动的高光。 */
@Composable
fun AuraShimmer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val progress = rememberActiveLoop(
        from = -0.4f,
        to = 1.4f,
        durationMillis = com.pocketagent.app.ui.theme.PocketMotion.shimmerDurationMs
    )
    AuraShimmerBar(progress = progress, modifier = modifier, shape = shape)
}

/** 共享相位的骨架高光：同一屏的骨架共用一次动画，避免几十个独立 transition。 */
@Composable
fun AuraShimmerBar(
    progress: Float,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    dark: Boolean = false
) {
    val aura = LocalAuraColors.current
    val colors = if (dark) {
        listOf(MediaShimmer, MediaCardBg, MediaShimmer)
    } else {
        listOf(aura.soft, aura.card, aura.soft)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = colors,
                    start = Offset(progress * 620f - 220f, 0f),
                    end = Offset(progress * 620f, 260f)
                )
            )
    )
}

/** 会话列表骨架：头像 + 两行文字，比单个转圈更稳。 */
@Composable
fun AuraConversationSkeleton(rows: Int = 6) {
    val aura = LocalAuraColors.current
    val progress = rememberActiveLoop(
        from = -0.4f,
        to = 1.4f,
        durationMillis = com.pocketagent.app.ui.theme.PocketMotion.shimmerDurationMs
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AuraRadius.card))
                    .background(aura.card)
                    .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraShimmerBar(progress, Modifier.size(46.dp), RoundedCornerShape(16.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    AuraShimmerBar(progress, Modifier.fillMaxWidth(0.42f).height(13.dp))
                    Spacer(Modifier.height(8.dp))
                    AuraShimmerBar(progress, Modifier.fillMaxWidth(0.78f).height(11.dp))
                }
                Spacer(Modifier.width(10.dp))
                AuraShimmerBar(progress, Modifier.size(10.dp), CircleShape)
            }
        }
    }
}

/** 广场帖子骨架：头像行 + 正文 + 图片块。dark 用于精选页的黑底内容区。 */
@Composable
fun AuraPostSkeleton(rows: Int = 3, dark: Boolean = false) {
    val aura = LocalAuraColors.current
    val cardColor = if (dark) MediaCardBg else aura.card
    val lineColor = if (dark) MediaLine else aura.border
    val progress = rememberActiveLoop(
        from = -0.4f,
        to = 1.4f,
        durationMillis = com.pocketagent.app.ui.theme.PocketMotion.shimmerDurationMs
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AuraRadius.card))
                    .background(cardColor)
                    .border(1.dp, lineColor, RoundedCornerShape(AuraRadius.card))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AuraShimmerBar(progress, Modifier.size(36.dp), CircleShape, dark)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        AuraShimmerBar(progress, Modifier.fillMaxWidth(0.3f).height(12.dp), dark = dark)
                        Spacer(Modifier.height(6.dp))
                        AuraShimmerBar(progress, Modifier.fillMaxWidth(0.18f).height(9.dp), dark = dark)
                    }
                }
                Spacer(Modifier.height(12.dp))
                AuraShimmerBar(progress, Modifier.fillMaxWidth().height(12.dp), dark = dark)
                Spacer(Modifier.height(7.dp))
                AuraShimmerBar(
                    progress,
                    Modifier.fillMaxWidth(if (index % 2 == 0) 0.72f else 0.86f).height(12.dp),
                    dark = dark
                )
                if (index == 0) {
                    Spacer(Modifier.height(12.dp))
                    AuraShimmerBar(
                        progress,
                        Modifier.fillMaxWidth().height(150.dp),
                        RoundedCornerShape(14.dp),
                        dark
                    )
                }
            }
        }
    }
}

/** 通用空态卡片：图标 / 标题 / 说明 / 主次按钮。 */
@Composable
fun AuraEmptyCard(
    glyph: String,
    title: String,
    subtitle: String,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AuraRadius.heroCard))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.heroCard))
            .padding(horizontal = 26.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(aura.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, fontSize = 24.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = aura.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(
            subtitle,
            color = aura.sub,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (primaryLabel != null && onPrimary != null) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (secondaryLabel != null && onSecondary != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(aura.soft)
                            .auraSquish { onSecondary() }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(secondaryLabel, color = aura.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(aura.brand)
                        .auraSquish { onPrimary() }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        primaryLabel,
                        color = if (aura.isDark) aura.bubbleOutText else androidx.compose.ui.graphics.Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** 触底自动加载：离底部剩 2 个 item 时触发一次。 */
@Composable
fun AuraAutoLoadMore(
    listState: LazyListState,
    enabled: Boolean,
    loading: Boolean,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(listState, enabled, loading) {
        if (!enabled || loading) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (last, total) ->
                if (total > 0 && last >= total - 2) onLoadMore()
            }
    }
}

/** 列表尾部：加载中 / 上拉加载 / 已经到底。 */
@Composable
fun AuraListFooter(
    loading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    exhaustedText: String = "已经到底啦",
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            loading -> Text("正在加载…", color = aura.sub, fontSize = 12.sp)
            hasMore -> Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(aura.soft)
                    .auraSquish { onLoadMore() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("加载更多", color = aura.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            else -> Text(exhaustedText, color = aura.sub.copy(alpha = 0.7f), fontSize = AuraType.label)
        }
    }
}

/** 统一最小点击区，避免 AURA 的小圆角图标按钮难以点中。 */
fun Modifier.auraTouchTarget(size: Dp = 44.dp): Modifier = this.size(size)
