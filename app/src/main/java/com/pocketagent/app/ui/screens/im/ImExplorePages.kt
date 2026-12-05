package com.pocketagent.app.ui.screens.im

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.pocketagent.app.data.social.SocialNearbyUser
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 发现页的三个二级页：看一看、扫一扫、附近的人。
 *
 * 三个都是真数据：看一看复用朋友圈动态按赞排序；扫一扫拍照后用 zxing 解二维码；
 * 附近的人读设备定位、把位置共享给云端，再拉回同样共享过位置的人按距离排。
 */

// ------------------------------------------------------------------ 看一看

@Composable
internal fun LookPage(
    posts: List<SocialPost>,
    me: SocialProfile?,
    onBack: () -> Unit,
    onLike: (SocialPost) -> Unit,
    onComment: (SocialPost) -> Unit
) {
    val ranked = remember(posts) {
        posts.sortedWith(
            compareByDescending<SocialPost> { it.likeCount }
                .thenByDescending { it.commentCount }
                .thenByDescending { it.createdAt }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "看一看", onBack = onBack) {}
        if (ranked.isEmpty()) {
            ImEmptyState(
                title = "还没有可看的动态",
                subtitle = "朋友圈发一条，这里就会按热度排出来",
                action = "返回" to onBack
            )
        } else {
            Text(
                text = "好友都在看的动态 · 按赞排序",
                color = ImColors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(ranked, key = { it.id }) { post ->
                    PostRow(
                        post = post,
                        selfUid = me?.uid.orEmpty(),
                        onLike = { onLike(post) },
                        onComment = { onComment(post) },
                        onDelete = {}
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 扫一扫

@Composable
internal fun ScanPage(
    onBack: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    var photoPath by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }

    fun newPhotoFile(): File {
        val dir = File(context.cacheDir, "scan").apply { mkdirs() }
        return File(dir, "qr_${System.currentTimeMillis()}.jpg")
    }

    var pending by remember { mutableStateOf<File?>(null) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pending
        if (!ok || file == null || !file.exists()) return@rememberLauncherForActivityResult
        photoPath = file.absolutePath
        result = decodeQr(file.absolutePath).orEmpty()
    }

    fun launchCamera() {
        val file = newPhotoFile()
        pending = file
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file
        )
        takePicture.launch(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "扫一扫", onBack = onBack) {}

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (photoPath.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ImColors.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = ImColors.textMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "对着二维码拍一张，自动识别微信号",
                            color = ImColors.textMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                val bitmap = remember(photoPath) { BitmapFactory.decodeFile(photoPath) }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ImColors.surface)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (result.isBlank()) "没识别到二维码，再来一张" else "识别到：$result",
                    color = if (result.isBlank()) ImColors.textMuted else ImColors.text,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { launchCamera() }) {
                    Text(if (photoPath.isBlank()) "拍照扫码" else "再扫一次")
                }
                if (result.isNotBlank()) {
                    OutlinedButton(onClick = { onScanned(parseUid(result)) }) {
                        Text("用这个微信号加好友")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "认得出 pocketagent://uid/xxx 这类名片码，也认纯微信号。",
                color = ImColors.textMuted,
                fontSize = 12.sp
            )
        }
    }
}

/** 名片码里取 uid；普通二维码就当微信号原样用。 */
private fun parseUid(raw: String): String {
    val text = raw.trim()
    val marker = "/uid/"
    val index = text.indexOf(marker)
    val value = if (index >= 0) text.substring(index + marker.length) else text
    return value.substringBefore('/').substringBefore('?').take(64)
}

private fun decodeQr(path: String): String? {
    val bitmap = BitmapFactory.decodeFile(path) ?: return null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    bitmap.recycle()
    val source = RGBLuminanceSource(width, height, pixels)
    val binary = BinaryBitmap(HybridBinarizer(source))
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.TRY_HARDER to true))
    }
    return runCatching { reader.decode(binary).text }.getOrNull()
}

// ------------------------------------------------------------------ 附近的人

@Composable
internal fun NearbyPage(
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onTip: (String) -> Unit
) {
    val context = LocalContext.current
    var users by remember { mutableStateOf<List<SocialNearbyUser>>(emptyList()) }
    var mine by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }

    fun load(lat: Double, lng: Double) {
        loading = true
        mine = lat to lng
        viewModel.shareLocation(lat, lng) {
            viewModel.nearby { list ->
                users = list
                loading = false
            }
        }
    }

    fun locate() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onTip("这台设备没有定位服务")
            return
        }
        val best = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (best == null) {
            onTip("还没拿到定位，先到空旷处或打开定位开关再试")
        } else {
            load(best.latitude, best.longitude)
        }
    }

    val askLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) locate() else onTip("没有定位权限，附近的人看不了")
    }

    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            locate()
        } else {
            askLocation.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val rows = remember(users, mine) {
        val origin = mine
        if (origin == null) users.map { it to -1.0 }
        else users.map { it to distanceMeters(origin.first, origin.second, it.lat, it.lng) }
            .sortedBy { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "附近的人", onBack = onBack) {
            Icon(
                Icons.Outlined.MyLocation,
                contentDescription = "重新定位",
                tint = ImColors.text,
                modifier = Modifier
                    .size(22.dp)
                    .clickable { locate() }
            )
        }

        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }

            rows.isEmpty() -> ImEmptyState(
                title = "附近还没有人",
                subtitle = "你已共享位置，等同学也打开社交页就能互相看见",
                action = "重新定位" to { locate() }
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(rows, key = { it.first.uid }) { (user, meters) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = user.nickName.ifBlank { "?" },
                            seed = user.avatarSeed,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (meters < 0) "距离未知" else formatDistance(meters),
                                color = ImColors.textMuted,
                                fontSize = 13.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    viewModel.openChatWith(user.uid) { convId -> onOpenChat(convId) }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "打招呼",
                                tint = ImColors.greenText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("打招呼", color = ImColors.greenText, fontSize = 13.sp)
                        }
                    }
                    HorizontalDivider(
                        color = ImColors.hairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 72.dp)
                    )
                }
            }
        }
    }
}

private fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    if (lat2 == 0.0 && lng2 == 0.0) return -1.0
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}

private fun formatDistance(meters: Double): String = when {
    meters < 0 -> "距离未知"
    meters < 1000 -> "${meters.roundToInt()} m"
    meters < 10_000 -> String.format("%.1f km", meters / 1000)
    else -> "${(meters / 1000).roundToInt()} km"
}
