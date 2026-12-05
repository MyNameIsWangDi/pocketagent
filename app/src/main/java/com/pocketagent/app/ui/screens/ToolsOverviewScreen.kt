package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.agent.tools.ToolInfo
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 工具一览：展示 AI 能调用的全部工具（内置 + 自定义 + MCP）。
 *
 * 按类别分组，可折叠；每个工具显示名称、说明、参数。
 */
@Composable
fun ToolsOverviewScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val tools by viewModel.allTools.collectAsStateWithLifecycle()
    val loading by viewModel.toolsLoading.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf("全部") }
    var collapsed by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) { viewModel.refreshAllTools() }

    val groups = remember(tools) {
        tools.groupBy { it.category }
    }
    val categories = remember(groups) {
        listOf("UTILITY", "DEVICE", "CUSTOM", "MCP").filter { groups.containsKey(it) }
    }
    val visibleCats = if (filter == "全部") categories else listOfNotNull(
        categories.firstOrNull { catLabel(it) == filter }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
    ) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = extra.glassFill,
                border = BorderStroke(1.dp, extra.glassBorder),
                modifier = Modifier.size(40.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("可用工具", style = MaterialTheme.typography.titleLarge)
                Text(
                    "AI 能调用的全部能力 · 共 ${tools.size} 个",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                IconButton(onClick = { viewModel.refreshAllTools() }) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = "刷新",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // 筛选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("全部") + categories.map { catLabel(it) }
                .let { it }
                .distinct()
                .forEach { label ->
                    val on = filter == label
                    Surface(
                        shape = CircleShape,
                        color = if (on) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (on) extra.thinkingAccent.copy(alpha = 0.5f) else extra.borderSubtle
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { filter = label }
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) extra.thinkingAccent
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            visibleCats.forEach { cat ->
                val catTools = groups[cat].orEmpty()
                if (catTools.isEmpty()) return@forEach
                val isCollapsed = collapsed.contains(cat)

                item(key = "hdr_$cat") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                collapsed = if (isCollapsed) collapsed - cat
                                else collapsed + cat
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(catColor(cat, extra))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            catLabel(cat),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${catTools.size} 个",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (isCollapsed) Icons.Outlined.ExpandMore
                            else Icons.Outlined.ExpandLess,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!isCollapsed) {
                    items(catTools, key = { "${cat}_${it.name}" }) { tool ->
                        ToolCard(tool)
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ToolCard(tool: ToolInfo) {
    val extra = LocalPocketColors.current
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tool.name,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    ),
                    color = extra.thinkingAccent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tool.serverName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = extra.surfaceSoft
                    ) {
                        Text(
                            tool.serverName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = tool.description.ifBlank { "（无说明）" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) 10 else 2,
                overflow = TextOverflow.Ellipsis
            )

            if (expanded && tool.params.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "参数",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tool.params,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (tool.required.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "必填：${tool.required.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.coral
                    )
                }
            }
        }
    }
}

private fun catLabel(cat: String): String = when (cat) {
    "UTILITY" -> "实用工具"
    "DEVICE" -> "手机操控"
    "CUSTOM" -> "自定义工具"
    "MCP" -> "MCP 远端"
    else -> cat
}

@Composable
private fun catColor(
    cat: String,
    extra: com.pocketagent.app.ui.theme.PocketExtraColors
) = when (cat) {
    "UTILITY" -> extra.thinkingAccent
    "DEVICE" -> extra.warning
    "CUSTOM" -> extra.success
    "MCP" -> extra.coral
    else -> extra.thinkingAccent
}
