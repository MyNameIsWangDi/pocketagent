package com.pocketagent.app.ui.screens.media

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.media.MediaGalleryRepository
import com.pocketagent.app.media.MediaGroup
import com.pocketagent.app.media.MediaItem
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.screens.im.ImPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 按格式分类的图片选择器。
 *
 * 顶部一条可横滑的分类条（带张数），下方网格原地过滤，不换页。
 * RAW 走独立查询（[MediaGalleryRepository]），所以相机原包在这里能看到；
 * RAW 没有系统缩略图，画格式角标占位，不提前真解码。
 */
@Composable
internal fun MediaPickerPage(
    onBack: () -> Unit,
    rawOnly: Boolean = false,
    title: String = "选择图片",
    onPicked: (MediaItem) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var granted by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var loading by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var group by remember { mutableStateOf(MediaGroup.ALL) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok -> granted = ok }

    suspend fun reload() {
        loading = true
        all = withContext(Dispatchers.IO) { MediaGalleryRepository.loadAll(context) }
        loading = false
    }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        loading = true
        val loaded = withContext(Dispatchers.IO) { MediaGalleryRepository.loadAll(context) }
        all = loaded
        loading = false
    }

    val visibleGroups = remember(rawOnly) {
        if (rawOnly) MediaGroup.all.filter { it != MediaGroup.BITMAP } else MediaGroup.all
    }
    val counts = remember(all, rawOnly) {
        visibleGroups.associateWith { g ->
            all.count { (!rawOnly || it.format.isRaw) && g.matches(it) }
        }
    }
    val filtered = remember(all, group, rawOnly) {
        all.filter { (!rawOnly || it.format.isRaw) && group.matches(it) }
    }

    ImPageScaffold(title = title, onBack = onBack) {
        Column(modifier = Modifier.fillMaxSize()) {
            when {
                !granted -> PermissionBlock(
                    onRequest = { permissionLauncher.launch(permission) },
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }
                    }
                )
                else -> {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
                    ) {
                        listItems(visibleGroups) { g ->
                            GroupChip(
                                label = "${g.label} ${counts[g] ?: 0}",
                                active = g == group,
                                onClick = { group = g }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "共 ${all.size} 张 · 当前 ${filtered.size} 张",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "刷新",
                            color = ImColors.green,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !loading) {
                                    scope.launch { reload() }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    when {
                        loading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.width(22.dp).height(22.dp),
                                strokeWidth = 2.dp,
                                color = ImColors.green
                            )
                        }
                        filtered.isEmpty() -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (all.isEmpty()) "媒体库里没找到图片" else "这个分类下没有图片",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                start = 12.dp, end = 12.dp, bottom = 20.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            gridItems(filtered, key = { it.uri.toString() }) { item ->
                                MediaCell(item = item, onClick = { onPicked(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (active) Color(0xFF101114) else ImColors.textSub,
        fontSize = 12.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) ImColors.green else ImColors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun MediaCell(item: MediaItem, onClick: () -> Unit) {
    val context = LocalContext.current
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.uri) {
        if (item.format.isRaw) return@LaunchedEffect
        thumb = withContext(Dispatchers.IO) {
            MediaGalleryRepository.thumbnail(context, item)
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(ImColors.surface)
            .clickable(onClick = onClick)
    ) {
        val bitmap = thumb
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.displayName.substringAfterLast('.', "").uppercase()
                        .ifBlank { "IMG" },
                    color = ImColors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            text = item.format.label,
            color = Color.White,
            fontSize = 9.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (item.format.isRaw) Color(0xB3554ED6) else Color(0xA6000000))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun PermissionBlock(onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("需要读取相册权限才能浏览图片", color = ImColors.text, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "授予权限",
                color = Color(0xFF101114),
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ImColors.green)
                    .clickable(onClick = onRequest)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                "去设置",
                color = ImColors.textSub,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ImColors.surface)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}