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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Place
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.pocketagent.app.data.local.TripPlanEntity
import com.pocketagent.app.data.local.TripStopEntity
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.formatTokens
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripPlanScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onAskAiToPlan: () -> Unit
) {
    val extra = LocalPocketColors.current
    val plans by viewModel.tripPlans.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedTripId.collectAsStateWithLifecycle()
    val stops by viewModel.selectedTripStops.collectAsStateWithLifecycle()
    val selectedPlan = remember(plans, selectedId) { plans.firstOrNull { it.id == selectedId } }

    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreateTripDialog(
            onDismiss = { showCreate = false },
            onCreate = { title, dest, date, days, budget ->
                viewModel.createTrip(title, dest, date, days, budget)
                showCreate = false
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlan?.title ?: "旅行计划",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = selectedPlan?.let {
                                    buildString {
                                        it.destination.takeIf { d -> d.isNotBlank() }?.let { d ->
                                            append("$d · ")
                                        }
                                        append("${it.days} 天 · ${stops.size} 个站点")
                                    }
                                } ?: "让 AI 帮你规划行程",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedPlan != null) {
                            IconButton(onClick = { viewModel.selectTrip(0) }) {
                                Icon(
                                    Icons.Outlined.Luggage,
                                    contentDescription = "所有行程",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        },
        floatingActionButton = {
            if (selectedPlan == null) {
                FloatingActionButton(
                    onClick = { showCreate = true },
                    containerColor = extra.coral,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "新建行程")
                }
            }
        }
    ) { innerPadding ->
        TripContent(
            plans = plans,
            selectedPlan = selectedPlan,
            stops = stops,
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
                .padding(innerPadding),
            onOpen = { viewModel.selectTrip(it) },
            onDelete = { viewModel.deleteTrip(it) },
            onAskAi = onAskAiToPlan,
            onToggleDone = { viewModel.toggleTripStop(it.id) },
            onDeleteStop = { viewModel.deleteTripStop(it.id, selectedPlan!!.id) },
            onDeletePlan = {
                viewModel.deleteTrip(selectedPlan!!.id)
                viewModel.selectTrip(0)
            }
        )
    }
}

/** 旅行内容（工作台标签页直接复用）。 */
@Composable
fun TripContent(
    plans: List<com.pocketagent.app.data.local.TripPlanEntity>,
    selectedPlan: com.pocketagent.app.data.local.TripPlanEntity?,
    stops: List<com.pocketagent.app.data.local.TripStopEntity>,
    modifier: Modifier = Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onAskAi: () -> Unit,
    onToggleDone: (com.pocketagent.app.data.local.TripStopEntity) -> Unit,
    onDeleteStop: (com.pocketagent.app.data.local.TripStopEntity) -> Unit,
    onDeletePlan: () -> Unit
) {
    if (selectedPlan == null) {
        TripList(
            plans = plans,
            modifier = modifier,
            onOpen = onOpen,
            onDelete = onDelete,
            onAskAi = onAskAi
        )
    } else {
        TripDetail(
            plan = selectedPlan,
            stops = stops,
            modifier = modifier,
            onToggleDone = onToggleDone,
            onDeleteStop = onDeleteStop,
            onDeletePlan = onDeletePlan
        )
    }
}

@Composable
private fun TripList(
    plans: List<TripPlanEntity>,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onAskAi: () -> Unit
) {
    val extra = LocalPocketColors.current
    LazyColumn(
        modifier = modifier,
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
                            Icons.Outlined.Luggage,
                            contentDescription = null,
                            tint = extra.thinkingAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "让 AI 帮你规划行程",
                            style = MaterialTheme.typography.titleSmall,
                            color = extra.thinkingAccent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "直接对 Agent 说「帮我规划京都五日游，包含住宿和美食，预算 8000」，" +
                            "它会自动创建行程、按天排站点并生成卡片。",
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
                    ) {
                        Text("去和 AI 说")
                    }
                }
            }
        }

        if (plans.isEmpty()) {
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
                        Text("还没有旅行计划", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "点右下角 + 手动创建，或直接让 AI 帮你规划。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpen(plan.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(extra.accentGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Luggage,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    plan.destination.takeIf { it.isNotBlank() }?.let {
                                        append("$it · ")
                                    }
                                    append("${plan.days} 天")
                                    plan.startDate.takeIf { it.isNotBlank() }?.let {
                                        append(" · $it 出发")
                                    }
                                    if (plan.budget > 0) {
                                        append(" · 预算 ¥${String.format(Locale.US, "%.0f", plan.budget)}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDelete(plan.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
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
private fun TripDetail(
    plan: TripPlanEntity,
    stops: List<TripStopEntity>,
    modifier: Modifier,
    onToggleDone: (TripStopEntity) -> Unit,
    onDeleteStop: (TripStopEntity) -> Unit,
    onDeletePlan: () -> Unit
) {
    val extra = LocalPocketColors.current
    val totalCost = stops.sumOf { it.cost }
    val totalMinutes = stops.sumOf { it.stayMinutes }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    Text(
                        text = plan.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            plan.destination.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                            append("${plan.days} 天 · ${stops.size} 站")
                        },
                        color = Color(0xFFA9B2DD),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TripStat(
                            Modifier.weight(1f),
                            "总花费",
                            "¥${String.format(Locale.US, "%.0f", totalCost)}"
                        )
                        TripStat(
                            Modifier.weight(1f),
                            "预算剩余",
                            if (plan.budget > 0) {
                                "¥${String.format(Locale.US, "%.0f", plan.budget - totalCost)}"
                            } else "未设置"
                        )
                        TripStat(
                            Modifier.weight(1f),
                            "预计时长",
                            if (totalMinutes >= 60) "${totalMinutes / 60}h" else "${totalMinutes}m"
                        )
                    }
                }
            }
        }

        if (stops.isEmpty()) {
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
                        Text("行程还是空的", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "对 Agent 说「给这个行程加上第 1 天的景点」，它会自动填充。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            stops.groupBy { it.day }.toSortedMap().forEach { (day, dayStops) ->
                item(key = "day_$day") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "第 $day 天",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${dayStops.size} 站",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(dayStops, key = { it.id }) { stop ->
                    StopRow(
                        stop = stop,
                        onToggleDone = { onToggleDone(stop) },
                        onDelete = { onDeleteStop(stop) }
                    )
                }
            }
        }

        item {
            TextButton(
                onClick = onDeletePlan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("删除这个行程", color = MaterialTheme.colorScheme.error)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StopRow(
    stop: TripStopEntity,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit
) {
    val extra = LocalPocketColors.current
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
            // 完成勾选
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (stop.done) extra.successContainer else extra.surfaceSoft)
                    .clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center
            ) {
                if (stop.done) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = extra.toolAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stop.startTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stop.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        append(typeLabel(stop.type))
                        if (stop.stayMinutes > 0) append(" · ${stop.stayMinutes} 分钟")
                        if (stop.cost > 0) append(" · ¥${String.format(Locale.US, "%.0f", stop.cost)}")
                        stop.address.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                        stop.note.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "删除站点",
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TripStat(modifier: Modifier, label: String, value: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(10.dp)
    ) {
        Text(label, color = Color(0xFFA9B2DD), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CreateTripDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, Int, Double) -> Unit
) {
    val extra = LocalPocketColors.current
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("3") }
    var budget by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建旅行计划") },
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
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("目的地") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("出发日期 (yyyy-MM-dd)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = days,
                        onValueChange = { days = it.filter { c -> c.isDigit() } },
                        label = { Text("天数") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = budget,
                        onValueChange = { budget = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("预算(元)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.coral,
                    contentColor = Color.White
                ),
                onClick = {
                    onCreate(
                        title,
                        destination,
                        startDate,
                        days.toIntOrNull() ?: 1,
                        budget.toDoubleOrNull() ?: 0.0
                    )
                }
            ) { Text("创建") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private fun typeLabel(type: String): String = when (type) {
    "sight" -> "景点"
    "food" -> "餐饮"
    "hotel" -> "住宿"
    "transport" -> "交通"
    "shopping" -> "购物"
    else -> "其他"
}
