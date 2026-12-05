package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.AgentHookEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * Agent 流程钩子管理：用 JS 插手 Agent 循环的每个关键节点。
 */
@Composable
fun AgentHooksScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val hooks by viewModel.agentHooks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AgentHookEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
    ) {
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
                Text("Agent 流程钩子", style = MaterialTheme.typography.titleLarge)
                Text(
                    "用 JS 改写请求、工具、循环，全流程可自定义",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = {
                editing = null
                showEditor = true
            }) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "新建钩子",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extra.thinkingBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "可插手的节点",
                            style = MaterialTheme.typography.labelLarge,
                            color = extra.thinkingAccent
                        )
                        Spacer(Modifier.height(6.dp))
                        HookDocRow("beforeRequest", "改 prompt / 工具清单，或中止")
                        HookDocRow("beforeTool", "改参数、跳过、直接给结果")
                        HookDocRow("afterTool", "加工工具结果")
                        HookDocRow("shouldContinue", "模型想结束时强制继续")
                    }
                }
            }

            if (hooks.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extra.cardElevated,
                        border = BorderStroke(1.dp, extra.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("还没有钩子", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "点右上角 + 新建。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(hooks, key = { it.id }) { hook ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extra.cardElevated,
                        border = BorderStroke(1.dp, extra.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                editing = hook
                                showEditor = true
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = extra.thinkingBg
                                ) {
                                    Text(
                                        hook.event,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.thinkingAccent,
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp, vertical = 2.dp
                                        )
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    hook.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Switch(
                                    checked = hook.enabled,
                                    onCheckedChange = { viewModel.toggleAgentHook(hook.id, it) }
                                )
                            }
                            if (hook.toolPattern.isNotBlank()) {
                                Text(
                                    "匹配工具：${hook.toolPattern}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                hook.code.take(120).replace("\n", " "),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    editing = hook
                                    showEditor = true
                                }) { Text("编辑") }
                                TextButton(onClick = { viewModel.deleteAgentHook(hook.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("删除", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showEditor) {
        AgentHookEditorSheet(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { hook ->
                viewModel.saveAgentHook(hook)
                showEditor = false
            }
        )
    }
}

@Composable
private fun HookDocRow(event: String, desc: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            event,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(8.dp))
        Text(
            desc,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AgentHookEditorSheet(
    initial: AgentHookEntity?,
    onDismiss: () -> Unit,
    onSave: (AgentHookEntity) -> Unit
) {
    val extra = LocalPocketColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var event by remember { mutableStateOf(initial?.event ?: "beforeRequest") }
    var code by remember { mutableStateOf(initial?.code ?: DEFAULT_HOOK_CODE) }
    var toolPattern by remember { mutableStateOf(initial?.toolPattern ?: "") }
    var priorityText by remember { mutableStateOf((initial?.priority ?: 0).toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardElevated,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("钩子设置", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("名称") },
                placeholder = { Text("例如：只允许搜索和计算") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                "触发点",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("beforeRequest", "beforeTool", "afterTool", "shouldContinue")
                    .forEach { ev ->
                        val on = event == ev
                        Surface(
                            shape = CircleShape,
                            color = if (on) extra.thinkingBg else extra.surfaceSoft,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { event = ev }
                        ) {
                            Text(
                                ev,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (on) extra.thinkingAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
            }

            OutlinedTextField(
                value = toolPattern,
                onValueChange = { toolPattern = it },
                label = { Text("匹配工具（beforeTool/afterTool 用）") },
                placeholder = { Text("device_* 或 web_search,calculate") },
                supportingText = {
                    Text("留空 = 全部工具，支持 * 通配", style = MaterialTheme.typography.labelSmall)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("JS 脚本") },
                minLines = 10,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                "ctx 里是当前阶段数据，return 对象表示修改。" +
                    "例如 beforeRequest 返回 { tools: ['web_search','calculate'] } 只保留这两个工具。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = priorityText,
                onValueChange = { priorityText = it.filter { c -> c.isDigit() || c == '-' } },
                label = { Text("执行顺序（越小越先）") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        onSave(
                            (initial ?: AgentHookEntity(name = "", event = event)).copy(
                                name = name.trim().ifBlank { event },
                                event = event,
                                code = code,
                                toolPattern = toolPattern.trim(),
                                priority = priorityText.toIntOrNull() ?: 0
                            )
                        )
                    },
                    enabled = code.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private val DEFAULT_HOOK_CODE = """
// ctx 里是当前阶段数据：
// beforeRequest: ctx.systemPrompt / ctx.tools / ctx.step / ctx.model
// beforeTool:    ctx.toolName / ctx.arguments
// afterTool:     ctx.toolName / ctx.result
// shouldContinue:ctx.content / ctx.step

// 示例 1：只允许两个工具
// return { tools: ['web_search', 'calculate'] };

// 示例 2：给系统提示追加一句
// return { systemPrompt: ctx.systemPrompt + '\n回答一律用简体中文。' };

// 示例 3：工具结果脱敏（手机号打码）
// return { result: ctx.result.replace(/\d{11}/g, '***') };

// 示例 4：跳过所有 device_ 工具
// if (ctx.toolName.indexOf('device_') === 0) { return { skip: true }; }

return {};
""".trimIndent()
