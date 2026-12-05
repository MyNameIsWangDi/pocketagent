package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.repository.AppConnectorRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 连接应用（开放平台 OAuth）：AI 通过官方 API 读取用户账号数据。
 *
 * 与 MCP 的区别：MCP 是通用远端服务；这里对接具体 App 的开放平台，
 * 用 OAuth 授权后调 REST API（不需要无障碍权限）。
 */
class AppConnectorTool(
    private val connectors: AppConnectorRepository
) : AgentTool {

    override val name = "app_connect"

    override val description = buildString {
        append("连接并读取手机上/已授权的 App 开放平台数据（当前支持抖音开放平台）。\n")
        append("action=list：列出可连接的应用与授权状态\n")
        append("action=info：查看某应用支持的动作（传 app，如 douyin 或 抖音）\n")
        append("action=run：执行动作（传 app、action_name，必要时传 params）\n")
        append("抖音动作：user_info 账号信息 / video_list 我的视频 / video_data 单条视频数据 / ")
        append("user_fans 粉丝数据 / following_list 关注列表 / raw_api 自定义 GET 路径\n")
        append("若返回「尚未授权」，请提示用户到「连接应用」页填写 client_key 并点连接完成授权。")
    }

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("list", "info", "run").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "list=列表 / info=查看动作 / run=执行")
        }
        putJsonObject("app") {
            put("type", "string")
            put("description", "目标应用，如 douyin（也可传中文「抖音」）")
        }
        putJsonObject("action_name") {
            put("type", "string")
            put("description", "run 时的动作名，如 user_info / video_list")
        }
        putJsonObject("params") {
            put("type", "object")
            put("description", "动作参数，如 {\"cursor\":\"0\",\"count\":\"10\"}")
            put("additionalProperties", true)
        }
    }

    override suspend fun execute(args: JsonObject): String = when (val r = executeRich(args)) {
        is ToolResult.Text -> r.text
        is ToolResult.Rich -> r.text
    }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "list" -> listConnectors()
            "info" -> info(args)
            "run" -> run(args)
            else -> ToolResult.Text("未知 action，支持 list / info / run")
        }
    }

    private suspend fun listConnectors(): ToolResult {
        val all = connectors.getAll()
        if (all.isEmpty()) return ToolResult.Text("还没有可连接的应用。")
        val rows = all.map { c ->
            val configured = if (connectors.isConfigured(c)) "已配置" else "未配置 client_key"
            val authorized = connectors.isAuthorized(c)
            Triple(c, configured, authorized)
        }
        return ToolResult.Rich(
            text = buildString {
                append("可连接的应用：\n")
                rows.forEach { (c, configured, authorized) ->
                    append("- ${c.emoji} ${c.name}（${c.key}）· $configured · ")
                    append(if (authorized) "已授权" else "未授权")
                    if (c.description.isNotBlank()) append("：${c.description}")
                    append("\n")
                }
            }.trimEnd(),
            card = CardPayload(
                type = "list",
                title = "连接应用",
                subtitle = "开放平台 OAuth 授权",
                emoji = "🔗",
                items = rows.map { (c, configured, authorized) ->
                    CardItem(
                        label = "${c.emoji} ${c.name}",
                        hint = "$configured · ${if (authorized) "已授权" else "未授权"}"
                    )
                }
            )
        )
    }

    private suspend fun info(args: JsonObject): ToolResult {
        val c = connectors.getByKeyOrName(args.stringArg("app"))
            ?: return ToolResult.Text("找不到该应用。可用 app_connect(action=\"list\") 查看清单。")
        val actions = connectors.actionsOf(c)
        val authorized = connectors.isAuthorized(c)
        return ToolResult.Rich(
            text = buildString {
                append("${c.emoji} ${c.name}（${c.key}）支持 ${actions.size} 个动作")
                append(if (authorized) "（已授权）\n" else "（未授权，请先在「连接应用」页完成授权）\n")
                actions.forEach { a ->
                    append("- ${a.action}：${a.label}")
                    if (a.params.isNotEmpty()) append("（参数：${a.params.joinToString("、")}）")
                    append("\n")
                }
            }.trimEnd(),
            card = CardPayload(
                type = "list",
                title = "${c.name} · 可用动作",
                subtitle = if (authorized) "已授权" else "未授权",
                emoji = c.emoji,
                items = actions.map { a ->
                    CardItem(
                        label = a.label,
                        hint = if (a.params.isEmpty()) a.action
                        else "${a.action} · ${a.params.joinToString("/")}"
                    )
                }
            )
        )
    }

    private suspend fun run(args: JsonObject): ToolResult {
        val c = connectors.getByKeyOrName(args.stringArg("app"))
            ?: return ToolResult.Text("找不到该应用。")
        if (!c.enabled) return ToolResult.Text("「${c.name}」已停用，请先在「连接应用」页开启。")
        if (!connectors.isConfigured(c)) {
            return ToolResult.Text(
                "❌ 「${c.name}」还没配置开放平台应用。\n" +
                    "请提示用户打开「连接应用 → ${c.name}」，填写开放平台控制台里的 client_key 与 client_secret 后点连接授权。"
            )
        }

        val actionName = args.stringArg("action_name")?.trim().orEmpty()
        if (actionName.isBlank()) return ToolResult.Text("run 需要提供 action_name，如 user_info。")

        val params = (args["params"] as? JsonObject)?.mapValues { (_, v) ->
            (v as? JsonPrimitive)?.content.orEmpty()
        }.orEmpty()

        return connectors.runAction(c, actionName, params).fold(
            onSuccess = { raw ->
                val pretty = raw.take(4000)
                ToolResult.Text("✅ ${c.name} · $actionName 返回：\n$pretty")
            },
            onFailure = { err ->
                ToolResult.Text(
                    "❌ ${c.name} · $actionName 失败：${err.message}\n" +
                        "常见原因：未授权/令牌过期（重新连接）、scope 未申请（去开放平台补充权限）、" +
                        "client_key 与回调地址不匹配。"
                )
            }
        )
    }
}
