package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.CustomModuleRepository
import com.pocketagent.app.data.repository.ModuleField
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AI 自建功能模块：像内置「记账」一样，AI 可以定义字段、建出可长期使用的数据模块。
 * 建好后用户在工作台就能看到该模块，并可以继续让 AI 录入 / 查询 / 统计。
 */
class CustomModuleTool(
    private val modules: CustomModuleRepository
) : AgentTool {

    override val name = "custom_module"
    override val description =
        "创建并管理自定义数据模块（类似内置的记账功能）。" +
            "action=create 按用户需求新建模块（定义字段）；" +
            "action=list 列出所有模块；" +
            "action=add_record 写入一条记录；" +
            "action=query 查询最近记录；" +
            "action=stats 统计汇总（分类占比、数值合计）；" +
            "action=delete 删除模块或记录。" +
            "典型场景：喝水记录、健身打卡、读书进度、服药记录、宠物喂食、油耗记录等。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("add_record"))
                add(JsonPrimitive("query"))
                add(JsonPrimitive("stats"))
                add(JsonPrimitive("delete"))
            })
            put("description", "操作类型")
        }
        putJsonObject("module") {
            put("type", "string")
            put("description", "模块名称，例如「喝水记录」")
        }
        putJsonObject("module_id") {
            put("type", "integer")
            put("description", "模块 id（可用 list 查看）")
        }
        putJsonObject("description") {
            put("type", "string")
            put("description", "模块用途说明，告诉未来的你何时该用这个模块")
        }
        putJsonObject("fields") {
            put("type", "array")
            put("description", "字段定义，create 时必填")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("key") {
                        put("type", "string")
                        put("description", "字段标识，英文小写，如 amount / category / note")
                    }
                    putJsonObject("label") { put("type", "string") }
                    putJsonObject("type") {
                        put("type", "string")
                        put("enum", buildJsonArray {
                            add(JsonPrimitive("text"))
                            add(JsonPrimitive("number"))
                            add(JsonPrimitive("date"))
                            add(JsonPrimitive("bool"))
                            add(JsonPrimitive("option"))
                        })
                    }
                    putJsonObject("options") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                    }
                    putJsonObject("required") { put("type", "boolean") }
                    putJsonObject("unit") {
                        put("type", "string")
                        put("description", "单位，如 毫升 / 元 / 次")
                    }
                }
                put("required", buildJsonArray {
                    add(JsonPrimitive("key"))
                    add(JsonPrimitive("label"))
                })
            }
        }
        putJsonObject("title_field") {
            put("type", "string")
            put("description", "列表主展示字段的 key")
        }
        putJsonObject("category_field") {
            put("type", "string")
            put("description", "用于分类统计的字段 key（可选）")
        }
        putJsonObject("amount_field") {
            put("type", "string")
            put("description", "用于数值求和的字段 key（可选）")
        }
        putJsonObject("values") {
            put("type", "object")
            put("description", "add_record 时的字段值，键为字段 key")
        }
        putJsonObject("record_id") {
            put("type", "integer")
            put("description", "delete 记录时使用")
        }
        putJsonObject("limit") {
            put("type", "integer")
            put("description", "query 返回条数，默认 10")
        }
        putJsonObject("script") {
            put("type", "string")
            put("description", "可选：AI 编写的 JS 脚本（Rhino 沙箱）。可访问 ctx.values / ctx.records / ctx.now，" +
                "返回 { fields:{...}, listTitle, listValue, listHint, summary, error }。" +
                "用于派生字段（如 BMI=体重/身高²）、校验、自定义展示文案或统计。")
        }
        putJsonObject("view_script") {
            put("type", "string")
            put(
                "description",
                "可选：小程序式界面脚本。AI 返回 JSON.stringify(view)，App 会原生渲染成自定义界面。" +
                    "view 是节点树：{type:'column', children:[...]}。" +
                    "支持的 type：column/row/grid/card（children）、text（text,size,weight,color）、" +
                    "stat（label,value）、list（title,items:[{label,value,hint}]）、" +
                    "chart（title,items:[{label,value}]）、input（key,label,placeholder）、" +
                    "button（text,action —— 点击后 action 作为指令发回 AI，可用 {{key}} 引用输入框值）、" +
                    "divider、spacer（height）。" +
                    "脚本可读 ctx.records（历史记录数组）与 ctx.state（输入值）来动态生成界面。"
            )
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "create" -> createModule(args)
            "list" -> listModules()
            "add_record" -> addRecord(args)
            "query" -> queryRecords(args)
            "stats" -> statsOf(args)
            "delete" -> deleteSomething(args)
            else -> ToolResult.Text("不支持的 action，可选：create / list / add_record / query / stats / delete")
        }
    }

    // ---------------------------------------------------------------- create

    private suspend fun createModule(args: JsonObject): ToolResult {
        val name = args.stringArg("module")?.trim().orEmpty()
        if (name.isBlank()) return ToolResult.Text("错误：create 需要提供 module 名称")

        val fieldArray = args["fields"] as? JsonArray
        if (fieldArray == null) return ToolResult.Text("错误：create 需要提供 fields 字段定义")

        val fields = fieldArray.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val key = (obj["key"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content ?: key
            ModuleField(
                key = key,
                label = label,
                type = (obj["type"] as? JsonPrimitive)?.content ?: "text",
                options = (obj["options"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
                required = (obj["required"] as? JsonPrimitive)?.content == "true",
                unit = (obj["unit"] as? JsonPrimitive)?.content.orEmpty()
            )
        }
        if (fields.isEmpty()) return ToolResult.Text("错误：fields 解析结果为空")

        val titleField = args.stringArg("title_field") ?: fields.first().key
        val categoryField = args.stringArg("category_field").orEmpty()
        val amountField = args.stringArg("amount_field").orEmpty()

        val id = modules.saveModule(
            name = name,
            description = args.stringArg("description").orEmpty(),
            fields = fields,
            titleField = titleField,
            categoryField = categoryField,
            amountField = amountField,
            script = args.stringArg("script").orEmpty(),
            viewScript = args.stringArg("view_script").orEmpty()
        )

        val text = buildString {
            append("已创建自定义模块 #$id「$name」，包含 ${fields.size} 个字段：")
            append(fields.joinToString("、") { "${it.label}(${it.key})" })
            if (args.stringArg("view_script")?.isNotBlank() == true) {
                append("。该模块带自定义界面，会以「小程序」形式在模块页渲染。")
            }
            append("\n现在可以直接让我记录数据，例如「记录一次…」，也可以在「工作台 → 我的模块」中查看。")
        }

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "新模块已创建 · $name",
                subtitle = "共 ${fields.size} 个字段",
                items = fields.map { f ->
                    CardItem(
                        label = f.label,
                        value = f.unit.ifBlank { f.type },
                        hint = f.key
                    )
                }
            )
        )
    }

    // ------------------------------------------------------------------ list

    private suspend fun listModules(): ToolResult {
        val all = modules.getModules()
        if (all.isEmpty()) {
            return ToolResult.Text("还没有自定义模块。可以对我说「帮我做一个喝水记录功能」来创建。")
        }
        val items = all.take(10).map { m ->
            val fields = modules.fieldsOf(m)
            CardItem(
                label = m.name,
                value = "${fields.size} 字段",
                hint = m.description.takeIf { it.isNotBlank() }
            )
        }
        val text = all.joinToString("\n") { m ->
            "#${m.id} ${m.name}${if (m.enabled) "" else "（已停用）"}：${m.description}"
        }
        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "我的自定义模块",
                subtitle = "共 ${all.size} 个",
                items = items
            )
        )
    }

    // ------------------------------------------------------------ add_record

    private suspend fun addRecord(args: JsonObject): ToolResult {
        val module = resolveModule(args) ?: return ToolResult.Text("错误：找不到该模块，请先用 list 查看")
        val valuesObj = args["values"] as? JsonObject
            ?: return ToolResult.Text("错误：add_record 需要提供 values 对象")

        val fields = modules.fieldsOf(module)
        val values = valuesObj.mapValues { (_, v) -> (v as? JsonPrimitive)?.content.orEmpty() }

        val missing = fields.filter { it.required && values[it.key].isNullOrBlank() }
        if (missing.isNotEmpty()) {
            return ToolResult.Text("错误：缺少必填字段 ${missing.joinToString("、") { it.label }}")
        }

        val (recordId, scriptResult) = modules.addRecordWithScript(module, values)
        if (recordId < 0) {
            return ToolResult.Text("记录未保存：${scriptResult.error ?: "脚本校验未通过"}")
        }
        val stats = modules.stats(module)

        val mainKey = module.titleField.ifBlank { fields.firstOrNull()?.key.orEmpty() }
        val mainValue = values[mainKey].orEmpty()

        val text = buildString {
            append("已记录到「${module.name}」")
            if (mainValue.isNotBlank()) append("：$mainValue")
            scriptResult.summary?.let { append("｜$it") }
            append("。当前共 ${stats.recordCount} 条记录")
            if (stats.numericTotal > 0) {
                val unit = fields.firstOrNull { it.key == module.amountField }?.unit.orEmpty()
                append("，累计 ${format(stats.numericTotal)}$unit")
            }
            append("，今日 ${stats.todayCount} 条。")
            if (scriptResult.fields.isNotEmpty()) {
                append("\n派生字段：")
                append(scriptResult.fields.entries.joinToString("、") { "${it.key}=${it.value}" })
            }
        }

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = scriptResult.listTitle ?: module.name,
                subtitle = "最新记录已保存 · 共 ${stats.recordCount} 条",
                stats = buildList {
                    add(CardStat("总记录", "${stats.recordCount}"))
                    add(CardStat("今日", "${stats.todayCount}"))
                    if (module.amountField.isNotBlank()) {
                        add(CardStat("累计", format(stats.numericTotal)))
                    }
                },
                items = buildList {
                    fields.mapNotNull { f ->
                        val v = (values + scriptResult.fields)[f.key] ?: return@mapNotNull null
                        add(CardItem(label = f.label, value = v + f.unit))
                    }
                    scriptResult.listValue?.let { v ->
                        add(CardItem(label = scriptResult.listHint ?: "结果", value = v))
                    }
                }
            )
        )
    }

    // ----------------------------------------------------------------- query

    private suspend fun queryRecords(args: JsonObject): ToolResult {
        val module = resolveModule(args) ?: return ToolResult.Text("错误：找不到该模块")
        val limit = args.intArg("limit") ?: 10
        val records = modules.records(module.id).take(limit)
        if (records.isEmpty()) {
            return ToolResult.Text("「${module.name}」还没有任何记录。")
        }
        val fields = modules.fieldsOf(module)
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

        val text = records.joinToString("\n") { r ->
            "#${r.id} ${fmt.format(Date(r.occurredAt))} " +
                fields.joinToString(" ") { f ->
                    r.values[f.key]?.takeIf { it.isNotBlank() }?.let { "${f.label}:$it" }.orEmpty()
                }.trim()
        }

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = module.name,
                subtitle = "最近 ${records.size} 条记录",
                items = records.map { r ->
                    CardItem(
                        label = fmt.format(Date(r.occurredAt)),
                        value = fields.firstOrNull { it.key == module.titleField }
                            ?.let { r.values[it.key] }
                            ?: r.values.values.firstOrNull().orEmpty(),
                        hint = fields.drop(1).mapNotNull { f ->
                            r.values[f.key]?.takeIf { it.isNotBlank() }?.let { "${f.label} $it${f.unit}" }
                        }.joinToString(" · ").takeIf { it.isNotBlank() }
                    )
                }
            )
        )
    }

    // ----------------------------------------------------------------- stats

    private suspend fun statsOf(args: JsonObject): ToolResult {
        val module = resolveModule(args) ?: return ToolResult.Text("错误：找不到该模块")
        val stats = modules.stats(module)
        val fields = modules.fieldsOf(module)
        val amountUnit = fields.firstOrNull { it.key == module.amountField }?.unit.orEmpty()

        val text = buildString {
            append("「${module.name}」统计：共 ${stats.recordCount} 条，")
            append("今日 ${stats.todayCount} 条，近 7 天 ${stats.weekCount} 条")
            if (module.amountField.isNotBlank()) {
                append("，累计 ${format(stats.numericTotal)}$amountUnit")
            }
            if (stats.byCategory.isNotEmpty()) {
                append("。\n分类：")
                append(
                    stats.byCategory.take(6).joinToString("、") { (k, v) ->
                        "$k ${if (module.amountField.isNotBlank()) format(v) + amountUnit else "${v.toInt()} 条"}"
                    }
                )
            }
        }

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "${module.name} · 统计",
                subtitle = "共 ${stats.recordCount} 条记录",
                stats = buildList {
                    add(CardStat("今日", "${stats.todayCount}"))
                    add(CardStat("近7天", "${stats.weekCount}"))
                    if (module.amountField.isNotBlank()) {
                        add(CardStat("累计", format(stats.numericTotal)))
                    }
                },
                items = stats.byCategory.take(6).map { (k, v) ->
                    CardItem(
                        label = k,
                        value = if (module.amountField.isNotBlank()) format(v) + amountUnit
                        else "${v.toInt()} 条"
                    )
                }
            )
        )
    }

    // ---------------------------------------------------------------- delete

    private suspend fun deleteSomething(args: JsonObject): ToolResult {
        val recordId = args.intArg("record_id")?.toLong()
        if (recordId != null && recordId > 0) {
            modules.deleteRecord(recordId)
            return ToolResult.Text("已删除记录 #$recordId")
        }
        val module = resolveModule(args) ?: return ToolResult.Text("错误：请提供 module_id 或 record_id")
        modules.deleteModule(module.id)
        return ToolResult.Text("已删除模块「${module.name}」及其全部记录")
    }

    private suspend fun resolveModule(args: JsonObject) =
        args.intArg("module_id")?.toLong()?.takeIf { it > 0 }?.let { modules.getModule(it) }
            ?: args.stringArg("module")?.takeIf { it.isNotBlank() }?.let { modules.findByName(it) }

    private fun format(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString()
        else String.format(Locale.US, "%.2f", v)
}
