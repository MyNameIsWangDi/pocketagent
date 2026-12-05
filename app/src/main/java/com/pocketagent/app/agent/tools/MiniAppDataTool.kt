package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.data.script.BuiltInMiniApps
import com.pocketagent.app.data.script.MiniAppRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 操作内置小程序的数据：AI 可以用它代替用户在「记账本 / 行程计划」里增删改，
 * 数据与 App 内看到的是同一份（都走 ctx.state）。
 *
 * 注意：本工具**不能改代码**。内置小程序的代码由系统维护，任何试图写代码的调用
 * 都会被拒绝并提示改用 mini_app(action=create) 新建一个自己的小程序。
 */
class MiniAppDataTool(
    private val apps: MiniAppRepository
) : AgentTool {

    override val name = "mini_app_data"
    override val description =
        "读写内置小程序（记账本 / 行程计划）的数据。内置小程序代码只读，AI 只能操作数据。\n" +
            "action=info：查看内置小程序清单、当前数据摘要与可用指令\n" +
            "action=ledger：操作记账本，cmd 传指令：\n" +
            "  add|名称|金额|分类   金额正数=收入、负数=支出，如 add|午饭|-32|餐饮\n" +
            "  del:id               按条目 id 删除（界面列表项 action 里带的就是这个 id）\n" +
            "  clear                清空全部账目\n" +
            "  filter:全部|收入|支出  切换筛选\n" +
            "action=trip：操作行程计划，cmd 传指令：\n" +
            "  title|行程名称        重命名行程\n" +
            "  add|站点|地点|第几天|预算  如 add|故宫|北京|1|60\n" +
            "  done:id              勾选/取消该站\n" +
            "  del:id               按站点 id 删除\n" +
            "  clear                清空行程\n" +
            "写入后返回最新统计，便于你直接答复用户。"

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("info", "ledger", "trip").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "info=查看清单 / ledger=记账本 / trip=行程计划")
        }
        putJsonObject("cmd") {
            put("type", "string")
            put(
                "description",
                "要下发的指令，格式与用户在界面点击完全一致。" +
                    "记账示例：add|午饭|-32|餐饮；行程示例：add|故宫|北京|1|60。留空则只读取当前数据。"
            )
        }
    }

    override suspend fun execute(args: JsonObject): String = when (val r = executeRich(args)) {
        is ToolResult.Text -> r.text
        is ToolResult.Rich -> r.text
    }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        val action = args.stringArg("action")?.trim()?.lowercase() ?: "info"
        val cmd = args.stringArg("cmd")?.trim().orEmpty()

        return when (action) {
            "info" -> info()
            "ledger" -> applyCmd(BuiltInMiniApps.KEY_LEDGER, cmd)
            "trip" -> applyCmd(BuiltInMiniApps.KEY_TRIP, cmd)
            else -> ToolResult.Text("未知 action：$action，支持 info / ledger / trip")
        }
    }

    private suspend fun info(): ToolResult {
        // 确认内置小程序已就位（幂等）
        runCatching { apps.ensureBuiltInApps() }
        val list = BuiltInMiniApps.all
        val lines = list.map { spec ->
            val app = apps.findByBuiltInKey(spec.key)
            val state = app?.let { apps.loadStateJson(it.id) }
            "- ${spec.emoji} ${spec.name}（id=${app?.id ?: "未安装"}）：${spec.description}" +
                (state?.takeIf { it.isNotBlank() && it != "{}" }?.let { "\n  当前数据：${it.take(200)}" }
                    ?: "\n  当前数据：空")
        }
        return ToolResult.Rich(
            text = "内置小程序（代码只读，可用 mini_app_data 操作数据）：\n" + lines.joinToString("\n"),
            card = CardPayload(
                type = "list",
                title = "内置小程序",
                subtitle = "AI 可操作数据，代码不可修改",
                emoji = "🧩",
                items = list.map { spec ->
                    CardItem(
                        label = "${spec.emoji} ${spec.name}",
                        hint = spec.description.take(40)
                    )
                }
            )
        )
    }

    private suspend fun applyCmd(key: String, cmd: String): ToolResult = withContext(Dispatchers.IO) {
        val app = apps.findByBuiltInKey(key)
            ?: run {
                // 首次使用：先播种，再取
                runCatching { apps.ensureBuiltInApps() }
                apps.findByBuiltInKey(key)
            }
            ?: return@withContext ToolResult.Text("内置小程序「${BuiltInMiniApps.byKey(key)?.name ?: key}」未安装")

        if (!app.builtIn) {
            return@withContext ToolResult.Text("该小程序不是内置应用，请用 mini_app 工具操作")
        }

        val stateJson = apps.loadStateJson(app.id)
        val result = MiniAppRuntime.run(
            code = app.code,
            stateJson = stateJson,
            action = cmd,
            payload = "",
            kv = apps.loadKv(app.id)
        )

        if (!result.ok) {
            return@withContext ToolResult.Text(
                "操作失败：${result.error}\n（内置小程序代码只读，无法通过修改代码修复；" +
                    "如果指令格式不对，请参考工具说明里的 cmd 格式）"
            )
        }
        result.stateJson?.let { apps.saveState(app.id, it) }

        ToolResult.Text(summarize(key, result.stateJson))
    }

    private suspend fun summarize(key: String, stateJson: String?): String {
        val spec = BuiltInMiniApps.byKey(key)
        val name = spec?.name ?: key
        val state = stateJson.orEmpty()

        return when (key) {
            BuiltInMiniApps.KEY_LEDGER -> {
                var count = 0
                var income = 0.0
                var expense = 0.0
                runCatching {
                    val root = kotlinx.serialization.json.Json.parseToJsonElement(state)
                        as? JsonObject ?: return@runCatching
                    val arr = root["entries"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching
                    count = arr.size
                    arr.forEach { el ->
                        val obj = el as? JsonObject ?: return@forEach
                        val amount = (obj["amount"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
                        if (amount >= 0) income += amount else expense += -amount
                    }
                }
                val balance = income - expense
                "记账本已更新：共 $count 笔，收入 ${fmt(income)}，支出 ${fmt(expense)}，结余 ${fmt(balance)}。\n" +
                    "（用户打开「我的小程序 → 记账本」即可看到同样的数据）"
            }

            BuiltInMiniApps.KEY_TRIP -> {
                var stops = 0
                var done = 0
                var budget = 0.0
                runCatching {
                    val root = kotlinx.serialization.json.Json.parseToJsonElement(state)
                        as? JsonObject ?: return@runCatching
                    val arr = root["stops"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching
                    stops = arr.size
                    arr.forEach { el ->
                        val obj = el as? JsonObject ?: return@forEach
                        if ((obj["done"] as? JsonPrimitive)?.content == "true") done += 1
                        budget += (obj["cost"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
                    }
                }
                "行程已更新：共 $stops 站，已完成 $done 站，预算合计 ${fmt(budget)}。\n" +
                    "（用户打开「我的小程序 → 行程计划」即可看到同样的数据）"
            }

            else -> "$name 已更新。"
        }
    }

    private fun fmt(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else String.format("%.2f", v)
}
