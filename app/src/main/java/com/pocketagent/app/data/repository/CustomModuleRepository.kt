package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.CustomModuleEntity
import com.pocketagent.app.data.local.CustomModuleRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.Calendar

/** 模块字段定义。 */
@kotlinx.serialization.Serializable
data class ModuleField(
    val key: String,
    val label: String,
    /** text / number / date / bool / option */
    val type: String = "text",
    val options: List<String> = emptyList(),
    val required: Boolean = false,
    val unit: String = ""
)

/** 一条记录的扁平化视图，便于渲染。 */
data class ModuleRecordView(
    val id: Long,
    val occurredAt: Long,
    val values: Map<String, String>
)

/** 模块统计结果。 */
data class ModuleStats(
    val recordCount: Int,
    val numericTotal: Double,
    val byCategory: List<Pair<String, Double>>,
    val todayCount: Int,
    val weekCount: Int
)

class CustomModuleRepository(private val db: AppDatabase) {

    private val dao = db.customModuleDao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeModules(): Flow<List<CustomModuleEntity>> = dao.observeModules()

    fun observeRecords(moduleId: Long): Flow<List<CustomModuleRecordEntity>> =
        dao.observeRecords(moduleId)

    suspend fun getModules(): List<CustomModuleEntity> = dao.getModules()

    suspend fun getEnabledModules(): List<CustomModuleEntity> = dao.getEnabledModules()

    suspend fun getModule(id: Long): CustomModuleEntity? = dao.getModule(id)

    suspend fun findByName(name: String): CustomModuleEntity? = dao.findByName(name)

    /** 解析字段定义。 */
    fun fieldsOf(module: CustomModuleEntity): List<ModuleField> =
        runCatching {
            json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(ModuleField.serializer()),
                module.fieldsJson.ifBlank { "[]" }
            )
        }.getOrDefault(emptyList())

    /** 创建或更新模块（AI 建模块时调用）。 */
    suspend fun saveModule(
        id: Long = 0,
        name: String,
        description: String = "",
        fields: List<ModuleField>,
        titleField: String = "",
        categoryField: String = "",
        amountField: String = "",
        enabled: Boolean = true,
        script: String = "",
        viewScript: String = ""
    ): Long {
        val existing = if (id > 0) dao.getModule(id) else dao.findByName(name)
        val entity = CustomModuleEntity(
            id = existing?.id ?: 0,
            name = name.trim(),
            description = description.trim(),
            titleField = titleField.ifBlank { fields.firstOrNull()?.key.orEmpty() },
            fieldsJson = json.encodeToString(
                kotlinx.serialization.builtins.ListSerializer(ModuleField.serializer()),
                fields
            ),
            categoryField = categoryField,
            amountField = amountField,
            enabled = enabled,
            builtIn = existing?.builtIn ?: false,
            script = script.ifBlank { existing?.script.orEmpty() },
            viewScript = viewScript.ifBlank { existing?.viewScript.orEmpty() },
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        return dao.insertModule(entity)
    }

    /** 运行模块的视图脚本，得到界面 JSON。 */
    suspend fun renderView(
        module: CustomModuleEntity,
        inputs: Map<String, String> = emptyMap()
    ): com.pocketagent.app.data.script.ViewScriptRunner.ViewResult {
        val history = records(module.id).map { it.values }
        return com.pocketagent.app.data.script.ViewScriptRunner.run(
            viewScript = module.viewScript,
            values = emptyMap(),
            records = history,
            state = inputs
        )
    }

    suspend fun setModuleEnabled(module: CustomModuleEntity, enabled: Boolean) =
        dao.updateModule(module.copy(enabled = enabled))

    suspend fun deleteModule(id: Long) = dao.deleteModule(id)

    /** 写入一条记录。 */
    suspend fun addRecord(
        moduleId: Long,
        values: Map<String, String>,
        occurredAt: Long = System.currentTimeMillis()
    ): Long {
        val payload = buildJsonObject {
            values.forEach { (k, v) -> put(k, v) }
        }
        return dao.insertRecord(
            CustomModuleRecordEntity(
                moduleId = moduleId,
                dataJson = payload.toString(),
                occurredAt = occurredAt
            )
        )
    }

    /**
     * 写入记录并执行模块脚本：脚本可派生字段、校验或给出展示文案。
     */
    suspend fun addRecordWithScript(
        module: CustomModuleEntity,
        values: Map<String, String>,
        occurredAt: Long = System.currentTimeMillis()
    ): Pair<Long, com.pocketagent.app.data.script.ScriptRunner.ScriptResult> {
        val history = records(module.id).map { it.values }
        val result = com.pocketagent.app.data.script.ScriptRunner.run(
            script = module.script,
            values = values,
            records = history,
            now = occurredAt
        )
        if (!result.ok) {
            return -1L to result
        }
        val merged = values + result.fields
        val id = addRecord(module.id, merged, occurredAt)
        return id to result
    }

    suspend fun deleteRecord(id: Long) = dao.deleteRecord(id)

    suspend fun clearRecords(moduleId: Long) = dao.clearRecords(moduleId)

    /** 读取记录并按字段展开。 */
    suspend fun records(moduleId: Long): List<ModuleRecordView> =
        dao.getRecords(moduleId).map { it.toView() }

    suspend fun recordsSince(moduleId: Long, from: Long): List<ModuleRecordView> =
        dao.getRecordsSince(moduleId, from).map { it.toView() }

    /** 统计：总条数、数值合计、分类聚合、今日/本周条数。 */
    suspend fun stats(module: CustomModuleEntity): ModuleStats {
        val all = records(module.id)
        val amountKey = module.amountField
        val catKey = module.categoryField

        val total = if (amountKey.isBlank()) 0.0 else all.sumOf { view ->
            view.values[amountKey]?.toDoubleOrNull() ?: 0.0
        }

        val byCategory = if (catKey.isBlank()) emptyList() else {
            all.groupBy { it.values[catKey].orEmpty().ifBlank { "未分类" } }
                .mapValues { (_, list) ->
                    if (amountKey.isBlank()) list.size.toDouble()
                    else list.sumOf { it.values[amountKey]?.toDoubleOrNull() ?: 0.0 }
                }
                .toList()
                .sortedByDescending { it.second }
        }

        val todayStart = startOfDay()
        val weekStart = System.currentTimeMillis() - 7L * 24 * 3600 * 1000

        return ModuleStats(
            recordCount = all.size,
            numericTotal = total,
            byCategory = byCategory,
            todayCount = all.count { it.occurredAt >= todayStart },
            weekCount = all.count { it.occurredAt >= weekStart }
        )
    }

    private fun CustomModuleRecordEntity.toView(): ModuleRecordView {
        val obj = runCatching { json.parseToJsonElement(dataJson).jsonObject }
            .getOrElse { JsonObject(emptyMap()) }
        val values = obj.mapValues { (_, v) -> (v as? JsonPrimitive)?.content.orEmpty() }
        return ModuleRecordView(id = id, occurredAt = occurredAt, values = values)
    }

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
