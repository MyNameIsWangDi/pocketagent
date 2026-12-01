package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.local.LedgerEntryEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkbenchScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val ledger by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val summary by viewModel.ledgerSummary.collectAsStateWithLifecycle()
    val customTools by viewModel.customTools.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val tripPlans by viewModel.tripPlans.collectAsStateWithLifecycle()
    val selectedTripId by viewModel.selectedTripId.collectAsStateWithLifecycle()
    val tripStops by viewModel.selectedTripStops.collectAsStateWithLifecycle()
    val selectedTripPlan = remember(tripPlans, selectedTripId) {
        tripPlans.firstOrNull { it.id == selectedTripId }
    }
    val reminderFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    var showAddEntry by remember { mutableStateOf(false) }
    var showAddReminder by remember { mutableStateOf(false) }
    var showCreateTrip by remember { mutableStateOf(false) }
    var editingTool by remember { mutableStateOf<CustomToolEntity?>(null) }
    var showToolEditor by remember { mutableStateOf(false) }

    // 提醒新建对话框（与独立页面同一套解析规则）
    val reminderParser = remember { com.pocketagent.app.agent.tools.ReminderTool(viewModel.reminderRepositoryForUi()) }
    if (showAddReminder) {
        var title by remember { mutableStateOf("") }
        var timeText by remember { mutableStateOf("08:00") }
        val parsed = remember(timeText) { reminderParser.parseTime(timeText) }
        AlertDialog(
            onDismissRequest = { showAddReminder = false },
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank() && parsed != null,
                    onClick = {
                        viewModel.addReminder(title, parsed ?: 0L, "", "alarm", "none")
                        showAddReminder = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showAddReminder = false }) { Text("取消") }
            }
        )
    }

    // 新建行程对话框
    if (showCreateTrip) {
        var title by remember { mutableStateOf("") }
        var dest by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("3") }
        AlertDialog(
            onDismissRequest = { showCreateTrip = false },
            title = { Text("新建行程") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("行程名称") },
                        placeholder = { Text("京都五日游") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dest,
                        onValueChange = { dest = it },
                        label = { Text("目的地") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = days,
                        onValueChange = { days = it.filter { c -> c.isDigit() } },
                        label = { Text("天数") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank(),
                    onClick = {
                        viewModel.createTrip(
                            title = title,
                            destination = dest,
                            startDate = "",
                            days = days.toIntOrNull() ?: 1,
                            budget = 0.0
                        )
                        showCreateTrip = false
                    }
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateTrip = false }) { Text("取消") }
            }
        )
    }

    LaunchedEffect(Unit) { viewModel.refreshLedgerSummary() }

    if (showAddEntry) {
        AddLedgerDialog(
            onDismiss = { showAddEntry = false },
            onSave = { amount, type, category, note ->
                viewModel.addLedgerEntry(amount, type, category, note)
                showAddEntry = false
            }
        )
    }

    if (showToolEditor) {
        CustomToolEditorSheet(
            initial = editingTool,
            onDismiss = { showToolEditor = false },
            onTest = { tool, args -> viewModel.testCustomTool(tool, args) },
            onSave = { tool ->
                viewModel.saveCustomTool(tool)
                showToolEditor = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f)) {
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
                            Text("功能工作台", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "记账 · 提醒 · 旅行 · 自定义工具",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(extra.surfaceSoft)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WorkbenchTab(
                            title = "记账",
                            selected = tab == 0,
                            modifier = Modifier.weight(1f),
                            onClick = { tab = 0 }
                        )
                        WorkbenchTab(
                            title = "提醒",
                            selected = tab == 1,
                            modifier = Modifier.weight(1f),
                            onClick = { tab = 1 }
                        )
                        WorkbenchTab(
                            title = "旅行",
                            selected = tab == 2,
                            modifier = Modifier.weight(1f),
                            onClick = { tab = 2 }
                        )
                        WorkbenchTab(
                            title = "工具",
                            selected = tab == 3,
                            modifier = Modifier.weight(1f),
                            onClick = { tab = 3 }
                        )
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (tab) {
                        0 -> showAddEntry = true
                        1 -> showAddReminder = true
                        2 -> showCreateTrip = true
                        else -> {
                            editingTool = null
                            showToolEditor = true
                        }
                    }
                },
                containerColor = extra.coral,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "新增")
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
            .padding(innerPadding)
        when (tab) {
            0 -> LedgerTab(
                entries = ledger,
                summary = summary,
                modifier = contentModifier,
                onDelete = { viewModel.deleteLedgerEntry(it) }
            )

            1 -> ReminderContent(
                reminders = reminders,
                fmt = reminderFmt,
                modifier = contentModifier,
                onToggle = { id, on -> viewModel.toggleReminder(id, on) },
                onDelete = { viewModel.deleteReminder(it) },
                onAddToCalendar = { viewModel.addReminderToCalendar(it) }
            )

            2 -> TripContent(
                plans = tripPlans,
                selectedPlan = selectedTripPlan,
                stops = tripStops,
                modifier = contentModifier,
                onOpen = { viewModel.selectTrip(it) },
                onDelete = { viewModel.deleteTrip(it) },
                onAskAi = {},
                onToggleDone = { viewModel.toggleTripStop(it.id) },
                onDeleteStop = { viewModel.deleteTripStop(it.id, selectedTripPlan!!.id) },
                onDeletePlan = {
                    viewModel.deleteTrip(selectedTripPlan!!.id)
                    viewModel.selectTrip(0)
                }
            )

            else -> CustomToolsTab(
                tools = customTools,
                modifier = contentModifier,
                onEdit = {
                    editingTool = it
                    showToolEditor = true
                },
                onDelete = { viewModel.deleteCustomTool(it) },
                onToggle = { tool, enabled -> viewModel.saveCustomTool(tool.copy(enabled = enabled)) }
            )
        }
    }
}

@Composable
private fun WorkbenchTab(
    title: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) extra.cardElevated else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LedgerTab(
    entries: List<LedgerEntryEntity>,
    summary: com.pocketagent.app.data.repository.LedgerSummary?,
    modifier: Modifier,
    onDelete: (Long) -> Unit
) {
    val extra = LocalPocketColors.current
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        summary?.let { s ->
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(extra.heroGradient)
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color(0xFFCFD6FF),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${s.year}年${s.month}月账单",
                                color = Color(0xFFCED5FF),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "¥${String.format(Locale.US, "%.2f", s.balance)}",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "结余 · 共 ${s.count} 笔",
                            color = Color(0xFFA9B2DD),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryTile(
                                modifier = Modifier.weight(1f),
                                label = "支出",
                                value = "¥${String.format(Locale.US, "%.2f", s.expense)}",
                                tint = Color(0xFFFFB7A2)
                            )
                            SummaryTile(
                                modifier = Modifier.weight(1f),
                                label = "收入",
                                value = "¥${String.format(Locale.US, "%.2f", s.income)}",
                                tint = Color(0xFF6BE0AE)
                            )
                        }
                    }
                }
            }
        }

        if (entries.isEmpty()) {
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
                        Text("账本还是空的", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "可以在对话里说「今天午饭花了 35 块」，或点右下角 + 手动记一笔。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                val isIncome = entry.type == "income"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isIncome) extra.successContainer else extra.coralSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = entry.category.take(1),
                                color = if (isIncome) extra.toolAccent else extra.coral,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.category,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = buildString {
                                    append(fmt.format(Date(entry.occurredAt)))
                                    if (entry.note.isNotBlank()) {
                                        append(" · ")
                                        append(entry.note)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${if (isIncome) "+" else "-"}¥${String.format(Locale.US, "%.2f", entry.amount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncome) extra.toolAccent else MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { onDelete(entry.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "删除",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SummaryTile(
    modifier: Modifier,
    label: String,
    value: String,
    tint: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(10.dp)
    ) {
        Text(label, color = Color(0xFFA9B2DD), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = tint,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CustomToolsTab(
    tools: List<CustomToolEntity>,
    modifier: Modifier,
    onEdit: (CustomToolEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onToggle: (CustomToolEntity, Boolean) -> Unit
) {
    val extra = LocalPocketColors.current

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extra.thinkingBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        Icons.Outlined.Extension,
                        contentDescription = null,
                        tint = extra.thinkingAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "把任意 HTTP 接口包装成 Agent 可调用的工具。用 {{参数名}} 在 URL 或请求体中占位，AI 会自动填入参数。例如查询天气、查快递、调用你自己的服务器。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (tools.isEmpty()) {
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
                        Text("还没有自定义工具", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "点击右下角 + 添加，例如「查天气」接口，之后就能对 Agent 说「帮我查北京天气」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(tools, key = { it.id }) { tool ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(extra.thinkingBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Extension,
                                    contentDescription = null,
                                    tint = extra.thinkingAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tool.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = tool.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = tool.enabled,
                                onCheckedChange = { onToggle(tool, it) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extra.surfaceSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${tool.httpMethod} ${tool.urlTemplate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { onEdit(tool) }) { Text("编辑") }
                            TextButton(onClick = { onDelete(tool.id) }) {
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun AddLedgerDialog(
    onDismiss: () -> Unit,
    onSave: (Double, String, String, String) -> Unit
) {
    val extra = LocalPocketColors.current
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("expense") }
    var category by remember { mutableStateOf("餐饮") }
    var note by remember { mutableStateOf("") }
    val categories = listOf("餐饮", "交通", "购物", "娱乐", "居家", "医疗", "工资", "其他")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记一笔") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.surfaceSoft)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("expense" to "支出", "income" to "收入").forEach { (key, label) ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (type == key) extra.cardElevated else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { type = key }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (type == key) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("金额") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        Surface(
                            shape = CircleShape,
                            color = if (category == cat) extra.thinkingBg else extra.surfaceSoft,
                            border = BorderStroke(
                                1.dp,
                                if (category == cat) MaterialTheme.colorScheme.primary else Color.Transparent
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { category = cat }
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (category == cat) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
                enabled = amountText.toDoubleOrNull()?.let { it > 0 } == true,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.coral,
                    contentColor = Color.White
                ),
                onClick = {
                    onSave(
                        amountText.toDoubleOrNull() ?: 0.0,
                        type,
                        category,
                        note.trim()
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private fun Modifier.horizontalScrollCompat(): Modifier = this
