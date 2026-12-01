package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.ReminderRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 闹钟 / 日历 / 待办工具。
 * AI 可创建提醒、查询即将到来的日程、写入系统日历、一键打开系统闹钟。
 */
class ReminderTool(
    private val reminders: ReminderRepository,
    private val onOpenSystemAlarm: ((Long) -> Unit)? = null
) : AgentTool {

    override val name = "reminder"
    override val description =
        "创建与管理闹钟、日程、待办提醒。action=create 新建提醒（需 title 与时间）；" +
            "action=list 查看即将到来的提醒；action=cancel 删除提醒；" +
            "action=toggle 启用/停用；action=calendar 把提醒写入系统日历；" +
            "action=system_alarm 调用系统闹钟界面。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("cancel"))
                add(JsonPrimitive("toggle"))
                add(JsonPrimitive("calendar"))
                add(JsonPrimitive("system_alarm"))
            })
            put("description", "操作类型")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "提醒标题，如「吃药」「开会」")
        }
        putJsonObject("note") {
            put("type", "string")
            put("description", "备注内容")
        }
        putJsonObject("kind") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("alarm"))
                add(JsonPrimitive("calendar"))
                add(JsonPrimitive("todo"))
            })
            put("description", "类型：alarm 闹钟 / calendar 日程 / todo 待办")
        }
        putJsonObject("repeat") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("none"))
                add(JsonPrimitive("daily"))
                add(JsonPrimitive("weekly"))
                add(JsonPrimitive("monthly"))
            })
            put("description", "重复规则")
        }
        putJsonObject("time") {
            put("type", "string")
            put("description", "触发时间，支持 'HH:mm'（今天或明天）、'yyyy-MM-dd HH:mm'、或 'in 30m' / 'in 2h'")
        }
        putJsonObject("reminder_id") {
            put("type", "integer")
            put("description", "提醒 id（cancel/toggle/calendar/system_alarm 需要）")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "create" -> create(args)
            "list" -> list()
            "cancel" -> cancel(args)
            "toggle" -> toggle(args)
            "calendar" -> addToCalendar(args)
            "system_alarm" -> systemAlarm(args)
            else -> ToolResult.Text("不支持的 action，可选：create / list / cancel / toggle / calendar / system_alarm")
        }
    }

    private suspend fun create(args: JsonObject): ToolResult {
        val title = args.stringArg("title")?.trim().orEmpty()
        if (title.isBlank()) return ToolResult.Text("错误：create 需要提供 title")
        val timeText = args.stringArg("time").orEmpty()
        val triggerAt = parseTime(timeText)
            ?: return ToolResult.Text(
                "错误：无法解析时间「$timeText」，请用 HH:mm、yyyy-MM-dd HH:mm 或 in 30m 格式"
            )

        val kind = args.stringArg("kind") ?: "alarm"
        val repeat = args.stringArg("repeat") ?: "none"
        val id = reminders.create(
            title = title,
            triggerAt = triggerAt,
            note = args.stringArg("note").orEmpty(),
            kind = kind,
            repeatRule = repeat
        )
        val entity = reminders.getById(id)

        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm EEEE", Locale.CHINA)
        val text = "已创建${kindLabel(kind)}「$title」，将于 ${fmt.format(Date(triggerAt))} 提醒" +
            if (repeat != "none") "（${repeatLabel(repeat)}重复）" else "" + "。"

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "reminder",
                title = kindLabel(kind),
                subtitle = title,
                stats = listOf(
                    CardStat("时间", SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(triggerAt))),
                    CardStat("类型", kindLabel(kind)),
                    CardStat("重复", repeatLabel(repeat))
                ),
                items = listOfNotNull(
                    entity?.note?.takeIf { it.isNotBlank() }?.let { CardItem(label = "备注", value = it) },
                    CardItem(label = "提醒 ID", value = "#$id")
                )
            )
        )
    }

    private suspend fun list(): ToolResult {
        val all = reminders.getAll().filter { it.triggerAt > System.currentTimeMillis() - 60_000 }
        if (all.isEmpty()) return ToolResult.Text("当前没有即将到来的提醒。")
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        val text = all.take(12).joinToString("\n") { r ->
            "#${r.id} ${fmt.format(Date(r.triggerAt))} ${kindLabel(r.kind)} ${r.title}" +
                if (r.repeatRule != "none") "（${repeatLabel(r.repeatRule)}）" else ""
        }
        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "reminder",
                title = "即将到来的提醒",
                subtitle = "共 ${all.size} 条",
                items = all.take(10).map { r ->
                    CardItem(
                        label = fmt.format(Date(r.triggerAt)) + " · " + r.title,
                        value = kindLabel(r.kind),
                        hint = if (r.repeatRule != "none") repeatLabel(r.repeatRule) else null
                    )
                }
            )
        )
    }

    private suspend fun cancel(args: JsonObject): ToolResult {
        val id = args.intArg("reminder_id")?.toLong()
            ?: return ToolResult.Text("错误：cancel 需要提供 reminder_id")
        reminders.delete(id)
        return ToolResult.Text("已删除提醒 #$id")
    }

    private suspend fun toggle(args: JsonObject): ToolResult {
        val id = args.intArg("reminder_id")?.toLong()
            ?: return ToolResult.Text("错误：toggle 需要提供 reminder_id")
        val r = reminders.getById(id) ?: return ToolResult.Text("错误：找不到提醒 #$id")
        reminders.setEnabled(id, !r.enabled)
        return ToolResult.Text("提醒「${r.title}」已${if (r.enabled) "停用" else "启用"}")
    }

    private suspend fun addToCalendar(args: JsonObject): ToolResult {
        val id = args.intArg("reminder_id")?.toLong()
            ?: return ToolResult.Text("错误：calendar 需要提供 reminder_id")
        val r = reminders.getById(id) ?: return ToolResult.Text("错误：找不到提醒 #$id")
        return reminders.addToSystemCalendar(r).fold(
            onSuccess = { ToolResult.Text("已把「${r.title}」写入系统日历") },
            onFailure = { ToolResult.Text("写入日历失败：${it.message}（请检查日历权限）") }
        )
    }

    private suspend fun systemAlarm(args: JsonObject): ToolResult {
        val id = args.intArg("reminder_id")?.toLong()
            ?: return ToolResult.Text("错误：system_alarm 需要提供 reminder_id")
        val r = reminders.getById(id) ?: return ToolResult.Text("错误：找不到提醒 #$id")
        val ok = reminders.launchSystemAlarm(r)
        return ToolResult.Text(if (ok) "已打开系统闹钟界面" else "无法打开系统闹钟")
    }

    // ---------------------------------------------------------------- 时间解析

    /** 解析时间表达，返回时间戳。 */
    fun parseTime(text: String, now: Long = System.currentTimeMillis()): Long? {
        val t = text.trim()
        if (t.isBlank()) return null

        // in 30m / in 2h
        Regex("^in\\s+(\\d+)\\s*(m|min|minute|minutes|h|hour|hours)$", RegexOption.IGNORE_CASE)
            .find(t)?.let { m ->
                val amount = m.groupValues[1].toLongOrNull() ?: return null
                val unit = m.groupValues[2].lowercase()
                val ms = if (unit.startsWith("h")) amount * 3_600_000 else amount * 60_000
                return now + ms
            }

        val cal = Calendar.getInstance()

        // yyyy-MM-dd HH:mm
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})\\s+(\\d{1,2}):(\\d{2})$").find(t)?.let { m ->
            cal.timeInMillis = now
            cal.set(
                m.groupValues[1].toInt(), m.groupValues[2].toInt() - 1, m.groupValues[3].toInt(),
                m.groupValues[4].toInt(), m.groupValues[5].toInt(), 0
            )
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        // HH:mm（今天，已过则明天）
        Regex("^(\\d{1,2}):(\\d{2})$").find(t)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return null
            val minute = m.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            cal.timeInMillis = now
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }

        return null
    }

    private fun kindLabel(kind: String): String = when (kind) {
        "calendar" -> "日程"
        "todo" -> "待办"
        else -> "闹钟"
    }

    private fun repeatLabel(rule: String): String = when (rule) {
        "daily" -> "每天"
        "weekly" -> "每周"
        "monthly" -> "每月"
        else -> "不重复"
    }
}
