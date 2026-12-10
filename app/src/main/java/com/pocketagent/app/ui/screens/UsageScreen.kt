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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.data.local.QuotaSettingEntity
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.AiFeature
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.repository.UsageBucket
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.components.QuotaProgressBar
import com.pocketagent.app.ui.components.UsageBarChart
import com.pocketagent.app.ui.components.formatTokens
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.theme.LocalPocketColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UsageScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val extra = LocalPocketColors.current
    val overview by viewModel.usageOverview.collectAsStateWithLifecycle()
    val records by viewModel.usageRecords.collectAsStateWithLifecycle()
    val quotas by viewModel.quotas.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()

    var range by remember { mutableIntStateOf(1) } // 0=今日小时 1=近7天 2=近30天
    var editingQuota by remember { mutableStateOf<ApiProfile?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshUsage() }

    val currentProfile = activeProfile ?: profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()
    val quota = remember(quotas, currentProfile) {
        quotas.firstOrNull { it.profileId == currentProfile?.id }
    }

    editingQuota?.let { profile ->
        QuotaEditDialog(
            profile = profile,
            existing = quotas.firstOrNull { it.profileId == profile.id },
            localUsed = overview.totalTokens,
            onDismiss = { editingQuota = null },
            onSave = {
                viewModel.saveQuota(it)
                editingQuota = null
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
                            Text("用量与额度", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Token 消费统计、时间柱状图与剩余额度",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.refreshUsage() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                        }
                    }
                    HorizontalDivider(color = extra.borderSoft)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .frostBackground(extra)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---- 总览渐变卡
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
                                Icons.Outlined.Insights,
                                contentDescription = null,
                                tint = Color(0xFFCFD6FF),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                "累计消耗 Token",
                                color = Color(0xFFA9B2DD),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = formatTokens(overview.totalTokens),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UsageMiniTile(
                                modifier = Modifier.weight(1f),
                                label = "输入",
                                value = formatTokens(overview.promptTokens),
                                tint = Color(0xFF9FC0FF)
                            )
                            UsageMiniTile(
                                modifier = Modifier.weight(1f),
                                label = "输出",
                                value = formatTokens(overview.completionTokens),
                                tint = Color(0xFFFFB7A2)
                            )
                            UsageMiniTile(
                                modifier = Modifier.weight(1f),
                                label = "请求",
                                value = "${overview.requestCount}",
                                tint = Color(0xFF6BE0AE)
                            )
                        }
                    }
                }
            }

            // ---- 今日 / 本月
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UsageStatCard(
                        modifier = Modifier.weight(1f),
                        label = "今日消耗",
                        value = formatTokens(overview.todayTokens),
                        sub = "${overview.todayRequests} 次调用"
                    )
                    UsageStatCard(
                        modifier = Modifier.weight(1f),
                        label = "本月消耗",
                        value = formatTokens(overview.monthTokens),
                        sub = "${overview.monthRequests} 次调用"
                    )
                }
            }

            // ---- 额度卡
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(extra.coralSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = extra.coral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(9.dp))
                                Column {
                                    Text("额度与余额", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = currentProfile?.let { "${it.name} · ${it.model}" } ?: "未配置 API",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = { currentProfile?.let { editingQuota = it } },
                                enabled = currentProfile != null
                            ) {
                                Icon(
                                    Icons.Outlined.EditNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (quota == null) "设置额度" else "修改")
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        val totalQuota = quota?.totalQuota ?: 0L
                        val usedQuota = when {
                            quota == null -> overview.totalTokens
                            quota.usedQuota > 0 -> quota.usedQuota
                            else -> overview.totalTokens
                        }
                        val remain = if (totalQuota > 0) (totalQuota - usedQuota).coerceAtLeast(0) else 0L

                        if (totalQuota > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        "剩余 ${formatTokens(remain)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "已用 ${formatTokens(usedQuota)} / 总额度 ${formatTokens(totalQuota)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${((usedQuota.toFloat() / totalQuota.toFloat()) * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(9.dp))
                            QuotaProgressBar(used = usedQuota, total = totalQuota)
                        } else {
                            Text(
                                text = "尚未设置总额度。点击「设置额度」填写套餐额度，" +
                                    "即可看到剩余量与使用进度。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        quota?.takeIf { it.balanceText.isNotBlank() }?.let {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = extra.surfaceSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "账户余额",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        it.balanceText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        quota?.takeIf { it.expireAt > 0 }?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "有效期至 ${
                                    SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(it.expireAt))
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ---- 柱状图
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extra.cardElevated,
                    border = BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Token 消耗趋势", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(extra.surfaceSoft)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                listOf("今日", "近 7 天", "近 30 天").forEachIndexed { index, label ->
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (range == index) extra.cardElevated else Color.Transparent,
                                        shadowElevation = if (range == index) 1.dp else 0.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable { range = index }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (range == index) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        val buckets: List<UsageBucket> = when (range) {
                            0 -> overview.hourlyToday
                            2 -> overview.daily30
                            else -> overview.daily7
                        }
                        UsageBarChart(buckets = buckets)
                    }
                }
            }

            // ---- 按功能统计（哪里用了多少）
            if (overview.featureBreakdown.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = extra.cardElevated,
                        border = BorderStroke(1.dp, extra.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("按功能统计", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "这部分告诉你 token 花在哪：每个 AI 功能分别用了多少",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            overview.featureBreakdown.forEach { (label, tokens, calls) ->
                                val ratio = if (overview.totalTokens > 0)
                                    tokens.toFloat() / overview.totalTokens.toFloat() else 0f
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        QuotaProgressBar(
                                            used = tokens,
                                            total = overview.totalTokens,
                                            heightDp = 6
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = formatTokens(tokens),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = " ${(ratio * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "$calls 次调用",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // ---- 模型占比
            if (overview.modelBreakdown.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = extra.cardElevated,
                        border = BorderStroke(1.dp, extra.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("按模型统计", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(10.dp))
                            overview.modelBreakdown.forEach { (model, tokens) ->
                                val ratio = if (overview.totalTokens > 0)
                                    tokens.toFloat() / overview.totalTokens.toFloat() else 0f
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = model,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        QuotaProgressBar(used = tokens, total = overview.totalTokens, heightDp = 6)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = formatTokens(tokens),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = " ${(ratio * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- 最近记录
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("最近调用记录", style = MaterialTheme.typography.titleSmall)
                    if (records.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearUsageRecords() }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("清空", style = MaterialTheme.typography.labelSmall)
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
                            text = "还没有调用记录。发起一次对话后，这里会记录每次请求的输入/输出 token。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(records.take(30), key = { it.id }) { record ->
                    UsageRecordRow(record)
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun UsageMiniTile(
    modifier: Modifier,
    label: String,
    value: String,
    tint: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 9.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color(0xFFA9B2DD), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = tint,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun UsageStatCard(modifier: Modifier, label: String, value: String, sub: String = "") {
    val extra = LocalPocketColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (sub.isNotBlank()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UsageRecordRow(record: UsageRecordEntity) {
    val extra = LocalPocketColors.current
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.modelName.ifBlank { "未知模型" },
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = AiFeature.labelOf(record.feature) + " · " + fmt.format(Date(record.createdAt)) +
                        " · " + record.providerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatTokens(record.totalTokens.toLong()),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "↑${record.promptTokens} ↓${record.completionTokens}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuotaEditDialog(
    profile: ApiProfile,
    existing: QuotaSettingEntity?,
    localUsed: Long,
    onDismiss: () -> Unit,
    onSave: (QuotaSettingEntity) -> Unit
) {
    val extra = LocalPocketColors.current
    var totalText by remember { mutableStateOf(existing?.totalQuota?.takeIf { it > 0 }?.toString() ?: "") }
    var usedText by remember { mutableStateOf(existing?.usedQuota?.takeIf { it > 0 }?.toString() ?: "") }
    var balanceText by remember { mutableStateOf(existing?.balanceText ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置额度 · ${profile.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "额度由服务商提供，本应用无法自动查询。按需填写以便本地展示剩余量；" +
                        "「已用额度」留空则使用本机统计值 ${formatTokens(localUsed)}。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = it.filter { c -> c.isDigit() } },
                    label = { Text("总额度 (tokens)") },
                    placeholder = { Text("例如 1000000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usedText,
                    onValueChange = { usedText = it.filter { c -> c.isDigit() } },
                    label = { Text("已用额度 (可选)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("账户余额文本 (可选)") },
                    placeholder = { Text("例如 ¥ 45.20 或 200 万 tokens") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注 (可选)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        QuotaSettingEntity(
                            profileId = profile.id,
                            providerName = profile.name,
                            totalQuota = totalText.toLongOrNull() ?: 0L,
                            usedQuota = usedText.toLongOrNull() ?: 0L,
                            expireAt = existing?.expireAt ?: 0L,
                            balanceText = balanceText.trim(),
                            note = note.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.coral,
                    contentColor = Color.White
                )
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
