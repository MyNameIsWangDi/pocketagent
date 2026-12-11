package com.pocketagent.app.ui.screens.forum

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.ui.aura.LocalAuraColors
import com.pocketagent.app.ui.components.shimmerSweep

/**
 * 学校论坛交付包的设计令牌。
 *
 * 设计稿按 750px @2x 标注，这里全部除以 2 换算成 dp / sp。
 * 文档未覆盖深色模式，深色取值按同一层级关系推导，避免纯白卡片刺眼。
 */
internal data class ForumColors(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val text: Color,
    val sub: Color,
    val weak: Color,
    val border: Color,
    val primary: Color,
    val primarySoft: Color,
    val primaryInk: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val glass: Color
)

internal fun forumColors(dark: Boolean): ForumColors = if (dark) {
    ForumColors(
        dark = true,
        bg = Color(0xFF0C0D10),
        card = Color(0xFF16181F),
        cardAlt = Color(0xFF1F222C),
        text = Color(0xFFF3F5F8),
        sub = Color(0xFF9098A6),
        weak = Color(0xFF6B7280),
        border = Color(0xFF2A2D36),
        primary = Color(0xFF8B7CFF),
        primarySoft = Color(0x298B7CFF),
        primaryInk = Color(0xFFC7C0FF),
        success = Color(0xFF1FE0A1),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFF6B63),
        heroStart = Color(0xFF2A2560),
        heroEnd = Color(0xFF0F3B36),
        glass = Color(0xE61A1D26)
    )
} else {
    ForumColors(
        dark = false,
        bg = Color(0xFFF9F9FB),
        card = Color(0xFFFFFFFF),
        cardAlt = Color(0xFFF4F5F8),
        text = Color(0xFF0F1419),
        sub = Color(0xFF6B7280),
        weak = Color(0xFF9CA3AF),
        border = Color(0xFFE7E7EA),
        primary = Color(0xFF5046E5),
        primarySoft = Color(0xFFEDEBFF),
        primaryInk = Color(0xFF3F37C9),
        success = Color(0xFF10B981),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFEF4444),
        heroStart = Color(0xFF4F46E5),
        heroEnd = Color(0xFF0F766E),
        glass = Color(0xF2FFFFFF)
    )
}

@Composable
internal fun rememberForumColors(): ForumColors {
    val dark = LocalAuraColors.current.isDark
    return remember(dark) { forumColors(dark) }
}

internal object ForumDimens {
    val pagePadding = 16.dp
    val cardRadius = 10.dp
    val chipRadius = 12.dp
    val heroHeight = 260.dp
    val topBarHeight = 44.dp
    val channelHeight = 44.dp
    val bottomBarHeight = 49.dp
    val avatar = 28.dp
    val circleAvatar = 44.dp
    val iconTile = 40.dp
    val actionHeight = 24.dp
}

internal object ForumType {
    val heroTitle = 26.sp
    val heroSub = 13.sp
    val pageTitle = 18.sp
    val sectionTitle = 15.sp
    val cardTitle = 14.sp
    val body = 13.sp
    val label = 12.sp
    val micro = 11.sp
    val bottomLabel = 10.sp
}

internal enum class ForumContentState { Loading, Ready, Empty, Error, NoPermission }

/**
 * 状态页：加载 / 空 / 错误 / 无权限共用一套结构，插画位用矢量图标代替切图。
 */
@Composable
internal fun ForumStateView(
    state: ForumContentState,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
    bodyOverride: String? = null,
    actionOverride: String? = null,
    onAction: () -> Unit = {}
) {
    val c = rememberForumColors()
    val icon: ImageVector = when (state) {
        ForumContentState.Loading -> Icons.Outlined.Refresh
        ForumContentState.Empty -> Icons.Outlined.Groups
        ForumContentState.Error -> Icons.Outlined.WifiOff
        ForumContentState.NoPermission -> Icons.Outlined.Lock
        ForumContentState.Ready -> Icons.Outlined.Home
    }
    val title = titleOverride ?: when (state) {
        ForumContentState.Loading -> "正在加载"
        ForumContentState.Empty -> "这里还没有新动态"
        ForumContentState.Error -> "内容加载失败"
        ForumContentState.NoPermission -> "暂无访问权限"
        ForumContentState.Ready -> ""
    }
    val body = bodyOverride ?: when (state) {
        ForumContentState.Loading -> "正在为你整理校园里的新鲜事"
        ForumContentState.Empty -> "发一条动态，让同学认识你"
        ForumContentState.Error -> "网络开小差了，请稍后再试"
        ForumContentState.NoPermission -> "完成身份认证后即可解锁"
        ForumContentState.Ready -> ""
    }
    val action = actionOverride ?: when (state) {
        ForumContentState.Loading -> ""
        ForumContentState.Empty -> "去发布"
        ForumContentState.Error -> "重新加载"
        ForumContentState.NoPermission -> "去认证"
        ForumContentState.Ready -> ""
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(c.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, color = c.text, fontSize = ForumType.sectionTitle, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            color = c.sub,
            fontSize = ForumType.body,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        if (action.isNotBlank()) {
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.primary)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 22.dp, vertical = 9.dp)
            ) {
                Text(action, color = Color.White, fontSize = ForumType.label, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** 论坛骨架屏：与真实卡片同高，避免数据回来时列表跳动。 */
@Composable
internal fun ForumSkeletonList(modifier: Modifier = Modifier, showHero: Boolean = true) {
    val c = rememberForumColors()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = ForumDimens.pagePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showHero) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(ForumDimens.cardRadius))
                    .background(c.cardAlt)
                    .shimmerSweep()
            )
        }
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ForumDimens.cardRadius))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(ForumDimens.cardRadius))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c.cardAlt)
                            .shimmerSweep()
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .height(12.dp)
                            .width(96.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.cardAlt)
                            .shimmerSweep()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(c.cardAlt)
                        .shimmerSweep()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.cardAlt)
                        .shimmerSweep()
                )
            }
        }
    }
}

/**
 * 底部五栏：首页 / 圈子 / 发布 / 消息 / 我的。发布做成主色圆形强调。
 */
@Composable
internal fun ForumBottomBar(
    active: Int,
    colors: ForumColors,
    onSelect: (Int) -> Unit
) {
    val items = listOf(
        Icons.Outlined.Home to "首页",
        Icons.Outlined.Groups to "圈子",
        Icons.Outlined.Add to "发布",
        Icons.Outlined.ChatBubbleOutline to "消息",
        Icons.Outlined.Person to "我的"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .border(width = 0.5.dp, color = colors.border)
            .navigationBarsPadding()
            .height(ForumDimens.bottomBarHeight)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, (icon, label) ->
            val selected = index == active
            if (index == 2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                val tint by animateColorAsState(
                    targetValue = if (selected) colors.primary else colors.weak,
                    label = "forumTabTint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label,
                        color = tint,
                        fontSize = ForumType.bottomLabel,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/** 论坛通用点击态：0.97 缩放由 AURA 的 auraSquish 统一处理，这里只提供列表项外壳。 */
@Composable
internal fun ForumCard(
    colors: ForumColors,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(ForumDimens.cardRadius))
        .background(colors.card)
        .border(1.dp, colors.border, RoundedCornerShape(ForumDimens.cardRadius))
    Column(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base
    ) {
        content()
    }
}

@Composable
internal fun ForumTag(
    text: String,
    colors: ForumColors,
    tint: Color = colors.primary,
    background: Color = colors.primarySoft
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(text, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

/** 设计稿里的头图渐变；没有真实校景时用它兜底，保证版式不塌。 */
internal fun forumHeroBrush(colors: ForumColors): Brush = Brush.linearGradient(
    listOf(colors.heroStart, colors.heroEnd)
)
