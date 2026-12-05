package com.pocketagent.app.data.script

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextAction
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * 在沙箱中执行 AI 生成的 JavaScript（Rhino）。
 *
 * 脚本可访问：
 *  - ctx.values   当前记录字段（数字会转成 Number）
 *  - ctx.records  历史记录数组，每项 { values: {...} }
 *  - ctx.now      当前时间戳
 *  - format(n)    数字格式化
 * 返回对象可含：
 *  - fields: {key: value}  派生/覆盖字段
 *  - listTitle / listValue / listHint  自定义展示
 *  - summary  统计摘要
 *  - error    非空视为校验失败
 *
 * 隔离策略：
 *  - 关闭 Java 包访问（ClassShutter），脚本无法触碰 Android API
 *  - 限制标准对象初始化，禁止读取宿主对象
 *  - 在守护线程执行，主线程最多等待 1.5 秒，超时直接放弃结果
 */
object ScriptRunner {

    private val json = Json { ignoreUnknownKeys = true }

    data class ScriptResult(
        val ok: Boolean,
        val fields: Map<String, String> = emptyMap(),
        val listTitle: String? = null,
        val listValue: String? = null,
        val listHint: String? = null,
        val summary: String? = null,
        val error: String? = null
    )

    private const val MAX_INSTRUCTIONS = 150_000
    private const val OBSERVE_EVERY = 2_000

    /** cached 池：单次极端卡死不会永久饿死后续脚本执行。 */
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "ai-script-runner").apply { isDaemon = true }
    }

    fun run(
        script: String,
        values: Map<String, String>,
        records: List<Map<String, String>> = emptyList(),
        now: Long = System.currentTimeMillis(),
        timeoutMs: Long = 1500
    ): ScriptResult = runStructured(script, values, records, now, timeoutMs)

    /** 原始执行结果：脚本返回值转成字符串（用于视图脚本）。 */
    data class RawResult(
        val ok: Boolean,
        val rawString: String? = null,
        val error: String? = null
    )

    fun runRaw(
        script: String,
        values: Map<String, String>,
        records: List<Map<String, String>> = emptyList(),
        extra: Map<String, String> = emptyMap(),
        now: Long = System.currentTimeMillis(),
        timeoutMs: Long = 1500
    ): RawResult {
        if (script.isBlank()) return RawResult(ok = false, error = "空脚本")

        val future = executor.submit<RawResult> {
            runCatching { executeRawInSandbox(script, values, records, extra, now) }
                .getOrElse { RawResult(ok = false, error = "脚本执行失败：${it.message}") }
        }

        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            RawResult(ok = false, error = "脚本执行超时（疑似死循环）")
        } catch (e: Exception) {
            RawResult(ok = false, error = "脚本执行失败：${e.message}")
        }
    }

    private fun executeRawInSandbox(
        script: String,
        values: Map<String, String>,
        records: List<Map<String, String>>,
        extra: Map<String, String>,
        now: Long
    ): RawResult {
        val factory = RhinoSandbox.newGuardedFactory(MAX_INSTRUCTIONS)
        return factory.call(ContextAction { context ->
            runCatching {
                runCatching { context.instructionObserverThreshold = OBSERVE_EVERY }
                val scope: Scriptable = context.initSafeStandardObjects()

                val ctxObj = context.newObject(scope).apply {
                    put("values", this, buildJsObject(context, scope, values))
                    put("state", this, buildJsObject(context, scope, extra))
                    put(
                        "records",
                        this,
                        buildJsArray(
                            context, scope,
                            records.map { rec ->
                                context.newObject(scope).apply {
                                    put("values", this, buildJsObject(context, scope, rec))
                                }
                            }
                        )
                    )
                    put("now", this, now.toDouble())
                }
                ScriptableObject.putProperty(scope, "ctx", ctxObj)

                val result = context.evaluateString(
                    scope,
                    "(function(){ $script\n})();",
                    "ai_view.js",
                    1,
                    null
                )

                if (result == null || result == Context.getUndefinedValue()) {
                    RawResult(ok = true, rawString = null)
                } else {
                    RawResult(ok = true, rawString = Context.toString(result))
                }
            }.getOrElse { e ->
                RawResult(ok = false, error = "脚本执行失败：${e.message ?: e.javaClass.simpleName}")
            }
        })
    }

    private fun runStructured(
        script: String,
        values: Map<String, String>,
        records: List<Map<String, String>>,
        now: Long,
        timeoutMs: Long
    ): ScriptResult {
        if (script.isBlank()) return ScriptResult(ok = true)

        val future = executor.submit<ScriptResult> {
            executeInSandbox(script, values, records, now)
        }

        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            ScriptResult(ok = false, error = "脚本执行超时（疑似死循环）")
        } catch (e: ExecutionException) {
            ScriptResult(ok = false, error = "脚本执行失败：${e.cause?.message ?: "未知错误"}")
        } catch (e: Exception) {
            ScriptResult(ok = false, error = "脚本执行失败：${e.message}")
        }
    }

    private fun executeInSandbox(
        script: String,
        values: Map<String, String>,
        records: List<Map<String, String>>,
        now: Long
    ): ScriptResult {
        val factory = RhinoSandbox.newGuardedFactory(MAX_INSTRUCTIONS)
        return factory.call(ContextAction { context ->
            try {
                runCatching { context.instructionObserverThreshold = OBSERVE_EVERY }

                // initSafeStandardObjects 已移除 Packages / java / javax 等宿主访问入口，配合 ClassShutter 彻底隔离
                val scope: Scriptable = context.initSafeStandardObjects()
                val ctxObj = context.newObject(scope).apply {
                    put("values", this, buildJsObject(context, scope, values))
                    put(
                        "records",
                        this,
                        buildJsArray(context, scope, records.map { rec ->
                            context.newObject(scope).apply {
                                put("values", this, buildJsObject(context, scope, rec))
                            }
                        })
                    )
                    put("now", this, now.toDouble())
                    put(
                        "format",
                        this,
                        object : BaseFunction() {
                            override fun call(
                                cx: Context,
                                s: Scriptable,
                                thisObj: Scriptable,
                                args: Array<out Any?>
                            ): Any {
                                val v = Context.toNumber(args.firstOrNull() ?: 0.0)
                                return if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString()
                                else v.toString()
                            }
                        }
                    )
                }
                ScriptableObject.putProperty(scope, "ctx", ctxObj)

                val result = context.evaluateString(
                    scope,
                    "(function(){ $script\n})();",
                    "ai_module.js",
                    1,
                    null
                )

                val resultObj = result as? Scriptable ?: return@ContextAction ScriptResult(ok = true)
                parseResult(resultObj)
            } catch (e: Exception) {
                ScriptResult(
                    ok = false,
                    error = "脚本执行失败：${e.message ?: e.javaClass.simpleName}" +
                        " @${e.stackTrace.firstOrNull()?.let { "${it.className}.${it.methodName}:${it.lineNumber}" }.orEmpty()}"
                )
            }
        })
    }

    private fun parseResult(resultObj: Scriptable): ScriptResult {
        fun raw(name: String): Any? {
            val v = ScriptableObject.getProperty(resultObj, name)
            return if (v == Scriptable.NOT_FOUND || v == Context.getUndefinedValue()) null else v
        }

        fun str(name: String): String? =
            raw(name)?.let { Context.toString(it) }?.takeIf { it.isNotBlank() && it != "null" }

        val fieldsOut = mutableMapOf<String, String>()
        (raw("fields") as? Scriptable)?.let { f ->
            f.ids.forEach { id ->
                val key = Context.toString(id)
                val v = ScriptableObject.getProperty(f, key)
                if (v != Scriptable.NOT_FOUND && v != Context.getUndefinedValue()) {
                    fieldsOut[key] = Context.toString(v)
                }
            }
        }

        val error = str("error")
        return ScriptResult(
            ok = error == null,
            fields = fieldsOut,
            listTitle = str("listTitle"),
            listValue = str("listValue"),
            listHint = str("listHint"),
            summary = str("summary"),
            error = error
        )
    }

    private fun buildJsObject(
        context: Context,
        scope: Scriptable,
        values: Map<String, String>
    ): Scriptable {
        val obj = context.newObject(scope)
        values.forEach { (k, v) ->
            val asNumber = v.toDoubleOrNull()
            obj.put(k, obj, if (asNumber != null) asNumber else v)
        }
        return obj
    }

    /** 手动构造 JS 数组，避免 Context.newArray 在解释模式下的参数限制。 */
    private fun buildJsArray(
        context: Context,
        scope: Scriptable,
        items: List<Any>
    ): Scriptable {
        val arrayCtor = ScriptableObject.getProperty(scope, "Array") as? Scriptable
        val array = if (arrayCtor != null) {
            context.newObject(arrayCtor) as? Scriptable
        } else {
            context.newObject(scope)
        } ?: context.newObject(scope)
        items.forEachIndexed { index, item ->
            array.put(index, array, item)
        }
        ScriptableObject.putProperty(array, "length", items.size)
        return array
    }

    fun encodeValues(values: Map<String, String>): String =
        buildJsonObject { values.forEach { (k, v) -> put(k, v) } }.toString()

    fun decodeValues(raw: String): Map<String, String> =
        runCatching {
            (json.parseToJsonElement(raw) as? JsonObject)?.mapValues { (_, v) ->
                (v as? JsonPrimitive)?.content.orEmpty()
            }.orEmpty()
        }.getOrDefault(emptyMap())
}
