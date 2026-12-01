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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketagent.app.ui.DashboardState
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 运行状态仪表盘：API 连通性 / 延迟 / 当前模型 / 无障碍 / 工具数。
 * 参考 droidrun-portal 的连接状态面板。
 */
@Composable
fun StatusDashboardCard(
    state: DashboardState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalPocketColors.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(extra.heroGradient)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFCFD6FF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "运行状态",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.providerName} · ${state.modelName}",
                            color = Color(0xFFA9B2DD),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !state.healthChecking, onClick = onRefresh)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    if (state.healthChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFFCFD6FF)
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = "刷新",
                            tint = Color(0xFFCFD6FF),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.healthChecking) "检测中" else "检测",
                        color = Color(0xFFCFD6FF),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.CloudQueue,
                    label = "API 连通",
                    value = when {
                        state.healthChecking -> "检测中"
                        state.apiReachable == true -> "正常"
                        state.apiReachable == false -> "不可达"
                        state.apiConfigured -> "待检测"
                        else -> "未配置"
                    },
                    good = state.apiReachable == true,
                    bad = state.apiReachable == false || !state.apiConfigured
                )
                DashboardTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Bolt,
                    label = "响应延迟",
                    value = state.latencyMs?.let { "${it}ms" } ?: "—",
                    good = state.latencyMs != null && state.latencyMs < 3000,
                    bad = state.latencyMs != null && state.latencyMs >= 3000
                )
                DashboardTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.AccessibilityNew,
                    label = "无障碍",
                    value = if (state.accessibilityConnected) "已开启" else "未开启",
                    good = state.accessibilityConnected,
                    bad = false
                )
                DashboardTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Build,
                    label = "可用工具",
                    value = if (state.toolCount > 0) "${state.toolCount} 个" else "—",
                    good = state.toolCount > 0,
                    bad = false
                )
            }

            state.healthMessage?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = msg.take(160),
                    color = Color(0xFFFFB7A2),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun DashboardTile(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    good: Boolean,
    bad: Boolean
) {
    val tone = when {
        good -> Color(0xFF6BE0AE)
        bad -> Color(0xFFFFB7A2)
        else -> Color(0xFFCFD6FF)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = Color(0xFFA9B2DD),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

/**
 * 悬浮窗开关卡片。
 */
@Composable
fun OverlayToggleCard(
    overlayEnabled: Boolean,
    hasPermission: Boolean,
    onToggle: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, if (overlayEnabled) extra.coral.copy(alpha = 0.4f) else extra.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.coralSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = extra.coral,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Agent 悬浮窗动作流", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = when {
                            !hasPermission -> "需授予「显示在其他应用上层」权限"
                            overlayEnabled -> "已开启，可在任意界面查看并中断"
                            else -> "在其他 App 上层实时显示 Agent 动作"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            androidx.compose.material3.Switch(
                checked = overlayEnabled && hasPermission,
                onCheckedChange = { checked ->
                    if (checked && !hasPermission) onRequestPermission() else onToggle(checked)
                }
            )
        }
    }
}
