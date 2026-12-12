package com.pocketagent.app.ui.screens.im

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketagent.app.data.store.AppStoreRepository
import com.pocketagent.app.data.store.StoreApp
import com.pocketagent.app.data.store.formatApkSize
import com.pocketagent.app.ui.aura.AuraFollowPullRefresh
import com.pocketagent.app.ui.aura.auraSquish
import com.pocketagent.app.ui.components.ImColors
import kotlinx.coroutines.launch

/**
 * 设置 → 应用商店：列出云端可安装的安装包，下载后交给系统安装。
 *
 * 清单来自 `http://101.201.51.220/app/store.json`；服务端新增 APK 后这里自动出现，
 * 不需要发版。安装走系统的「未知来源」授权，没授权时先带去授权页，回来自动继续。
 */
@Composable
internal fun AppStorePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var apps by remember { mutableStateOf<List<StoreApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    /** 当前正在下载的包 id 与进度（null 表示大小未知）。 */
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Float?>(0f) }
    /** 未知来源授权返回后自动继续安装的包。 */
    var pendingAfterGrant by remember { mutableStateOf<StoreApp?>(null) }
    /** 已安装版本会被缓存，回到前台时刷新。 */
    var installedTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                installedTick++
                pendingAfterGrant?.let { app ->
                    pendingAfterGrant = null
                    if (AppStoreRepository.canInstall(context)) {
                        AppStoreRepository.cachedApk(context, app)?.let { file ->
                            runCatching { AppStoreRepository.install(context, file) }
                                .onFailure { error = it.message }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick) {
        if (refreshTick == 0) loading = true
        error = null
        AppStoreRepository.fetch()
            .onSuccess { apps = it }
            .onFailure { error = it.message ?: "加载失败" }
        loading = false
        refreshing = false
    }

    fun startInstall(app: StoreApp) {
        val cached = AppStoreRepository.cachedApk(context, app)
        if (cached != null) {
            if (!AppStoreRepository.canInstall(context)) {
                pendingAfterGrant = app
                Toast.makeText(context, "先允许本应用安装未知应用", Toast.LENGTH_SHORT).show()
                AppStoreRepository.openInstallSettings(context)
                return
            }
            runCatching { AppStoreRepository.install(context, cached) }
                .onFailure { error = it.message }
            return
        }
        if (downloadingId != null) return
        downloadingId = app.id
        progress = 0f
        scope.launch {
            runCatching {
                AppStoreRepository.download(context, app) { p -> progress = p }
            }.onSuccess { file ->
                downloadingId = null
                if (!AppStoreRepository.canInstall(context)) {
                    pendingAfterGrant = app
                    Toast.makeText(context, "先允许本应用安装未知应用", Toast.LENGTH_SHORT).show()
                    AppStoreRepository.openInstallSettings(context)
                } else {
                    runCatching { AppStoreRepository.install(context, file) }
                        .onFailure { error = it.message }
                }
            }.onFailure {
                downloadingId = null
                error = it.message ?: "下载失败"
            }
        }
    }

    ImPageScaffold(title = "应用商店", onBack = onBack) {
        AuraFollowPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                refreshTick++
            },
            listState = listState,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.bg),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "store_header") {
                    StoreHeaderCard(
                        count = apps.size,
                        loading = loading,
                        error = error,
                        onRetry = { refreshTick++ }
                    )
                }
                items(apps, key = { it.id }) { app ->
                    val installedCode = remember(app.packageName, installedTick) {
                        AppStoreRepository.installedVersionCode(context, app.packageName)
                    }
                    StoreAppCard(
                        app = app,
                        installedVersionCode = installedCode,
                        downloading = downloadingId == app.id,
                        progress = if (downloadingId == app.id) progress else null,
                        onInstall = { startInstall(app) },
                        onOpen = {
                            if (!AppStoreRepository.launch(context, app.packageName)) {
                                Toast.makeText(context, "打不开这个应用", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
                if (!loading && error == null && apps.isEmpty()) {
                    item(key = "store_empty") {
                        Text(
                            "云端还没有可安装的包",
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreHeaderCard(
    count: Int,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ImColors.surface)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ImColors.green.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Storefront,
                contentDescription = null,
                tint = ImColors.green,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (loading) "正在读取云端商店…" else "云端安装包 · $count 个",
                color = ImColors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                error ?: "下拉刷新可获取最新版本；安装前需允许安装未知应用",
                color = if (error != null) ImColors.iconRed else ImColors.textMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (error != null) {
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ImColors.green.copy(alpha = 0.12f))
                    .auraSquish(pressedScale = 0.94f, onClick = onRetry)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = ImColors.green,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text("重试", color = ImColors.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = ImColors.green
            )
        }
    }
}

@Composable
private fun StoreAppCard(
    app: StoreApp,
    installedVersionCode: Int?,
    downloading: Boolean,
    progress: Float?,
    onInstall: () -> Unit,
    onOpen: () -> Unit
) {
    val installed = installedVersionCode != null
    val hasNewer = installed && app.versionCode > (installedVersionCode ?: 0)
    val actionText = when {
        downloading -> progress?.let { "${(it * 100).toInt()}%" } ?: "下载中"
        hasNewer -> "更新"
        installed -> "打开"
        else -> "安装"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ImColors.surface)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(ImColors.bg),
                contentAlignment = Alignment.Center
            ) {
                Text(app.icon, fontSize = 24.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.name,
                        color = ImColors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "v${app.versionName}",
                        color = ImColors.textMuted,
                        fontSize = 11.5.sp
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        append(formatApkSize(app.size))
                        if (app.category.isNotBlank()) append(" · ").append(app.category)
                        if (installed) append(" · 已安装 v${installedVersionCode}")
                    },
                    color = ImColors.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (installed && !hasNewer) ImColors.bg else ImColors.green
                    )
                    .auraSquish(pressedScale = 0.94f) {
                        when {
                            downloading -> Unit
                            installed && !hasNewer -> onOpen()
                            else -> onInstall()
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(5.dp))
                    } else if (!installed || hasNewer) {
                        Icon(
                            Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        actionText,
                        color = if (installed && !hasNewer) ImColors.text else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (app.notes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            app.notes.take(3).forEach { line ->
                Text(
                    "· $line",
                    color = ImColors.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (downloading) {
            Spacer(Modifier.height(10.dp))
            val p = progress
            if (p == null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = ImColors.green,
                    trackColor = ImColors.bg
                )
            } else {
                LinearProgressIndicator(
                    progress = { p },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = ImColors.green,
                    trackColor = ImColors.bg
                )
            }
        }
    }
}