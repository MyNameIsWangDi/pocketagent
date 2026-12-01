package com.pocketagent.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.theme.LocalPocketColors
import com.pocketagent.app.ui.theme.PocketRadius
import com.pocketagent.app.ui.theme.PocketShadow
import com.pocketagent.app.ui.theme.PocketSpacing

/** 霜蓝基础卡片：白/深表面 + 1dp 冷蓝描边 + 轻阴影。 */
@Composable
fun PocketCard(
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    shape: androidx.compose.ui.graphics.Shape = PocketRadius.cardShape,
    content: @Composable () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = extra.cardElevated,
        border = border ?: BorderStroke(1.dp, extra.borderSubtle),
        shadowElevation = PocketShadow.cardElevation
    ) {
        content()
    }
}

/** 卡片内统一横向间距。 */
@Composable
fun PocketCardRow(
    modifier: Modifier = Modifier,
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(PocketSpacing.lg),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Row(
        modifier = modifier.padding(padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PocketSpacing.md),
        content = content
    )
}

/** 主操作按钮：品牌蓝渐变 + 全圆角胶囊。 */
@Composable
fun PocketPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    val extra = LocalPocketColors.current
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = PocketRadius.pillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = extra.surfaceSoft,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = PocketSpacing.xl,
            vertical = PocketSpacing.md
        )
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(PocketSpacing.sm))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

/** 次操作按钮：浅底描边胶囊。 */
@Composable
fun PocketOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = PocketRadius.pillShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = PocketSpacing.xl,
            vertical = PocketSpacing.md
        )
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(PocketSpacing.sm))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

/** 筛选 / 角色 / 能力标签。 */
@Composable
fun PocketChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val extra = LocalPocketColors.current
    Surface(
        modifier = modifier.clip(PocketRadius.pillShape),
        shape = PocketRadius.pillShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else extra.cardElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extra.borderSubtle
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = PocketSpacing.md, vertical = PocketSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PocketSpacing.xs)
        ) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

/** 页面分区标题。 */
@Composable
fun PocketSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PocketSpacing.xs)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 子页面玻璃顶栏：返回 + 标题 + 右侧动作。 */
@Composable
fun PocketTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: @Composable (() -> Unit)? = null
) {
    val extra = LocalPocketColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = PocketSpacing.lg, vertical = PocketSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PocketSpacing.md)
    ) {
        Surface(
            shape = PocketRadius.controlShape,
            color = extra.cardElevated,
            border = BorderStroke(1.dp, extra.borderSubtle)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        action?.invoke()
    }
}

/** 品牌头像 / 入口图标。 */
@Composable
fun PocketAvatar(
    text: String,
    modifier: Modifier = Modifier,
    background: Brush? = null
) {
    val extra = LocalPocketColors.current
    Box(
        modifier = modifier
            .clip(PocketRadius.controlShape)
            .background(background ?: extra.accentGradient),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
