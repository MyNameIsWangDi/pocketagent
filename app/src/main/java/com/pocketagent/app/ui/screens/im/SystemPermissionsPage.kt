package com.pocketagent.app.ui.screens.im

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketagent.app.ui.components.ImColors

/** 权限的授权方式：运行时权限走系统弹窗，其余只能跳系统页面。 */
private enum class PermKind { RUNTIME, NOTIFICATION, OVERLAY, ACCESSIBILITY, INSTALL }

private data class SystemPerm(
    val key: String,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val tint: Color,
    val kind: PermKind,
    val permission: String? = null
)

/** 相册权限在 Android 13 之后换成了 READ_MEDIA_IMAGES。 */
private val mediaPermission: String
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun buildPermissions(): List<SystemPerm> = listOf(
    SystemPerm(
        key = "notify",
        title = "通知",
        desc = "新消息、@我、好友申请的横幅与角标提醒",
        icon = Icons.Outlined.NotificationsActive,
        tint = Color(0xFFF59E0B),
        kind = PermKind.NOTIFICATION
    ),
    SystemPerm(
        key = "camera",
        title = "相机",
        desc = "拍照发动态、扫一扫、证件照与视频通话",
        icon = Icons.Outlined.PhotoCamera,
        tint = Color(0xFF3B82F6),
        kind = PermKind.RUNTIME,
        permission = Manifest.permission.CAMERA
    ),
    SystemPerm(
        key = "mic",
        title = "麦克风",
        desc = "语音消息、语音通话与语音输入",
        icon = Icons.Outlined.Mic,
        tint = Color(0xFFEF4444),
        kind = PermKind.RUNTIME,
        permission = Manifest.permission.RECORD_AUDIO
    ),
    SystemPerm(
        key = "media",
        title = "照片与视频",
        desc = "发送相册图片、视频，以及文件预览",
        icon = Icons.Outlined.PhotoLibrary,
        tint = Color(0xFF8B5CF6),
        kind = PermKind.RUNTIME,
        permission = mediaPermission
    ),
    SystemPerm(
        key = "location",
        title = "位置信息",
        desc = "附近的人、校区定位与同城动态",
        icon = Icons.Outlined.LocationOn,
        tint = Color(0xFF10B981),
        kind = PermKind.RUNTIME,
        permission = Manifest.permission.ACCESS_FINE_LOCATION
    ),
    SystemPerm(
        key = "calendar",
        title = "日历",
        desc = "把课程表、倒计时和活动提醒写进系统日历",
        icon = Icons.Outlined.CalendarMonth,
        tint = Color(0xFF06B6D4),
        kind = PermKind.RUNTIME,
        permission = Manifest.permission.READ_CALENDAR
    ),
    SystemPerm(
        key = "overlay",
        title = "悬浮窗",
        desc = "迷你助手悬浮球、聊天小窗和实时屏幕共享",
        icon = Icons.Outlined.Layers,
        tint = Color(0xFF64748B),
        kind = PermKind.OVERLAY
    ),
    SystemPerm(
        key = "accessibility",
        title = "无障碍服务",
        desc = "让 AI 帮你操作其它 App、自动点按与读屏",
        icon = Icons.Outlined.AccessibilityNew,
        tint = Color(0xFF0EA5E9),
        kind = PermKind.ACCESSIBILITY
    ),
    SystemPerm(
        key = "install",
        title = "安装未知应用",
        desc = "应用内检查更新后直接安装新版本 APK",
        icon = Icons.Outlined.InstallMobile,
        tint = Color(0xFFF97316),
        kind = PermKind.INSTALL
    )
)

private fun accessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ).orEmpty()
    return enabled.split(':').any { it.startsWith(context.packageName) }
}

private fun isGranted(context: Context, perm: SystemPerm): Boolean = when (perm.kind) {
    PermKind.RUNTIME -> perm.permission?.let {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    } ?: false

    PermKind.NOTIFICATION ->
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)

    PermKind.OVERLAY -> Settings.canDrawOverlays(context)
    PermKind.ACCESSIBILITY -> accessibilityEnabled(context)
    PermKind.INSTALL -> context.packageManager.canRequestPackageInstalls()
}

private fun openAppDetails(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openSpecialSettings(context: Context, perm: SystemPerm) {
    val intent = when (perm.kind) {
        PermKind.OVERLAY -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.fromParts("package", context.packageName, null)
        )

        PermKind.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

        PermKind.INSTALL -> Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", context.packageName, null)
        )

        PermKind.NOTIFICATION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
        }

        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { openAppDetails(context) }
}

/**
 * 设置 → 系统权限：逐项列出 App 用到的系统权限、当前授权状态，
 * 未开启的点击开关先请求运行时权限，被拒或属于特殊权限时跳系统页面。
 */
@Composable
internal fun SystemPermissionsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<SystemPerm?>(null) }

    // 用户可能去系统设置里改完再回来，回到前台就重算一次状态。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissions = remember { buildPermissions() }
    val grantedMap = remember(tick) { permissions.associate { it.key to isGranted(context, it) } }
    val missing = grantedMap.count { !it.value }

    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pending
        pending = null
        tick++
        if (!granted && target != null) {
            android.widget.Toast.makeText(
                context,
                "系统没有放行「" + target.title + "」，已为你打开权限设置",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            openSpecialSettings(context, target)
        }
    }

    val onToggle: (SystemPerm) -> Unit = { perm ->
        when {
            // 已开启的权限无法由 App 关闭，只能带去系统页面。
            grantedMap[perm.key] == true -> openSpecialSettings(context, perm)
            perm.kind == PermKind.RUNTIME && perm.permission != null -> {
                pending = perm
                askPermission.launch(perm.permission)
            }

            else -> openSpecialSettings(context, perm)
        }
    }

    ImPageScaffold(title = "系统权限", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PermissionSummary(
                total = permissions.size,
                missing = missing,
                onOpenSettings = { openAppDetails(context) }
            )

            PermGroup(
                label = "常用权限",
                items = permissions.filter {
                    it.kind == PermKind.RUNTIME || it.kind == PermKind.NOTIFICATION
                },
                grantedMap = grantedMap,
                onToggle = onToggle
            )

            PermGroup(
                label = "特殊权限",
                items = permissions.filter {
                    it.kind == PermKind.OVERLAY ||
                        it.kind == PermKind.ACCESSIBILITY ||
                        it.kind == PermKind.INSTALL
                },
                grantedMap = grantedMap,
                onToggle = onToggle
            )

            Text(
                "系统出于安全考虑，不允许 App 自己打开或关闭权限；开关打开表示已授权，点击后会跳到对应的系统设置页面。",
                color = ImColors.textMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionSummary(total: Int, missing: Int, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ImColors.surface)
            .padding(14.dp)
    ) {
        Text(
            if (missing == 0) "全部 $total 项权限已开启" else "共 $total 项权限，$missing 项未开启",
            color = ImColors.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (missing == 0) {
                "拍照、语音、定位等功能都可以正常使用。"
            } else {
                "未开启的权限对应的功能会不可用，可以在下面逐项开启。"
            },
            color = ImColors.textMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(ImColors.greenSoft)
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text("打开系统设置", color = ImColors.greenText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PermGroup(
    label: String,
    items: List<SystemPerm>,
    grantedMap: Map<String, Boolean>,
    onToggle: (SystemPerm) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            color = ImColors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ImColors.surface)
        ) {
            items.forEachIndexed { index, perm ->
                PermRow(
                    perm = perm,
                    granted = grantedMap[perm.key] == true,
                    onToggle = { onToggle(perm) }
                )
                if (index != items.lastIndex) ImDivider(start = 62)
            }
        }
    }
}

@Composable
private fun PermRow(perm: SystemPerm, granted: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(perm.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(perm.icon, contentDescription = null, tint = perm.tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    perm.title,
                    color = ImColors.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (granted) "已开启" else "未开启",
                    color = if (granted) ImColors.green else ImColors.iconOrange,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            (if (granted) ImColors.green else ImColors.iconOrange).copy(alpha = 0.12f)
                        )
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                perm.desc,
                color = ImColors.textMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = granted,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ImColors.green,
                checkedBorderColor = ImColors.green,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = ImColors.hairline,
                uncheckedBorderColor = ImColors.hairline
            )
        )
    }
}