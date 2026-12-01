package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.FeatureRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 记账工具：AI 记录开支/收入，并可查询统计（返回账本卡片）。
 */
class LedgerTool(
    private val features: FeatureRepository
) : AgentTool {
    override val name = "ledger"
    override val description =
        "个人记账。action=add 记录一笔支出/收入；action=summary 统计某月收支与分类；action=list 列出最近账目；action=delete 删除。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("add"))
                add(JsonPrimitive("summary"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("delete"))
            })
            put("description", "add=记一笔, summary=月度统计, list=最近账目, delete=删除")
        }
        putJsonObject("amount") {
            put("type", "number")
            put("description", "金额（正数），add 时必填")
        }
        putJsonObject("type") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("expense"))
                add(JsonPrimitive("income"))
            })
            put("description", "expense=支出（默认）, income=收入")
        }
        putJsonObject("category") {
            put("type", "string")
            put("description", "分类，如 餐饮、交通、购物、工资、其他")
        }
        putJsonObject("note") {
            put("type", "string")
            put("description", "备注说明")
        }
        putJsonObject("id") {
            put("type", "integer")
            put("description", "delete 时的账目 id")
        }
        putJsonObject("year") {
            put("type", "integer")
            put("description", "summary 的年份，默认今年")
        }
        putJsonObject("month") {
            put("type", "integer")
            put("description", "summary 的月份 1-12，默认本月")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val result = executeRich(args)) {
            is ToolResult.Text -> result.text
            is ToolResult.Rich -> result.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "add" -> addEntry(args)
            "summary" -> summary(args)
            "list" -> listEntries()
            "delete" -> deleteEntry(args)
            else -> ToolResult.Text("不支持的 action，可选: add, summary, list, delete")
        }
    }

    private suspend fun addEntry(args: JsonObject): ToolResult {
        val amount = args.doubleArg("amount")
            ?: return ToolResult.Text("错误: add 操作需要提供 amount 金额")
        if (amount <= 0) return ToolResult.Text("错误: 金额必须大于 0")
        val type = if (args.stringArg("type") == "income") "income" else "expense"
        val category = args.stringArg("category")?.ifBlank { "其他" } ?: "其他"
        val note = args.stringArg("note").orEmpty()

        val id = features.addLedgerEntry(amount, type, category, note)
        val summary = features.ledgerSummary()

        val sign = if (type == "income") "+" else "-"
        val text = "已记账 [#$id] ${if (type == "income") "收入" else "支出"} $category ¥${format(amount)}\n" +
            "本月累计：收入 ¥${format(summary.income)} / 支出 ¥${format(summary.expense)} / 结余 ¥${format(summary.balance)}"

        return ToolResult.Rich(
            text = text,
            card = ledgerCard(
                title = "记账成功 $sign¥${format(amount)}",
                subtitle = buildString {
                    append(if (type == "income") "收入" else "支出")
                    append(" · ")
                    append(category)
                    if (note.isNotBlank()) {
                        append(" · ")
                        append(note)
                    }
                },
                summary = summary,
                highlightId = id
            )
        )
    }

    private suspend fun summary(args: JsonObject): ToolResult {
        val summary = features.ledgerSummary(args.intArg("year"), args.intArg("month"))
        val text = "${summary.year}年${summary.month}月账目统计（共 ${summary.count} 笔）：\n" +
            "收入 ¥${format(summary.income)}\n支出 ¥${format(summary.expense)}\n结余 ¥${format(summary.balance)}\n" +
            "支出分类：${summary.categoryText()}"
        return ToolResult.Rich(
            text = text,
            card = ledgerCard(
                title = "${summary.year}年${summary.month}月账单",
                subtitle = "共 ${summary.count} 笔记录",
                summary = summary
            )
        )
    }

    private suspend fun listEntries(): ToolResult {
        val entries = features.getLedger().take(12)
        if (entries.isEmpty()) return ToolResult.Text("账本还是空的，可以让我帮你记第一笔。")
        val fmt = SimpleDateFormat("MM-dd", Locale.CHINA)
        val items = entries.map { entry ->
            CardItem(
                label = "${fmt.format(Date(entry.occurredAt))} · ${entry.category}",
                value = "${if (entry.type == "income") "+" else "-"}¥${format(entry.amount)}",
                hint = entry.note.ifBlank { null }
            )
        }
        val text = entries.joinToString("\n") { entry ->
            "#${entry.id} ${fmt.format(Date(entry.occurredAt))} ${if (entry.type == "income") "收入" else "支出"} " +
                "${entry.category} ¥${format(entry.amount)} ${entry.note}".trim()
        }
        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "ledger",
                title = "最近账目",
                subtitle = "共 ${entries.size} 条",
                items = items
            )
        )
    }

    private suspend fun deleteEntry(args: JsonObject): ToolResult {
        val id = args.intArg("id")?.toLong()
            ?: return ToolResult.Text("错误: delete 操作需要提供 id")
        features.deleteLedgerEntry(id)
        return ToolResult.Text("已删除账目 #$id")
    }

    private fun ledgerCard(
        title: String,
        subtitle: String,
        summary: com.pocketagent.app.data.repository.LedgerSummary,
        highlightId: Long? = null
    ): CardPayload = CardPayload(
        type = "ledger",
        title = title,
        subtitle = subtitle,
        stats = listOf(
            CardStat("支出", "¥${format(summary.expense)}"),
            CardStat("收入", "¥${format(summary.income)}"),
            CardStat("结余", "¥${format(summary.balance)}")
        ),
        items = summary.byCategory.take(5).map { (name, amount) ->
            CardItem(label = name, value = "¥${format(amount)}")
        }
    )

    private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
}
