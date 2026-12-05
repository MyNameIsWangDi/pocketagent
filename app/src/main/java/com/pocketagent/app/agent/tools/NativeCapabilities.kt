package com.pocketagent.app.agent.tools

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pocketagent.app.MainActivity
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.agent.NativePopupRequest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 原生能力桥：给内置 Android 工具、自定义工具（make_tool）及交互卡片（show_card）
 * 提供调用手机原生系统能力的统一入口。
 */
class NativeCapabilities(private val context: Context) {

    data class Cap(
        val name: String,
        val params: String,
        val description: String,
        /** 在 JS 里怎么调 */
        val jsCall: String
    )

    /** 真正执行，返回结果说明。 */
    fun invoke(name: String, args: JsonObject): String = when (name) {
        "clipboard_write" -> clipboardWrite(args.str("text"))
        "clipboard_read" -> clipboardRead()
        "notify" -> notify(
            title = args.str("title") ?: "PocketAgent",
            text = args.str("text") ?: args.str("message").orEmpty(),
            urgent = args.bool("urgent") == true
        )
        "dialog" -> showDialog(
            title = args.str("title") ?: "提示",
            message = args.str("message") ?: args.str("text").orEmpty(),
            confirmLabel = args.str("confirm_label") ?: args.str("confirmLabel") ?: "确定",
            cancelLabel = args.str("cancel_label") ?: args.str("cancelLabel"),
            copyText = args.str("copy_text") ?: args.str("copyText"),
            actionPrompt = args.str("action_prompt") ?: args.str("actionPrompt")
        )
        "toast" -> toast(
            text = args.str("text") ?: args.str("message").orEmpty(),
            long = args.bool("long") == true
        )
        "vibrate" -> vibrate(args.str("ms")?.toLongOrNull() ?: 200L)
        "share_text" -> shareText(args.str("text").orEmpty(), args.str("title"))
        "open_url" -> openUrl(args.str("url").orEmpty())
        "open_app" -> openApp(args.str("package").orEmpty())
        "open_settings" -> openSettings(args.str("target") ?: args.str("setting") ?: "main")
        "flashlight" -> setFlashlight(args.bool("enabled") ?: (args.str("state") != "off"))
        "volume_get" -> getVolume(args.str("stream"))
        "volume_set" -> setVolume(args.str("stream") ?: "media", args.int("percent") ?: 50)
        "device_status", "device_info" -> deviceStatus()
        "set_alarm" -> setAlarm(
            hour = args.int("hour") ?: -1,
            minute = args.int("minute") ?: 0,
            message = args.str("message") ?: args.str("label")
        )
        "set_timer" -> setTimer(
            seconds = args.int("seconds") ?: -1,
            message = args.str("message") ?: args.str("label")
        )
        "dial" -> openDialer(args.str("phone") ?: args.str("number").orEmpty())
        "sms" -> openSms(
            phone = args.str("phone") ?: args.str("number").orEmpty(),
            body = args.str("text") ?: args.str("body").orEmpty()
        )
        "calendar_list" -> listCalendarEvents(days = (args.int("days") ?: 7).coerceIn(1, 90))
        else -> "未知原生能力：$name"
    }

    private fun clipboardWrite(text: String?): String {
        if (text.isNullOrEmpty()) return "错误：text 为空"
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("PocketAgent", text))
        return "已复制 ${text.length} 字到剪贴板"
    }

    private fun clipboardRead(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return "剪贴板为空"
        if (clip.itemCount == 0) return "剪贴板为空"
        return clip.getItemAt(0).coerceToText(context).toString()
    }

    private fun ensureNotificationChannel(urgent: Boolean): String {
        val channelId = if (urgent) CHANNEL_ID_HIGH else CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.getNotificationChannel(channelId) == null) {
                val importance = if (urgent) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
                val label = if (urgent) "重要提醒通知" else "通用通知"
                nm.createNotificationChannel(
                    NotificationChannel(channelId, label, importance).apply {
                        description = "PocketAgent 助手主动发送的通知"
                    }
                )
            }
        }
        return channelId
    }

    private fun notify(title: String, text: String, urgent: Boolean = false): String {
        if (text.isBlank()) return "错误：text 为空"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return "通知失败：缺少 POST_NOTIFICATIONS 通知权限，请在系统设置中开启应用通知权限"
            }
        }
        val mgr = NotificationManagerCompat.from(context)
        if (!mgr.areNotificationsEnabled()) {
            return "通知失败：系统通知开关未开启，请在系统设置中允许 PocketAgent 发送通知"
        }

        val chId = ensureNotificationChannel(urgent)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val n = NotificationCompat.Builder(context, chId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title.ifBlank { "PocketAgent" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(if (urgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            mgr.notify((System.currentTimeMillis() % 100000).toInt(), n)
            "已发送系统通知：$title"
        }.getOrElse { "通知失败：${it.message}" }
    }

    private fun showDialog(
        title: String,
        message: String,
        confirmLabel: String,
        cancelLabel: String?,
        copyText: String?,
        actionPrompt: String?
    ): String {
        if (message.isBlank() && title.isBlank()) return "错误：弹窗标题与正文不能同时为空"
        AgentActionBus.showPopup(
            NativePopupRequest(
                title = title.ifBlank { "提示" },
                message = message,
                confirmLabel = confirmLabel.ifBlank { "确定" },
                cancelLabel = cancelLabel?.takeIf { it.isNotBlank() },
                copyText = copyText?.takeIf { it.isNotBlank() },
                actionPrompt = actionPrompt?.takeIf { it.isNotBlank() }
            )
        )
        return "已弹出应用内弹窗：$title"
    }

    private fun vibrate(ms: Long): String {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return "设备不支持震动"
        return runCatching {
            val duration = ms.coerceIn(20, 3000)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(duration)
            }
            "已震动 ${duration}ms"
        }.getOrElse { "震动失败：${it.message}" }
    }

    private fun shareText(text: String, title: String?): String {
        if (text.isBlank()) return "错误：text 为空"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, title ?: "分享").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            "已打开系统分享面板"
        }.getOrElse { "分享失败：${it.message}" }
    }

    private fun openUrl(url: String): String {
        if (url.isBlank()) return "错误：url 为空"
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            "已打开：$url"
        }.getOrElse { "打开失败：${it.message}" }
    }

    private fun openApp(pkg: String): String {
        if (pkg.isBlank()) return "错误：package 为空"
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return "找不到应用：$pkg"
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            "已打开应用：$pkg"
        }.getOrElse { "打开失败：${it.message}" }
    }

    private fun openSettings(target: String): String {
        val action = when (target.trim().lowercase()) {
            "wifi", "wlan" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS
            "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "notification", "notifications" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            "app_details", "app" -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "date", "time" -> Settings.ACTION_DATE_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                data = Uri.fromParts("package", context.packageName, null)
            } else if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "已打开系统设置：$target"
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "已打开系统设置主页"
            }.getOrElse { "打开系统设置失败：${it.message}" }
        }
    }

    private fun setFlashlight(enabled: Boolean): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return "当前设备不支持手电筒控制"
        return runCatching {
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "未找到带闪光灯的摄像头"
            cm.setTorchMode(camId, enabled)
            if (enabled) "已开启手电筒" else "已关闭手电筒"
        }.getOrElse { "手电筒控制失败：${it.message}" }
    }

    private fun streamTypeOf(name: String?): Pair<Int, String> = when (name?.trim()?.lowercase()) {
        "ring", "ringer" -> AudioManager.STREAM_RING to "铃声音量"
        "alarm" -> AudioManager.STREAM_ALARM to "闹钟音量"
        "notification", "notify" -> AudioManager.STREAM_NOTIFICATION to "通知音量"
        "call", "voice" -> AudioManager.STREAM_VOICE_CALL to "通话音量"
        else -> AudioManager.STREAM_MUSIC to "媒体音量"
    }

    private fun getVolume(streamName: String?): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return "无法访问音频服务"
        val targets = if (streamName.isNullOrBlank()) {
            listOf("media", "ring", "alarm", "notification")
        } else {
            listOf(streamName)
        }
        return targets.joinToString("\n") { key ->
            val (stream, label) = streamTypeOf(key)
            val cur = am.getStreamVolume(stream)
            val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
            val pct = (cur * 100f / max).toInt()
            "$label：$pct% ($cur/$max)"
        }
    }

    private fun setVolume(streamName: String, percent: Int): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return "无法访问音频服务"
        val (stream, label) = streamTypeOf(streamName)
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val targetVol = kotlin.math.round(max * clamped / 100f).toInt().coerceIn(0, max)
        return runCatching {
            am.setStreamVolume(stream, targetVol, 0)
            "已将$label 设置为 $clamped% ($targetVol/$max)"
        }.getOrElse { "调节音量失败（可能需要免打扰权限）：${it.message}" }
    }

    private fun setAlarm(hour: Int, minute: Int, message: String?): String {
        if (hour !in 0..23 || minute !in 0..59) {
            return "错误：请提供有效的 hour (0-23) 与 minute (0-59)"
        }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            if (!message.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "已设置闹钟：${"%02d:%02d".format(hour, minute)}${message?.let { "（$it）" }.orEmpty()}"
        }.getOrElse { "设置闹钟失败：${it.message}" }
    }

    private fun setTimer(seconds: Int, message: String?): String {
        if (seconds <= 0) return "错误：seconds 必须大于 0"
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            if (!message.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "已创建倒计时：${seconds}秒${message?.let { "（$it）" }.orEmpty()}"
        }.getOrElse { "创建倒计时失败：${it.message}" }
    }

    private fun openDialer(phone: String): String {
        val clean = phone.trim()
        if (clean.isBlank()) return "错误：phone 不能为空"
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "已打开拨号界面：$clean"
        }.getOrElse { "打开拨号失败：${it.message}" }
    }

    private fun openSms(phone: String, body: String): String {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phone.trim()}")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "已打开短信编辑界面"
        }.getOrElse { "打开短信失败：${it.message}" }
    }

    private fun listCalendarEvents(days: Int): String {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return "读取日历失败：缺少日历读取权限，请先在系统设置中授予 PocketAgent 日历权限"
        }
        val now = System.currentTimeMillis()
        val end = now + days * 24L * 3600L * 1000L
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        return runCatching {
            val events = mutableListOf<String>()
            val projection = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.EVENT_LOCATION
            )
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?",
                arrayOf(now.toString(), end.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { c ->
                while (c.moveToNext() && events.size < 20) {
                    val title = c.getString(0)?.takeIf { it.isNotBlank() } ?: "无标题日程"
                    val startMs = c.getLong(1)
                    val loc = c.getString(2)?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    events.add("- ${fmt.format(Date(startMs))} $title$loc")
                }
            }
            if (events.isEmpty()) "未来 $days 天暂无系统日历日程"
            else "未来 $days 天系统日历日程：\n${events.joinToString("\n")}"
        }.getOrElse { "读取日历失败：${it.message}" }
    }

    private fun toast(text: String, long: Boolean = false): String {
        if (text.isBlank()) return "错误：text 为空"
        val duration = if (long) android.widget.Toast.LENGTH_LONG else android.widget.Toast.LENGTH_SHORT
        android.os.Handler(context.mainLooper).post {
            android.widget.Toast.makeText(context, text, duration).show()
        }
        return "已显示轻提示：$text"
    }

    private fun deviceStatus(): String {
        val pm = context.packageManager
        val pkg = context.packageName
        val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batteryPct = if (level >= 0) "${level * 100 / scale}%" else "未知"
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netDesc = runCatching {
            val active = cm?.activeNetwork ?: return@runCatching "未连接"
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching "未知"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动蜂窝网络"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
                else -> "其他网络"
            }
        }.getOrDefault("未知")

        val storageDesc = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val availGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
            val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
            "${"%.1f".format(availGb)}GB 可用 / 共 ${"%.1f".format(totalGb)}GB"
        }.getOrDefault("未知")

        val dm = context.resources.displayMetrics
        return buildString {
            append("设备：${Build.BRAND} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / SDK ${Build.VERSION.SDK_INT})\n")
            append("电量：$batteryPct${if (charging) "（充电中）" else ""}\n")
            append("网络：$netDesc\n")
            append("存储：$storageDesc\n")
            append("屏幕：${dm.widthPixels}x${dm.heightPixels}\n")
            append("应用：$pkg v${info?.versionName ?: "?"}")
        }
    }

    companion object {
        private const val CHANNEL_ID = "pocket_agent_custom"
        private const val CHANNEL_ID_HIGH = "pocket_agent_custom_high"

        /** 供 make_tool(action=native) 展示给模型的能力清单。 */
        val list: List<Cap> = listOf(
            Cap("notify", "title, text, urgent", "发送系统通知栏通知", "native.notify('提醒','该喝水了')"),
            Cap("dialog", "title, message, confirm_label, cancel_label", "在 App 内弹出原生弹窗对话框", "native.dialog('提示','确认继续？')"),
            Cap("toast", "text, long", "弹出系统 Toast 轻提示", "native.toast('操作完成')"),
            Cap("clipboard_write", "text", "写入系统剪贴板", "native.clipboard_write('内容')"),
            Cap("clipboard_read", "—", "读取系统剪贴板文本", "native.clipboard_read()"),
            Cap("share_text", "text, title", "调起系统分享面板", "native.share_text('分享内容','标题')"),
            Cap("vibrate", "ms", "触发手机震动", "native.vibrate(300)"),
            Cap("flashlight", "enabled", "开关手机手电筒", "native.flashlight(true)"),
            Cap("volume_get", "stream", "查询媒体/铃声/闹钟音量", "native.volume_get('media')"),
            Cap("volume_set", "stream, percent", "调节媒体/铃声/闹钟音量百分比", "native.volume_set('media', 50)"),
            Cap("device_status", "—", "读取电量、网络、存储、机型、系统版本", "native.device_status()"),
            Cap("open_settings", "target", "打开 Wi-Fi/蓝牙/声音/显示/通知/无障碍等系统设置", "native.open_settings('wifi')"),
            Cap("set_alarm", "hour, minute, message", "调用系统时钟设置闹钟", "native.set_alarm(8, 30, '起床')"),
            Cap("set_timer", "seconds, message", "调用系统时钟启动倒计时", "native.set_timer(180, '泡茶')"),
            Cap("dial", "phone", "打开系统拨号盘并预填号码", "native.dial('10086')"),
            Cap("sms", "phone, text", "打开短信编辑界面并预填正文", "native.sms('10086', '查询余额')"),
            Cap("calendar_list", "days", "读取未来 N 天系统日历日程", "native.calendar_list(7)"),
            Cap("open_url", "url", "使用浏览器打开链接", "native.open_url('https://…')"),
            Cap("open_app", "package", "按包名启动应用", "native.open_app('com.tencent.mm')")
        )
    }
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.content

private fun JsonObject.int(key: String): Int? =
    (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

private fun JsonObject.bool(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.content?.let {
        it.equals("true", ignoreCase = true) || it == "1"
    }
