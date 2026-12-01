package com.pocketagent.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 圆环进度指示器：中间可显示百分比或数值。
 */
@Composable
fun TokenRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    strokeWidth: Dp = 3.5.dp,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    centerText: String? = null,
    centerTextSize: Int = 9,
    trackColor: Color? = null
) {
    val extra = LocalPocketColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(420),
        label = "ring"
    )
    val track = trackColor ?: extra.borderSoft

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)

            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.001f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(ringColor.copy(alpha = 0.75f), ringColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        if (centerText != null) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = centerTextSize.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * 聊天输入框上方的用量仪表条：圆环进度 + 数值。
 *
 * @param sessionTokens 本次会话累计 token
 * @param contextTokens 当前上下文占用（prompt tokens）
 * @param contextLimit  上下文窗口上限
 * @param totalTokens   全部历史累计 token
 * @param quotaTotal    套餐总额度，0 表示未设置
 */
@Composable
fun TokenUsageBar(
    sessionTokens: Long,
    contextTokens: Long,
    contextLimit: Long,
    totalTokens: Long,
    quotaTotal: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val extra = LocalPocketColors.current

    val contextProgress = if (contextLimit > 0) {
        contextTokens.toFloat() / contextLimit.toFloat()
    } else 0f
    val quotaProgress = if (quotaTotal > 0) {
        totalTokens.toFloat() / quotaTotal.toFloat()
    } else 0f

    val contextColor = when {
        contextProgress >= 0.9f -> MaterialTheme.colorScheme.error
        contextProgress >= 0.7f -> extra.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val quotaColor = when {
        quotaProgress >= 0.9f -> MaterialTheme.colorScheme.error
        quotaProgress >= 0.7f -> extra.warning
        else -> extra.toolAccent
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extra.cardElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, extra.borderSoft),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 上下文占用
            TokenRing(
                progress = contextProgress,
                ringColor = contextColor,
                centerText = "${(contextProgress * 100).toInt()}"
            )
            Spacer(Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "上下文",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (contextLimit > 0) {
                        "${formatTokens(contextTokens)} / ${formatTokens(contextLimit)}"
                    } else {
                        formatTokens(contextTokens)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 24.dp)
                    .background(extra.borderSoft)
            )
            Spacer(Modifier.width(10.dp))

            // 本次会话
            Column {
                Text(
                    text = "本轮",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatTokens(sessionTokens),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(12.dp))

            // 累计 / 额度
            TokenRing(
                progress = quotaProgress,
                ringColor = quotaColor,
                centerText = if (quotaTotal > 0) "${(quotaProgress * 100).toInt()}" else null
            )
            Spacer(Modifier.width(7.dp))
            Column {
                Text(
                    text = if (quotaTotal > 0) "额度" else "累计",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (quotaTotal > 0) {
                        "${formatTokens(totalTokens)} / ${formatTokens(quotaTotal)}"
                    } else {
                        formatTokens(totalTokens)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}
