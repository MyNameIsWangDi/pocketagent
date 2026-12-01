package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.theme.LocalPocketColors
import com.pocketagent.app.ui.theme.PocketRadius

/**
 * 霜蓝顶栏：一条玻璃胶囊，对应 lvyou `.theme-next .nav-bar`：
 * ```
 * border: 1rpx solid rgba(46,52,110,.10);
 * border-radius: 999rpx;
 * background: rgba(255,255,255,.82);
 * backdrop-filter: blur(20rpx) saturate(150%);
 * box-shadow: 0 18rpx 46rpx rgba(46,52,110,.14);
 * ```
 *
 * Compose 侧用「真实模糊底 + 82% 玻璃填充 + 1dp 冷蓝描边 + 柔和冷蓝投影」逼近，
 * 深色模式换成冷蓝玻璃，不再是灰块。
 */
@Composable
fun FrostTopBar(
    modifier: Modifier = Modifier,
    /** 胶囊高度，默认 56dp */
    height: Dp = 56.dp,
    /** 胶囊内左右留白 */
    contentPadding: PaddingValues = PaddingValues(start = 6.dp, end = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val extra = LocalPocketColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // 玻璃胶囊：投影 → 模糊底 → 玻璃色 → 描边
        RealBlurPanel(
            modifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = extra.navBarShadow,
                    spotColor = extra.navBarShadow
                ),
            shape = CircleShape,
            blurRadius = 26.dp,
            tintColor = extra.navBarFill,
            borderColor = extra.navBarBorder
        ) {}

        // 顶部内高光：让玻璃有“弧面”反光
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(extra.glassHighlight)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * 顶栏内的圆形图标按钮：无独立底色，靠胶囊玻璃承托；
 * 避免暗色下再叠一块灰方块。
 */
@Composable
fun FrostBarIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    size: Dp = 42.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(21.dp),
            tint = tint ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 顶栏标题区：品牌渐变头像 + 主标题 + 副标题（模型 / 连接状态）。
 */
@Composable
fun FrostTopBarTitle(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 32.dp,
    avatarText: String = "P",
    onClick: (() -> Unit)? = null
) {
    val extra = LocalPocketColors.current
    Row(
        modifier = modifier
            .clip(PocketRadius.pillShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(extra.accentGradient),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = avatarText,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )
        }
        Spacer(Modifier.size(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
