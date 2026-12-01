package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.TripRepository
import com.pocketagent.app.data.repository.TripStopDraft
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.Locale

/**
 * 旅行计划工具：AI 可创建行程、批量生成每日站点、查询行程、勾选完成。
 * 数据模型参考 lvyou 项目的 TripPlan / PlanStop。
 */
class TripPlanTool(
    private val trips: TripRepository
) : AgentTool {

    override val name = "trip_plan"
    override val description =
        "旅行行程规划。action=create 新建行程；action=add_stops 向行程批量添加每日站点；" +
            "action=list 列出所有行程；action=detail 查看某行程详细日程与预算；" +
            "action=done 勾选/取消某站点完成；action=delete 删除行程。" +
            "站点 type 可为 sight(景点)/food(餐饮)/hotel(住宿)/transport(交通)/shopping(购物)/other。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("add_stops"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("detail"))
                add(JsonPrimitive("done"))
                add(JsonPrimitive("delete"))
            })
            put("description", "操作类型")
        }
        putJsonObject("plan_id") {
            put("type", "integer")
            put("description", "行程 id（add_stops/detail/done/delete 需要）")
        }
        putJsonObject("stop_id") {
            put("type", "integer")
            put("description", "站点 id（done 需要）")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "行程标题，如「京都五日游」")
        }
        putJsonObject("destination") {
            put("type", "string")
            put("description", "目的地城市")
        }
        putJsonObject("start_date") {
            put("type", "string")
            put("description", "出发日期 yyyy-MM-dd，可选")
        }
        putJsonObject("days") {
            put("type", "integer")
            put("description", "行程天数")
        }
        putJsonObject("budget") {
            put("type", "number")
            put("description", "总预算（元）")
        }
        putJsonObject("note") {
            put("type", "string")
            put("description", "备注")
        }
        putJsonObject("stops") {
            put("type", "array")
            put("description", "要添加的站点数组，每项含 title/type/day/start_time/stay_minutes/cost/address/note")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("title") { put("type", "string") }
                    putJsonObject("type") { put("type", "string") }
                    putJsonObject("day") { put("type", "integer") }
                    putJsonObject("start_time") { put("type", "string") }
                    putJsonObject("stay_minutes") { put("type", "integer") }
                    putJsonObject("cost") { put("type", "number") }
                    putJsonObject("address") { put("type", "string") }
                    putJsonObject("note") { put("type", "string") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("title")) })
            }
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "create" -> createPlan(args)
            "add_stops" -> addStops(args)
            "list" -> listPlans()
            "detail" -> detail(args)
            "done" -> markDone(args)
            "delete" -> deletePlan(args)
            else -> ToolResult.Text("不支持的 action，可选：create / add_stops / list / detail / done / delete")
        }
    }

    private suspend fun createPlan(args: JsonObject): ToolResult {
        val title = args.stringArg("title")?.trim().orEmpty()
        if (title.isBlank()) return ToolResult.Text("错误：create 需要提供 title")
        val id = trips.createPlan(
            title = title,
            destination = args.stringArg("destination").orEmpty(),
            startDate = args.stringArg("start_date").orEmpty(),
            days = args.intArg("days") ?: 1,
            budget = args.doubleArg("budget") ?: 0.0,
            note = args.stringArg("note").orEmpty()
        )
        val plan = trips.getPlan(id)
        val text = "已创建行程 #$id「${plan?.title}」，共 ${plan?.days} 天，预算 ¥${format(plan?.budget ?: 0.0)}。\n" +
            "接下来可用 action=add_stops 添加每日站点。"

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "行程已创建 · ${plan?.title.orEmpty()}",
                subtitle = buildString {
                    plan?.destination?.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                    append("${plan?.days ?: 1} 天")
                    if ((plan?.budget ?: 0.0) > 0) append(" · 预算 ¥${format(plan!!.budget)}")
                },
                stats = listOf(
                    CardStat("天数", "${plan?.days ?: 1}"),
                    CardStat("预算", "¥${format(plan?.budget ?: 0.0)}"),
                    CardStat("站点", "0")
                )
            )
        )
    }

    private suspend fun addStops(args: JsonObject): ToolResult {
        val planId = args.intArg("plan_id")?.toLong()
            ?: return ToolResult.Text("错误：add_stops 需要提供 plan_id")
        val plan = trips.getPlan(planId)
            ?: return ToolResult.Text("错误：找不到行程 #$planId")

        val array = args["stops"] as? JsonArray
            ?: return ToolResult.Text("错误：add_stops 需要提供 stops 数组")

        val drafts = array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val title = (obj["title"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            TripStopDraft(
                title = title,
                type = (obj["type"] as? JsonPrimitive)?.content ?: "sight",
                address = (obj["address"] as? JsonPrimitive)?.content.orEmpty(),
                day = (obj["day"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 1,
                startTime = (obj["start_time"] as? JsonPrimitive)?.content ?: "09:00",
                stayMinutes = (obj["stay_minutes"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 90,
                cost = (obj["cost"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0,
                note = (obj["note"] as? JsonPrimitive)?.content.orEmpty()
            )
        }
        if (drafts.isEmpty()) return ToolResult.Text("错误：stops 数组为空或格式不正确")

        val added = trips.addStops(planId, drafts)
        val summary = trips.summary(planId) ?: return ToolResult.Text("已添加 $added 个站点")

        return ToolResult.Rich(
            text = "已向「${plan.title}」添加 $added 个站点，当前共 ${summary.stopCount} 个站点，" +
                "总花费 ¥${format(summary.totalCost)}，预计停留 ${summary.totalMinutes} 分钟。",
            card = itineraryCard(summary)
        )
    }

    private suspend fun listPlans(): ToolResult {
        val plans = trips.getPlans()
        if (plans.isEmpty()) {
            return ToolResult.Text("还没有任何旅行计划。可以说「帮我做一个京都五日游的行程」来创建。")
        }
        val items = plans.take(8).map { plan ->
            CardItem(
                label = plan.title,
                value = "${plan.days}天",
                hint = plan.destination.takeIf { it.isNotBlank() }
                    ?: plan.startDate.takeIf { it.isNotBlank() }
            )
        }
        val text = plans.joinToString("\n") { plan ->
            "#${plan.id} ${plan.title}｜${plan.destination.ifBlank { "未填目的地" }}" +
                "｜${plan.days}天｜预算 ¥${format(plan.budget)}"
        }
        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "我的旅行计划",
                subtitle = "共 ${plans.size} 个",
                items = items
            )
        )
    }

    private suspend fun detail(args: JsonObject): ToolResult {
        val planId = args.intArg("plan_id")?.toLong()
            ?: return ToolResult.Text("错误：detail 需要提供 plan_id")
        val summary = trips.summary(planId)
            ?: return ToolResult.Text("错误：找不到行程 #$planId")

        val text = buildString {
            append("行程 #${summary.plan.id}「${summary.plan.title}」\n")
            summary.plan.destination.takeIf { it.isNotBlank() }?.let { append("目的地：$it\n") }
            summary.plan.startDate.takeIf { it.isNotBlank() }?.let { append("出发：$it\n") }
            append("共 ${summary.plan.days} 天，${summary.stopCount} 个站点，")
            append("总花费 ¥${format(summary.totalCost)}")
            if (summary.plan.budget > 0) {
                append("（预算 ¥${format(summary.plan.budget)}，")
                val left = summary.budgetLeft
                append(if (left >= 0) "剩余 ¥${format(left)}）" else "超支 ¥${format(-left)}）")
            } else {
                append("）")
            }
            append("\n")
            summary.stops.groupBy { it.day }.toSortedMap().forEach { (day, stops) ->
                append("\n第 $day 天\n")
                stops.forEach { stop ->
                    append("  ${stop.startTime} ${typeLabel(stop.type)} ${stop.title}")
                    if (stop.stayMinutes > 0) append("（约 ${stop.stayMinutes} 分钟）")
                    if (stop.cost > 0) append(" ¥${format(stop.cost)}")
                    if (stop.done) append(" ✓")
                    append("\n")
                }
            }
        }
        return ToolResult.Rich(text = text, card = itineraryCard(summary))
    }

    private suspend fun markDone(args: JsonObject): ToolResult {
        val stopId = args.intArg("stop_id")?.toLong()
            ?: return ToolResult.Text("错误：done 需要提供 stop_id")
        trips.toggleStopDone(stopId)
        val planId = args.intArg("plan_id")?.toLong()
        val summary = planId?.let { trips.summary(it) }
        return if (summary != null) {
            ToolResult.Rich(
                text = "已更新站点完成状态。当前 ${summary.doneCount}/${summary.stopCount} 已完成。",
                card = itineraryCard(summary)
            )
        } else {
            ToolResult.Text("已更新站点 #$stopId 的完成状态")
        }
    }

    private suspend fun deletePlan(args: JsonObject): ToolResult {
        val planId = args.intArg("plan_id")?.toLong()
            ?: return ToolResult.Text("错误：delete 需要提供 plan_id")
        trips.deletePlan(planId)
        return ToolResult.Text("已删除行程 #$planId")
    }

    private fun itineraryCard(summary: com.pocketagent.app.data.repository.TripSummary): CardPayload {
        val items = summary.stops.groupBy { it.day }.toSortedMap().flatMap { (day, stops) ->
            listOf(
                CardItem(label = "第 $day 天", value = "${stops.size} 站")
            ) + stops.take(6).map { stop ->
                CardItem(
                    label = "${stop.startTime} · ${stop.title}",
                    value = if (stop.cost > 0) "¥${format(stop.cost)}" else null,
                    hint = typeLabel(stop.type) + if (stop.done) " · 已完成" else ""
                )
            }
        }
        return CardPayload(
            type = "list",
            title = summary.plan.title,
            subtitle = buildString {
                summary.plan.destination.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                append("${summary.plan.days} 天 · ${summary.stopCount} 站")
            },
            stats = listOf(
                CardStat("天数", "${summary.plan.days}"),
                CardStat("总花费", "¥${format(summary.totalCost)}"),
                CardStat(
                    "预算剩余",
                    if (summary.plan.budget > 0) "¥${format(summary.budgetLeft)}" else "未设置"
                )
            ),
            items = items
        )
    }

    private fun typeLabel(type: String): String = when (type) {
        "sight" -> "景点"
        "food" -> "餐饮"
        "hotel" -> "住宿"
        "transport" -> "交通"
        "shopping" -> "购物"
        else -> "其他"
    }

    private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
}
