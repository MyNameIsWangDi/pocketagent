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
 * 自定义「脚本工具」运行时。
 *
 * 让 AI 创建**纯本地**工具：不依赖外部接口，用 JS 完成计算、格式化、
 * 文本处理、数据转换等逻辑。
 *
 * 脚本契约：
 * ```js
 * // ctx.args 是模型传入的参数对象
 * const n = Number(ctx.args.n || 0);
 * return String(n * n);
 * ```
 *
 * 可用能力（全部沙箱内，无 Java/网络）：
 * - `ctx.args` / `ctx.now`
 * - `JSON.stringify` / `JSON.parse`
 * - `log(...)` 调试输出
 * - 标准 JS 内建对象（Math / Date / String / Array / RegExp 等）
 */
object ScriptToolRuntime {

    private val json = Json { ignoreUnknownKeys = true }
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "script-tool").apply { isDaemon = true }
    }

    private const val DEFAULT_MAX_INSTRUCTIONS = 200_000
    private const val OBSERVE_EVERY = 2_000

    data class Result(
        val ok: Boolean,
        /** 脚本 return 的值（字符串化后） */
        val output: String = "",
        val error: String? = null,
        val logs: List<String> = emptyList()
    )

    fun run(
        code: String,
        args: JsonObject,
        timeoutMs: Long = 2500,
        maxInstructions: Int = DEFAULT_MAX_INSTRUCTIONS,
        /** 原生能力桥：脚本里通过 native.xxx(...) 调用。 */
        native: com.pocketagent.app.agent.tools.NativeCapabilities? = null
    ): Result {
        if (code.isBlank()) return Result(ok = false, error = "脚本为空")
        val future = executor.submit<Result> {
            runCatching { execute(code, args, maxInstructions, native) }
                .getOrElse { Result(ok = false, error = "脚本异常：${it.message}") }
        }
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            Result(ok = false, error = "脚本超时（可能死循环）")
        } catch (e: Exception) {
            Result(ok = false, error = "脚本失败：${e.message}")
        }
    }

    private fun execute(
        code: String,
        args: JsonObject,
        maxInstructions: Int,
        native: com.pocketagent.app.agent.tools.NativeCapabilities? = null
    ): Result {
        val logs = mutableListOf<String>()
        val factory = RhinoSandbox.newGuardedFactory(
            maxInstructions = maxInstructions,
            timeoutMessage = "脚本执行步数超限"
        )

        val action = ContextAction<Result> { cx ->
            try {
                val scope: Scriptable = cx.initSafeStandardObjects()
                runCatching { cx.instructionObserverThreshold = OBSERVE_EVERY }

                val ctxObj = cx.newObject(scope).apply {
                    put("args", this, jsonToJs(cx, scope, args))
                    put("now", this, System.currentTimeMillis().toDouble())
                }
                ScriptableObject.putProperty(scope, "ctx", ctxObj)

                ScriptableObject.putProperty(scope, "log", baseFn(cx) { a, _, _ ->
                    logs.add(a.joinToString(" ") { Context.toString(it) })
                    null
                })

                // 原生能力桥：每个能力都是一个 JS 函数，返回字符串结果
                if (native != null) {
                    val nativeObj = cx.newObject(scope)
                    com.pocketagent.app.agent.tools.NativeCapabilities.list.forEach { cap ->
                        ScriptableObject.putProperty(nativeObj, cap.name, baseFn(cx) { a, _, _ ->
                            val argObj = JsonObject(
                                cap.params.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() && it != "—" }
                                    .mapIndexedNotNull { i, key ->
                                        val v = a.getOrNull(i) ?: return@mapIndexedNotNull null
                                        key to JsonPrimitive(Context.toString(v))
                                    }
                                    .toMap()
                            )
                            runCatching { native.invoke(cap.name, argObj) }
                                .getOrElse { "调用失败：${it.message}" }
                        })
                    }
                    ScriptableObject.putProperty(scope, "native", nativeObj)
                }

                val result = cx.evaluateString(
                    scope,
                    "(function(){ $code\n})();",
                    "script_tool.js",
                    1,
                    null
                )

                if (result == null || result == Context.getUndefinedValue()) {
                    return@ContextAction Result(ok = true, output = "", logs = logs)
                }
                val text = when (result) {
                    is String -> result
                    else -> Context.toString(result)
                }
                Result(ok = true, output = text, logs = logs)
            } catch (e: Exception) {
                Result(
                    ok = false,
                    error = "脚本错误：${e.message ?: e.javaClass.simpleName}",
                    logs = logs
                )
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
}
