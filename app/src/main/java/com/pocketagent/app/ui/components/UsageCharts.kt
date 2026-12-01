package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.repository.UsageBucket
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlin.math.max

/**
 * 纯 Compose 柱状图：输入/输出 token 堆叠柱。
 */
@Composable
fun UsageBarChart(
    buckets: List<UsageBucket>,
    modifier: Modifier = Modifier,
    chartHeight: Int = 118,
    showPromptAndCompletion: Boolean = true
) {
    val extra = LocalPocketColors.current
    val maxValue = max(1L, buckets.maxOfOrNull { it.totalTokens } ?: 1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            buckets.forEach { bucket ->
                val total = bucket.totalTokens
                val heightFraction = (total.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                val promptFraction = if (total <= 0L) 0f
                else (bucket.promptTokens.toFloat() / total.toFloat()).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height((chartHeight.dp * heightFraction).coerceAtLeast(if (total > 0) 3.dp else 1.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (total <= 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(extra.borderSoft)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            // 输出（上）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(
                                        if (showPromptAndCompletion) (1f - promptFraction).coerceAtLeast(0.05f)
                                        else 1f
                                    )
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(extra.coral, extra.coral.copy(alpha = 0.82f))
                                        )
                                    )
                            )
                            // 输入（下）
                            if (showPromptAndCompletion && promptFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(promptFraction)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                                )
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(5.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            buckets.forEach { bucket ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (bucket.label.isNotEmpty()) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showPromptAndCompletion) {
                LegendDot(color = MaterialTheme.colorScheme.primary, label = "输入")
                LegendDot(color = extra.coral, label = "输出")
            }
            LegendDot(color = extra.surfaceSoft, label = "峰值 ${formatTokens(maxValue)}")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** token 数量格式化：1.2k / 34.5k / 1.2M */
fun formatTokens(value: Long): String = when {
    value >= 1_000_000 -> String.format(java.util.Locale.US, "%.2fM", value / 1_000_000.0)
    value >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", value / 1_000.0)
    else -> value.toString()
}

/** 额度进度条。 */
@Composable
fun QuotaProgressBar(
    used: Long,
    total: Long,
    modifier: Modifier = Modifier,
    heightDp: Int = 10
) {
    val extra = LocalPocketColors.current
    val ratio = if (total <= 0L) 0f else (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        ratio >= 0.9f -> MaterialTheme.colorScheme.error
        ratio >= 0.7f -> extra.warning
        else -> MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(extra.surfaceSoft)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(ratio)
                .height(heightDp.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(barColor.copy(alpha = 0.85f), barColor)
                    )
                )
        )
    }
}
