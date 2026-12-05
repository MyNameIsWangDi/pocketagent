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
 * 小程序运行时。
 *
 * AI 写的 JS 每次渲染执行一次，签名约定：
 * ```
 * // 可用：ctx.state / ctx.action / ctx.payload / ctx.now
 * // 必须 return：JSON.stringify({ view: {...}, state: {...} })
 * ```
 * 点击按钮时，App 传 action + payload 再次执行，脚本据 state 更新并返回新界面。
 * 这样交互完全在本机完成，不需要每次调用大模型。
 *
 * 安全与稳定性：
 * - `initSafeStandardObjects()` 去掉 Java/Packages 等宿主对象，脚本碰不到系统 API；
 * - 指令预算：Rhino 解释器每执行若干条指令回调一次，超过预算直接抛错，
 *   死循环（while(true){}）会被强制终止，不会卡死界面；
 * - 每次运行独立线程 + 超时兜底，线程池为 cached 型，单次卡死不会拖垮后续运行。
 */
object MiniAppRuntime {

    private val json = Json { ignoreUnknownKeys = true }

    /** cached 池：某次运行即便卡住（极端情况），下一个小程序仍能正常渲染。 */
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "mini-app-runtime").apply { isDaemon = true }
    }

    /** 指令预算：约等于「执行了多少条字节码」。2.5 万条约几百毫秒，足够正常小应用。 */
    private const val DEFAULT_MAX_INSTRUCTIONS = 250_000
    private const val OBSERVE_EVERY = 2_000

    data class Result(
        val ok: Boolean,
        /** 渲染结果：界面 JSON 字符串 */
        val viewJson: String? = null,
        /** 脚本返回的新状态 JSON（表达式求值后的规范形式） */
        val stateJson: String? = null,
        /** 脚本请求宿主执行的动作，如 notify / clipboard / alarm */
        val hostCalls: List<HostCall> = emptyList(),
        val logs: List<String> = emptyList(),
        val error: String? = null,
        /** 脚本写入的本地 KV（跨次保留） */
        val kv: Map<String, String> = emptyMap()
    )

    data class HostCall(val name: String, val arg: String)

    /**
     * 执行小程序。
     *
     * @param stateJson 上次保存的状态（JSON 文本），可以是对象/数组/基础值
     * @param action    本次触发的动作名（首屏为空）
     * @param payload   动作携带的数据（输入框内容等）
     */
    fun run(
        code: String,
        stateJson: String? = null,
        action: String = "",
        payload: String = "",
        now: Long = System.currentTimeMillis(),
        timeoutMs: Long = 2200,
        maxInstructions: Int = DEFAULT_MAX_INSTRUCTIONS,
        /** 小程序的本地 KV 存储（跨次运行保留） */
        kv: Map<String, String> = emptyMap()
    ): Result {
        if (code.isBlank()) return Result(ok = false, error = "小程序代码为空")

        val state = parseState(stateJson)
        val kvValues = LinkedHashMap(kv)
        val future = executor.submit<Result> {
            runCatching { execute(code, state, action, payload, now, maxInstructions, kvValues) }
                .getOrElse { Result(ok = false, error = "运行失败：${it.message}") }
        }

        return try {
            val r = future.get(timeoutMs, TimeUnit.MILLISECONDS)
            // 把脚本写过的 kv 一并带回去，供上层持久化
            r.copy(kv = kvValues.toMap())
        } catch (e: TimeoutException) {
            future.cancel(true)
            Result(ok = false, error = "小程序执行超时（界面可能有死循环）", kv = kvValues.toMap())
        } catch (e: Exception) {
            Result(ok = false, error = "运行失败：${e.message}", kv = kvValues.toMap())
        }
    }

    /** 宽松解析状态：空/非法 → 空对象。 */
    fun parseState(raw: String?): JsonElement {
        if (raw.isNullOrBlank()) return JsonObject(emptyMap())
        return runCatching { json.parseToJsonElement(raw) }.getOrDefault(JsonObject(emptyMap()))
    }

    /**
     * 已知组件白名单。AI 写错组件名时给出明确错误，
     * 而不是静默渲染成白板——让它能自我纠正。
     */
    val KNOWN_NODE_TYPES: Set<String> = setOf(
        // 布局
        "column", "row", "grid", "stack", "center", "scroll", "card", "surface",
        // 内容
        "text", "title", "label", "badge", "tag", "icon", "emoji", "image", "avatar",
        "stat", "stats", "list", "table", "chart", "progress", "ring", "timeline",
        // 交互
        "input", "textarea", "switch", "checkbox", "radio", "slider", "stepper",
        "select", "tabs", "button", "link",
        // 反馈
        "alert", "empty", "loading", "divider", "spacer"
    )

    /** 微信小程序风格的组件别名 → 原生组件 */
    private val WECHAT_ALIASES: Map<String, String> = mapOf(
        "view" to "column",
        "scroll-view" to "scroll",
        "swiper" to "scroll",
        "block" to "column",
        "rich-text" to "text",
        "navigator" to "link",
        "form" to "column",
        "label" to "label",
        "picker" to "select",
        "checkbox-group" to "column",
        "radio-group" to "column",
        "progress" to "progress",
        "icon" to "icon",
        "image" to "image",
        "textarea" to "textarea"
    )

    /**
     * 校验 view 树里的组件名。返回第一个未知组件（用于报错），
     * 全部合法则返回 null。同时把微信别名规范化为内部名。
     */
    fun validateAndNormalize(viewJson: String): String? {
        val root = runCatching { json.parseToJsonElement(viewJson) }.getOrNull()
            ?: return "界面 JSON 解析失败"
        return validateNode(root as? JsonObject ?: return "界面根节点必须是对象")
    }

    private fun validateNode(node: JsonObject): String? {
        val type = (node["type"] as? JsonPrimitive)?.content?.lowercase().orEmpty()
        if (type.isNotBlank() && type !in KNOWN_NODE_TYPES && type !in WECHAT_ALIASES) {
            val hint = KNOWN_NODE_TYPES.sorted().joinToString(", ")
            return "未知组件 '$type'。可用组件：$hint"
        }
        val children = node["children"] as? JsonArray
        children?.forEach { el ->
            (el as? JsonObject)?.let { child ->
                validateNode(child)?.let { return it }
            }
        }
        return null
    }

    private fun execute(
        code: String,
        state: JsonElement,
        action: String,
        payload: String,
        now: Long,
        maxInstructions: Int,
        kvValues: MutableMap<String, String>
    ): Result {
        val logs = mutableListOf<String>()
        val hostCalls = mutableListOf<HostCall>()
        val factory = RhinoSandbox.newGuardedFactory(
            maxInstructions = maxInstructions,
            timeoutMessage = "小程序执行步数超限，可能有死循环"
        )

        val actionCallback = ContextAction<Result> { cx ->
            try {
                val scope: Scriptable = cx.initSafeStandardObjects()
                runCatching { cx.instructionObserverThreshold = OBSERVE_EVERY }

                // ---- 宿主注入：ctx
                val ctxObj = cx.newObject(scope).apply {
                    put("state", this, jsonToJs(cx, scope, state))
                    put("action", this, action)
                    put("payload", this, payload)
                    put("now", this, now.toDouble())
                }
                ScriptableObject.putProperty(scope, "ctx", ctxObj)

                // ---- 宿主 API
                ScriptableObject.putProperty(scope, "log", baseFn(cx) { args, _, _ ->
                    logs.add(args.joinToString(" ") { Context.toString(it) })
                    null
                })
                ScriptableObject.putProperty(scope, "notify", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("notify", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                ScriptableObject.putProperty(scope, "copyText", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("clipboard", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                ScriptableObject.putProperty(scope, "setAlarm", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("alarm", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                ScriptableObject.putProperty(scope, "formatNum", baseFn(cx) { args, _, _ ->
                    val d = Context.toNumber(args.firstOrNull() ?: 0.0)
                    if (d == Math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString()
                })
                ScriptableObject.putProperty(scope, "now", now.toDouble())

                // ---- 更多宿主能力
                ScriptableObject.putProperty(scope, "vibrate", baseFn(cx) { args, _, _ ->
                    val ms = Context.toNumber(args.firstOrNull() ?: 30.0).toInt()
                    hostCalls.add(HostCall("vibrate", ms.toString()))
                    null
                })
                ScriptableObject.putProperty(scope, "share", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("share", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                ScriptableObject.putProperty(scope, "openUrl", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("openUrl", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                ScriptableObject.putProperty(scope, "toast", baseFn(cx) { args, _, _ ->
                    hostCalls.add(HostCall("notify", Context.toString(args.firstOrNull() ?: "")))
                    null
                })
                // 本地 KV 存储：kv.set(k,v) / kv.get(k) / kv.remove(k) / kv.all()
                val kvStore = cx.newObject(scope)
                ScriptableObject.putProperty(scope, "kv", kvStore)
                ScriptableObject.putProperty(kvStore, "get", baseFn(cx) { args, _, _ ->
                    val k = Context.toString(args.firstOrNull() ?: "")
                    kvValues[k]
                })
                ScriptableObject.putProperty(kvStore, "set", baseFn(cx) { args, _, _ ->
                    val k = Context.toString(args.getOrNull(0) ?: "")
                    val v = Context.toString(args.getOrNull(1) ?: "")
                    if (k.isNotBlank()) kvValues[k] = v
                    null
                })
                ScriptableObject.putProperty(kvStore, "remove", baseFn(cx) { args, _, _ ->
                    kvValues.remove(Context.toString(args.firstOrNull() ?: ""))
                    null
                })
                ScriptableObject.putProperty(kvStore, "all", baseFn(cx) { _, _, _ ->
                    val o = cx.newObject(scope)
                    kvValues.forEach { (k, v) -> ScriptableObject.putProperty(o, k, v) }
                    o
                })

                // 工具函数
                ScriptableObject.putProperty(scope, "random", baseFn(cx) { args, _, _ ->
                    val max = Context.toNumber(args.firstOrNull() ?: 100.0).toInt().coerceAtLeast(1)
                    kotlin.random.Random.nextInt(max).toDouble()
                })
                ScriptableObject.putProperty(scope, "uuid", baseFn(cx) { _, _, _ ->
                    java.util.UUID.randomUUID().toString()
                })
                ScriptableObject.putProperty(scope, "round", baseFn(cx) { args, _, _ ->
                    val d = Context.toNumber(args.getOrNull(0) ?: 0.0)
                    val digits = Context.toNumber(args.getOrNull(1) ?: 0.0).toInt()
                    val f = Math.pow(10.0, digits.toDouble())
                    Math.round(d * f) / f
                })
                ScriptableObject.putProperty(scope, "pad", baseFn(cx) { args, _, _ ->
                    val v = Context.toString(args.getOrNull(0) ?: "")
                    val n = Context.toNumber(args.getOrNull(1) ?: 2.0).toInt()
                    v.padStart(n, '0')
                })
                // 日期工具：date(fmt?) 返回格式化后的当前时间
                ScriptableObject.putProperty(scope, "date", baseFn(cx) { args, _, _ ->
                    val fmt = Context.toString(args.firstOrNull() ?: "MM-dd HH:mm")
                    runCatching {
                        java.text.SimpleDateFormat(fmt, java.util.Locale.getDefault())
                            .format(java.util.Date(now))
                    }.getOrDefault("")
                })
                ScriptableObject.putProperty(scope, "http", baseFn(cx) { args, _, _ ->
                    // 网络请求走宿主队列，脚本里同步拿不到结果（沙箱内不做阻塞 IO）
                    hostCalls.add(HostCall("http", Context.toString(args.firstOrNull() ?: "")))
                    null
                })

                val result = cx.evaluateString(
                    scope,
                    "(function(){ $code\n})();",
                    "mini_app.js",
                    1,
                    null
                )

                if (result == null || result == Context.getUndefinedValue()) {
                    return@ContextAction Result(ok = false, error = "脚本没有返回任何内容", logs = logs)
                }

                val raw = Context.toString(result).trim()
                if (raw.isBlank()) {
                    return@ContextAction Result(ok = false, error = "脚本返回为空", logs = logs)
                }

                // 期望 JSON.stringify({view, state})
                val parsed = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                if (parsed is JsonObject) {
                    val newState = parsed["state"]
                    return@ContextAction Result(
                        ok = true,
                        viewJson = parsed["view"]?.toString(),
                        // 规范化：数字/布尔原样，字符串加引号，便于下次交给脚本
                        stateJson = newState?.toString(),
                        hostCalls = hostCalls,
                        logs = logs
                    )
                }

                // 兼容：直接返回视图树
                Result(ok = true, viewJson = raw, hostCalls = hostCalls, logs = logs)
            } catch (e: Exception) {
                Result(
                    ok = false,
                    error = "脚本错误：${e.message ?: e.javaClass.simpleName}",
                    logs = logs
                )
            }
        }

        return factory.call(actionCallback)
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

    /** JSON → JS 值（对象、数组、数字、布尔、字符串、null）。 */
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
