package com.pocketagent.app.agent.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.pocketagent.app.accessibility.AgentAccessibilityService
import com.pocketagent.app.overlay.HighlightOverlay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private fun requireService(): AgentAccessibilityService? = AgentAccessibilityService.current()

private const val NOT_CONNECTED_MSG =
    "无障碍服务未开启。请引导用户在 PocketAgent 顶部或设置中开启「PocketAgent 手机操控助手」无障碍权限后再重试。"

class DeviceOpenAppTool(private val context: Context) : AgentTool {
    override val name = "device_open_app"
    override val description = "根据应用名称（如 微信、设置、浏览器）或包名在手机上打开对应 App。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject(required = listOf("app_name")) {
        putJsonObject("app_name") {
            put("type", "string")
            put("description", "应用名称或包名，例如 微信、设置、com.android.settings")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val target = args.stringArg("app_name")?.trim().orEmpty()
        if (target.isEmpty()) return "错误: 缺少 app_name 参数"

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val candidates = apps.map { resolveInfo ->
            val label = resolveInfo.loadLabel(pm)?.toString().orEmpty()
            val pkg = resolveInfo.activityInfo.packageName
            label to pkg
        }.distinctBy { it.second }

        val exact = candidates.firstOrNull { (label, pkg) ->
            label.equals(target, ignoreCase = true) || pkg.equals(target, ignoreCase = true)
        }
        val fuzzy = exact ?: candidates.firstOrNull { (label, pkg) ->
            label.contains(target, ignoreCase = true) || pkg.contains(target, ignoreCase = true)
        }

        if (fuzzy == null) {
            val sample = candidates.take(15).joinToString(", ") { "${it.first}(${it.second})" }
            return "未找到匹配 \"$target\" 的可启动应用。部分已安装应用: $sample"
        }

        val launchIntent = pm.getLaunchIntentForPackage(fuzzy.second)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return "找到应用 ${fuzzy.first}(${fuzzy.second})，但无法获取启动入口。"

        return runCatching {
            context.startActivity(launchIntent)
            "已启动应用: ${fuzzy.first} (${fuzzy.second})"
        }.getOrElse { "启动应用失败: ${it.message}" }
    }
}

class DeviceGetScreenTool : AgentTool {
    override val name = "device_get_screen"
    override val description = "读取当前手机屏幕上的前台应用包名和可交互 UI 元素列表（包含编号、文本、类型与中心坐标）。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject() {}

    override suspend fun execute(args: JsonObject): String {
        val service = requireService() ?: return NOT_CONNECTED_MSG
        return service.captureScreenHierarchy()
    }
}

class DeviceTapTool(private val context: Context) : AgentTool {
    override val name = "device_tap"
    override val description = "点击手机屏幕上的某个元素。优先传 index（来自 device_get_screen 的编号）或 text，也可直接传 x、y 像素坐标。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject() {
        putJsonObject("index") {
            put("type", "integer")
            put("description", "device_get_screen 返回的元素编号")
        }
        putJsonObject("text") {
            put("type", "string")
            put("description", "按钮或元素上的文本关键词")
        }
        putJsonObject("x") {
            put("type", "number")
            put("description", "屏幕 X 坐标")
        }
        putJsonObject("y") {
            put("type", "number")
            put("description", "屏幕 Y 坐标")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val service = requireService() ?: return NOT_CONNECTED_MSG

        // 操作前高亮目标元素，让用户看清 Agent 要点哪里
        runCatching {
            args.intArg("index")?.let { idx ->
                service.previewBounds(idx)?.let { (rect, label) ->
                    HighlightOverlay.show(context, rect, label, 450)
                    kotlinx.coroutines.delay(260)
                }
            }
            if (args.intArg("index") == null) {
                args.floatArg("x")?.let { x ->
                    args.floatArg("y")?.let { y ->
                        val rect = android.graphics.Rect(
                            (x - 40).toInt(), (y - 40).toInt(),
                            (x + 40).toInt(), (y + 40).toInt()
                        )
                        HighlightOverlay.show(context, rect, "", 380)
                        kotlinx.coroutines.delay(220)
                    }
                }
            }
        }

        args.intArg("index")?.let { idx ->
            return service.tapByIndex(idx)
        }
        args.stringArg("text")?.takeIf { it.isNotBlank() }?.let { query ->
            return service.tapByText(query)
        }
        val x = args.floatArg("x")
        val y = args.floatArg("y")
        if (x != null && y != null) {
            val ok = service.tapAt(x, y)
            return if (ok) "已点击坐标 ($x, $y)" else "点击坐标 ($x, $y) 失败"
        }
        return "错误: 请至少提供 index、text 或 (x, y) 参数之一"
    }
}

class DeviceInputTextTool : AgentTool {
    override val name = "device_input_text"
    override val description = "向手机当前焦点输入框或指定编号的输入框填入文本内容。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject(required = listOf("text")) {
        putJsonObject("text") {
            put("type", "string")
            put("description", "要输入的文本内容")
        }
        putJsonObject("index") {
            put("type", "integer")
            put("description", "可选，目标输入框在 device_get_screen 中的编号")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val service = requireService() ?: return NOT_CONNECTED_MSG
        val text = args.stringArg("text") ?: return "错误: 缺少 text 参数"
        val index = args.intArg("index")
        return service.inputText(text, index)
    }
}

class DeviceSwipeTool : AgentTool {
    override val name = "device_swipe"
    override val description = "在手机屏幕上执行滑动操作（上滑翻页、下滑刷新、左右切换等）。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject(required = listOf("direction")) {
        putJsonObject("direction") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("up"))
                add(JsonPrimitive("down"))
                add(JsonPrimitive("left"))
                add(JsonPrimitive("right"))
            })
            put("description", "滑动方向: up(内容上滑/向下浏览), down(内容下滑/返回顶部), left, right")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val service = requireService() ?: return NOT_CONNECTED_MSG
        val direction = args.stringArg("direction") ?: return "错误: 缺少 direction 参数"
        return service.swipeDirection(direction)
    }
}

class DeviceGlobalActionTool : AgentTool {
    override val name = "device_global_action"
    override val description = "执行系统级全局导航操作：返回上一页(back)、回到桌面(home)、最近任务(recents)、通知栏(notifications)。"
    override val category = ToolCategory.DEVICE
    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("back"))
                add(JsonPrimitive("home"))
                add(JsonPrimitive("recents"))
                add(JsonPrimitive("notifications"))
            })
            put("description", "全局操作类型")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val service = requireService() ?: return NOT_CONNECTED_MSG
        val action = args.stringArg("action") ?: return "错误: 缺少 action 参数"
        return service.performGlobal(action)
    }
}
