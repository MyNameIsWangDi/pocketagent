package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AgentHookDao
import com.pocketagent.app.data.local.AgentHookEntity
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.script.AgentHookRuntime
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject

/**
 * Agent 流程钩子仓库。
 *
 * 把「事件 → 多个脚本依次执行 → 合并结果」的编排封装在这里，
 * 让 AgentOrchestrator 只关心「在哪个点调用哪个事件」。
 */
class AgentHookRepository(db: AppDatabase) {

    private val dao = db.agentHookDao()

    fun observeAll(): Flow<List<AgentHookEntity>> = dao.observeAll()

    suspend fun get(id: Long): AgentHookEntity? = dao.getById(id)

    suspend fun save(hook: AgentHookEntity): Long {
        val now = System.currentTimeMillis()
        return dao.insert(
            hook.copy(
                createdAt = if (hook.id > 0) hook.createdAt else now,
                updatedAt = now
            )
        )
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun setEnabled(id: Long, enabled: Boolean) =
        dao.setEnabled(id, enabled, System.currentTimeMillis())

    /**
     * 依次执行某个事件的所有钩子，把每个脚本的返回值合并进 payload。
     *
     * 合并规则：后面的脚本可以覆盖前面的字段。
     * 任一脚本返回 `{ abort: true }` 则立刻停止，并把 abort 传给调用方。
     */
    suspend fun fire(
        event: String,
        roleId: Long,
        payload: JsonObject,
        toolName: String = ""
    ): FireResult {
        val hooks = runCatching { dao.getForEvent(event, roleId) }.getOrDefault(emptyList())
        if (hooks.isEmpty()) return FireResult(payload, aborted = false, logs = emptyList())

        var current = payload
        val allLogs = mutableListOf<String>()
        var aborted = false

        for (hook in hooks) {
            // 工具级过滤
            if (toolName.isNotBlank() && hook.toolPattern.isNotBlank()) {
                val patterns = hook.toolPattern.split(",", "，", " ")
                    .map { it.trim() }.filter { it.isNotBlank() }
                if (patterns.isNotEmpty() && patterns.none { matches(it, toolName) }) continue
            }

            val input = JsonObject(
                current.toMutableMap().apply {
                    put("event", kotlinx.serialization.json.JsonPrimitive(event))
                    put("step", get("step") ?: kotlinx.serialization.json.JsonPrimitive(0))
                    if (toolName.isNotBlank()) {
                        put("toolName", kotlinx.serialization.json.JsonPrimitive(toolName))
                    }
                }
            )

            val r = AgentHookRuntime.run(hook.code, input)
            allLogs.addAll(r.logs.map { "[${hook.name}] $it" })
            if (!r.ok) {
                allLogs.add("[${hook.name}] 失败：${r.error}")
                continue
            }
            val out = r.output ?: continue

            // 合并：新字段覆盖旧字段
            current = JsonObject(current.toMutableMap().apply { putAll(out) })

            if ((out["abort"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.content == "true"
            ) {
                aborted = true
                break
            }
        }

        return FireResult(current, aborted, allLogs)
    }

    /** 简单通配符匹配：`device_*` 匹配 `device_tap`。 */
    private fun matches(pattern: String, name: String): Boolean {
        if (pattern == "*") return true
        if (!pattern.contains("*")) return pattern.equals(name, ignoreCase = true)
        val regex = Regex(
            "^" + Regex.escape(pattern).replace("\\*", ".*") + "$",
            RegexOption.IGNORE_CASE
        )
        return regex.matches(name)
    }

    data class FireResult(
        val payload: JsonObject,
        val aborted: Boolean,
        val logs: List<String>
    )
}
