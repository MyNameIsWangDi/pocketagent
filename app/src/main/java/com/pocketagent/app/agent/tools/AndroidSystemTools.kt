package com.pocketagent.app.agent.tools

import android.content.Context
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 安卓通知与弹窗工具：
 * 让 AI 直接发送系统通知、在应用内弹出原生对话框或 Toast 轻提示。
 */
class AndroidPopupTool(private val context: Context) : AgentTool {

    private val native = NativeCapabilities(context)

    override val name = "android_popup"
    override val description =
        "调用安卓原生通知与弹窗能力：\n" +
            "- notify：发送手机系统通知栏通知（title 标题、text 正文、urgent=true 可设为重要通知）\n" +
            "- dialog：在 App 内弹出原生 Material 对话框（title、message/text、confirm_label、cancel_label、copy_text、action_prompt）\n" +
            "- toast：在屏幕底部弹出简短轻提示（text、long=true/false）"

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("notify", "dialog", "toast").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "notify=系统通知 / dialog=应用内弹窗 / toast=轻提示")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "通知或弹窗标题")
        }
        putJsonObject("text") {
            put("type", "string")
            put("description", "通知/弹窗/Toast 正文")
        }
        putJsonObject("message") {
            put("type", "string")
            put("description", "弹窗正文（同 text）")
        }
        putJsonObject("urgent") {
            put("type", "boolean")
            put("description", "notify 时是否设为高优先级弹出通知")
        }
        putJsonObject("confirm_label") {
            put("type", "string")
            put("description", "dialog 确认按钮文案，默认「确定」")
        }
        putJsonObject("cancel_label") {
            put("type", "string")
            put("description", "dialog 左侧取消按钮文案（不填则只显示确认按钮）")
        }
        putJsonObject("copy_text") {
            put("type", "string")
            put("description", "dialog 可选的一键复制内容按钮")
        }
        putJsonObject("action_prompt") {
            put("type", "string")
            put("description", "dialog 点击确认按钮后自动发回给 AI 继续执行的指令")
        }
        putJsonObject("long") {
            put("type", "boolean")
            put("description", "toast 是否长时间显示")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        return when (val action = args.stringArg("action")?.trim()?.lowercase()) {
            "notify", "dialog", "toast" -> native.invoke(action, args)
            else -> "未知 action：$action，支持 notify / dialog / toast"
        }
    }
}

/**
 * 安卓原生硬件与系统功能工具：
 * 补齐手机本地能力（剪贴板、分享、震动、手电筒、音量、设备状态、系统设置、闹钟/倒计时、拨号/短信、系统日历、打开链接）。
 */
class AndroidDeviceTool(private val context: Context) : AgentTool {

    private val native = NativeCapabilities(context)

    override val name = "android_device"
    override val description =
        "调用丰富的安卓原生系统功能（无需开启无障碍即可使用）：\n" +
            "- device_status：读取手机电量/充电状态、网络类型、存储空间、屏幕与机型信息\n" +
            "- clipboard_write / clipboard_read：读写手机系统剪贴板\n" +
            "- share_text：调用系统分享面板分享文本\n" +
            "- vibrate：震动反馈（ms 毫秒）\n" +
            "- flashlight：开关手电筒（enabled=true/false）\n" +
            "- volume_get / volume_set：查询或调节音量（stream=media/ring/alarm/notification，percent=0..100）\n" +
            "- open_settings：打开系统设置（target=wifi/bluetooth/sound/display/notification/accessibility/app_details/location/battery/main）\n" +
            "- set_alarm / set_timer：调用系统时钟设闹钟（hour/minute/message）或倒计时（seconds/message）\n" +
            "- dial / sms：打开系统拨号盘或短信编辑页（phone、text）\n" +
            "- calendar_list：读取未来 N 天系统日历日程（days）\n" +
            "- open_url：用系统浏览器打开链接（url）"

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf(
                    "device_status", "clipboard_write", "clipboard_read", "share_text",
                    "vibrate", "flashlight", "volume_get", "volume_set",
                    "open_settings", "set_alarm", "set_timer",
                    "dial", "sms", "calendar_list", "open_url"
                ).forEach { add(JsonPrimitive(it)) }
            })
            put("description", "要调用的安卓原生能力")
        }
        putJsonObject("text") { put("type", "string"); put("description", "文本内容（剪贴板/分享/短信）") }
        putJsonObject("title") { put("type", "string"); put("description", "分享标题") }
        putJsonObject("ms") { put("type", "integer"); put("description", "震动毫秒数（20..3000）") }
        putJsonObject("enabled") { put("type", "boolean"); put("description", "手电筒开关") }
        putJsonObject("stream") { put("type", "string"); put("description", "音量流：media/ring/alarm/notification") }
        putJsonObject("percent") { put("type", "integer"); put("description", "目标音量百分比 0..100") }
        putJsonObject("target") { put("type", "string"); put("description", "open_settings 目标设置页") }
        putJsonObject("hour") { put("type", "integer"); put("description", "闹钟小时 0..23") }
        putJsonObject("minute") { put("type", "integer"); put("description", "闹钟分钟 0..59") }
        putJsonObject("seconds") { put("type", "integer"); put("description", "倒计时秒数") }
        putJsonObject("message") { put("type", "string"); put("description", "闹钟或倒计时备注") }
        putJsonObject("phone") { put("type", "string"); put("description", "电话号码") }
        putJsonObject("days") { put("type", "integer"); put("description", "读取日历天数，默认 7") }
        putJsonObject("url") { put("type", "string"); put("description", "要打开的 URL") }
    }

    override suspend fun execute(args: JsonObject): String {
        val action = args.stringArg("action")?.trim()?.lowercase()
            ?: return "错误：缺少 action 参数"
        return native.invoke(action, args)
    }
}
