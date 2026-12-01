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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.CustomModuleEntity
import com.pocketagent.app.data.repository.ModuleField
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.formatTokens
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomModuleScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onAskAi: () -> Unit
) {
    val extra = LocalPocketColors.current
    val modules by viewModel.customModules.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedModuleId.collectAsStateWithLifecycle()
    val records by viewModel.selectedModuleRecords.collectAsStateWithLifecycle()
    val selected = remember(modules, selectedId) { modules.firstOrNull { it.id == selectedId } }

    var addingRecord by remember { mutableStateOf(false) }
    val json = remember { Json { ignoreUnknownKeys = true } }

    if (addingRecord && selected != null) {
        val fields = remember(selected.id) {
            runCatching { json.decodeFromString<List<ModuleField>>(selected.fieldsJson) }
                .getOrDefault(emptyList())
        }
        var values by remember(selected.id) {
            mutableStateOf(fields.associate { it.key to "" })
        }
        AlertDialog(
            onDismissRequest = { addingRecord = false },
            title = { Text("记录到「${selected.name}」") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fields.forEach { field ->
                        OutlinedTextField(
                            value = values[field.key].orEmpty(),
                            onValueChange = { values = values.toMutableMap().apply { put(field.key, it) } },
                            label = { Text(field.label + if (field.unit.isNotBlank()) " (${field.unit})" else "") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    onClick = {
                        viewModel.addModuleRecord(selected, values)
                        addingRecord = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { addingRecord = false }) { Text("取消") }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f)) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(onClick = if (selected != null) {
                                { viewModel.selectModule(0) }
                            } else onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "返回",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selected?.name ?: "我的功能模块",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = selected?.let { "${records.size} 条记录" }
                                    ?: "让 AI 为你造任何功能",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected != null) {
                            IconButton(onClick = { addingRecord = true }) {
                                Icon(
                                    Icons.Outlined.Code,
                                    contentDescription = "手动记录",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        }
    ) { innerPadding ->
        if (selected == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .frostBackground(extra)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = extra.thinkingBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = extra.thinkingAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "让 AI 给你造功能",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extra.thinkingAccent
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "不止记账。你可以说「做个喝水记录，记录毫升和温度」「做个健身打卡，记录部位和组数」" +
                                    "「做个宝宝喂养记录」，AI 会定义字段、必要时写一段 JS 脚本做计算和校验，" +
                                    "之后这个模块就能长期使用。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onAskAi,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extra.coral,
                                    contentColor = Color.White
                                )
                            ) { Text("去和 AI 说") }
                        }
                    }
                }

                if (modules.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("还没有自定义模块", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "对 Agent 说出你的需求，它会自动创建。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(modules, key = { it.id }) { module ->
                        val fields = remember(module.id, module.fieldsJson) {
                            runCatching {
                                json.decodeFromString<List<ModuleField>>(module.fieldsJson)
                            }.getOrDefault(emptyList())
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.selectModule(module.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(extra.accentGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.Extension,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = module.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (module.script.isNotBlank()) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(shape = CircleShape, color = extra.thinkingBg) {
                                                Text(
                                                    "脚本",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = extra.thinkingAccent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = module.description.ifBlank {
                                            fields.joinToString("、") { it.label }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteModule(module.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "删除模块",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        } else {
            val fields = remember(selected.id, selected.fieldsJson) {
                runCatching { json.decodeFromString<List<ModuleField>>(selected.fieldsJson) }
                    .getOrDefault(emptyList())
            }
            val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }
            val viewState by viewModel.moduleView.collectAsStateWithLifecycle()
            val viewInputs = remember(selected.id) {
                androidx.compose.runtime.mutableStateMapOf<String, String>()
            }

            LaunchedEffect(selected.id, selected.viewScript) {
                if (selected.viewScript.isNotBlank()) {
                    viewModel.renderModuleView(selected)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .frostBackground(extra)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 小程序式自定义界面
                if (selected.viewScript.isNotBlank() && viewState.moduleId == selected.id) {
                    item {
                        when {
                            viewState.loading -> Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extra.cardElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("正在生成界面…", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            viewState.node != null -> com.pocketagent.app.ui.components.AiViewRenderer(
                                root = viewState.node!!,
                                inputs = viewInputs,
                                onAction = { prompt -> viewModel.sendMessage(prompt) }
                            )
                            else -> Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "界面脚本执行失败：${viewState.error ?: "未知错误"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                if (selected.description.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = extra.thinkingBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selected.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.thinkingAccent,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (selected.script.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1E222D),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "AI 生成的脚本",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = selected.script,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.height(140.dp).verticalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
                if (records.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "还没有记录。可以让我帮你记，或点右上角手动录入。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(records.take(50), key = { it.id }) { record ->
                        val values = remember(record.id, record.dataJson) {
                            runCatching {
                                json.parseToJsonElement(record.dataJson)
                                    as? kotlinx.serialization.json.JsonObject
                            }.getOrNull()?.mapValues { (_, v) ->
                                (v as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
                            }.orEmpty()
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = extra.cardElevated,
                            border = BorderStroke(1.dp, extra.borderSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fmt.format(Date(record.occurredAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = fields.mapNotNull { f ->
                                            values[f.key]?.takeIf { it.isNotBlank() }?.let {
                                                "${f.label} $it${f.unit}"
                                            }
                                        }.joinToString(" · ").ifBlank { record.dataJson },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteModuleRecord(record.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "删除记录",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
