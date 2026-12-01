package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.repository.MiniAppRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 让 AI 直接「造一个小程序」并持久化。
 * 与 custom_module 的区别：这里是完整 JS 小程序，有状态、可交互、可调宿主能力。
 */
class MiniAppTool(
    private val apps: MiniAppRepository
) : AgentTool {

    override val name = "mini_app"
    override val description =
        "创建/修改/运行小程序（类似微信小程序）。\n" +
            "【重要】创建前必须先问用户要哪种模式，除非用户已明确说了：\n" +
            "  · native（原生）：code 是 JS，返回 view 树，用原生 Compose 渲染。交互快、与 App 风格一致，适合表单/清单/计数器/记账类。\n" +
            "  · web（网页）：code 是完整 HTML 文档（含 <style>/<script>），塞进 WebView 运行。样式最自由，适合图表、动画、复杂布局、仿某个网站。\n" +
            "问的时候给一句简短建议：要速度选 native，要好看/复杂选 web。\n" +
            "【native 模式】必须 return JSON.stringify({ view: <界面树>, state: <新状态对象> })。\n" +
            "  布局 column/row/grid/stack/center/scroll/card/surface；内容 text/title/label/badge/tag/icon/emoji/image/avatar/stat/stats/list/table/chart/progress/ring/timeline；\n" +
            "  交互 input/textarea/switch/checkbox/radio/slider/stepper/select/tabs/button/link；反馈 alert/empty/loading/divider/spacer。\n" +
            "  样式 bg/gradient('a,b')/radius/border/borderWidth/shadow/opacity/color/size/fontWeight/italic/textAlign/maxLines/lineHeight；\n" +
            "  布局属性 gap/padding/paddingX/paddingY/align/justify/width/height/flex/columns/scroll/horizontal。\n" +
            "  ctx.state 是上次保存的 JSON；ctx.action / ctx.payload 是本次点击；input 用 key，button 的 action 里用 {{key}}。\n" +
            "  宿主 API：log notify toast copyText setAlarm vibrate share openUrl kv.set/get/all random uuid round pad date http。\n" +
            "【web 模式】code 就是完整 HTML（自包含，不要外链 CDN，除非用户允许联网）。\n" +
            "  可用 localStorage 存数据；按钮点击等交互全在页面内用 JS 完成，不需要回调 App。\n" +
            "  需要调用 App 能力时，在 JS 里调 window.PocketAgent.postMessage(JSON.stringify({type:'notify',text:'...'}))，\n" +
            "  支持 type: notify / copy / vibrate / share / openUrl / setState。\n" +
            "注意：不要写死循环（native 单次执行有步数上限）。\n" +
            "action=create 新建；action=update 修改；action=list 列出；action=delete 删除；action=run 本地试跑。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("update"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("delete"))
                add(JsonPrimitive("run"))
            })
            put("description", "操作类型")
        }
        putJsonObject("app_id") {
            put("type", "integer")
            put("description", "小程序 id（update/delete/run 需要）")
        }
        putJsonObject("name") {
            put("type", "string")
            put("description", "小程序名称")
        }
        putJsonObject("emoji") {
            put("type", "string")
            put("description", "图标 emoji")
        }
        putJsonObject("description") {
            put("type", "string")
            put("description", "功能说明")
        }
        putJsonObject("code") {
            put("type", "string")
            put("description",
                "完整 JS 源码。必须 return JSON.stringify({view, state})。" +
                    "示例：const s = ctx.state || {}; let n = Number(s.count || 0);" +
                    "if (ctx.action === 'inc') n++; " +
                    "return JSON.stringify({ " +
                    "state: { count: n }, " +
                    "view: { type:'column', children:[ " +
                    "{type:'text', text:'计数：'+n, size:28, weight:'bold'}, " +
                    "{type:'button', text:'+1', action:'inc'} ] } });"
            )
        }
        putJsonObject("mode") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("native"))
                add(JsonPrimitive("web"))
            })
            put(
                "description",
                "运行模式。native=原生渲染（code 是 JS，返回 view 树，交互最快）；" +
                    "web=网页渲染（code 是完整 HTML 文档，含 CSS/JS，塞进 WebView 运行，样式最自由）。" +
                    "创建前必须问用户选哪种。"
            )
        }
        putJsonObject("permissions") {
            put("type", "string")
            put("description", "所需权限，逗号分隔：notify/clipboard/alarm/http")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "create" -> save(args, isUpdate = false)
            "update" -> save(args, isUpdate = true)
            "list" -> list()
            "delete" -> delete(args)
            "run" -> runOnce(args)
            else -> ToolResult.Text("不支持的 action，可选：create / update / list / delete / run")
        }
    }

    private suspend fun save(args: JsonObject, isUpdate: Boolean): ToolResult {
        val name = args.stringArg("name")?.trim().orEmpty()
        if (name.isBlank()) return ToolResult.Text("错误：需要提供 name")
        val code = args.stringArg("code").orEmpty()
        if (code.isBlank()) return ToolResult.Text("错误：需要提供 code")

        val id = apps.saveApp(
            id = args.intArg("app_id")?.toLong() ?: 0L,
            name = name,
            emoji = args.stringArg("emoji") ?: "🧩",
            description = args.stringArg("description").orEmpty(),
            code = code,
            permissions = args.stringArg("permissions").orEmpty(),
            mode = args.stringArg("mode")?.lowercase()?.takeIf { it == "web" } ?: "native"
        )
        val saved = apps.getApp(id)

        return ToolResult.Rich(
            text = "小程序「$name」已${if (isUpdate) "更新" else "创建"}（id=$id），" +
                "可在「我的小程序」中打开使用，界面与交互完全由代码控制。",
            card = CardPayload(
                type = "list",
                title = "小程序已就绪 · $name",
                subtitle = saved?.description?.takeIf { it.isNotBlank() } ?: "点击进入即可使用",
                emoji = saved?.emoji ?: "🧩",
                stats = listOf(
                    com.pocketagent.app.data.model.CardStat("代码", "${code.length} 字符"),
                    com.pocketagent.app.data.model.CardStat("ID", "#$id")
                ),
                items = listOf(
                    CardItem(label = "打开方式", value = "我的小程序"),
                    CardItem(label = "交互", value = "按钮即时响应，无需联网")
                )
            )
        )
    }

    private suspend fun list(): ToolResult {
        val all = apps.getApps()
        if (all.isEmpty()) {
            return ToolResult.Text("还没有小程序。可以说「给我做一个小程序：…」来创建。")
        }
        return ToolResult.Rich(
            text = all.joinToString("\n") { "#${it.id} ${it.emoji} ${it.name}：${it.description}" },
            card = CardPayload(
                type = "list",
                title = "我的小程序",
                subtitle = "共 ${all.size} 个",
                items = all.take(10).map { a ->
                    CardItem(label = "${a.emoji} ${a.name}", hint = a.description.take(40))
                }
            )
        )
    }

    private suspend fun delete(args: JsonObject): ToolResult {
        val id = args.intArg("app_id")?.toLong()
            ?: return ToolResult.Text("错误：delete 需要 app_id")
        apps.deleteApp(id)
        return ToolResult.Text("已删除小程序 #$id")
    }

    private suspend fun runOnce(args: JsonObject): ToolResult {
        val id = args.intArg("app_id")?.toLong()
            ?: return ToolResult.Text("错误：run 需要 app_id")
        val app = apps.getApp(id) ?: return ToolResult.Text("找不到小程序 #$id")
        val stateJson = apps.loadStateJson(id)

        val result = com.pocketagent.app.data.script.MiniAppRuntime.run(
            code = app.code,
            stateJson = stateJson,
            action = "",
            payload = ""
        )

        return if (result.ok) {
            val preview = result.viewJson?.take(400).orEmpty()
            ToolResult.Text(
                "小程序「${app.name}」运行正常。\n界面片段：$preview" +
                    (result.logs.takeIf { it.isNotEmpty() }?.let { "\n日志：" + it.joinToString(" | ") } ?: "")
            )
        } else {
            ToolResult.Text("运行失败：${result.error}")
        }
    }
}
