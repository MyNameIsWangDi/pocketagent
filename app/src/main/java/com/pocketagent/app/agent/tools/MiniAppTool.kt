package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.ui.components.MiniGaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
        "创建/修改/运行小程序。有三种模式，创建前必须先问用户选哪种（除非用户已明确说了）：\n" +
            "  · native（原生）：code 是 JS，返回 view 树，用原生 Compose 渲染。交互最快、与 App 风格一致。\n" +
            "  · web（网页）：code 是完整 HTML 文档，塞进 WebView 运行。样式最自由，适合图表/动画/仿站。\n" +
            "  · wechat（微信小程序风）：code 是 JS，但用微信小程序的组件名（view/text/scroll-view/rich-text 等），\n" +
            "    渲染成微信那种绿白风格。适合用户说「要像微信小程序那样」。\n" +
            "【推荐规则】用户没指定时，按需求给建议：\n" +
            "  提到 记录/清单/打卡/表单/记账/计数器 → 推荐 native\n" +
            "  提到 图表/动画/炫酷/仿某个网站/复杂布局 → 推荐 web\n" +
            "  提到 微信小程序风格/绿白风格 → 推荐 wechat\n" +
            "  然后一句话说明理由并给出替代选项。\n" +
            "【native / wechat 模式】必须 return JSON.stringify({ view: <界面树>, state: <新状态对象> })。\n" +
            "  布局 column/row/grid/stack/center/scroll/card/surface；内容 text/title/label/badge/tag/icon/emoji/image/avatar/stat/stats/list/table/chart/progress/ring/timeline；\n" +
            "  交互 input/textarea/switch/checkbox/radio/slider/stepper/select/tabs/button/link；反馈 alert/empty/loading/divider/spacer。\n" +
            "  样式 bg/gradient('a,b')/radius/border/borderWidth/shadow/opacity/color/size/fontWeight/italic/textAlign/maxLines/lineHeight；\n" +
            "  布局属性 gap/padding/paddingX/paddingY/align/justify/width/height/flex/columns/scroll/horizontal。\n" +
            "  ctx.state 是上次保存的 JSON；ctx.action / ctx.payload 是本次点击；input 用 key，button 的 action 里用 {{key}}。\n" +
            "  宿主 API：log notify toast copyText setAlarm vibrate share openUrl kv.set/get/all random uuid round pad date http。\n" +
            "  wechat 模式额外支持别名：view→column、scroll-view→scroll、rich-text→text、navigator→link、picker→select。\n" +
            DESIGN_SPEC +
            "【web 模式·默认】code 就是完整 HTML（自包含；外链资源会被 CSP 拦截，除非用 data: 内联）。\n" +
            "  ★ 数据存储必须用 PocketData，不要直接用 localStorage：\n" +
            "    PocketData.set(key, value)   写（value 会自动 JSON 序列化，支持对象/数组/数字）\n" +
            "    PocketData.get(key, fallback) 读（不存在或坏数据返回 fallback，不会抛错）\n" +
            "    PocketData.remove(key) / PocketData.all() / PocketData.clear()\n" +
            "    为什么：每个小程序有独立 origin，PocketData 会自动加前缀、做 JSON 容错，\n" +
            "    并在每次写入后把整份数据备份给宿主（Room）。WebView 数据被系统清理后，\n" +
            "    下次打开会自动 restore，数据不会丢。直接用 localStorage 则没有备份，容易丢。\n" +
            "  示例：var list = PocketData.get('items', []); list.push(x); PocketData.set('items', list);\n" +
            "  调 App 能力：PocketAgent.notify('文本') / copy() / vibrate(ms) / share() / open(url)。\n" +
            "【重要】组件名必须严格来自上面的白名单，写错会直接报错。不要写死循环。\n" +
            "【交付前必须自测】写完代码先 action=test（传 code + mode）或 action=run（传 app_id）验证能跑通；\n" +
            "  失败就按返回的错误改，改完再测，直到通过才 create/update 交付。\n" +
            "  create 时若带 code，工具会自动预跑一遍，失败会拒绝保存并返回错误细节。\n" +
            "action=create 新建；action=update 修改；action=list 列出；action=delete 删除；" +
            "action=run 本地试跑已保存的小程序；action=test 直接试跑一段新代码（不保存）。"

    override val category = ToolCategory.UTILITY

    /**
     * 原生小程序设计规范。
     *
     * 单独抽出来是因为「AI 写得难看」的主因不是组件不够，而是缺少约束：
     * 间距随手写、字号全一样、按钮到处都是主色、列表没有层次。
     * 这里给出明确令牌和配方，AI 照抄即可得到能看的界面。
     */
    private companion object {
        val DESIGN_SPEC: String = """

【设计规范·必须遵守，否则界面会很丑】
一、只用这 5 个字号档（不要写 13/15/17 这种随手数）：
  variant="h1" 26sp 粗体（页面主指标/大数字）
  variant="h2" 20sp 粗体（区块大标题）
  variant="h3" 17sp 半粗（卡片标题）
  variant="body" 14.5sp 常规（正文，默认）
  variant="caption" 12.5sp 灰色（说明、时间、单位注释）
  标题类文字用 type="title" 或 variant="h3"，不要给正文加 fontWeight="bold"。

二、间距只用这几档：4 / 8 / 10 / 12 / 16 / 20 / 24（gap 只能用这些值，其它数字会被设计体检判为不合规）。
  屏幕最外层 column 用 gap=16；卡片内部 column 用 gap=10 或 12；同一行元素之间 gap=8；
  相关标签之间 gap=4。不要出现 gap=5、gap=7、gap=13。

三、卡片（type="card"）默认已有 16 内边距和 16 圆角，不要重复写 padding/radius，
  只有需要特殊外观时才覆盖。页面里最多两层嵌套卡片，三层以上会显得脏。

四、一屏视觉节奏：
  顶部一个 h1 或 hero 数字 → 一个 stats 或 card 概览 → 主操作按钮 → 列表/明细。
  不要一上来就堆满输入框；输入框放在需要填写的地方，不要全部堆在顶部。

五、按钮分级（用 variant，默认 primary）：
  variant="primary" 主操作，整屏最多 1~2 个（如「添加」「保存」）
  variant="secondary" 次要操作（如「清空筛选」）
  variant="ghost" 弱操作/取消（描边样式）
  variant="danger" 删除类
  一排两个按钮时用 row + 每个按钮 flex=1，不要用三个以上并排。

六、列表必须用 list 节点，不要用一堆 text 手写：
  {type:"list", items:[{label:"主标题", hint:"副标题/时间", value:"右侧数值", emoji:"📌", action:"tap:1"}]}
  需要左图右文时给 item 加 image。列表项点击统一在 action 里带唯一 id，如 "del:12"。

七、数据和状态用 stat / stats，不要用大段文字描述：
  stats 一行放 2~3 个指标（label+value），超过 3 个改用 list。

八、留白与对齐：
  内容默认左对齐；只有纯数字/图标格子可以 center。
  每个 card 之间用外层 column 的 gap 隔开，不要塞 spacer 手动调。
  需要强调的整块信息用 alert，不要给文字加背景色硬凑。

九、配色克制：
  除主色按钮外，尽量不写 bg/color，让 App 主题自动生效（适配深色模式）。
  必须强调时最多用一个强调色，不要彩虹色。
  状态色：成功/收入用 #2E9C7E，失败/支出用 #E0533F，警告用 #E0A030。

十、必须避免的写法：
  × 所有文字同一字号、同一颜色
  × 每个元素都写 size/fontWeight/bg
  × 用一堆 row 拼假表格（用 table 或 list）
  × 用 text 写 "———" 当分割线（用 divider）
  × 一层套一层 card 又加 padding 造成双重留白

【标准骨架·直接套用】
{"type":"column","gap":16,"children":[
  {"type":"title","variant":"h1","text":"今日支出"},
  {"type":"stats","items":[{"label":"笔数","value":"12"},{"label":"合计","value":"¥328"}]},
  {"type":"card","children":[
    {"type":"title","variant":"h3","text":"最近记录"},
    {"type":"list","items":[
      {"label":"午饭","hint":"12:30 · 餐饮","value":"-¥32"},
      {"label":"打车","hint":"09:10 · 交通","value":"-¥18"}
    ]}
  ]},
  {"type":"row","gap":8,"children":[
    {"type":"button","flex":1,"variant":"ghost","text":"清空","action":"clear"},
    {"type":"button","flex":1,"variant":"primary","text":"记一笔","action":"add"}
  ]}
]}
"""

    }


    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("update"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("delete"))
                add(JsonPrimitive("run"))
                add(JsonPrimitive("test"))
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
                add(JsonPrimitive("web"))
                add(JsonPrimitive("native"))
                add(JsonPrimitive("wechat"))
            })
            put(
                "description",
                "运行模式，默认 web（样式最自由、推荐）。" +
                    "native=原生组件（等价 App 风格）；wechat=微信小程序风（view/text 等组件名）。"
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
            "test" -> testCode(args)
            else -> ToolResult.Text("不支持的 action，可选：create / update / list / delete / run / test")
        }
    }

    private suspend fun save(args: JsonObject, isUpdate: Boolean): ToolResult {
        val name = args.stringArg("name")?.trim().orEmpty()
        if (name.isBlank()) return ToolResult.Text("错误：需要提供 name")
        val code = args.stringArg("code").orEmpty()
        if (code.isBlank()) return ToolResult.Text("错误：需要提供 code")

        // 内置小程序禁止改代码：既不能按 id 覆盖，也不能按同名覆盖
        val targetId = args.intArg("app_id")?.toLong() ?: 0L
        val existing = if (targetId > 0) apps.getApp(targetId) else apps.findByName(name)
        if (existing?.builtIn == true) {
            return ToolResult.Text(
                "❌ 「${existing.name}」是内置小程序，代码只读，不能修改。\n" +
                    "如需操作它的数据，请调用 mini_app_data(action=\"${existing.builtInKey}\", cmd=\"...\")。\n" +
                    "如需一个可自由定制的类似应用，请用 mini_app(action=\"create\") 新建一个自己的小程序。"
            )
        }

        // 默认 web：样式最自由，AI 产出质量最稳定；native / wechat 需显式指定
        val mode = args.stringArg("mode")?.lowercase()
            ?.takeIf { it == "native" || it == "wechat" } ?: "web"

        // 交付前自测：代码跑不通就不落库，把真实错误回给 AI 让它继续改。
        val selfTest = withContext(Dispatchers.IO) { selfTest(code, mode) }
        if (!selfTest.ok) {
            return ToolResult.Text(
                "❌ 自测未通过，未保存「$name」。\n" +
                    "错误：${selfTest.error}\n" +
                    selfTest.detail.takeIf { it.isNotBlank() }?.let { "\n细节：$it\n" }.orEmpty() +
                    "\n请修正代码后重新调用（可先用 action=test 单独试跑）。"
            )
        }

        val id = apps.saveApp(
            id = args.intArg("app_id")?.toLong() ?: 0L,
            name = name,
            emoji = args.stringArg("emoji") ?: "🧩",
            description = args.stringArg("description").orEmpty(),
            code = code,
            permissions = args.stringArg("permissions").orEmpty(),
            mode = mode
        )
        val saved = apps.getApp(id)

        return ToolResult.Rich(
            text = "小程序「$name」已${if (isUpdate) "更新" else "创建"}（id=$id），自测通过。" +
                "可在「我的小程序」中打开使用，界面与交互完全由代码控制。\n" +
                "它同时自带一个工具：「" +
                (saved?.let { MiniAppInvokeTool.toolNameFor(it) } ?: "app_$id") +
                "」，之后用户让我操作这个小程序的数据时，直接调用该工具（action=summary/list/get/set），" +
                "写进去的数据用户打开小程序就能看到。" +
                if (selfTest.designHints.isNotEmpty()) {
                    "\n\n（设计体检提示：${selfTest.designHints.first()}）"
                } else "",
            card = CardPayload(
                type = "list",
                title = "小程序已就绪 · $name",
                subtitle = saved?.description?.takeIf { it.isNotBlank() } ?: "点击进入即可使用",
                emoji = saved?.emoji ?: "🧩",
                stats = listOf(
                    com.pocketagent.app.data.model.CardStat("代码", "${code.length} 字符"),
                    com.pocketagent.app.data.model.CardStat(
                        "自测",
                        if (selfTest.designHints.isEmpty()) "✅ 通过" else "⚠️ 可改进"
                    ),
                    com.pocketagent.app.data.model.CardStat("ID", "#$id")
                ),
                items = buildList {
                    add(CardItem(label = "打开方式", value = "我的小程序"))
                    add(CardItem(label = "交互", value = "按钮即时响应，无需联网"))
                    add(CardItem(label = "试跑首屏", value = selfTest.detail.take(80).ifBlank { "正常渲染" }))
                    selfTest.designHints.take(3).forEachIndexed { i, hint ->
                        add(CardItem(label = "设计建议 ${i + 1}", hint = hint.take(80)))
                    }
                }
            )
        )
    }

    /** 自测结果。 */
    private data class SelfTest(
        val ok: Boolean,
        val error: String = "",
        val detail: String = "",
        /** 设计层面的改进建议（不阻断交付，但会提示 AI） */
        val designHints: List<String> = emptyList()
    )

    /**
     * 交付前自测：native/wechat 跑 MiniAppRuntime 并校验组件白名单；
     * web 模式检查是否是可用的 HTML 文档并包含可渲染内容。
     * 同时做一次轻量「设计体检」，把可读性问题提前告诉 AI。
     */
    private fun selfTest(code: String, mode: String): SelfTest {
        if (mode == "web") {
            val lower = code.lowercase()
            if (!lower.contains("<html") && !lower.contains("<body") && !lower.contains("<div")) {
                return SelfTest(false, "web 模式代码不像 HTML 文档", code.take(200))
            }
            if (code.length < 40) {
                return SelfTest(false, "web 模式代码过短，可能不完整", code)
            }
            return SelfTest(true, detail = "HTML ${code.length} 字符")
        }

        val result = com.pocketagent.app.data.script.MiniAppRuntime.run(
            code = code,
            stateJson = null,
            action = "",
            payload = ""
        )
        if (!result.ok) {
            return SelfTest(false, result.error ?: "运行失败", result.logs.takeLast(5).joinToString(" | "))
        }
        val viewJson = result.viewJson
        if (viewJson.isNullOrBlank()) {
            return SelfTest(false, "脚本没有返回 view 界面树", result.logs.takeLast(5).joinToString(" | "))
        }
        val invalid = com.pocketagent.app.data.script.MiniAppRuntime.validateAndNormalize(viewJson)
        if (invalid != null) {
            return SelfTest(false, invalid, viewJson.take(300))
        }
        val parsed = com.pocketagent.app.data.model.UiNodeParser.parse(viewJson)
            ?: return SelfTest(false, "界面 JSON 无法解析为可渲染节点", viewJson.take(300))
        return SelfTest(
            ok = true,
            detail = "首屏节点 ${parsed.type}，子节点 ${parsed.children.size} 个" +
                if (result.logs.isNotEmpty()) "，日志 ${result.logs.size} 条" else "",
            designHints = designReview(viewJson)
        )
    }

    /**
     * 设计体检：只看能自动判断的硬指标，给出可执行的改进建议。
     * 不阻断交付——版面审美不该让 AI 卡死，但要让它知道问题在哪。
     */
    private fun designReview(viewJson: String): List<String> {
        val hints = mutableListOf<String>()
        val nodes = mutableListOf<com.pocketagent.app.data.model.UiNode>()
        fun walk(n: com.pocketagent.app.data.model.UiNode) {
            nodes += n
            n.children.forEach { walk(it) }
        }
        runCatching {
            com.pocketagent.app.data.model.UiNodeParser.parse(viewJson)?.let { walk(it) }
        }
        if (nodes.isEmpty()) return hints

        val texts = nodes.filter {
            it.type.lowercase() in setOf("text", "title", "label")
        }
        // 1. 字号层次：所有文字都写死同一个 size → 没有层级
        val explicitSizes = texts.mapNotNull { it.size }.distinct()
        val hasVariant = texts.any { !it.variant.isNullOrBlank() }
        if (!hasVariant && explicitSizes.size <= 1 && texts.size >= 4) {
            hints += "文字缺乏层级：给主标题加 variant=\"h1\"、区块标题加 variant=\"h3\"、说明文字加 variant=\"caption\""
        }
        // 2. 正文被硬加粗 → 层级混乱
        val boldBodies = texts.count {
            it.type.lowercase() == "text" &&
                (it.fontWeight?.lowercase() in setOf("bold", "700", "800", "900"))
        }
        if (boldBodies >= 3) {
            hints += "粗体过多（$boldBodies 处）：正文不要加 fontWeight=bold，用标题节点或 variant 表达层级"
        }
        // 3. 主色按钮泛滥
        val buttons = nodes.filter { it.type.lowercase() == "button" }
        val primaryButtons = buttons.count {
            it.variant.isNullOrBlank() || it.variant?.lowercase() == "primary"
        }
        if (buttons.size >= 3 && primaryButtons == buttons.size) {
            hints += "所有按钮都是主色：只保留 1~2 个 primary，其余用 variant=\"ghost\" / \"secondary\""
        }
        // 4. 间距不统一
        val gaps = nodes.mapNotNull { it.gap }.distinct()
        val offGrid = gaps.filter { it !in MiniGaps.ALLOWED }
        if (offGrid.isNotEmpty()) {
            hints += "间距不合规范（${offGrid.joinToString("/")}）：gap 只用 " +
                MiniGaps.ALLOWED.joinToString(" / ") + "，避免视觉节奏凌乱"
        }
        // 5. 卡片嵌套过深
        val deepest = runCatching {
            var max = 0
            fun depth(n: com.pocketagent.app.data.model.UiNode, d: Int) {
                val nd = if (n.type.lowercase() in setOf("card", "surface")) d + 1 else d
                if (nd > max) max = nd
                n.children.forEach { depth(it, nd) }
            }
            com.pocketagent.app.data.model.UiNodeParser.parse(viewJson)?.let { depth(it, 0) }
            max
        }.getOrDefault(0)
        if (deepest > 2) {
            hints += "卡片嵌套 ${deepest} 层：最多两层，再深改用 divider / 分组标题"
        }
        // 6. 列表被手写替代
        val hasList = nodes.any { it.type.lowercase() == "list" }
        if (!hasList && texts.size >= 8) {
            hints += "条目很多但没有 list 节点：改用 type=\"list\" 承载明细，比堆 text 整齐得多"
        }
        return hints
    }

    /** 直接试跑一段尚未保存的代码。 */
    private suspend fun testCode(args: JsonObject): ToolResult {
        val code = args.stringArg("code").orEmpty()
        if (code.isBlank()) return ToolResult.Text("错误：test 需要提供 code")
        // 默认 web：样式最自由，AI 产出质量最稳定；native / wechat 需显式指定
        val mode = args.stringArg("mode")?.lowercase()
            ?.takeIf { it == "native" || it == "wechat" } ?: "web"
        val r = withContext(Dispatchers.IO) { selfTest(code, mode) }
        return if (r.ok) {
            ToolResult.Text(
                buildString {
                    append("✅ 自测通过：").append(r.detail)
                    if (r.designHints.isNotEmpty()) {
                        append("\n\n⚠️ 设计体检发现 ").append(r.designHints.size)
                            .append(" 项可改进（不影响运行，但界面会更好看）：")
                        r.designHints.forEach { append("\n- ").append(it) }
                        append("\n建议先按上面几条改一版再交付。")
                    } else {
                        append("\n设计体检通过，可以放心 create / update 交付。")
                    }
                }
            )
        } else {
            ToolResult.Text("❌ 自测未通过：${r.error}\n${r.detail}\n请修正后重新 test。")
        }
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
        val app = apps.getApp(id)
        if (app?.builtIn == true) {
            return ToolResult.Text("❌ 「${app.name}」是内置小程序，不能删除。")
        }
        apps.deleteApp(id)
        return ToolResult.Text("已删除小程序 #$id")
    }

    private suspend fun runOnce(args: JsonObject): ToolResult {
        val id = args.intArg("app_id")?.toLong()
            ?: return ToolResult.Text("错误：run 需要 app_id")
        val app = apps.getApp(id) ?: return ToolResult.Text("找不到小程序 #$id")
        val stateJson = apps.loadStateJson(id)

        val result = withContext(Dispatchers.IO) {
            com.pocketagent.app.data.script.MiniAppRuntime.run(
                code = app.code,
                stateJson = stateJson,
                action = "",
                payload = ""
            )
        }

        if (!result.ok) {
            return ToolResult.Text("❌ 运行失败：${result.error}")
        }
        val viewJson = result.viewJson
        if (viewJson.isNullOrBlank()) {
            return ToolResult.Text("❌ 运行未返回 view 界面树，需修复")
        }
        val invalid = com.pocketagent.app.data.script.MiniAppRuntime.validateAndNormalize(viewJson)
        if (invalid != null) {
            return ToolResult.Text("❌ 组件校验失败：$invalid")
        }
        val parsed = com.pocketagent.app.data.model.UiNodeParser.parse(viewJson)
            ?: return ToolResult.Text("❌ 界面 JSON 无法解析为可渲染节点")

        return ToolResult.Text(
            "✅ 小程序「${app.name}」运行正常。\n" +
                "首屏节点：${parsed.type}，子节点 ${parsed.children.size} 个\n" +
                "界面片段：${viewJson.take(400)}" +
                (result.logs.takeIf { it.isNotEmpty() }?.let { "\n日志：" + it.joinToString(" | ") } ?: "")
        )
    }
}
