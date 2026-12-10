# AI 用量与统一网关实施规格

> 状态：后端网关、计量、后台「AI 配置」、端上用量页已完成并编译通过（提交 `e98aac7`）。端上请求尚未切到网关，仍是自带密钥直连。

## 1. 要解决的问题

原来 AI 调用散在客户端：端上拿用户自己填的 Key 直连第三方，服务端只在 `actAiPost` 里记一条 `ai_usage(user_id, day, count)`。所以：

- 没有任何 token 数据，只有「调用次数」
- 不知道花在哪个功能上，也不知道花了多少钱
- 模型、密钥、地址全在端上，无法统一配置，也无法按功能切换供应商

目标是把这四件事一次做掉：统一入口、统一配置、全量计量、可视化。

## 2. 架构

```text
Compose 页面
  └─ OpenAiClient（后续收口为唯一出口）
       └─ POST /ai/chat  { feature, messages, stream }
            └─ Go AiGateway
                 ├─ 查 ai_routes：feature → 按 priority 排好的模型链
                 ├─ 查 ai_models / ai_providers：注入 base_url 与 api_key
                 ├─ 预算检查（ai_budgets）
                 ├─ 转发上游，流式原样回吐
                 └─ 结束后写 ai_call_logs + upsert ai_usage_daily
```

关键决定：**重计算不放服务器**。服务器 894MB，网关只做转发与记账，一个 SSE 连接内存占用几百 KB。

`/ai/chat` 单独挂在 `middleware.Timeout` 之外，避免 45 秒整体超时切断流式回答；单路由超时由 `ai_providers.timeout_ms` 控制。

## 3. 数据表（迁移 `026_ai_gateway.sql`）

| 表 | 作用 | 关键字段 |
| --- | --- | --- |
| `ai_providers` | 供应商 | `name`、`kind`、`base_url`、`api_key`、`timeout_ms`、`enabled` |
| `ai_models` | 模型与单价 | `provider_id`、`model`、`price_in/out/cache_in`（每百万 token）、`currency`、`effective_from` |
| `ai_routes` | 功能路由 | `(feature, priority)` 主键、`model_id`、`temperature`、`max_tokens` |
| `ai_call_logs` | 调用明细 | token 三档、`cost`、`latency_ms`、`status`、`estimated`、`key_source` |
| `ai_usage_daily` | 按天汇总 | `(day, user_id, feature, model)` 主键、`calls`、`tokens_*`、`cost`、`errors` |
| `ai_budgets` | 预算熔断 | `scope`(global/user)、`period`、`limit_tokens`、`limit_cost` |

所有统计只读 `ai_usage_daily`，不扫明细表。

## 4. 功能位（feature）

端上 `AiFeature` 与服务端 `aiFeatures` 用同一套 code：

`chat`、`bot_reply`、`title`、`summary`、`translate`、`memory`、`mini_app`、`moderation`、`image_prompt`、`asr`、`other`

新增功能只加常量，不改表结构。

## 5. 计量规则

1. 优先取响应体 `usage`
2. 流式读最后一个 `usage` 块（请求时强制加 `stream_options.include_usage=true`）
3. 用户中途关闭 / 断网 / 供应商不回 usage → 按中日韩字符 1:1、其余 4:1 估算，`estimated=true`
4. 费用在写入时按当时单价算好并落 `cost`，调价只影响之后，不动历史
5. 供应商返回 4xx/5xx、网络错误也落一条 `status=error` 的记录，方便看失败率

## 6. 接口

| 接口 | 说明 |
| --- | --- |
| `POST /ai/chat` | 网关主入口，支持 `stream`，取 token 后转发 |
| `action=ai.config` | 下发功能目录与每个功能当前模型（不含密钥） |
| `action=ai.usage` | 端上用量：今日/本月/累计 + 每日序列 + 按功能/模型 + 最近 50 条 |
| `action=ai.report` | 自带密钥直连后的补记，标 `estimated`、`key_source=user` |

后台（`/admin/api`）：

`ai/overview`、`ai/logs`、`ai/providers`(GET/POST/`{id}/toggle`/DELETE)、`ai/models`(同上)、`ai/routes`(GET/POST 整链替换)、`ai/budgets`、`ai/test`（测供应商连通）。

## 7. 后台「AI 配置」页

概览卡（今日 / 7 天 / 30 天 Token 与费用、估算占比）→ 近 30 天每日柱状图 → 按功能排行（带占比条）→ 按模型 / TOP 用户 → 供应商管理 → 模型与单价 → 功能路由（点一下设置模型链）→ 预算熔断。写操作全部进 `admin_audit_logs`。

「估算占比」超 30% 标黄：说明当前供应商不回 usage，看到的数是估出来的。

## 8. 端上用量页

`我的 → 用量与额度`：

- 今日 / 本月卡片补上调用次数
- 柱状图三档：今日小时 / 近 7 天 / 近 30 天
- 新增「按功能统计」：每个功能位用掉多少 token、占总量比例、调用次数
- 明细每行显示「功能 · 时间 · 供应商」

本地库版本 38 → 39，迁移只加一列 `usage_records.feature`。

## 9. 上线步骤

1. 部署新二进制，启动时自动跑 `026_ai_gateway.sql`
2. 后台「AI 配置」→ 新增供应商（Name + Base URL + Key），点「测试」确认连通
3. 新增模型：填 `model` 字段、展示名、输入/输出单价（元 / 百万 token）
4. 每个功能位点「设置模型链」，按优先级填模型 ID（逗号分隔），第一个失败自动降级
5. 可选：加一条 `global` 预算，填日 Token 上限和日费用上限，超了网关返回 429
6. 端上调 `action=ai.config` 验证能拿到路由

## 10. 待办

1. **端上收口**：`OpenAiClient` 改为请求 `/ai/chat`，全项目禁止再直连 `/chat/completions`；高级用户保留「自带密钥」开关（本地 Keystore 存 Key，走 `ai.report` 补记）
2. 其余调用点补功能位：社交通道 `SocialChatAgent`、`MemoryEngine`、小程序生成、ASR 目前都还没有记 token
3. 端上用量页接服务端 `ai.usage`，展示全站/跨设备口径（现在只用本地 Room 数据）
4. 后台补异常检测：某功能当天 token 超 7 日均值 3 倍标红
5. 预算告警（现在只做硬熔断，没有提前提醒）

## 11. 已知限制

- 网关依赖供应商是 OpenAI 兼容协议；Anthropic、Gemini 原生协议要单独写适配
- `estimated` 的 token 数不要用于对账，只能看趋势
- 明细表按需清理（建议保留 90 天），`ai_usage_daily` 长期保留
- 端上现在的统计只覆盖主对话链路，没走网关的调用看不到