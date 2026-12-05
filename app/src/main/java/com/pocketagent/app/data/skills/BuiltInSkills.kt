package com.pocketagent.app.data.skills

import com.pocketagent.app.data.local.SkillEntity

/**
 * 内置 Skill 清单。
 *
 * 代码随 App 发布，用户不可编辑（UI 上标「内置 · 只读」）。
 * 正文会被注入到系统提示词末尾，因此写的是「怎么做」而非「你是谁」。
 */
object BuiltInSkills {

    const val KEY_WEB_MINI_APP = "web-mini-app"

    data class Spec(
        val key: String,
        val name: String,
        val emoji: String,
        val description: String,
        val whenToUse: String,
        val tags: String,
        val prompt: String,
        val sortOrder: Int = 0
    )

    val all: List<Spec> by lazy {
        listOf(
            Spec(
                key = KEY_WEB_MINI_APP,
                name = "网页小程序设计",
                emoji = "🎨",
                description = "用 HTML/CSS/JS 做出好看、能存数据的网页版小程序",
                whenToUse = "用户要做一个网页小程序、界面类小工具、看板、图表、打卡/记账类应用时",
                tags = "小程序,网页,UI,设计",
                sortOrder = 0,
                prompt = WEB_MINI_APP_PROMPT
            )
        )
    }

    fun byKey(key: String): Spec? = all.firstOrNull { it.key == key }

    fun toEntities(): List<SkillEntity> = all.map { spec ->
        SkillEntity(
            key = spec.key,
            name = spec.name,
            emoji = spec.emoji,
            description = spec.description,
            prompt = spec.prompt,
            whenToUse = spec.whenToUse,
            tags = spec.tags,
            builtIn = true,
            enabled = true,
            sortOrder = spec.sortOrder
        )
    }

    // ---------------------------------------------------------------- 正文

    /**
     * 「网页小程序设计」skill 正文。
     *
     * 目标：让 AI 产出的页面不像「默认浏览器样式的一坨 div」，
     * 而是有明确视觉层级、留白、配色和移动端手感的产品级界面。
     */
    private val WEB_MINI_APP_PROMPT = """
【技能：网页小程序设计】
你正在用 mini_app 工具产出一个网页版小程序（mode="web"）。请严格按下面的规范设计。

一、交付流程
1. 先用 3 句话跟用户确认：这个应用解决什么问题、有几个主要界面/区块、需要存哪些数据。
2. 直接写完整 HTML（一份自包含文档），用 mini_app(action="test", mode="web") 自测通过后再 create。
3. 交付时说明：入口在「我的小程序」，数据存在本地不会丢。

二、页面结构（移动端优先）
- 宽度按 375px 设计，使用 meta viewport（已自动注入，不用自己写）。
- 顶部留 56px 空隙避免被系统状态栏遮挡：body { padding-top: 56px }。
- 一屏分三段：标题区（H1 + 一句说明）→ 主功能区（卡片）→ 列表/明细区。
- 每个区块之间 16px 间距，卡片内部 16px 内边距，元素之间 10~12px。
- 所有可点区域至少 44px 高（手指友好）。

三、视觉规范（照抄即可，不要自创混乱配色）
- 背景 #F3F4FC（浅灰蓝），卡片 #FFFFFF，主色 #4A5FE0，强调色 #FF7A5C。
- 文字：主文字 #1B1D2E，次要文字 #6A6E8C，分割线 #E2E4F1。
- 卡片圆角 16px，按钮圆角 999px（胶囊），输入框圆角 12px。
- 阴影只用一种：0 6px 24px rgba(58,64,130,.08)，不要叠多层。
- 字号档位只用 4 个：28px 大数字 / 20px 区块标题 / 15px 正文 / 12px 注释。
- 字体：-apple-system, "PingFang SC", "Noto Sans CJK SC", sans-serif。

四、组件写法
- 主按钮：背景主色渐变 linear-gradient(135deg,#5B6FF0,#4A5FE0)，白字，padding 13px，font-weight 600。
- 次要按钮：背景 #EEF0FB，文字 #4A5FE0。
- 危险操作：背景 #FDEDEA，文字 #E0533F。
- 输入框：背景 #F7F8FD，边框 1px #E2E4F1，focus 时边框变主色、背景变白。
- 列表项：flex 布局，左侧标题+副标题两行，右侧数值，底部 1px 分割线，最后一项不要线。
- 空状态：居中，一个大 emoji + 一句引导语，不要留白板。
- 数字展示用 tabular-nums，避免跳动。

五、数据存储（必须用 PocketData，不要用裸 localStorage）
- 读取：var list = PocketData.get('items', [])
- 写入：PocketData.set('items', list)
- 删除：PocketData.remove('key')；清空：PocketData.clear()
- 说明：PocketData 会自动加前缀、做 JSON 容错，并在每次写入后把整份数据备份给宿主，
  WebView 数据被系统清理后下次打开会自动恢复。直接用 localStorage 没有备份，容易丢。
- 数据结构建议：{ items: [...], meta: { updatedAt: 时间戳 } }，单条记录带唯一 id。

六、交互与反馈
- 所有按钮点击要有即时反馈：至少改一次 DOM（按钮按下态或列表立刻刷新），不要等异步。
- 危险操作（清空、删除全部）先弹 confirm() 二次确认。
- 保存成功后用 PocketAgent.notify('已保存') 或页面内 toast，别静默。
- 长列表滚动时保持顶部标题不遮挡内容。

七、必须避免
× 一堆无样式的 div 直接堆起来
× 每处写不同的圆角/阴影/字号
× 用 emoji 当唯一图标（可以点缀，但要有文字）
× 用 alert() 报错（用页面内提示）
× 引入外部 CDN 脚本或图片（CSP 会拦截；图片用 data: 或纯 CSS 绘制）
× 把状态存在全局变量里（刷新就丢，必须走 PocketData）

八、验收清单（交付前自查）
□ 首屏不需要滚动就能看到主功能
□ 新增/删除后列表立刻更新，刷新页面数据还在
□ 没有横向滚动条，没有元素溢出屏幕
□ 按钮都能点，点击有反馈
□ 空状态有引导文案
"""

}
