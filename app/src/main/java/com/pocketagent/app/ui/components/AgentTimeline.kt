package com.pocketagent.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * RikkaHub 风格消息操作面板：长按消息后弹出的底部抽屉。
 */
@Composable
fun MessageActionSheetContent(
    canRegenerate: Boolean,
    canCopy: Boolean,
    canEdit: Boolean = false,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    val extra = LocalPocketColors.current
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        Spacer(Modifier.height(14.dp))

        if (canCopy) {
            ActionRow(
                icon = Icons.Outlined.ContentCopy,
                label = "复制内容",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onCopy
            )
            HorizontalDivider(color = extra.borderSoft)
        }
        if (canRegenerate) {
            ActionRow(
                icon = Icons.Outlined.Refresh,
                label = "重新生成回复",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onRegenerate
            )
            HorizontalDivider(color = extra.borderSoft)
        }
        if (canEdit) {
            ActionRow(
                icon = Icons.Outlined.Edit,
                label = "编辑并重新发送",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onEdit
            )
            HorizontalDivider(color = extra.borderSoft)
        }
        ActionRow(
            icon = Icons.Outlined.DeleteOutline,
            label = "删除这条消息",
            tint = MaterialTheme.colorScheme.error,
            onClick = onDelete
        )
        HorizontalDivider(color = extra.borderSoft)
        ActionRow(
            icon = Icons.Outlined.SmartToy,
            label = "取消",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onCancel
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            fontWeight = FontWeight.Medium
        )
    }
}

/** 时间线节点类型 */
enum class StepKind { THINKING, TEXT, TOOL, DONE, PLAN, REFLECT, REMEMBER }

data class AgentStep(
    val kind: StepKind,
    val title: String,
    val detail: String? = null
)

/**
 * Agent 执行步骤时间线（参考 Mobile-Agent / AppAgent 的步骤日志呈现）。
 */
@Composable
fun AgentTimeline(
    steps: List<AgentStep>,
    modifier: Modifier = Modifier,
    expandedIndex: Int? = null,
    onStepClick: ((Int) -> Unit)? = null
) {
    val extra = LocalPocketColors.current

    Column(modifier = modifier) {
        steps.forEachIndexed { index, step ->
            val isLast = index == steps.lastIndex
            val accent = when (step.kind) {
                StepKind.THINKING -> extra.thinkingAccent
                StepKind.TEXT -> MaterialTheme.colorScheme.onSurface
                StepKind.TOOL, StepKind.PLAN -> extra.toolAccent
                StepKind.DONE, StepKind.REMEMBER -> MaterialTheme.colorScheme.primary
                StepKind.REFLECT -> extra.coral
            }
            val icon = when (step.kind) {
                StepKind.THINKING -> Icons.Outlined.Psychology
                StepKind.TEXT -> Icons.Outlined.ChatBubbleOutline
                StepKind.TOOL -> Icons.Outlined.Build
                StepKind.PLAN -> Icons.Outlined.AccountTree
                StepKind.REFLECT -> Icons.Outlined.VerifiedUser
                StepKind.REMEMBER -> Icons.Outlined.BookmarkAdd
                StepKind.DONE -> Icons.Outlined.Check
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                // Rail
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                    }
                    if (!isLast) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(if (expandedIndex == index) 44.dp else 26.dp)
                                .background(extra.borderSubtle)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (isLast) 0.dp else 10.dp)
                        .then(
                            if (step.detail != null && onStepClick != null) {
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStepClick(index) }
                            } else Modifier
                        )
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (step.detail != null && expandedIndex == index) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = extra.surfaceSoft,
                            border = BorderStroke(1.dp, extra.borderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            // 最大高度 220dp，超出在框内滚动
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (step.detail != null) {
                        Text(
                            text = step.detail.replace("\n", " ").take(60),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
