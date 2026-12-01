package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * 角色编辑器：名字、头像、开场白、System Prompt、回复风格、快捷指令、工具开关。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentRoleEditorSheet(
    initial: AgentRoleEntity?,
    onDismiss: () -> Unit,
    onSave: (AgentRoleEntity) -> Unit
) {
    val extra = LocalPocketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val json = remember { Json { ignoreUnknownKeys = true } }

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "🤖") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var greeting by remember { mutableStateOf(initial?.greeting ?: "") }
    var prompt by remember {
        mutableStateOf(initial?.systemPrompt ?: "")
    }
    var replyStyle by remember { mutableStateOf(initial?.replyStyle ?: "balanced") }
    var allowClarify by remember { mutableStateOf(initial?.allowClarify ?: true) }
    var useCustomTemp by remember { mutableStateOf((initial?.temperature ?: -1f) >= 0f) }
    var temperature by remember { mutableFloatStateOf((initial?.temperature ?: 0.7f).coerceAtLeast(0f)) }
    var enableUtility by remember { mutableStateOf(initial?.enableUtilityTools ?: true) }
    var enableDevice by remember { mutableStateOf(initial?.enableDeviceTools ?: false) }
    var enableCustom by remember { mutableStateOf(initial?.enableCustomTools ?: true) }
    var enableMcp by remember { mutableStateOf(initial?.enableMcpTools ?: true) }
    var quickPrompts by remember {
        mutableStateOf(
            runCatching {
                json.decodeFromString<List<String>>(initial?.quickPromptsJson ?: "[]")
            }.getOrDefault(emptyList())
        )
    }
    var newPrompt by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "新建 Agent 角色" else "编辑 Agent 角色",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "自定义 AI 的样子、说话方式与可用能力。所有改动只影响这个角色。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 头像 emoji 选择
            Text("头像", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AgentPersona.EMOJI_CHOICES.forEach { candidate ->
                    val selected = emoji == candidate
                    Surface(
                        shape = CircleShape,
                        color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        ),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { emoji = candidate }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(candidate, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("角色名称") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("简短描述") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = greeting,
                onValueChange = { greeting = it },
                label = { Text("开场白（新会话第一条消息）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("System Prompt（人设与规则）") },
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 回复风格
            Text("回复风格", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AgentPersona.STYLES.forEach { (key, label) ->
                    val selected = replyStyle == key
                    Surface(
                        shape = CircleShape,
                        color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else extra.borderSoft
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { replyStyle = key }
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("允许 AI 主动追问", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "信息不足时先问清楚，而不是猜测",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = allowClarify, onCheckedChange = { allowClarify = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("单独设置温度", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = useCustomTemp, onCheckedChange = { useCustomTemp = it })
            }
            if (useCustomTemp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Temperature", style = MaterialTheme.typography.labelMedium)
                    Text(
                        String.format(Locale.US, "%.2f", temperature),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0f..1.5f
                )
            }

            HorizontalDivider(color = extra.borderSoft)

            // 快捷指令
            Text("快捷指令", style = MaterialTheme.typography.labelMedium)
            if (quickPrompts.isNotEmpty()) {
                quickPrompts.forEachIndexed { index, p ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = extra.surfaceSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                p,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    quickPrompts = quickPrompts.toMutableList().apply { removeAt(index) }
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newPrompt,
                    onValueChange = { newPrompt = it },
                    placeholder = { Text("如：帮我总结今天的待办") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val p = newPrompt.trim()
                        if (p.isNotEmpty() && quickPrompts.size < 8) {
                            quickPrompts = quickPrompts + p
                            newPrompt = ""
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "添加指令")
                }
            }

            HorizontalDivider(color = extra.borderSoft)

            Text("可用能力", style = MaterialTheme.typography.labelMedium)
            ToggleRow("实用工具（时间/计算/记账/提醒/卡片等）", enableUtility) { enableUtility = it }
            ToggleRow("手机操控（无障碍自动化）", enableDevice) { enableDevice = it }
            ToggleRow("自定义工具（HTTP）", enableCustom) { enableCustom = it }
            ToggleRow("MCP 远端工具", enableMcp) { enableMcp = it }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        onSave(
                            AgentRoleEntity(
                                id = initial?.id ?: 0,
                                name = name.trim(),
                                description = description.trim().ifBlank { "自定义 Agent 角色" },
                                systemPrompt = prompt.trim(),
                                enableUtilityTools = enableUtility,
                                enableDeviceTools = enableDevice,
                                enableCustomTools = enableCustom,
                                enableMcpTools = enableMcp,
                                isBuiltIn = initial?.isBuiltIn ?: false,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                                emoji = emoji,
                                greeting = greeting.trim(),
                                temperature = if (useCustomTemp) temperature else -1f,
                                quickPromptsJson = kotlinx.serialization.json.buildJsonArray {
                                    quickPrompts.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                                }.toString(),
                                replyStyle = replyStyle,
                                allowClarify = allowClarify
                            )
                        )
                    },
                    enabled = name.isNotBlank() && prompt.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
