package com.pocketagent.app.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * AI 卡片渲染：网页 / 列表 / 数据 / 富文本 / 账本 / 提醒 / 链接 / 步骤 / 确认卡。
 */
@Composable
fun RichCard(
    card: CardPayload,
    modifier: Modifier = Modifier,
    onAction: ((String) -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    /** 计划卡：用户直接点某一步即可勾选（不必等 AI 回报）。参数为 (goalId, 步骤序号从 0 开始)。 */
    onPlanStepToggle: ((Long, Int) -> Unit)? = null
) {
    val extra = LocalPocketColors.current
    val context = LocalContext.current

    // 网页卡：直接在卡片内嵌 WebView 浏览，不跳转外部浏览器
    if (card.type == "web") {
        if (card.html.isNullOrBlank() && card.url.isNullOrBlank()) {
            MissingWebContentCard(card = card, modifier = modifier)
        } else {
            InlineWebCard(
                title = card.title,
                subtitle = card.subtitle,
                url = card.url,
                html = card.html,
                modifier = modifier
            )
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            runCatching {
                                card.accent?.let { Color(android.graphics.Color.parseColor(it)) }
                            }.getOrNull()?.let { SolidColor(it) } ?: extra.accentGradient
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!card.emoji.isNullOrBlank()) {
                        Text(text = card.emoji, fontSize = 14.sp)
                    } else {
                        Icon(
                            imageVector = when (card.type) {
                                "web" -> Icons.Outlined.Language
                                "ledger" -> Icons.Outlined.AccountBalanceWallet
                                "reminder" -> Icons.Outlined.NotificationsActive
                                "links" -> Icons.Outlined.Link
                                "steps" -> Icons.Outlined.FormatListNumbered
                                "confirm" -> Icons.Outlined.HelpOutline
                                else -> Icons.Outlined.AutoAwesome
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    card.subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Stats row
            if (card.stats.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.surfaceSoft)
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    card.stats.take(3).forEach { stat ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stat.value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = stat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Items list
            if (card.items.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                val numbered = card.type == "steps"
                val asLinks = card.type == "links"
                // 计划卡：副标题形如 PLAN:<goalId>:<done>:<total>，用于画进度条
                val planProgress = remember(card.subtitle) {
                    parsePlanProgress(card.subtitle)
                }
                if (planProgress != null && planProgress.third > 0) {
                    LinearProgressIndicator(
                        progress = { planProgress.second.toFloat() / planProgress.third },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = extra.thinkingAccent,
                        trackColor = extra.surfaceSoft
                    )
                    Spacer(Modifier.height(8.dp))
                }
                card.items.take(if (asLinks) 8 else 12).forEachIndexed { index, item ->
                    // 步骤完成状态：label 以 ✅ 开头视为完成
                    val stepDone = numbered && (item.label.startsWith("✅") ||
                        item.label.startsWith("☑") ||
                        item.label.startsWith("[x]"))
                    val label = if (numbered) {
                        item.label.removePrefix("✅").removePrefix("⬜")
                            .removePrefix("☑").removePrefix("[x]").trimStart()
                    } else item.label
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                enabled = item.url != null ||
                                    (numbered && planProgress != null && onPlanStepToggle != null)
                            ) {
                                if (numbered && planProgress != null && onPlanStepToggle != null) {
                                    // 点一步直接勾选/取消，本机生效，不等 AI
                                    onPlanStepToggle(planProgress.first, index)
                                } else {
                                    item.url?.let { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (numbered) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (stepDone) extra.successContainer else extra.thinkingBg),
                                contentAlignment = Alignment.Center
                            ) {
                                if (stepDone) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = extra.success
                                    )
                                } else {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.thinkingAccent
                                    )
                                }
                            }
                        } else if (asLinks) {
                            Icon(
                                Icons.Outlined.Link,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(extra.coral)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (stepDone) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = if (asLinks) 2 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            (item.hint ?: if (asLinks) item.url else null)?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        item.value?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        // 计划卡：右侧显式勾选按钮，明确可点
                        if (numbered && planProgress != null && onPlanStepToggle != null) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (stepDone) extra.successContainer else extra.thinkingBg
                                    )
                                    .clickable {
                                        onPlanStepToggle(planProgress.first, index)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = if (stepDone) "标记未完成" else "标记完成",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (stepDone) extra.success else extra.thinkingAccent
                                )
                            }
                        }
                    }
                }
            }

            // Markdown body
            card.markdown?.takeIf { it.isNotBlank() }?.let { md ->
                Spacer(Modifier.height(8.dp))
                MarkdownText(text = md, color = MaterialTheme.colorScheme.onSurface)
            }

            // 确认卡：向用户征求同意，点击后把 actionPrompt 发回给 AI
            if (card.type == "confirm" && onAction != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = extra.surfaceSoft,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { onDismiss?.invoke() }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = card.dismissLabel ?: "取消",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(extra.coralGradient)
                            .clickable {
                                val prompt = card.actionPrompt
                                    ?: card.confirmLabel
                                    ?: "确认"
                                onAction(prompt)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = card.confirmLabel ?: "确认",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Web card footer
            if (card.type == "web") {
                Spacer(Modifier.height(10.dp))
                val url = card.url
                if (url.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LinkOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "未提供有效网页地址",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** 网页卡缺少 URL / HTML 时的兜底卡片。 */
@Composable
private fun MissingWebContentCard(
    card: CardPayload,
    modifier: Modifier = Modifier
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.LinkOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = card.title.ifBlank { "网页卡片" },
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "该网页卡未提供有效 URL 或 HTML 内容。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            card.markdown?.takeIf { it.isNotBlank() }?.let { md ->
                Spacer(Modifier.height(8.dp))
                MarkdownText(text = md, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/**
 * 解析计划卡副标题：`PLAN:<goalId>:<done>:<total>`。
 * 返回 (goalId, done, total)；不是计划卡则返回 null。
 */
internal fun parsePlanProgress(subtitle: String?): Triple<Long, Int, Int>? {
    val raw = subtitle?.trim().orEmpty()
    if (!raw.startsWith("PLAN:")) return null
    val parts = raw.removePrefix("PLAN:").split(":")
    if (parts.size < 3) return null
    val goalId = parts[0].toLongOrNull() ?: return null
    val done = parts[1].toIntOrNull() ?: return null
    val total = parts[2].toIntOrNull() ?: return null
    return Triple(goalId, done, total)
}

