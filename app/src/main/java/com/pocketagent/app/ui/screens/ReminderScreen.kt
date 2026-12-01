package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.agent.tools.ReminderTool
import com.pocketagent.app.data.local.ReminderEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }
    var showAdd by remember { mutableStateOf(false) }
    // 时间解析复用 AI 工具里的同一套规则，保证手动与对话行为一致
    val parser = remember { ReminderTool(viewModel.reminderRepositoryForUi()) }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var timeText by remember { mutableStateOf("08:00") }
        var note by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("alarm") }
        var repeat by remember { mutableStateOf("none") }
        val parsed = remember(timeText) { parser.parseTime(timeText) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("新建提醒") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("标题") },
                        placeholder = { Text("吃药 / 开会 / 交房租") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("时间") },
                        placeholder = { Text("08:00 或 2026-12-05 14:30 或 in 30m") },
                        singleLine = true,
                        isError = parsed == null && timeText.isNotBlank(),
                        supportingText = {
                            Text(
                                if (parsed != null) "将在 ${fmt.format(Date(parsed))} 提醒"
                                else "支持 HH:mm / yyyy-MM-dd HH:mm / in 30m"
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("类型", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("alarm" to "闹钟", "calendar" to "日程", "todo" to "待办").forEach { (k, label) ->
                            val selected = kind == k
                            Surface(
                                shape = CircleShape,
                                color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { kind = k }
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Text("重复", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "none" to "不重复",
                            "daily" to "每天",
                            "weekly" to "每周",
                            "monthly" to "每月"
                        ).forEach { (k, label) ->
                            val selected = repeat == k
                            Surface(
                                shape = CircleShape,
                                color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { repeat = k }
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("备注（可选）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && parsed != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    onClick = {
                        viewModel.addReminder(title, parsed ?: 0L, note, kind, repeat)
                        showAdd = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("取消") }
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
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "返回",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("提醒与日程", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "闹钟、日程与待办，也可写入系统日历",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = extra.coral,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "新建提醒")
            }
        }
    ) { innerPadding ->
        ReminderContent(
            reminders = reminders,
            fmt = fmt,
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
                .padding(innerPadding),
            onToggle = { id, on -> viewModel.toggleReminder(id, on) },
            onDelete = { viewModel.deleteReminder(it) },
            onAddToCalendar = { viewModel.addReminderToCalendar(it) }
        )
    }
}

/** 提醒列表内容（工作台标签页直接复用）。 */
@Composable
fun ReminderContent(
    reminders: List<com.pocketagent.app.data.local.ReminderEntity>,
    fmt: SimpleDateFormat,
    modifier: Modifier = Modifier,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onAddToCalendar: (com.pocketagent.app.data.local.ReminderEntity) -> Unit
) {
    val extra = LocalPocketColors.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (reminders.isEmpty()) {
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
                        Text("还没有提醒", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "可以对 Agent 说「明早 8 点提醒我吃药」，" +
                                "它会自动建闹钟并在到点通知你。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(reminders, key = { it.id }) { reminder ->
                ReminderRow(
                    reminder = reminder,
                    timeText = fmt.format(Date(reminder.triggerAt)),
                    onToggle = { onToggle(reminder.id, it) },
                    onDelete = { onDelete(reminder.id) },
                    onAddToCalendar = { onAddToCalendar(reminder) }
                )
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun ReminderRow(
    reminder: ReminderEntity,
    timeText: String,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onAddToCalendar: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (reminder.enabled) Modifier.background(extra.accentGradient)
                            else Modifier.background(extra.surfaceSoft)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = if (reminder.enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(timeText)
                            append(" · ")
                            append(
                                when (reminder.kind) {
                                    "calendar" -> "日程"
                                    "todo" -> "待办"
                                    else -> "闹钟"
                                }
                            )
                            if (reminder.repeatRule != "none") {
                                append(" · ")
                                append(
                                    when (reminder.repeatRule) {
                                        "daily" -> "每天"
                                        "weekly" -> "每周"
                                        "monthly" -> "每月"
                                        else -> ""
                                    }
                                )
                            }
                            if (reminder.addedToCalendar) append(" · 已入日历")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = reminder.enabled, onCheckedChange = onToggle)
            }
            if (reminder.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = reminder.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (!reminder.addedToCalendar) {
                    TextButton(onClick = onAddToCalendar) {
                        Text("加入日历", style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "删除",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
