# PocketAgent · AI 能力清单

> 自动核对自 `agent/tools/` 源码（2026-12-01）。共 **19 个内置工具 + 3 类动态工具**。

---

## 一、总览

| # | 工具名 | 分类 | 一句话 |
|---|---|---|---|
| 1 | `get_current_time` | 实用 | 取当前日期时间 |
| 2 | `calculate` | 实用 | 精确数学计算 |
| 3 | `web_search` | 实用 | 联网搜索 |
| 4 | `web_fetch` | 实用 | 抓网页正文 |
| 5 | `notes_manage` | 实用 | 本地备忘录 |
| 6 | `ledger` | 实用 | 记账 |
| 7 | `trip_plan` | 实用 | 旅行行程 |
| 8 | `custom_module` | 实用 | 自定义记录模块 |
| 9 | `mini_app` | 实用 | 造小程序 |
| 10 | `goal` | 实用 | 给自己排计划 |
| 11 | `reminder` | 实用 | 闹钟/日程 |
| 12 | `show_card` | 实用 | 渲染卡片 |
| 13 | `app_shortcut` | 实用 | 手机操作捷径 |
| 14 | `device_open_app` | 设备 | 打开 App |
| 15 | `device_get_screen` | 设备 | 读屏幕元素 |
| 16 | `device_tap` | 设备 | 点击 |
| 17 | `device_input_text` | 设备 | 输入文字 |
| 18 | `device_swipe` | 设备 | 滑动 |
| 19 | `device_global_action` | 设备 | 返回/桌面/最近任务 |
| 20 | `mcp_*` | MCP | 远端 MCP 服务器工具 |
| 21 | `mcp_status` | MCP | 查 MCP 连接状态 |
| 22 | 自定义 HTTP 工具 | 自定义 | 用户配的 HTTP 接口 |

---

## 二、实用工具（UTILITY）

> 由对话里的「实用工具」开关控制。

### 1. `get_current_time`
获取手机当前的日期、星期、精确时间和时区。

| 参数 | 类型 | 说明 |
|---|---|---|
| — | — | 无参数 |

---

### 2. `calculate`
精确计算数学表达式。支持 `+ - * / % ^`、括号，以及 `sqrt abs sin cos ln round pi e`。

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `expression` | string | ✅ | 数学表达式，如 `(12+8)*3/2` |

---

### 3. `web_search`
用搜索引擎检索互联网实时信息，返回标题、链接、摘要。

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `query` | string | ✅ | 搜索关键词 |

---

### 4. `web_fetch`
抓取指定 HTTP/HTTPS 网页的正文文本。

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `url` | string | ✅ | 网页地址 |

---

### 5. `notes_manage`
读取、搜索、新增或删除本地备忘录。

**action**：`list` / `search` / `add` / `delete`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `title` | string | 笔记标题（add 用） |
| `content` | string | 笔记内容（add 用） |
| `query` | string | 搜索词（search 用） |
| `id` | integer | 笔记 id（delete 用） |

---

### 6. `ledger`
记账。增删查、按月汇总。

**action**：`add` / `summary` / `list` / `delete`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `amount` | number | 金额 |
| `type` | string | `expense` 支出 / `income` 收入 |
| `category` | string | 分类（餐饮/交通/购物…） |
| `note` | string | 备注 |
| `id` | integer | 记录 id（delete 用） |
| `year` | integer | 汇总年份 |
| `month` | integer | 汇总月份 |

---

### 7. `trip_plan`
创建旅行行程、批量加站点、查看详情。

**action**：`create` / `add_stops` / `list` / `detail` / `done` / `delete`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `plan_id` | integer | 行程 id |
| `stop_id` | integer | 站点 id |
| `title` | string | 行程名（create 必填） |
| `destination` | string | 目的地 |
| `start_date` | string | 出发日期 `yyyy-MM-dd` |
| `days` | integer | 天数 |
| `budget` | number | 预算（元） |
| `note` | string | 备注 |
| `stops` | array | 站点数组 |

**stops 每项字段**

| 字段 | 类型 | 说明 |
|---|---|---|
| `title` | string | 站点名 |
| `type` | string | `sight` / `food` / `hotel` / `transport` / `shopping` / `other` |
| `day` | integer | 第几天 |
| `start_time` | string | `HH:mm` |
| `stay_minutes` | integer | 停留分钟 |
| `cost` | number | 花费 |
| `address` | string | 地址 |
| `note` | string | 备注 |

---

### 8. `custom_module`
创建「记录型」数据模块（账本、打卡、收藏、库存…）。

**action**：`create` / `list` / `add_record` / `query` / `stats` / `delete`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `module` | string | 模块名 |
| `module_id` | integer | 模块 id |
| `description` | string | 模块说明 |
| `fields` | array | 字段定义 |
| `items` | object | 记录数据（键值对） |
| `values` | object | 同上（add_record 用） |
| `record_id` | integer | 记录 id |
| `limit` | integer | 返回条数上限 |
| `title_field` | string | 用哪个字段当标题 |
| `category_field` | string | 分类字段 |
| `amount_field` | string | 金额字段 |
| `script` | string | 自定义计算脚本 |
| `view_script` | string | 自定义视图脚本 |

**fields 每项**

| 字段 | 类型 | 说明 |
|---|---|---|
| `key` | string | 字段标识 |
| `label` | string | 显示名 |
| `type` | string | `text` / `number` / `date` / `bool` / `option` |
| `options` | array | 选项（type=option） |
| `required` | boolean | 是否必填 |
| `unit` | string | 单位 |

---

### 9. `mini_app`
创建/修改/运行小程序（完整界面 + 状态 + 交互，本机运行）。

**action**：`create` / `update` / `list` / `delete` / `run`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `app_id` | integer | 小程序 id |
| `name` | string | 名称 |
| `emoji` | string | 图标 |
| `description` | string | 功能说明 |
| `code` | string | 完整 JS 源码 |
| `permissions` | string | 所需权限，逗号分隔 |

**小程序 JS 契约**

```js
const s = ctx.state || {};          // 上次状态（完整 JSON）
if (ctx.action === 'inc') { /* ... */ }
// ctx.payload 是 {{key}} 替换后的值

notify('保存成功');                   // 宿主 API
kv.set('k', 'v');                    // 跨次持久 KV

return JSON.stringify({
  view: { /* 界面树 */ },
  state: { /* 新状态 */ }
});
```

**界面组件（45+）**

| 类别 | 组件 |
|---|---|
| 布局 | `column` `row` `grid` `stack` `center` `scroll` `card` `surface` |
| 内容 | `text` `title` `label` `badge` `tag` `icon` `emoji` `image` `avatar` `stat` `stats` `list` `table` `chart` `progress` `ring` `timeline` |
| 交互 | `input` `textarea` `switch` `checkbox` `radio` `slider` `stepper` `select` `tabs` `button` `link` |
| 反馈 | `alert` `empty` `loading` `divider` `spacer` |

**通用样式属性**：`bg` `gradient` `radius` `border` `borderWidth` `shadow` `opacity` `color` `size` `fontWeight` `italic` `textAlign` `maxLines` `lineHeight` `gap` `padding` `paddingX/Y` `align` `justify` `width` `height` `flex` `columns`

**宿主 API**

| API | 作用 |
|---|---|
| `log(...)` | 写日志 |
| `notify(msg)` / `toast(msg)` | 弹提示 |
| `copyText(text)` | 复制到剪贴板 |
| `setAlarm(ms)` | 创建提醒 |
| `vibrate(ms)` | 振动 |
| `share(text)` | 系统分享 |
| `openUrl(url)` | 打开链接 |
| `kv.set/get/remove/all` | 跨次持久 KV |
| `random(n)` `uuid()` `round(n,d)` `pad(v,n)` | 工具函数 |
| `date(fmt)` | 日期格式化 |
| `http(url)` | 异步请求，结果存 `kv.get('http:<url>')` |

**沙箱约束**：Rhino 解释模式、`initSafeStandardObjects`（无 Java/Packages）、指令预算 250,000、超时 2200ms、cached 线程池。

---

### 10. `goal`
**给自己**排执行计划（不是给用户的功能）。

**action**：`set_plan` / `step_done` / `finish` / `plan_status`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `title` | string | 本次任务目标 |
| `steps` | string | 步骤列表，换行或 `\|` 分隔 |
| `step` | integer | 第几步（从 1 开始） |
| `note` | string | 该步结果备注 |

---

### 11. `reminder`
创建闹钟/日程/待办，可写系统日历。

**action**：`create` / `list` / `cancel` / `toggle` / `calendar`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `title` | string | 标题 |
| `note` | string | 备注 |
| `kind` | string | `alarm` / `calendar` / `todo` / `system_alarm` |
| `repeat` | string | `none` / `daily` / `weekly` / `monthly` |
| `time` | string | `HH:mm` / `yyyy-MM-dd HH:mm` / `in 30m` |
| `reminder_id` | integer | 提醒 id |

---

### 12. `show_card`
把结果渲染成卡片（比纯文字直观）。

**type**：`web` / `list` / `stat` / `markdown` / `links` / `steps` / `confirm`

| 参数 | 类型 | 说明 |
|---|---|---|
| `type` | string | 卡片类型 |
| `title` | string | 标题 |
| `subtitle` | string | 副标题 |
| `emoji` | string | 图标 |
| `accent` | string | 强调色 hex |
| `markdown` | string | 富文本正文 |
| `url` | string | 网页卡地址 |
| `html` | string | 网页卡内嵌 HTML |
| `items` | array | 列表项 `{label, value, hint, url}` |
| `stats` | array | 数据项 `{label, value}` |
| `confirm_label` | string | 确认按钮文字 |
| `dismiss_label` | string | 取消按钮文字 |
| `action_prompt` | string | 点确认后发回给 AI 的指令 |

---

### 13. `app_shortcut`
把一串手机操作记成捷径，下次一句话复用。

**action**：`find` / `remember` / `list` / `forget` / `clear`

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | 操作类型 |
| `query` | string | 检索词 |
| `app_name` | string | App 名 |
| `steps` | array | 步骤 `{tool, args}` |
| `shortcut_id` | integer | 捷径 id |

---

## 三、设备操控（DEVICE）

> 由对话里的「手机操控」开关控制，**需要无障碍权限**。专家模式下默认关闭，需单独开启「允许自动操控手机」。

### 14. `device_open_app`
按名称或包名打开 App。

| 参数 | 类型 | 说明 |
|---|---|---|
| `app_name` | string | 应用名（微信/设置/浏览器）或包名 |

### 15. `device_get_screen`
读取当前屏幕：前台包名 + 可交互元素列表（编号、文本、类型、中心坐标）。

无参数。

### 16. `device_tap`
点击元素。优先用 `index`（来自 `device_get_screen`），或 `text`，或直接坐标。

| 参数 | 类型 | 说明 |
|---|---|---|
| `index` | integer | 元素编号 |
| `text` | string | 元素文本 |
| `x` / `y` | integer | 像素坐标 |

> 点击前会在屏幕上高亮预览 260ms，避免误触。

### 17. `device_input_text`
向当前焦点或指定编号的输入框填文字。

| 参数 | 类型 | 说明 |
|---|---|---|
| `text` | string | 要输入的文字 |
| `index` | integer | 输入框编号 |

### 18. `device_swipe`
滑动。

| 参数 | 类型 | 说明 |
|---|---|---|
| `direction` | string | `up` / `down` / `left` / `right` |

### 19. `device_global_action`
系统级导航。

| 参数 | 类型 | 说明 |
|---|---|---|
| `action` | string | `back` / `home` / `recents` / `notifications` |

---

## 四、MCP 工具（MCP）

> 由「MCP」开关控制。安装 MCP 服务器后自动出现。

### 20. `mcp_<server>_<tool>`
每个远端 MCP 工具映射成一个本地工具名，直接调用。

### 21. `mcp_<server>_invoke`
通用兜底：不确定具体工具名时，留空 `tool` 先取工具清单，再带 `tool` + `arguments` 重试。

### 22. `mcp_status`
查各 MCP 服务器的连接状态与工具数量。无参数。

---

## 五、自定义工具（CUSTOM）

> 由「我的工具」开关控制。用户在工作台配置 HTTP 接口后，每个工具独立注册。

| 参数 | 说明 |
|---|---|
| 自定义 | 由用户在「工作台 → 工具」里定义 URL、方法、Header、参数 |

---

## 六、开关与生效条件

| 开关 | 位置 | 控制 |
|---|---|---|
| 实用工具 | 对话底部胶囊 | 13 个 UTILITY 工具 |
| 手机操控 | 对话底部胶囊 | 6 个 DEVICE 工具 |
| 我的工具 | 对话底部胶囊 | 自定义 HTTP 工具 |
| MCP | 对话底部胶囊 | 远端 MCP 工具 |
| 快速 / 专家 | 对话卡片 → 模型 | 专家模式步数 12/24/48 |
| 允许自动操控手机 | 专家模式细项 | 专家下是否放开 `device_*` |

---

## 七、Agent 循环上限

| 模式 | 单轮最大步数 |
|---|---|
| 快速 | 12 |
| 专家 | 12 / 24 / 48（可选） |

每步 = 一次模型调用；工具调用算在步数内。每步后有一次 **REFLECT 校验**（判断工具是否真的成功）。

---

## 八、不能做的事

- ❌ 读文件系统 / 访问其他 App 私有数据
- ❌ 后台静默发消息、转账、支付
- ❌ 绕过无障碍权限做自动化
- ❌ 小程序沙箱内访问 Java / 网络（只能走宿主 API）
