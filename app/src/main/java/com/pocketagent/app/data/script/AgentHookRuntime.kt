package com.pocketagent.app.data.script

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Callable
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextAction
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Agent 流程钩子运行时。
 *
 * 与 MiniAppRuntime 同源（Rhino 沙箱 + 指令预算 + 超时），
 * 但用途不同：这里执行的是**流程干预脚本**，输入输出都是结构化数据。
 *
 * 脚本契约：
 * ```js
 * // ctx 里有当前阶段的数据，例如 beforeRequest 阶段：
 * //   ctx.systemPrompt / ctx.messages / ctx.tools / ctx.step / ctx.model
 * // 直接修改 ctx 上的字段，或 return 一个新对象
 * return { systemPrompt: ctx.systemPrompt + "\n【额外要求】..." };
 * ```
 */
object AgentHookRuntime {

    private val json = Json { ignoreUnknownKeys = true }
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "agent-hook").apply { isDaemon = true }
    }

    private const val DEFAULT_MAX_INSTRUCTIONS = 120_000
    private const val OBSERVE_EVERY = 2_000

    data class Result(
        val ok: Boolean,
        /** 脚本返回的 JSON（对象）；null 表示没返回 */
        val output: JsonObject? = null,
        val error: String? = null,
        val logs: List<String> = emptyList()
    )

    fun run(
        code: String,
        input: JsonObject,
        timeoutMs: Long = 1500,
        maxInstructions: Int = DEFAULT_MAX_INSTRUCTIONS
    ): Result {
        if (code.isBlank()) return Result(ok = true, output = null)
        val future = executor.submit<Result> {
            runCatching { execute(code, input, maxInstructions) }
                .getOrElse { Result(ok = false, error = "钩子异常：${it.message}") }
        }
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            Result(ok = false, error = "钩子超时（可能死循环）")
        } catch (e: Exception) {
            Result(ok = false, error = "钩子失败：${e.message}")
        }
    }

    private fun execute(code: String, input: JsonObject, maxInstructions: Int): Result {
        val logs = mutableListOf<String>()
        val factory = RhinoSandbox.newGuardedFactory(
            maxInstructions = maxInstructions,
            timeoutMessage = "钩子执行步数超限"
        )

        val action = ContextAction<Result> { cx ->
            try {
                val scope: Scriptable = cx.initSafeStandardObjects()
                runCatching { cx.instructionObserverThreshold = OBSERVE_EVERY }

                // ctx = 输入数据（可读可改）
                val ctxObj = cx.newObject(scope).apply {
                    input.forEach { (k, v) -> put(k, this, jsonToJs(cx, scope, v)) }
                }
                ScriptableObject.putProperty(scope, "ctx", ctxObj)

                // 日志
                ScriptableObject.putProperty(scope, "log", baseFn(cx) { args, _, _ ->
                    logs.add(args.joinToString(" ") { Context.toString(it) })
                    null
                })
                ScriptableObject.putProperty(scope, "stringify", baseFn(cx) { args, _, _ ->
                    val obj = args.firstOrNull() ?: return@baseFn "{}"
                    jsToJson(cx, obj).toString()
                })
                ScriptableObject.putProperty(scope, "now", System.currentTimeMillis().toDouble())

                val result = cx.evaluateString(
                    scope,
                    "(function(){ $code\n})();",
                    "agent_hook.js",
                    1,
                    null
                )

                if (result == null || result == Context.getUndefinedValue()) {
                    return@ContextAction Result(ok = true, output = null, logs = logs)
                }

                // 若脚本直接 return { ... } JS 对象，先安全转 JsonElement，避免 "[object Object]"
                if (result is Scriptable) {
                    val converted = jsToJson(cx, result)
                    val obj = converted as? JsonObject
                        ?: JsonObject(mapOf("value" to converted))
                    return@ContextAction Result(ok = true, output = obj, logs = logs)
                }

                val raw = Context.toString(result).trim()
                if (raw.isBlank() || raw == "null" || raw == "undefined") {
                    return@ContextAction Result(ok = true, output = null, logs = logs)
                }

                val parsed = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                val obj = parsed as? JsonObject
                    ?: return@ContextAction Result(
                        ok = true,
                        output = JsonObject(mapOf("value" to JsonPrimitive(raw))),
                        logs = logs
                    )

                Result(ok = true, output = obj, logs = logs)
            } catch (e: Exception) {
                Result(ok = false, error = "脚本错误：${e.message ?: e.javaClass.simpleName}", logs = logs)
            }
        }

        return factory.call(action)
    }

    private fun baseFn(
        context: Context,
        body: (Array<out Any?>, Scriptable, Scriptable) -> Any?
    ): BaseFunction = object : BaseFunction() {
        override fun call(
            cx: Context,
            scope: Scriptable,
            thisObj: Scriptable,
            args: Array<out Any?>
        ): Any? = body(args, scope, thisObj)
    }

    private fun jsonToJs(cx: Context, scope: Scriptable, el: JsonElement): Any? = when (el) {
        is JsonNull -> null
        is JsonPrimitive -> when {
            el.isString -> el.content
            el.content == "true" -> true
            el.content == "false" -> false
            else -> el.content.toDoubleOrNull() ?: el.content
        }
        is JsonArray -> {
            val arr = cx.newArray(scope, el.size)
            el.forEachIndexed { i, v -> ScriptableObject.putProperty(arr, i, jsonToJs(cx, scope, v)) }
            arr
        }
        is JsonObject -> cx.newObject(scope).apply {
            el.forEach { (k, v) -> put(k, this, jsonToJs(cx, scope, v)) }
        }
    }

    /** JS 值 → JSON。用于 stringify 与对象返回值转换（带环检测与深度限制）。 */
    private fun jsToJson(
        cx: Context,
        value: Any?,
        depth: Int = 0,
        seen: MutableSet<Scriptable> = java.util.Collections.newSetFromMap(java.util.IdentityHashMap())
    ): JsonElement {
        if (depth > 20) return JsonPrimitive("[MaxDepth]")
        return when (value) {
            null, Context.getUndefinedValue() -> JsonNull
            is String -> JsonPrimitive(value)
            is Boolean -> JsonPrimitive(value)
            is Number -> JsonPrimitive(value)
            is Scriptable -> {
                if (!seen.add(value)) return JsonPrimitive("[Circular]")
                try {
                    val isArray = runCatching {
                        (value as? ScriptableObject)?.className == "Array" ||
                            ScriptableObject.getProperty(value, "length") is Number &&
                            ScriptableObject.getProperty(value, "splice") != Scriptable.NOT_FOUND
                    }.getOrDefault(false)
                    if (isArray) {
                        val len = ((ScriptableObject.getProperty(value, "length") as? Number)?.toInt() ?: 0)
                            .coerceIn(0, 1000)
                        JsonArray((0 until len).map { i ->
                            jsToJson(cx, ScriptableObject.getProperty(value, i), depth + 1, seen)
                        })
                    } else {
                        val keys = ScriptableObject.getPropertyIds(value)
                        val map = LinkedHashMap<String, JsonElement>()
                        keys.forEach { k ->
                            val name = k.toString()
                            map[name] = jsToJson(cx, ScriptableObject.getProperty(value, name), depth + 1, seen)
                        }
                        JsonObject(map)
                    }
                } finally {
                    seen.remove(value)
                }
            }
            else -> JsonPrimitive(Context.toString(value))
        }
    }
}
