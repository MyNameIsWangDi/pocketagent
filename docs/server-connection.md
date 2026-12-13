# 阿里云后端服务器连接与部署记录

> 最后验证：2026-12-09
>
> 这份文档记录后续对话需要的服务器连接信息。**不要写入私钥内容、AccessKey、密码或任何密钥正文。**

## 1. 服务器信息

| 项目 | 值 |
| --- | --- |
| 云厂商 | 阿里云轻量应用服务器 |
| 实例 ID | `332c1bfaa71e4fc59d75e37a9d82496f` |
| 实例名称 | `Ubuntu-sagj` |
| 地域 | 华北 2（北京） |
| 公网 IP | `101.201.51.220` |
| 私网 IP | `172.25.50.113` |
| 操作系统 | Ubuntu 24.04.2 LTS |
| 内核 | Linux 6.8.0-63-generic |
| CPU | 2 核 |
| 内存 | 约 894MB |
| 系统盘 | 30GB，已用约 2.5GB，剩余约 26GB |
| 创建时间 | 2026-12-07 |
| 到期时间 | 2027-01-07 |
| 密钥对名称 | `aaa` |

## 2. SSH 连接

已确认使用的本地私钥：

```text
C:\Users\联想电脑\.ssh\aliyun-aaa.pem
```

原始下载位置：

```text
F:\下载\aaa.pem
```

`F:\下载\aaa (1).pem` 内容相同；`F:\下载\aaa (2).pem` 是另一把，不使用。

连接命令：

```powershell
ssh -o IdentitiesOnly=yes -i "$HOME\.ssh\aliyun-aaa.pem" root@101.201.51.220
```

执行远程命令时建议加上：

```text
-o BatchMode=yes
-o ConnectTimeout=10
-o ConnectionAttempts=1
-o IdentitiesOnly=yes
```

不要并发反复尝试 SSH。之前连续多次连接后，服务器曾短暂在握手阶段主动断开，等待一段时间后恢复。若再次出现 `Connection closed by ... port 22`，先等待几分钟再单次重试，或通过阿里云 Workbench 登录检查 `fail2ban`、SSH 服务和安全组。

## 3. 当前系统环境

截至 2026-12-07 已部署完成：

- SSH 服务：正常，仅密钥登录
- Go：1.22.2
- PostgreSQL：16.15，仅监听本机，库名与用户均为 `pocketagent`
- Nginx：1.24，监听 80，反向代理 `/social`、`/media/`、`/app/`、`/admin`、`/healthz`
- systemd 服务：`pocketagent.service`，运行用户 `pocketagent`
- Swap：已增加 1GB
- 媒体：本机磁盘 `/srv/pocketagent/shared/media`，由 Nginx 直出
- 后端代码：已部署，公网可访问

健康检查：

```text
GET http://101.201.51.220/healthz
{"ok":true,"status":"ok","time":...}
```

统一管理后台（Go 服务内嵌 SPA，和业务接口同源同库）：

```text
http://101.201.51.220/admin/
```

首次开通需要服务器环境变量 `ADMIN_BOOTSTRAP_CODE` 中的一次性开通码，用已有账号在登录页
「首次开通后台」里提权；开通成功后该接口会返回 `BOOTSTRAP_DONE`，开通码随即失效。
旧的 `/app/social-admin.html` 已改为跳转页，保留书签兼容。

手机远程控制网页控制台（登录 App 同账号，输入手机端 6 位配对码）：

```text
http://101.201.51.220/app/remote.html
```

静态文件位于 `/srv/pocketagent/shared/app/remote.html`，依赖同目录 `js/api.js`。

社交接口：

```text
POST http://101.201.51.220/social
{"action":"ping"}
```

Android 端地址在 `app/src/main/java/com/pocketagent/app/data/social/SocialConfig.kt` 的
`ENDPOINT`，当前为 `http://101.201.51.220/social`。

## 4. 资源约束

这台机器是 2 核 1G 规格，实际可见内存约 894MB。

部署前必须注意：

1. 先增加至少 1GB swap，降低 OOM 风险。
2. 不要在服务器上执行大体积前端/Android 构建。
3. 当前媒体暂存本机磁盘；量上来后迁移到阿里云 OSS，避免挤占系统盘。
4. 不要同时运行 PostgreSQL、Redis、Docker、Node/Java 多个重服务而不做内存评估。
5. 不要在这台机器上跑本地大模型，AI 调用外部 API。

## 5. 后端目录

实际使用：

```text
/srv/pocketagent/
  releases/
    <release>/
  shared/
    env
    media/
  build/
  current -> releases/<release>
```

发布方式：编译出二进制后放入新的 `releases/<时间戳>`，切换 `current` 软链，
再 `systemctl restart pocketagent`。回滚只需把软链切回旧 release。

当前线上版本：`releases/20261212-noauction`（2026-12-12 删除拍卖/竞价：
服务端移除 `auction.list / auction.create / auction.bid`，未知 action 实测返回 `UNKNOWN_ACTION`；
Android 端同步删除拍卖模型、仓库、ViewModel、路由、发现页入口与校园拍卖页面；
网页发现页移除“校园拍卖”入口；旧 CloudBase 云函数同步清理拍卖代码，仅作历史归档。
同时包含 `releases/20261212-legal1` 的合规整改首批内容：隐私政策、用户协议与社区公约，
注册与登录记录协议版本；身份认证敏感信息单独同意，学生证照片 30 天后自动删除；
AI 回复与机器人消息标注「内容由 AI 生成」；AI 聊天与伴侣机器人危机干预；
平台 AI 网关默认只允许境内端点；校园集市违禁品类拦截；应用商店安装前校验首方签名。
真实临时账号验证危机干预返回热线后已注销。
上一版 `releases/webclient-20261212-2149`（2026-12-12 网页端登录设备判定修复：
网页端登录与注册显式上报 `client=web` 和浏览器稳定设备 ID；服务端在旧网页漏传 `client` 时按
`User-Agent` / `Referer` 兜底识别浏览器，Web 登录不再被记成手机端；登录设备管理、登录事件和
会话限额现在都按 Web 端统计。真实临时账号验证显式 Web 注册得到 `mobile=0 web=1`，
浏览器漏传 `client` 登录得到 `mobile=1 web=1`（手机注册会话 + Web 登录会话）。
上一版 `releases/club-system-20261212-212851`（2026-12-12 社团系统全量升级：
新增社团审批入社、人数上限、加入申请与批量审批；社团资料、公告、封面、标签、招新与入社方式可配置；
新增成员搜索/职称/禁言/移出、社长转让与输入社名解散；社团帖子支持置顶、精华、删除，
`posts` 新增 `essence` 列与置顶/精华索引；新增社团活动发布、报名、取消与开始前 30 分钟群内提醒；
新增社团相册与职称编辑页；`club.list` 支持分类、关键词、游标分页并批量聚合帖子数/今日帖子数；
真实接口已验证创建社团、审批入社、人数校验、活动报名、置顶/加精/删除和解散。
上一版 `releases/20261212-loginsec2-20261212-210341`（2026-12-12 多端登录与登录安全：
新增 `users.max_sessions_mobile / web / desktop / miniapp` 与 `sessions.client_type / device_id`，
手机、Web、电脑、小程序每端可分别设置 1-5 台在线设备；同一设备重新登录替换旧会话，不额外占名额；
降低上限时服务端自动清理较旧会话，保留最新会话；管理后台使用独立 `admin` 会话，不占普通 Web 名额；
Web 端登录补齐 `client=web` 与稳定设备 ID；新增 `login_events` 记录每次登录的 IP、端类型、设备、
User-Agent、成功/失败原因和风险标记；新网络登录写入站内安全提醒，10 分钟内多地登录标记 `multi_ip`，
同一 IP 10 分钟内失败过多会在密码校验前临时限流；会话限额校验在用户行锁内重读策略，避免与修改限额并发超限；
`go test ./...` 通过，临时账号实测同设备替换、超限拒绝、改上限放行、降上限踢旧会话、新网络通知后已删除。
上一版 `releases/20261212-adminsec3-201226`（2026-12-12 管理后台安全加固：
后台 API 增加同源校验，跨站 GET/POST/DELETE 均在鉴权前拒绝；
后台页面增加 CSP、禁止嵌入、Referrer-Policy，API 禁止缓存；
登录 Cookie 在 HTTPS/反代 HTTPS 下自动加 Secure，并移除登录响应里的明文 token；
CSV 导出防止 `= + - @` 开头内容触发 Excel/WPS 公式注入；
静态资源限制在嵌入目录内，缺失的静态文件不再误回落到首页；
管理员被封禁时立即清理会话并拒绝后台访问；
后台证件/媒体只允许白名单类型内联，未知扩展强制下载并以 `default-src 'none'` 沙箱返回；
新增跨站写请求、Cookie、CSV、媒体类型与静态路径安全测试，`go test ./...` 通过。
上一版 `releases/20261212-audit6`（2026-12-12 可用性、审核与性能审计：
注册按真实客户端 IP 限流，同一来源 10 分钟最多 10 次注册尝试；
Argon2id 密码哈希限制为最多 2 个并发，避免 64MB 级内存占用把 894MB 服务器拖垮；
上一版 `releases/20261212-audit5`（2026-12-12 可用性、审核与性能审计：
补齐评论频控索引，评论量增长后频控查询仍走索引；
后台处理举报后给举报人写入处理结果通知；
保留 `audit4` 的结构化消息审核、发帖与评论频控、登录防爆破、媒体上传硬限制、
广场置顶游标分页修复、集市越权修复和输入状态内存清理；
上一版 `releases/20261212-audit4`（2026-12-12 可用性、审核与性能审计：
聊天投票 / 接龙 / 清单 / 问卷等结构化消息整段纳入违规词审核，帖子卡片正文同样审核；
发帖增加 8 秒冷却与 24 小时 100 条上限，评论增加 1.2 秒冷却，登录失败 10 次锁定 10 分钟；
修复广场置顶帖在游标翻页时重复出现、挤掉正常内容的问题；
集市下架 / 删除改为先校验卖家身份，非本人不再静默返回成功；
媒体上传增加服务端真实字节上限（图片/文件 20MB、视频 80MB），不再只信任客户端上报的 size；
清理“正在输入”内存表中的过期成员，长时间运行后不再无限增长；
移除校论坛首页无真实数据时不可点击的假轮播；
后台新增审核员 / 运营 / 超管三级权限，封禁与 AI 配置仅超管可用；
同一图片并发加载合并请求，降低九宫格与快速滑动的重复下载和解码。
上一版 `releases/20261212-moderation5` 的内容审核全链路补齐：
个人资料、状态、时光胶囊、辩论、习惯、拍卖、悬赏、心愿墙、搭子、Citywalk、接龙、
专栏、食堂与菜品点评、群介绍和标签全部接入审核开关；
新增 `rejectModeration` 统一开关判断，并补充开关生效单元测试；
真实接口验证个人资料、状态、辩论的违规内容返回 `CONTENT_REJECTED`，正常内容不受影响；
社团分区搜索入口已接通，所有 Android action 均有 Go handler；
上一版 `releases/20261212-moderation3` 的功能可用性与集市审核补齐如下：
校园集市发布和编辑的标题、描述、分类、成色、校区统一接入审核开关；
机器人后台气泡不再每秒重复投递两次；远程清理任务缩进与执行顺序整理；
上一版 `releases/20261212-moderation2` 的内容审核加固与机器人解析兜底如下：
群名称、群公告、群 AI 管家配置纳入违规词审核，审核开关关闭后仍可正常保存；
`extractBubbles` 增加迭代上限，供应商返回畸形 JSON 时不再可能卡死请求；
新增内容审核规则测试、机器人流式解析终止测试，以及 Android `call("action")` 与 Go handler 全量映射测试；
真实接口验证违规群名、群公告、群管家返回 `CONTENT_REJECTED`，正常群创建不受影响，测试账号已注销；
`go test ./internal/app -count=1` 与 action 映射测试通过，`/healthz` 正常）。
上一版 `releases/20261212-clubscope4`（2026-12-12 社团学校隔离与跨校合作：
社团新增 `scope`（school/cross）与 `schoolId`；本校社团在 `club.list` 中只返回给同校用户，
跨校合作社团对所有绑定学校用户可见；`club.join`、`club.posts` 与帖子可见性均按学校校验；
`feed.delete` 允许部长及以上社团管理员删除本社团帖子；社团名称/分类/招新宣言纳入违规词审核；
客户端社团列表新增「本校社团 / 跨校合作」分区，创建社团可选择归属范围，成员与职称管理改为全屏页。
真实接口验证同校可见、外校不可见、外校可浏览跨校社团、外校不可加入本校社团、
跨校非成员可浏览合作帖，测试账号与社团数据已清理；`go test ./internal/app -count=1` 通过，`/healthz` 正常）。
补丁：`feed.list` 携带 `clubId` 时也执行学校/跨校可见性校验，修复可绕过 `club.posts`
直接拉取外校社团帖的越权入口；跨校社团保存发起学校名称用于展示。
上一版 `releases/20261212-clubscope3`（2026-12-12 跨校社团发起学校展示与社团帖子分页配套）。
上一版 `releases/20261212-clubscope2`（2026-12-12 社团学校隔离与跨校合作第二次部署）。
上一版 `releases/20261212-clubscope`（2026-12-12 社团学校隔离与跨校合作首次部署）。
上一版 `releases/20261212-roles-moderation`（2026-12-12 社团职称体系与内容审核：
新增 `035_clubs.sql` 与 `036_content_moderation.sql`；社团帖子按 `club_id` 独立归属并自动创建社团群聊；
默认社长 / 副社长 / 部长 / 干事 / 社员五级职称，社长可自定义职称名称与 20-90 等级，服务端按等级校验
成员管理权限；聊天、评论、发帖和编辑帖子在审核开启时拦截广告、诈骗、辱骂、低俗、违法和隐私违规词。
真实接口验证社长权限、成员改职、越权拒绝、自定义职称、重复等级拒绝、审核开关与放行均正常，
测试账号已注销；`go test ./internal/app -count=1` 通过，`/healthz` 正常）。
上一版 `releases/20261212-clubs1`（2026-12-12 社团基础闭环：跨校小组升级为校园社团，创建自动生成
社团群聊，加入同步进群，社团帖子不混入普通广场，支持退出社团）。
上一版 `releases/20261211-aikeyfix3`（2026-12-11 API Key 与云端路由修复：
`ai.config` 只下发供应商密钥有效的路由；补齐缺失的 `chat` 路由，迁移
`034_ai_chat_route.sql` 保证主聊天功能位至少挂一条可用模型；平台网关强制使用
服务端路由的 `max_tokens`，避免客户端本地上限绕过后台成本控制。真实接口验证
临时账号 `ai.config` 返回 1 条 chat 路由，`/ai/chat` 返回「正常」并记录 usage
`9+1`，测试账号已注销。`go test ./...` 通过，`/healthz` 正常）。
上一版 `releases/20261211-affinity4`（2026-12-11 伴侣机器人好感度：新增迁移
`033_bot_affinity.sql`，按真实聊天累积 `affinity_score`，只增不减；分为初见 / 眼熟 / 朋友 /
知己 / 心动 / 唯一六个阶段。用户消息、长消息、提问、每天第一句和每 5 句都会增加好感，单日上限 40；
好感阶段会注入机器人提示词，影响称呼、语气、主动频率和记忆，并新增 `bot.affinity` action。
`bot.list` 与 `bot.world.today` 返回好感面板，世界页和机器人列表显示分数、等级、连续天数、
今日增量和最近变化。接口实测首条消息 +7，`go test ./internal/app -count=1` 通过，`/healthz` 正常。
上一版 `releases/20261211-worldlive2`（机器人世界可由聊天动态改变：去掉「换件/下楼」这类固定词门槛，
每轮由模型判断是否输出 `worldPatch`，可以同意也可以拒绝；同意改变正在做的事时，正在进行的日程会
提前结束（或之后接着做，`resume`），插入一条临时安排，并在「今天发生的小事」里记一笔；新增
`scene_changed_at`，世界接口返回 `sceneChangedAt`，事件带 `adhoc/cut/resume/origEnd`）。
上一版 `releases/20261211-botreply5`（2026-12-11 机器人回复解析修复：模型把 `bubbles`
写成字符串数组（`["第一句","第二句"]`）时现在能正常解析并逐句发出，不再因为格式不合规而
整轮没有回复；流式解析遇到 `ifNoReply` 就停，延时补话不会被当成本轮回复立刻发出；模型自己
写的「刚看到/嗯嗯我在」这类敷衍承接先压住，同一轮后面有正事就不发，整轮只有这一句时才发。
新增 `bot_plan_parse_test.go`。`go test ./...` 通过，`/healthz` 正常。
上一版 `releases/20261211-botreply4`（2026-12-11 按要求去掉全部固定答复：删除
`fallbackReplyBubbles`、`quickAckText`、`fallbackProactive` 和 5.5 秒占位定时器；模型连续
失败时该轮不回复并记 `bot reply failed` 日志；群机器人解析不出内容时用普通文字，仍没有就不回）。
上一版 `releases/20261211-botreply3`（2026-12-11 机器人回复「宁可多等、不可乱回」：
模型没按 JSON 输出、直接写了普通文字时，把这段文字按行拆成回复原样发出，不再丢弃后补
「在的/刚看到消息/嗯嗯我在」这类固定话术；两次调用都没解析出内容时先记一条
`bot reply unparsed` 日志（含前 300 字原始输出），再补一次调用，仍失败才用兜底话术；
机器人历史上说过的敷衍承接（在的、刚看到、嗯嗯等）不再进入上下文；回复温度 0.9 降到
0.7，「你最近说过」从 6 条减到 4 条。`go test ./...` 通过，`/healthz` 正常。
上一版 `releases/20261211-botreply2`（2026-12-11 机器人回复提速与答非所问修复：
去重只和紧邻上一轮比对，模型的话即使全部被判重也原样发出，不再用「在的/刚看到/怎么啦」
这类固定话术顶替；模型明确 `skipReply` 时不再重试、不补话；回复提示词把「先回应对方
刚发来的这句话」列为第一条规则，隔很久时只允许承接一句、不许另起话题，换装规则和
`worldPatch` 字段只在对方确实提出换装/换场景时才发给模型；气泡投递从 2 秒一拍改为
1 秒一拍，同一轮气泡间隔从 900ms 降到 450ms，主动消息扫描与清理仍为 2 秒一次。
配套的 App 聊天页轮询 3 秒改 1.5 秒、发消息后 8 秒内和对方消息陆续到达时 0.5 秒一次，
均已写入代码，尚未打包发布）。
上一版 `releases/20261211-usagefix`（2026-12-11 AI 用量记账修复：伴侣机器人
回复、群机器人回复、主动消息和世界状态改写原来由服务端直连模型，完全绕过网关记账，
导致 `ai_call_logs` / `ai_usage_daily` 长时间为 0。现在所有 bot LLM 调用统一按
`bot_reply` 记录，流式请求打开 `include_usage`，优先使用供应商返回的精确 token，
缺失时按文本估算并标 `estimated=true`；同时 `recordAiUsage` 改为脱离请求生命周期的
独立 5 秒上下文，端上收到 `[DONE]` 后断开连接也不会再把记账写成 context canceled。
实测机器人一句话回复后明细与当日聚合立即增加，真实用户的历史机器人回复也已开始入库）。
上一版 `releases/20261211-aidefault`（2026-12-11 AI 默认网关：
`ai_providers` 新增 TeleAI（base_url `https://api-maas.teleai.com.cn/v1`，密钥复用
`BOT_LLM_API_KEY`，不落在代码/文档里）；`ai_models` 新增 `Xing4.1-Preview`；
`ai_routes` 为 chat / bot_reply / title / summary / translate / memory / mini_app /
moderation / image_prompt / other 各挂一条 priority 0 路由，App 的 `ai.config` 会自动切到
平台网关。网关对 TeleAI/Xing 模型自动补 `enable_thinking=false`，实测非流式一句话回复
从 42 秒降到 0.9 秒。
上一版 `releases/20261211-market-orders2`（2026-12-11 集市交易端上闭环：
新增 `031_market_post_orders.sql`，`market_items` 增加 `post_id`；帖子内商品点「记录交易」
时服务端生成隐藏商品影子记录并复用 `market_orders`，买卖双方可在 App「我的交易」确认完成、
取消或申诉；确认/取消/后台处理都会同步帖子商品在售状态；交易强制同校，跨校返回
`OTHER_SCHOOL`。
`go test ./...` 通过，`/healthz` 正常，`market.order.list` 未登录返回 `NOT_LOGGED_IN`，
生产库 `market_items.post_id` 已存在；真实接口回归了同校创建、列表与取消，跨校创建被拒绝，
测试账号与商品已清理）。

上一版 `releases/20261211-admin-canteen-market3`（2026-12-11 后台食堂与集市治理：
新增 `029_canteen_market_admin.sql`，`canteens` 增加营业时间与公告，新增 `canteen_floors`
楼层表；后台支持食堂新增/编辑/停用、楼层新增/编辑/停用、营业时间 `HH:MM` 归一化；
新增 `market_orders` 交易记录表与 `market.order.create / list / update`，支持买家发起交易、
双方确认/取消/申诉，后台交易与申诉页支持退款、判定完成、取消。
`go test ./internal/app` 通过，`/healthz` 正常，真实接口回归了食堂/楼层 CRUD、时间归一化、
交易创建、申诉、取消和后台退款，测试账号与数据已清理）。

上一版 `releases/20261211-admin-batch`（2026-12-11 后台批量审核：新增
`POST /admin/api/posts/batch` 与 `POST /admin/api/comments/batch`，支持多选通过、驳回、
下架、恢复、置顶和加精；评论批量操作在同一事务内重算受影响帖子的评论数。
`go test ./internal/app` 通过，`/healthz` 正常，未登录访问两个批量接口均返回
`NOT_LOGGED_IN`）。

上一版 `releases/20261211-admin-export`（2026-12-11 后台 CSV 导出：新增
`GET /admin/api/export/{users|posts|reports}`，沿用后台 cookie/Bearer 鉴权，单次最多
5000 行，输出带 BOM 的 UTF-8 CSV；后台用户、内容、举报三页各加「导出 CSV」按钮，
导出会带上当前搜索词与筛选条件。`go build ./cmd/api` 通过，`/healthz` 正常，
未登录访问导出接口返回 `NOT_LOGGED_IN`，线上 `app.js` 已包含导出入口）。

上一版 `releases/20261211-authfix`（2026-12-11 安全修复：移除
`auth.resetPassword` 的 action 注册，未登录/普通用户不能再绕过旧密码重置任意账号；
线上调用已返回 `UNKNOWN_ACTION`。`go test ./internal/app` 通过，`/healthz` 正常）。

上一版 `releases/20261211-share-aiops`（2026-12-11 AI 运营与转发计数：后台
`ai/overview` 新增「今日某功能 token 超过近 6 日均值 3 倍」异常检测；`ai/budgets`
返回 `usedTokens / usedCost / ratio / alert / exceeded`，支持 day/week/month/total 与
用户范围；后台新增「用量异常」面板和预算「已用 / 状态」列。沿用 `028_post_share_count.sql`
与 `posts.share_count`，帖子卡片、详情和推荐/最热排序统一使用真实转发数；
`chat.send` 发送 `post_card` 时递增并返回最新计数。后端 `go test ./internal/app` 通过，
生产 `/healthz` 正常）。

上一版 `releases/20261211-share-count`（2026-12-11 广场转发计数：新增
`028_post_share_count.sql` 与 `posts.share_count`，帖子卡片、详情和推荐/最热排序统一使用真实
转发数；`chat.send` 发送 `post_card` 时递增并返回最新计数。后端 `go test ./internal/app` 通过，
迁移已在生产执行，临时双账号实测 `ackShareCount=1 / detailShareCount=1` 后已清理）。

上一版 `releases/20261211-profile-cover`（2026-12-11 个人主页封面账号级同步：新增
`users.cover_url` 字段与 `027_profile_cover.sql` 迁移，`auth.update` 接受 `coverUrl`，`auth.me`
与 `user.profile` 返回封面，聊天对方资料同步携带；Android 端封面上传成功后写回账号，换机可恢复。
后端 `go test ./internal/app` 通过，迁移已在生产执行，封面写入与读取已用临时账号验证并清理）。

上一版 `releases/20261210-profilefresh`（2026-12-10 个人主页资料刷新：新增 `user.profile`
action，进入他人主页时重新拉取公开资料，修复头像/昵称停留在列表快照的问题。后端
`go test ./internal/app` 通过，生产环境 `user.profile` 已注册并返回 `NOT_LOGGED_IN` 验证通过）。

上一版 `releases/20261210-aigateway`（2026-12-10 AI 统一网关上线：新增 `ai_providers /
ai_models / ai_routes / ai_call_logs / ai_usage_daily / ai_budgets` 表与 `POST /ai/chat` 流式
转发入口，按功能位路由、按 token 计量并按当时单价落费用；新增 `ai.config / ai.usage / ai.report`
action 与后台 AI 配置接口；Nginx 增加 `/ai/` 反向代理并关闭缓冲以支持 SSE。后端 `go test ./...`
通过，`ai.config` 与 `/ai/chat` 已在生产验证注册成功）。

上一版 `releases/20261210-admin`（2026-12-10 统一管理后台：Go 服务内嵌 SPA 挂载到
`/admin/`，Nginx 增加 `/admin` 反向代理；九个栏目覆盖概览、用户、内容、举报、认证、学校、
食堂、集市、系统；新增一次性 `ADMIN_BOOTSTRAP_CODE` 开通流程；认证证件改为后台鉴权读取
`/admin/api/media/{id}`；帖子支持通过 / 驳回 / 下架 / 恢复 / 置顶 / 加精并记录审核原因；
举报处理可同时下架帖子、评论、菜品或关闭群聊公开收录；所有写操作写入 `admin_audit_logs`。
后端 `go test ./...` 通过，生产接口已用临时管理员账号回归并清理测试数据）。

上一版 `releases/20261210-profileui`（2026-12-10 测试期认证开关 + 个人主页样式：新增
`IDENTITY_REQUIRED` 环境变量，默认关闭，发帖 / 评论 / 发布商品不再强制身份认证；发现页
「资料页演示」替换为真实个人主页入口；聊天头像进入的个人主页支持「经典 / 展开封面」两种样式，
展开封面主页补齐动态、资料、AI 破冰、匿名提问与关系操作；「我的」页保持原 AURA 经典主页不变。
Go 单测通过，线上发布无需认证即可发帖，服务 `active`）。

上一版 `releases/20261210-groupsettings`（2026-12-10 群聊设置与举报：修复聊天点击对方头像
自动弹出删除好友弹窗、无法取消或返回的问题；删除好友改为真正执行；群聊设置页重做为微信式分组卡片
（群信息、群应用中心、聊天会话、群管理、删除记录/退出/举报）；群聊右上角直接进入群聊设置；
`report.submit` 新增 `targetType=group`，管理端下架时关闭群聊公开收录）。

上一版 `releases/20261210-commentlikes`（2026-12-10 评论点赞：新增 `comment_likes` 表与
`feed.commentLike` 动作，评论返回 `likeCount / liked`；评论详情页按参考样式重排，支持按赞数/时间排序、
嵌套回复与评论点赞）。

上一版 `releases/20261210-friendsfix3`（2026-12-10 修复身份认证字段 `identity_status /
identity_verified` 加入 `profileColumns` 后，好友列表、好友申请、好友推荐、评论作者、群成员、
单聊对方资料 6 处手写 Scan 未同步，导致 `friend.suggestions` 等接口返回 500 /「服务暂时不可用」；
新增 `profileScanDest` 统一绑定 `profileColumns`，并由 `profileColumnList` 单一列定义生成；
新增 `TestProfileScanDestMatchesColumns` 单测，后续资料字段扩展不会再出现列数漂移。
真实验证：`friend.suggestions`、`friend.list`、`feed.comments`、`chat.list` 均返回 `ok=true`）。

上一版 `releases/20261210-identity`（2026-12-10 身份认证：新增 `identity_verifications` 表与
`identity.status / identity.submit / admin.identityList / admin.identityResolve`；
未认证用户发帖、评论、集市发布返回 `NEED_IDENTITY`；证件照片使用私密媒体与签名地址；
审核通过后写入 `identity_verified / school_verified`，并同步院系）。

上一版 `releases/20261210-public-square`（2026-12-10 广场拆分为本校 / 公共两个独立内容池：
新增 `posts.visibility` 迁移，`feed.list` 支持 `scope=school|public`，公共池不聚合各校帖子；
公共帖禁止挂商品；帖子详情、评论、点赞、收藏、私聊按可见性校验；`posts` 返回 `schoolId/schoolName`）。

上一版 `releases/20261210-scanfix`（2026-12-10 修复 `friend.suggestions`、
`feed.comments`、好友申请/好友列表、群成员、单聊对方资料等手写 Scan 未同步学校字段，
导致 `number of field descriptions must equal number of destinations` 并返回 500 /
「服务暂时不可用」）。

上一版 `releases/20261209-school3`（2026-12-09 学校实体与本校内容范围：
新增 `schools / school_requests / school_verify_codes`，用户绑定学校、校园邮箱认证、
学校申请审核、集市与广场按 `school_id` 过滤；商品学校由服务端写入，旧商品不随卖家换校迁移）。
上一版 `releases/20261209-school2`（学校绑定市场首版 + 商品学校名按商品自身 `school_id` 解析）。
上一版 `releases/20261209-2035-square-anon`（2026-12-09 广场发布配套：
`feed.list` 新增 `onlyAnonymous` 过滤，匿名分类分页完整）。
上一版 `releases/20261209-1940-remote`（2026-12-09 手机远程控制：
新增 `remote.*` 接口、`remote_devices / remote_pair_codes / remote_sessions / remote_commands`
四张表，并部署网页控制台 `app/remote.html`）。
上一版 `releases/20261209-1510-bot-render`（2026-12-09 机器人聊天渲染修复：
连续气泡合并、形象快照落库、长文本按句拆分、机器人已读回执、富文本引用与皮肤统一）。
上一版 `releases/20261209-1358-me-page`（2026-12-09「我的」页重构：
`feed.liked`、草稿箱、主页访客、多账号切换；服务端四项接口已用双账号真实回归）。
上一版 `releases/20261209-1340-botflow`（2026-12-09 机器人聊天链路修复：
单聊统一服务端引擎、群聊分身型支持 @ 回复、主动消息遵守作息/限额、工具默认只读）。
上一版 `20261209-0935-companion-state`（星灵伙伴全站共同培养：公共等级/外观/贡献榜/升级播报，
资料修改冷独立于贡献时间）。更早 `20261208-2332-file-bundle-live-scan`
（2026-12-08 多文件合集、实时扫码；服务端 `fileBundle` 落库与私密媒体标记）。上一版 `20261208-2309-social-miniapp-mime`
（2026-12-08 聊天小程序卡片、
消息 MIME 透传、小程序面板长按管理与展开动效、扫码全屏取景页）。上一版 `20261208-2230-media-preview`
（2026-12-08 文件预览与媒体元信息：
`media.url` 返回 `mime/ext/size`，文件超限文案区分图片/文件，`chat.message` 与 `editedAt`
增量同步已生效）。上一版 `20261208-1927-qa` 为 QA 修复：`notify.read` 支持单条已读、
删除评论按实际条数回写 `comment_count`。上一版 `20261208-1715-media-sign` 为媒体私密化 + 增量同步：
私聊图片/视频/语音/文件在发送后标记为 private，`media.url` 返回带 `exp`/`sig` 的 7 天滚动签名链接，
`/media/*` 校验 HMAC 且只缓存私密标记，未签名或篡改签名返回 403；头像、广场图仍为公开直链。
`sync` 支持 `since`/`convCursor`/`convIncremental`/`convIds`，只返回有变化的会话并按 id 合并；
未读总数改为全量口径；`/media/*` 仍保持 Content-Type 白名单、`nosniff` 与 HTML/SVG 强制下载。
上一版 `20261208-1707-mediatype` 保留用于回滚。

App 更新分发目录：`/srv/pocketagent/shared/app/`

```text
latest.json                 版本清单
PocketAgent-latest.apk      当前最新安装包
PocketAgent-1.1.165.apk     当前版本留档（登录页记住账号密码、Keystore 加密保存、多账号一键登录）
PocketAgent-1.1.164.apk     上一版本留档（社团系统全量升级：审批入社、人数上限、成员/职称/禁言、置顶/精华、活动与相册）
PocketAgent-1.1.163.apk     上一版本留档（多端登录设备上限、登录 IP 安全检测与失败限流）
PocketAgent-1.1.159.apk     上一版本留档（食堂“添加食堂”改为独立页面）
PocketAgent-1.1.158.apk     上一版本留档（聊天“+”表单弹窗溢出、按钮换行与标签栏自适应）
PocketAgent-1.1.157.apk     上一版本留档（聊天拍摄闪退、附件入口异常兜底、位置权限引导）
PocketAgent-1.1.156.apk     上一版本留档（注册限流、密码哈希并发上限、图片下载硬上限）
PocketAgent-1.1.155.apk     上一版本留档（多端未读校准、举报结果通知、评论频控索引）
PocketAgent-1.1.152.apk     上一版本留档（全链路内容审核、社团搜索接通、审核开关测试）
PocketAgent-1.1.151.apk     上一版本留档（页面不可见停止后台轮询、在线绿点、空回调修复、集市审核）
PocketAgent-1.1.148.apk     上一版本留档（社团帖子加载更多、跨校社团来源学校、clubId 越权修复）
PocketAgent-1.1.147.apk     上一版本留档（社团按学校隔离、跨校合作交流、社团管理员删帖）
PocketAgent-1.1.146.apk     上一版本留档（校园社团、职称权限体系、内容审核）
PocketAgent-1.1.145.apk     上一版本留档（广场滚动重组、邻页请求门控、图片图层与解码优化）
PocketAgent-1.1.144.apk     上一版本留档（帖子图片缩略图解码、尺寸化内存缓存）
PocketAgent-1.1.143.apk     上一版本留档（应用商店与云端安装包）
PocketAgent-1.1.142.apk     上一版本留档（广场横滑优化、帖子视频仅展示封面）
PocketAgent-1.1.141.apk     上一版本留档（通讯录合并到消息页，顶部消息 / 通讯录切换）
PocketAgent-1.1.140.apk     上一版本留档（广场横滑卡顿与页面重复自动刷新修复）
PocketAgent-1.1.139.apk     上一版本留档（左侧侧栏展开后点击修复）
PocketAgent-1.1.138.apk     上一版本留档（广场新增跨校小组横滑页、顶部 tab 指示条偏移修复）
PocketAgent-1.1.136.apk     上一版本留档（公共广场回到 5 页滑动窗口、侧栏把手显隐设置、手势冲突修复）
PocketAgent-1.1.135.apk     上一版本留档（AI 记忆改为完整页面，拆分对话记忆 / 主记忆 / 机器人记忆入口）
PocketAgent-1.1.134.apk     上一版本留档（修复 STRATA / Compact 长对话上下文溢出与上游 400 上下文超限识别）
PocketAgent-1.1.133.apk     上一版本留档（重新打包发布，汇总 API Key 与云端默认 AI 修复）
PocketAgent-1.1.132.apk     上一版本留档（API Key 与云端默认路由逻辑修复）
PocketAgent-1.1.131.apk     上一版本留档（主页侧栏按钮显示开关、聊天页 AI 记忆入口恢复）
PocketAgent-1.1.130.apk     上一版本留档（伴侣机器人好感度：聊天顶栏徽章、世界页好感卡片、机器人列表进度）
PocketAgent-1.1.129.apk     上一版本留档（伴侣机器人好感度：世界页好感卡片、机器人列表进度）
PocketAgent-1.1.128.apk     上一版本留档（帖子详情页元素整体缩小：头像、标题、正文、标签、操作栏、评论区与底部输入框）
PocketAgent-1.1.127.apk     上一版本留档（重新打包发布，包含聊天输入栏字号、垂直居中与快捷短语条压缩）
PocketAgent-1.1.126.apk     上一版本留档（聊天输入栏提示文字缩小、两侧按钮纵向居中、快捷短语条压缩）
PocketAgent-1.1.125.apk     上一版本留档（消息头像对齐、公共广场并入滑动窗口、云端默认 AI 网关）
PocketAgent-1.1.123.apk     上一版本留档（全屏对话框与图片预览安全区修复、更新主动通知、关于页更新历史）
PocketAgent-1.1.122.apk     同日中间版本（仅修全屏对话框安全区，已被 1.1.123 取代）
PocketAgent-1.1.121.apk     当前版本留档（帖子商品记录交易、我的交易、确认完成/取消/申诉、后台食堂与楼层管理）
PocketAgent-1.1.120.apk     上一版本留档（顶栏/聊天横向安全区、大字号顶栏、后台食堂与楼层管理、集市交易申诉处理）
PocketAgent-1.1.119.apk     上一版本留档（顶栏/聊天横向安全区、大字号顶栏、后台食堂与楼层管理、集市交易申诉处理）
PocketAgent-1.1.118.apk     上一版本留档（后台内容/评论批量审核、旧内置 API Key 迁移只清共享 Key、ASR 补记 token 用量）
PocketAgent-1.1.117.apk     上一版本留档（移除 APK 内置通用 API Key、聊天本地搜索后台线程、录音上滑取消、连续气泡间距、评论独立审核）
PocketAgent-1.1.114.apk     更早版本留档（录音计时与 60 秒上限、文件失效提示、定位高亮主题化、发送状态 11sp）
PocketAgent-1.1.113.apk     上一版本留档（翻译失败重试、表情退格、输入 2000 字上限、小程序失效提示、消息 contentType、出价卡语义色）
PocketAgent-1.1.112.apk     更早版本留档（聊天三态、token Keystore 加密、冷启动主题背景、可访问性补齐、无效路由清理）
PocketAgent-1.1.108.apk     更早版本留档（假主题入口/假群功能清理、小程序安全区、Muse 状态栏、商品行深色修复、FAB 遮挡修复、移除越权重置密码）
PocketAgent-1.1.107.apk     更早版本留档（假主题入口/假群功能清理、小程序安全区、Muse 状态栏、商品行深色修复、移除越权重置密码）
PocketAgent-1.1.106.apk     更早版本留档（AI 直连用量补记、用量页 7 天趋势与调用明细、后台异常检测与预算告警）
PocketAgent-1.1.105.apk     更早版本留档（广场真实转发计数、用量页平台趋势与调用明细、封面跨设备同步）
PocketAgent-1.1.104.apk     上一版本留档（个人主页封面账号级同步、聊天历史增量合并修复、恢复完整聊天记录入口）
PocketAgent-1.1.103.apk     更早版本留档（广场纯视频帖时长角标、用量页平台用量卡、IM 热区与深色选中态修复）
PocketAgent-1.1.102.apk     更早版本留档（用量页平台用量卡、IM 深色选中态与热区、聊天多选返回）
PocketAgent-1.1.101.apk     更早版本留档（端上接入 AI 统一网关，按功能位路由并在未配置时回退自带密钥）
PocketAgent-1.1.100.apk     更早版本留档（修复个人主页展开封面后滚动卡住；AI 网关上线；修复发帖/设置闪退）
PocketAgent-1.1.99.apk      上一版本留档（广场页禁止打开左侧栏：关闭整页右滑开栏并隐藏边缘拖拽带/把手，进入广场自动收起侧栏）
PocketAgent-1.1.98.apk      当前版本留档（修复从 Muse 退出时左侧抽屉一闪：Muse 模式不再挂载抽屉内容）
PocketAgent-1.1.97.apk      当前版本留档（Muse 入口改为真实 AI 完整对话；融合 Muse 浅色悬浮头部，移除左右侧滑栏，新增底部对话记录面板）
PocketAgent-1.1.96.apk      当前版本留档（修复发帖页 / 设置页 ART VerifyError 闪退；发帖页状态收敛到状态类并拆分组合方法）
PocketAgent-1.1.95.apk      上一版本留档（移除 QQ 式界面、QQ 皮肤和设置入口；聊天与顶栏统一保留 AURA 样式；清理 QQ 气泡、时间标签和残留引用）
PocketAgent-1.1.94.apk      上一版本留档（广场顶部「食堂美食」提升为一级分区；食堂首页/详情/菜品/加菜全部接入横向滑动分页；动态分类条移除重复入口）
PocketAgent-1.1.93.apk      上一版本留档（展开封面个人主页整页统一滚动；封面、标题、按钮、简介与动态一起滚；顶部下拉展开、上滑收起）
PocketAgent-1.1.92.apk      上一版本留档（个人主页样式切换只作用于聊天头像/作者头像入口；经典与展开封面主页底部可直接互切；「我的」页保持原样）
PocketAgent-1.1.91.apk      更早版本留档（修正 1.1.90 误把「我的」页作为切换对象；聊天头像个人主页支持经典 / 展开封面切换）
PocketAgent-1.1.90.apk      更早版本留档（测试期关闭身份认证强制；发现页个人主页入口；展开封面主页补全内容；误把「我的」页接入样式切换）
PocketAgent-1.1.89.apk      上一版本留档（修复删除好友自动弹窗；群聊设置微信式分组卡片；群聊举报）
PocketAgent-1.1.88.apk      上一版本留档（帖子详情页按参考样式重排；评论按赞数/时间排序、嵌套回复与评论点赞）
PocketAgent-1.1.87.apk      上一版本留档（还原广场主页导航为原 AURA 动态/精选/发现样式；撤销误改的学校论坛式频道栏）
PocketAgent-1.1.86.apk      误改后撤回版本留档（曾把广场主页导航改成学校论坛式 44dp 三等分频道栏，已被 1.1.87 还原）
PocketAgent-1.1.85.apk      上一版本留档（学校论坛主页 + 圈子广场：折叠头图/吸顶频道/快捷入口/校园快讯/Banner/热门帖子；我的圈子/分类/推荐/热榜；两页 5 态；发现页新入口）
PocketAgent-1.1.84.apk      更早版本留档（身份认证：实名信息 + 学生证照片审核；未认证禁止发帖/评论/集市发布；后台认证审核）
PocketAgent-1.1.83.apk      上一版本留档（修复精选页浅色模式仍显示深色底；精选配色跟随主题）
PocketAgent-1.1.82.apk      上一版本留档（广场拆分本校 / 公共两个独立内容池；公共广场不支持商品）
PocketAgent-1.1.81.apk      上一版本留档（广场默认本校 + 本校/所有学校切换）
  PocketAgent-1.1.80.apk      上一版本留档（社交 UI 拆分、24 个 Compose Preview、封面页编译修复）
  PocketAgent-1.1.79.apk      上一版本留档（广场精选卡片宽度、间距与方形图片/视频封面调整）
  PocketAgent-1.1.78.apk      上一版本留档（重新打包发布当前最新广场卡片改动）
  PocketAgent-1.1.77.apk      更早版本留档（广场精选双列卡片加宽、间距收紧，图文/视频封面统一方形小圆角）
  PocketAgent-1.1.76.apk      更早版本留档（修复我的页顶栏图标、封面云端上传与内存释放、精选合并视图、下拉刷新/小程序面板修复）
  PocketAgent-1.1.74.apk      更早版本留档（精选合并双视图、下拉刷新/小程序面板修复）
  PocketAgent-1.1.73.apk      更早版本留档（学校绑定、按校过滤、校园认证、学校申请审核）
  PocketAgent-1.1.72.apk      上一版本留档（广场三类卡片仿图改版）
  PocketAgent-1.1.53.apk      更早版本留档（机器人气泡合并、形象快照、长文本拆分、已读修复）
  PocketAgent-1.1.52.apk      当前版本留档（抖音式「我的」页、喜欢/草稿箱/访客/多账号）
  PocketAgent-1.1.51.apk      上一版本留档（恢复 QQ 式新界面入口；机器人回复链与 AI 失败恢复）
  PocketAgent-1.1.50.apk      上一版本留档（机器人 1:1/群聊回复链、主动消息限额、AI 取消与失败恢复）
  PocketAgent-1.1.49.apk      更早版本留档（设置/我的页分组重构、二级设置页、注销账号独立）
  PocketAgent-1.1.46.apk      更早版本留档（消息页组件迁移、微信式状态页、状态入口移至「我」页）
PocketAgent-1.1.45.apk      上一版本留档（冷调霜蓝背景、全屏沉浸式状态栏、图片选择器底部按钮修复）
PocketAgent-1.1.42.apk      上一线上版本留档（聊天图片预览签名取址、多图滑动、登录页平板宽度）
PocketAgent-1.1.41.apk      更早版本留档（发现页收敛、广场相关玩法与匿名频道、通讯录认识新朋友）
PocketAgent-1.1.40.apk      更早版本留档（图片预览边到边、系统栏安全区、暗色玻璃胶囊）
PocketAgent-1.1.35.apk      更早版本留档（多文件合集气泡、CameraX 实时扫码）
PocketAgent-1.1.34.apk      当前版本留档（聊天小程序卡片、MIME、断点续传、扫码全屏取景页）
PocketAgent-1.1.28.apk      当前版本留档（通讯录密度/A-Z 索引、聊天工具箱收敛、我的页分组与状态入口、动效二轮修复）
PocketAgent-1.1.27.apk      上一版本留档（通讯录密度/A-Z 索引、聊天工具箱收敛、状态横条固定、我的页分组、动效 P0 修复）
PocketAgent-1.1.26.apk      上一版本留档（通讯录密度/A-Z 索引、聊天工具箱收敛、状态横条固定、我的页分组、动效 P0 修复）
PocketAgent-1.1.25.apk      上一版本留档（广场分类+排序合并、通讯录搜人、会话连续列表、48dp 命中区、更新检查真实化）
PocketAgent-1.1.24.apk      当前版本留档（UI 审查：AURA 广场搜索+排序、通讯录单入口、卡片密度、切 tab 保活、副标题状态化）
PocketAgent-1.1.23.apk      当前版本留档（QA 缺陷单 D-01~D-09 全部修复：通知已读时机、评论计数/排序/触底加载、广场单一数据源、删除二次确认）
PocketAgent-1.1.22.apk      当前版本留档（24 处表单弹窗统一高度上限+滚动、二级页平板限宽、帖子媒体按屏高收敛、AURA 角标字体自适应）
PocketAgent-1.1.21.apk      当前版本留档（消息通知：前台只静默当前会话、20s 轮询、新通知渠道 v2、测试通知入口；顶栏/徽章/表单布局约束）
PocketAgent-1.1.20.apk      当前版本留档（仅保留 AURA：删除标准四栏 UI 与旧底栏、4 Tab、通讯录标题、广场“功能”分区、删除撤销）
PocketAgent-1.1.18.apk      当前版本留档（4 Tab、导航栈持久化、平板双栏保活、动效状态化、上传/删除反馈）
PocketAgent-1.1.17.apk      上一版本留档（私聊媒体签名 URL + 聊天/广场代码拆分 + 主题色统一）
PocketAgent-1.1.16.apk      上一版本留档（会话增量同步 + 会话列表历史消息搜索）
PocketAgent-1.1.15.apk      更早版本留档（社交 P0 修复、隐私与媒体安全、通讯录/广场刷新、列表举报）
PocketAgent-1.1.14.apk      更早版本留档
PocketAgent-1.1.12.apk      当前版本留档（关系/共同记忆/世界动态 + 群聊机器人）
PocketAgent-1.1.11.apk      上一版本留档
PocketAgent-1.1.10.apk      更早版本留档
PocketAgent-1.1.9.apk       对应版本留档（官方角色库 + 领养/释放）
PocketAgent-1.1.8.apk       对应版本留档（世界身份 + 聊天内改世界）
PocketAgent-1.1.6.apk       上一版本留档
PocketAgent-1.1.7.apk       对应版本留档
```

Android 每次启动请求 `http://101.201.51.220/app/latest.json`；发现 `versionCode` 更高时
弹出不可通过返回键/点击外部关闭的更新弹窗，用户点“立即更新”后下载并通过系统安装器安装。
发布新版本时覆盖 `PocketAgent-latest.apk`，并同步修改 `latest.json` 的 `versionCode`、
`versionName`、`size`、`sha256` 和更新说明。

环境变量：`/srv/pocketagent/shared/env`（`600`，不要读取或输出内容）。

## 6. 技术栈状态

已从零重做并上线，不再迁移旧 CloudBase 后端数据：

- 语言：Go
- 数据库：PostgreSQL
- 媒体存储：本机磁盘（后续可切 OSS）
- 反向代理：Nginx
- 进程管理：systemd
- 架构：单机模块化单体，不使用微服务
- 对外接口：保留现有 `/social` action 协议，Android 端无需改调用方式
- 旧 CloudBase 云函数和旧数据：不迁移、不双写、不兼容
- 新数据库从空库开始，迁移脚本位于 `server/internal/db/migrations/`

后端源码：

```text
server/
  cmd/api/main.go
  internal/app/       action 分发与业务逻辑
  internal/db/        迁移与连接
```

已上线的迁移：`001_init.sql`、`002_features.sql`、`003_ai_and_jobs.sql`、`004_bots.sql`、`005_bot_proactive.sql`。
`006_bot_engine.sql`、`007_bot_thread_schedule.sql`、`008_bot_human.sql`（伴侣引擎与拟人节奏字段）。
`009_bot_world.sql`（机器人世界档案、每日快照与短期事实账本）、
`016_message_mime.sql`（消息 MIME 透传）、
`017_shared_companion.sql`（全站公共伙伴、贡献流水、升级播报）、
`018_companion_profile_cooldown.sql`（公共资料修改冷却独立字段）、
`023_identity_verification.sql`（身份认证记录、同一账号单条待审、同学号唯一认证）。

## 6.1 伴侣引擎（2026-12-08）

- 迁移 `006/007` 为 `bot_threads` 补齐 `unanswered_count`、`next_proactive_at` 等节奏字段。
- 新增 `server/internal/app/bot_engine.go`：服务端负责「什么时候开口」和「说什么」。
- 用户给陪伴型机器人发消息后，服务端一次思考生成一组气泡；同一轮回复的气泡连续投递，
  不再使用 15~180 秒的延时阵次，避免一条回复被拆成相隔几十秒的两段。
- 模型仍可输出多阵次 `beats` 兼容旧格式，但服务端会忽略 `afterSec`，只按到达顺序连续发送；
  同一轮内相同文本和重复的“刚看到”类承接语会自动去重。
- 新版本关闭模型慢思考（`enable_thinking:false`），实测首条约 0.8~1 秒出现；
  若模型 5.5 秒仍未产出，会先发一句自然承接，避免用户干等。
- 支持 `verbosity`：`terse` 3 条、`normal` 6 条、`chatty` 10 条上限。
- 会话阶段按时间差分为活跃（<2 分钟）、降温（<30 分钟）、沉寂（<24 小时）、休眠；
  提示词会把阶段、上次聊天间隔、主记忆和最近聊天一起交给模型。
- 机器人问出问题但用户长时间未回时，`deliverBotChases` 会自然轻追一次；
  用户回复会取消待投递轻追，同一问题不重复追问，安静时段会推迟而不是丢弃。
- 主动消息由 2 秒一轮的后台任务触发：按 `proactivity`（low/normal/high）、
  `dailyLimit`、作息时间、最近聊天间隔决定是否开口；连续聊天中不会插话。
- 新增 action `bot.proactive.nudge`：手动让机器人立刻说一句，生成也在服务端。
- 模型调用使用环境变量：`BOT_LLM_BASE_URL`、`BOT_LLM_API_KEY`、`BOT_LLM_MODEL`，
  写在 `/srv/pocketagent/shared/env`（600，不要输出内容）。未配置或调用失败时自动降级为本地文案。
- 旧版 `bot.proactive.schedule/cancel` 保留兼容，但 Android 1.1.4 起不再由客户端预生成主动消息。
- Android 1.1.5 起增加 `SocialGuardService` 前台消息守护；1.1.6 改为 `remoteMessaging`
  类型，避免 Android 15 的 dataSync 6 小时限制。App 退到后台时每 45 秒拉一次 `sync`，
  新消息用本地通知提醒；前台可见时拉长到 2 分钟并跳过通知，避免重复。
- Android 1.1.6 起在首次启动申请 `POST_NOTIFICATIONS`，并增加 `REQUEST_INSTALL_PACKAGES`。

自建机器人（2026-12-08 上线）：

- 迁移 `004_bots.sql` 新增 `bots` 表（机器人配置），机器人本身在 `users` 里有一条真实账号，
  id 前缀 `u_bot_`，所以它在会话里发的消息和普通用户一样落库。
- 旧版 action `bot.create` 已停用；`bot.list`、`bot.update`、`bot.delete` 保留兼容，
  `bot.delete` 语义已改为释放回角色库。
- `ai.post` 新增可选字段 `botId`：传了就以该机器人的身份发言（校验归属和启用状态），不传仍是内置小助手。
- 推理仍在 Android 端跑，服务端只负责落库，不消耗服务器内存。
- 机器人账号不会出现在 `user.search` 的结果里。

机器人主动消息与独立记忆（2026-12-08 上线）：

- 迁移 `005_bot_proactive.sql` 扩展 `bots` 字段，并新增 `bot_memories`、`bot_threads`。
- 新增 action：`bot.memory.list`、`bot.memory.upsert`、`bot.memory.delete`、
  `bot.companion.open`、`bot.proactive.schedule`、`bot.proactive.cancel`。
- 主动消息由 Android 端生成，服务端按 `deliverAt` 定时投递；投递前 20 秒写入“正在输入”状态。
- 作息时间按北京时间纠偏，主动消息每日上限同时计算已投递和待投递数量。
- `tests` 与真实接口冒烟测试已通过：创建机器人、打开陪伴会话、写入/读取独立记忆、
  排程 2 条主动消息、取消排程、删除测试账号均正常，测试数据已清理。
- 创建陪伴型机器人时会自动创建 1:1 会话，`bot.list` 也会为升级前已有的陪伴型机器人补建会话，
  保证它们直接出现在消息列表里。真实接口验证 `chat.list` 能立即返回机器人会话。

本地修改后端后的部署命令（在仓库根目录执行）：

```bash
tar -czf /tmp/server.tar.gz server
scp -i ~/.ssh/aliyun-aaa.pem /tmp/server.tar.gz root@101.201.51.220:/tmp/server.tar.gz
ssh -i ~/.ssh/aliyun-aaa.pem root@101.201.51.220 \
  "cd /srv/pocketagent/build && rm -rf server && tar xzf /tmp/server.tar.gz && \
   cd server && GOPROXY=https://goproxy.cn,direct go mod tidy && \
   GOPROXY=https://goproxy.cn,direct go test ./... && \
   GOPROXY=https://goproxy.cn,direct go build -o /tmp/pocketagent-server ./cmd/api"
```

编译通过后再创建新 release 并重启服务。

第一版 PostgreSQL 如果与 Go 服务同机部署，需要控制内存参数；如果预算允许，优先把 PostgreSQL 放到阿里云 RDS，应用服务器只跑 Go 服务。

## 6.2 伴侣机器人“平行世界”（2026-12-08）

机器人不再只靠一段 persona 现编，而是有一份持续存在的世界状态：

- 稳定档案 `bots.world_profile`：从 persona 解析职业类型、年龄、城市、学校/公司、专业/职位、
  住处、身高、外形、穿衣风格、手表/眼镜习惯、性格标签和兴趣。
- 每日快照 `bot_world_days`：天气、温度、今日穿搭、随身物品、心情、精力、时间线、当天小事件。
  由 `botId + 日期` 确定性生成，同一天内不会变；不额外调用模型。
- 短期事实 `bot_world_facts`：模型在回复 JSON 里通过 `worldFacts` 记录“刚买了冰美式”“现在在图书馆”
  这类会持续几小时的事实，下一轮继续带进提示词，避免十分钟后自相矛盾。
- 当前场景由服务端按北京时间计算：现在在做什么、地点、已进行/剩余时间、手机可用程度、下一件事。
- 回复提示词会注入“你现在的生活”，要求模型不得和当前时间、地点、穿搭冲突；
  主动消息也会带上当前场景和不久前发生的小事。
- 新增 action：`bot.world.today`、`bot.world.regenerate`。
- 修改 persona / 兴趣 / 作息后，旧世界档案、当天快照和短期事实会立即作废，下次访问按新人设重建。
- Android 1.1.7 起，陪伴机器人聊天顶部会显示“上课 / 在图书馆赶论文 / 睡着了”等当前状态；
  点标题或菜单“TA 的世界”进入 `BotWorldPage.kt`，可查看身份、此刻、今日穿搭、随身物品、
  今日时间线和今天发生的小事。

实机接口验证：临时账号创建陪伴型机器人后，`bot.world.today` 返回完整世界；
问“你在干嘛、今天穿什么、戴表了吗”时，机器人回答依次对应课表地点、当日穿搭和左手手表，
并自然接上“下课后去食堂”。测试账号已删除。

### 2026-12-08 回复质量修复

- 跨轮去重：回复和主动消息都会读取机器人最近说过的话，完全重复、包含关系、
  高相似度（二元组 / 最长公共子串）都会被拦截；只有当对方又问回同一话题
  （例如再次问“今天穿什么”）时才允许重复回答。
- 简单事实问题（穿什么、吃了吗、在干嘛、几点等）最多 2 条气泡，避免一条问题
  后面跟三四条无关的生活汇报。
- 世界状态在提示词里明确为“背景资料”，没被问到不主动汇报，同一生活细节短期只提一次。
- 已读回执：机器人生成回复或投递气泡时会同步 `conversation_members.last_read_at`，
  用户消息不会再一直显示“未读”。
- 模型只回 `skipReply` 或全部被去重时，会补一句自然兜底，避免只剩“刚看到”。
- 去重窗口从最近 8 条机器人消息扩大到 20 条，避免隔十几分钟后把“刚开完会腿坐麻了”
  这类旧话再播报一次。
- 禁止自问自答：本轮已经抛出问题（含“发生啥了/咋了/怎么样”这类无问号问句）后，
  不再接一句“回头再聊/先这样/早点休息”把对话关掉；用户说“现在就想”“想聊”“在吗”时
  也不会再被“你先忙/回头聊”打发。

## 6.3 世界身份选择与聊天内改世界（2026-12-08）

- `bots.world_archetype` 保存创建/编辑时手选的身份：
  `student / office / tech / teacher / medical / creative / service`，空字符串表示按 persona 自动识别。
- Android 新建/编辑陪伴机器人时可在“TA 的世界身份”里选择：自动识别、在校学生、上班族、
  程序员、老师、医生护士、自由职业、服务业；修改身份后会清空旧世界档案和当天快照，按新身份重建。
- `010_bot_world_edit.sql` 新增 `bot_world_days` 的 `scene_activity / scene_place / scene_detail /
  scene_until / scene_phone`，用于聊天里临时的“现在在做什么”改写。
- 聊天里说“换件衣服”“把外套换成大衣”“带个充电宝”“你现在下楼买杯咖啡”时：
  1. 服务端先做一次轻量模型调用，产出 `worldPatch`；
  2. 直接改写当天穿搭、随身物品、心情或当前场景（场景带持续分钟数）；
  3. 再用改写后的世界状态生成回复，所以气泡会自然说“换好了/正在去”，世界页也同步更新。
- 回复 JSON 本身也支持 `worldPatch` 字段，作为第二层兜底；只在对方明确要求改变时输出。
- 场景改写只持续 `minutes` 分钟（30~480，默认 120），到点自动回到当天时间线。

## 6.4 官方角色库与领养（2026-12-08）

- 用户不能自建机器人，只能从官方角色库领养；每个角色全局唯一，被领养后其他人看到“已被选”。
- 每人最多同时领养 3 个角色；释放后角色回到角色库，并进入 24 小时冷却。
- 领养成功会自动创建 1:1 会话，角色直接出现在消息列表。
- 释放会清空这一任领养者的私聊、独立记忆和临时世界事实；角色本身的世界、每日时间线和角色关系保留。
- 账号注销时先把官方角色释放回角色库，避免外键级联删除角色。
- 新增 action：`bot.catalog`、`bot.claim`、`bot.release`；`bot.delete` 保留为释放兼容。
- 首批角色包位于 `server/internal/app/botpacks/official_campus_v1.json`，共 20 个角色、30 条关系；
  服务启动时幂等导入，后续加角色只需更新角色包并发版，不需要发 Android 版本。
- 当前角色库页面在 App 的“我的 → 我的机器人”和消息页入口，分“角色库 / 我的”两页。

## 6.5 机器人关系、共同记忆与群聊（2026-12-08）

- 角色包新增 `relationMemories` 和 `worldEvents`，启动时双向写入共同记忆，并导入共享世界事件。
- 机器人的回复、主动消息、群聊回复都会读取同一份关系上下文；只认识关系表内的人，
  只看到自己参与或公开的世界事件，不会凭空编造共同经历。
- `bot.world.today` / `bot.world.regenerate` 返回 `relations` 和 `worldEvents`，
  App 的 TA 的世界页面新增“TA 的人际关系”和“TA 的世界动态”，用户与 AI 看到的是同一份数据。
- 群聊可以拉入自己领养的官方角色；`@机器人` 会按群聊上下文、群成员关系和共同记忆回复，
  说“你们聊聊”时会让群内机器人接一轮。不能把别人的机器人拉进群。

## 6.6 星灵伙伴全站共同培养（2026-12-09）

- 全站只有一个星灵伙伴：`shared_companion` 单行保存 `level / xp / totalXp / name / style / theme`。
- 新增 action：`companion.shared.get`、`companion.contribute`、`companion.profile.update`、
  `companion.leaderboard`。
- 贡献来源固定为 `chat_first=6`、`chat=3`、`feedback_up=6`、`memory=8`、`daily_reward=12`；
  单人每日上限 60 XP，同一 `ref` 当天去重，每分钟最多 30 次。
- 服务端在事务内用 `FOR UPDATE` 累加 XP 并结算升级，客户端不再上传 `level / xp / name / style / theme`；
  `companion.save` 收到这些字段会直接拒绝。
- 升级写 `companion_broadcasts`，返回本周贡献第一并点名；贡献榜支持今日/本周/全部。
- 仅本周贡献第一可修改公共资料，修改冷却使用独立的 `profile_updated_at`，不会被普通贡献刷新。
- 私有记忆、默契、连续陪伴天数仍保存在各人 `companions` 行；群聊不注入任何人的私有记忆。
- 已用双账号真实接口验证：双方看到同一等级/XP/名称/主题、A 改名后 B 立即可见、
  B 无改名权限、24 小时内二次改名返回 `COOLDOWN`、带 `level/xp` 的 `companion.save` 返回 `BAD_ARG`。

## 6.7 Qwen 中继服务（2026-12-11）

- 位置：`/opt/qwen-relay`（`app.py` + `venv/`），systemd 服务 `qwen-relay.service`，监听 `127.0.0.1:8000`（进程实际绑 `0.0.0.0`，建议后续收到本地）。
- 链路：App → `http://101.201.51.220/qwen/`（nginx 转 `127.0.0.1:8000`）→ Colab STRATA `Qwen4-35B-A3B Compact`（Cloudflare Tunnel 临时域名，写在 service 的 `COLAB_URL`）。
- 接口：`GET /health`、`GET /v1/models`、`POST /v1/chat/completions`（支持 `stream=true` 的 SSE 透传）、`POST /chat`（`{"prompt": ...}` 简易版）。
- 无鉴权；模型名 `strata/qwen4-35b-a3b-compact`，上游是 Compact 8K 预设，同时只能跑 1 个请求。
- App 侧已内置预设「自建 Qwen (我的服务器)」：`http://101.201.51.220/qwen/v1` + 占位 Key `relay-no-key`（中继不校验），工具调用关闭。
- Colab 掉线后的恢复步骤见 `/opt/qwen-relay/README.md`：改 `COLAB_URL` → `systemctl daemon-reload` → `systemctl restart qwen-relay`。

## 6.8 Web 前端站点（2026-12-12）

- 访问地址：<http://101.201.51.220/web/>（深链接如 `/web/messages` 直接可开，Nginx 回落 `index.html`）。
- 源码：本机 `F:\ruanjian\ai-web`（React 19 + TypeScript + Vite 7 + react-router-dom 7，与安卓端同一套 `/social` 协议）。
- 静态目录：`/srv/pocketagent/shared/web/`，构建产物 `dist/` 直接覆盖（`index.html` + `assets/`）。
- Nginx：在 `sites-available/pocketagent` 的 server 块内新增

  ```nginx
  location = /web { return 301 /web/; }
  location /web/ {
      root /srv/pocketagent/shared;
      index index.html;
      try_files $uri $uri/ /web/index.html;
      add_header Cache-Control "no-cache";
      location ~* ^/web/assets/ { expires 7d; add_header Cache-Control "public"; }
  }
  ```

  备份在 `/tmp/nginx-pocketagent.bak`；改完 `nginx -t && systemctl reload nginx`。
- 构建与发布：`cd F:\ruanjian\ai-web && npm run build`，然后 `scp -r dist/* root@101.201.51.220:/srv/pocketagent/shared/web/`。生产构建 base 为 `/web/`，`BrowserRouter` basename 取 `import.meta.env.BASE_URL`。
- 数据：默认 live 直连同源 `/social`，AI 走 `/ai/chat`（SSE，Bearer token）；本地 dev 因不同源自动改用 `http://101.201.51.220/social` 绝对地址。设置页可切回演示数据。
- 登录 / 注册：显式上报 `client=web` 与本机 `localStorage` 稳定 `deviceId`；旧网页漏传时服务端按浏览器特征兜底，Web 登录不会被记成手机端。
- 已对齐接口：`auth.login/register/logout/me/update/privacy/changePassword`、`chat.list/messages/send/read/flag/media/search/open/recall/react`、`group.create/members/add/leave/rename/announcement/kick/transfer/dismiss/discover/join`、`friend.list/requests/request/accept/reject/suggestions`、`user.profile/follow/block/unblock/blocks`、`feed.list/detail/like/favorite/comment(s)/commentLike/commentDelete/publish/delete/userPosts/favorites/liked`、`notify.*`、`omni.search/omni.hot`、`draft.save/list/delete`、`report.submit`、`media.upload`（申请 URL + PUT）。
- 本轮（2026-12-12 补功能）新增：聊天消息右键/长按菜单（表情回应 `chat.react`、引用回复 `replyToId`、撤回 `chat.recall`、复制、举报 `report.submit`）、会话内搜索 `chat.search`、图片灯箱、群管理面板（改名/公告/邀请/踢人/转让/解散/退群）、通讯录建群与发现群聊（`group.discover`、`group.join`）、全局搜索真实化（`omni.search`/`omni.hot` 分页 + 热门词 + 推荐群）、帖子/评论举报与评论点赞删除、我的页动态/收藏/赞过/草稿走真实接口、发帖页「存草稿」与草稿续写、用户主页发消息（`chat.open`）/举报/拉黑、设置页隐私开关写回 `auth.privacy` + 修改密码 + 黑名单管理。
- 已知限制：聊天页语音/视频通话、小程序容器未做；群「共享文件」只在演示模式展示；部分历史媒体 403 时气泡显示「图片不可见或已过期」；Web 端同一账号只允许 1 台设备登录（换新 profile 调试需复用原 `deviceId` 或先退出其他设备）。
- 本轮（2026-12-12 社团 + 消息头部）新增：
  - 社团模块：端点 `/web/clubs`、`/web/clubs/:clubId`，对应后端 26 个 `club.*` action（`club.list/get/create/join/leave/posts/members/update/requests/request.handle/member.role/member.remove/member.mute/transfer/dissolve/roles.update/post.pin/post.essence/post.remove/recruit.submit/activity.create/activity.list/activity.join/activity.leave/activity.cancel`），`feed.publish` 支持 `clubId`；建社要求已绑定学校（`school.bind`，30 天冷却），社团按学校可见；覆盖建社/招新申请/入社审批/自定义职称/成员管理（设职称、禁言、移出、转让）/活动发起与报名/社团内发帖/精华与置顶/解散二次确认。
  - 线上演示数据：社团「夜跑俱乐部」`club_c3cf1015d446aada4c6b6f265a08a9a3`（郑州大学，体育类），含群聊 `conv_bb1ae8457ecd02c12a231c851be582c0`、活动 `clubact_df93792af8b067b6cbf424b49ad8b89b`（12-14 20:30 东操场）、社团帖 `post_1696e5201d8746035d428ef04fdef7f7`；测试账号 `webtest20261212` 仍绑定 `sch_zzu`。
  - 消息列表头部重做：去掉常驻搜索框，标题行右侧放搜索与「+」，点搜索图标才展开搜索框（0.36s 高度/位移/透明度过渡 + 图标切换 + 品牌色高亮，Esc 收起并清空）；手机端把会话统计（`N 条未读 · M 个会话`）与搜索/新建按钮整块并进顶部标题栏（`AppShell` 的 `useMobileTopbar` 插槽），列表头只保留可展开搜索区与筛选行，顶栏不再重复显示全局搜索。
  - 当前构建：`assets/index-CBfqPzq8.js`（528.31 kB / gzip 159.43 kB）、`assets/index-CKQO9C55.css`（110.98 kB / gzip 20.81 kB）。


## 7. 安全约定

- 私钥只保存在本机固定路径，不提交到 Git，不粘贴到对话。
- 不在项目中写 AccessKey、API Key、数据库密码或管理员密码。
- 应用密钥放在服务器 `/srv/pocketagent/shared/env`，权限 `600`。
- 阿里云安全组只开放必要端口，计划为 `22 / 80 / 443`。
- 正式部署后使用非 root 用户运行应用；`root` 只用于初始化和系统管理。
- 数据库只监听本机，不直接暴露公网端口。
- OSS 使用最小权限 RAM 用户，不使用主账号 AccessKey。

## 8. 后续对话规则

后续进入本仓库处理后端任务时：

1. 先读本文件，直接使用已确认的连接方式。
2. 不需要再次询问服务器 IP、用户名或私钥位置。
3. 不输出私钥内容。
4. 不在未确认技术栈前重复安装多套运行时。
5. 每次服务器状态、部署目录、服务名或数据库选型变化后，更新本文件。

## 9. 应用更新与清单签名

- 应用商店：App「设置 → 应用商店」读取 `http://101.201.51.220/app/store.json`。清单由服务器脚本生成：`python3 /srv/pocketagent/bin/gen-store.py`。
  - 收录 PocketAgent 自身（数据取自 `latest.json`，发布新包后必须重跑一次脚本，否则商店里还是旧版本）。
  - 收录 `/srv/pocketagent/shared/app/store/*.apk` 里的其他安装包；可选同名 sidecar（`xxx.apk.json`）提供 `name / packageName / icon / category / versionName / versionCode / notes`，缺省用文件名兜底。
  - 脚本自动算 `sha256` 与 `size`，App 下载后按 sha256 校验，不匹配会删除重下。
- 发布规则：每次发布除 `versionCode` / `versionName` / `apkUrl` / `sha256` / `size` / `notes` 外，还要在 `latest.unsigned.json` 的 `history` 数组头部追加一条（versionCode、versionName、date、notes）。App「关于 → 更新历史」直接读取该字段；不追加的话用户看不到本次更新内容。发布完成后记得再跑一次 `gen-store.py`。
- 当前线上版本：`1.1.168` / `versionCode 170`（删除拍卖/竞价：发现页入口、校园拍卖页面、模型、仓库、ViewModel 与后端 auction action 全部移除，线上 `auction.list` 已返回 UNKNOWN_ACTION；修复群聊名称、群聊备注、添加好友等表单：ImFormDialog 与二级页补齐输入法底部安全区，键盘弹出时保存按钮不再出屏；添加朋友页改为整页滚动，搜索结果和我的二维码不再被底部裁掉）
- 上一线上版本：`1.1.166` / `versionCode 168`（合规整改首批：新增完整隐私政策、用户协议与社区公约，注册同意记录版本号；身份认证提交前单独同意敏感信息，学生证照片审核通过 30 天后自动删除；AI 回复与机器人消息标注「内容由 AI 生成」；AI 聊天与伴侣机器人加入危机干预，命中自伤风险返回 12356 / 110 / 120；应用商店仅允许安装同签名首方 APK；校园集市服务端拦截违禁品类；设置新增未成年人模式并隐藏交易入口；境外 AI 端点需显式确认，平台网关默认只走境内端点）
- 上一线上版本：`1.1.165` / `versionCode 167`（登录页支持记住账号密码：默认勾选，账号密码使用 Android Keystore AES-256-GCM 加密保存在本机，不落明文；登录页展示「本机登录过的账号」，点账号或「登录」即可一键登录，最多保存 8 个，可单独移除；不自动登录避免误登；同时发布网页端登录设备判定修复：Web 登录与注册上报 `client=web` 和浏览器设备 ID，旧网页漏传时服务端按浏览器特征兜底，登录设备管理不再把 Web 记成手机端）
- 上一线上版本：`1.1.164` / `versionCode 166`（社团系统全量升级：新社团默认社长审批入社，支持直接加入/暂停加入；人数上限 20-2000 由社长设置；新增加入申请页、成员管理、禁言、移出、转让社长与输入社名解散；社团资料/公告/封面/标签/招新可配置；社团帖子支持置顶、精华、删除，精华 Tab 与社团相册上线；新增社团活动发布、报名、取消和开始前 30 分钟群内提醒；社团列表支持分类、关键词、我的社团分组和真实帖子数；后端新增 `club.get/update/requests/request.handle/members/member.mute/transfer/dissolve/post.pin/post.essence/post.remove/activity.*` 等 action，发布 `posts.essence` 与 `club_join_requests`、`club_activities` 迁移）
- 上一线上版本：`1.1.163` / `versionCode 165`（多端登录设置与登录安全：账号可分别设置手机 / Web / 电脑 / 小程序允许同时在线的设备数 1-5 台；同设备重登替换旧会话，降低上限自动下线较旧设备；服务端记录每次登录 IP、端类型、设备与结果，新网络登录写站内提醒、多地登录标记风险、同 IP 失败过多临时限流；管理后台会话独立不占 Web 名额；同时包含更新清单签名/哈希校验、下载白名单、安装签名校验和食堂美食评分独立页面）
- 上一线上版本：`1.1.161` / `versionCode 163`（食堂美食评分编辑从弹窗改为独立页面：独立顶栏、正文滚动和底部固定保存；返回、移除卡片与发帖草稿状态保持；“添加食堂”和“加一道菜”继续使用完整页面）
- 上一线上版本：`1.1.160` / `versionCode 162`（管理后台安全审计：后台 API 同源校验、CSP 与禁止嵌入、API 禁止缓存、HTTPS 下 Cookie 自动 Secure、移除登录响应明文 token、CSV 公式注入防护、封禁管理员会话立即失效、证件/媒体白名单内联；新增跨站、Cookie、CSV、媒体类型与静态路径回归测试；同时包含 1.1.159 的食堂添加页面改造）
- 上一线上版本：`1.1.159` / `versionCode 161`（校园食堂“添加食堂”从底部弹窗改为独立页面，支持完整返回栈；页面内编辑食堂名称、位置和楼层，创建成功自动回到食堂首页并刷新；小屏和键盘弹出时可正常滚动，不再出现按钮被遮挡）
- 上一线上版本：`1.1.158` / `versionCode 160`（修复聊天“+”里红包、猜词、问卷、AI 帮写、定时发送、AA 记账、对时间、阅后即焚、抽签、共享清单、群管家等表单弹窗在小屏和键盘弹出时按钮出屏的问题，统一改为可滚动底部面板；全局 AlertDialog 底部按钮改为自动换行；聊天内容聚合页标签栏支持横向滚动；传统“+”面板图标改为等宽自适应）
- 上一线上版本：`1.1.157` / `versionCode 159`（修复聊天“拍摄”点击闪退：先检查并申请相机权限，永久拒绝时引导去系统设置；拍摄取消或未生成照片时自动清理缓存并明确提示；聊天“+”面板的相册、拍摄、视频、文件、位置入口统一异常兜底并自动收起面板；位置权限永久拒绝时提供设置引导；AURA 更多面板补回小程序入口）
- 上一线上版本：`1.1.156` / `versionCode 158`（注册按真实客户端 IP 限流，同一来源 10 分钟最多 10 次注册尝试；Argon2id 密码哈希最多 2 个并发，避免小内存服务器被批量登录/注册拖垮；远程图片下载增加 20MB 硬上限；保留 1.1.155 的多端未读校准、举报通知、评论频控索引和 1.1.154 的内容审核与可用性修复）
- 上一线上版本：`1.1.152` / `versionCode 154`（内容审核扩展到个人资料、状态、时光胶囊、辩论、习惯、拍卖、悬赏、心愿墙、搭子、Citywalk、接龙、专栏、食堂与菜品点评、群介绍和标签；统一遵守设置中的审核开关；修复广场社团分区搜索按钮；全量核对 173 个 Android action 均有后端 handler）
- 上一线上版本：`1.1.151` / `versionCode 153`（聊天正在输入、机器人世界、灵魂匹配、自习室、时光胶囊和拍卖等周期刷新在页面不可见时停止；服务端机器人气泡不再重复投递；会话列表与聊天头像显示在线绿点；我的动态、收藏和看一看中的作者、标签、活动、联系作者入口全部接通；校园集市发布和编辑补齐内容审核，并继续受设置中的审核开关控制）
- 上一线上版本：`1.1.147` / `versionCode 149`（社团按学校隔离：本校社团只有同校同学能看到，其他学校不可浏览、不可加入；新增跨校社团合作交流，创建社团可选本校社团或跨校合作，跨校社团所有绑定学校的用户都能看到并加入；社团管理员部长及以上可直接删除社团内违规帖；社团名称、分类、招新宣言纳入违规词审核；成员与职务管理、社团职称编辑改为全屏页；移除调试用聊天详情 Mock 预览入口）
- 上一线上版本：`1.1.146` / `versionCode 148`（跨校小组升级为校园社团：创建社团自动生成社团群聊，加入同步进群，社团帖子按 clubId 独立归属、不再混入普通广场，支持退出社团；新增默认职称社长 Lv.100 / 副社长 Lv.80 / 部长 Lv.60 / 干事 Lv.40 / 社员 Lv.10，社长可自定义职称名称与 20-90 等级，服务端按等级校验成员管理权限，支持调整成员职称与移除成员；新增内容审核，聊天、评论、发帖和编辑帖子前检查广告、诈骗、辱骂、低俗、违法和隐私违规词，设置 → 聊天与 AI → 安全与审核 可自行开关）
- 上一线上版本：`1.1.145` / `versionCode 147`（广场性能优化：顶栏滚动进度改由顶栏内部订阅，滚动时不再重组整个 Pager 和帖子列表；公共广场与食堂页增加可见性门控，Pager 预组合时不再主动发请求；帖子图片、列表封面和小头像按显示尺寸解码，九宫格移除不必要的淡入图层与加载转圈；分类条只在溢出状态变化时重组，帖子模型标记为稳定以减少卡片无效重组）
- 上一线上版本：`1.1.144` / `versionCode 146`（帖子图片默认按缩略图解码：九宫格 480px、单图与封面 720px；内存缓存改为按尺寸分键，缩略图与高清预览互不覆盖；限制并发解码并精确缩放到目标长边，修复九宫格采样过小导致的模糊；小尺寸聊天卡片、食堂缩略图、发帖选图同步降低解码尺寸；「认识新朋友」卡迁移到新的朋友页）
- 上一线上版本：`1.1.143` / `versionCode 145`（新增「应用商店」：设置里可浏览云端安装包、带下载进度与 sha256 校验，下完直接调起系统安装器；未授权时跳转「未知应用安装」页，返回后自动继续安装；已装版本显示「打开」，商店版本更新时显示「更新」；服务端新增 `/srv/pocketagent/bin/gen-store.py` 生成 `store.json`，上架新包不用再发版；已上架测试包「原小助 2.2.26」）
- 上一线上版本：`1.1.142` / `versionCode 144`（广场左右滑动优化：恢复预组合相邻一页，避免手指开始拖动时才创建整页长列表；视频卡片未点播放前不再创建 PlayerView；视频封面按内存淘汰、缩放到 720px 并限制 2 张并发抽帧；帖子视频统一只展示封面，不再内嵌播放器或提供播放入口；保留通讯录合并到消息页与顶部消息 / 通讯录切换）
- 上一线上版本：`1.1.141` / `versionCode 143`（通讯录合并到消息页：底部导航收为「消息 / 广场 / 我的」三项；消息页顶部新增「消息 / 通讯录」双文字切换，点击即可互相切换；通讯录模式复用消息页容器，好友搜索、好友申请、下拉刷新与个人页通讯录入口保持可用；通讯录模式返回键先回到消息列表，不再直接退出）
- 上一线上版本：`1.1.140` / `versionCode 142`（修复广场横向滑动卡顿：关闭相邻公共广场、食堂、精选等重页面预组合，避免一次组合三页长列表与媒体；精选按筛选条件复用结果，来回滑到精选不再自动请求；公共广场与食堂首页增加 5 分钟内存缓存，小组加载增加 2 分钟节流；保留侧栏点击修复与顶部 tab 指示条偏移修复）
- 上一线上版本：`1.1.139` / `versionCode 141`（修复左侧侧栏展开后内容点不动：侧栏面板改为绘制在主页内容之上，整屏主页不再抢占面板命中区域；侧栏关闭时仍保留右滑、左边缘拖拽和左下角把手打开方式；同时保留广场跨校小组第 6 个横滑分区与顶部 tab 指示条偏移修复）
- 上一线上版本：`1.1.138` / `versionCode 140`（广场顶部新增第 6 个「小组」横滑分区，可直接浏览跨校小组、加入并进入群聊；修复顶部 tab 指示条错位：扣除横向滚动偏移并限制在可视区，滚到精选 / 发现 / 小组时不再偏到搜索按钮下方；选中态跟 pager 当前页同步，首帧未测量完成前隐藏指示条，避免文字与横条错开或闪到最左）
- 上一线上版本：`1.1.136` / `versionCode 138`（公共广场回到广场顶部滑动页：动态 / 公共广场 / 食堂美食 / 精选 / 发现共 5 页；主页左下角侧栏把手支持显示/隐藏偏好，隐藏后仍可用手势打开；修复广场横滑、小程序二楼展开、整页右滑之间的手势冲突，小程序展开时自动收起侧栏；侧栏开合状态同步更稳定）
- 上一线上版本：`1.1.135` / `versionCode 137`（AI 记忆改为完整页面，不再使用底部弹窗或表单弹窗；聊天工具箱拆成「对话记忆」「主记忆」两个入口，群聊只保留对话记忆；机器人聊天新增「机器人记忆」全屏页，按机器人 × 用户隔离并同步服务端；对话记忆、主记忆与摘要会在下一轮回复自动注入；机器人管理页记忆同步改为全屏页）
- 上一线上版本：`1.1.134` / `versionCode 136`（修复长对话上下文溢出：STRATA / Compact 模型自动收窄历史窗口；识别上游 400「exceeds the context window」等上下文超限错误并自动压缩重试一次；自建中转预设默认输出上限 1024，减少长回复超时与截断；上下文窗口按模型识别 STRATA Qwen4-35B-A3B Compact 为 8K；同时汇总最新 API Key 与云端默认 AI 修复、主页侧栏按钮开关等近期更新）
- 上一线上版本：`1.1.133` / `versionCode 135`（重新打包发布，汇总 API Key 与云端默认 AI 修复：空 Key 时直接使用云端 chat 路由、填写 Key 时始终直连自有供应商、删除最后一个 API 配置后自动补回云端默认档案；同时包含主页侧栏按钮开关、聊天页 AI 记忆入口等近期更新）
- 上一线上版本：`1.1.132` / `versionCode 134`（API Key 与云端默认路由逻辑修复：空 Key 时不再要求本机 Base URL / 模型，登录后直接使用云端 chat 路由；填写 Key 时始终直连自有供应商，不再被云端路由静默覆盖；删除最后一个 API 配置后自动补回云端默认档案；主聊天发送、重新生成、编辑消息前统一校验 AI 可用性；服务端补齐 chat 路由并让 ai.config 只返回密钥有效的可用路由）
- 上一线上版本：`1.1.131` / `versionCode 133`（设置 → 外观与显示新增「显示主页侧栏按钮」开关，默认开启，修改后立即生效并持久保存；关闭后隐藏主页左下角侧栏把手，左边缘右滑与整页右滑仍可打开侧栏；聊天页「AI 记忆」入口恢复到聊天工具箱 → AI 助手第一项）
- 上一线上版本：`1.1.130` / `versionCode 132`（伴侣机器人好感度：聊天顶栏新增 ❤ 等级 + 分数徽章，进会话即可看到；点击昵称进入 TA 的世界查看完整好感面板、等级进度、连续天数、今日增量和最近变化；机器人列表同步显示进度；好感按真实聊天累积、只增不减，分为初见 / 眼熟 / 朋友 / 知己 / 心动 / 唯一六个阶段，并影响机器人称呼、语气、主动频率和记忆，聊天里不暴露数值）
- 上一线上版本：`1.1.129` / `versionCode 131`（伴侣机器人好感度：按真实聊天累积、只增不减，分为初见 / 眼熟 / 朋友 / 知己 / 心动 / 唯一六个阶段；TA 的世界新增好感度卡片，机器人列表显示当前好感进度）
- 上一线上版本：`1.1.128` / `versionCode 130`（帖子详情页整体元素缩小：作者头像 46→38dp、作者名 16→14sp、标题 19→17sp、正文 16→15sp、标签 14→12sp；帮顶/马住/分享/赞噢操作栏图标 28→22dp、文字 13→11sp；评论头像与字号、间距收紧；底部评论输入框 42→38dp、发送按钮 32→28dp）
- 上一线上版本：`1.1.127` / `versionCode 129`（重新打包发布，包含 1.1.126 的聊天输入栏调整：提示文字 14sp 单行、输入文字 15sp、语音/AI 帮写/表情/更多按钮纵向居中、快捷短语条压缩到 28dp）
- 上一线上版本：`1.1.126` / `versionCode 128`（聊天输入栏提示文字缩小为 14sp 单行，不再挤压输入区；输入文字 15sp；语音、AI 帮写、表情、更多等两侧按钮统一纵向居中；输入框上方快捷短语条高度由 34dp 缩至 28dp，emoji 与文字同步缩小，整体更紧凑）
- 上一线上版本：`1.1.125` / `versionCode 127`（消息页会话头像与顶部「消息」标题左缘对齐；公共广场改为顶部滑动窗口第 2 页，与动态、食堂美食、精选、发现统一分页，顶栏 tab、pager 页序与指示条严格同步，修复标签错位；服务端配置默认 AI 网关，沿用原 TeleAI Key，chat / bot_reply / title / summary / translate / memory / mini_app / moderation / image_prompt / other 全部功能位无需再自填 Key，TeleAI 默认关闭 thinking 后一句话回复约 0.9 秒且不再返回 reasoning 内容）
- 上一线上版本：`1.1.123` / `versionCode 125`（修复 `ImmersiveDialogBars` 与图片预览的 `FLAG_LAYOUT_NO_LIMITS` 导致全屏页 insets 归零：意见反馈、修改资料、注销账号等页面标题不再压状态栏、底部按钮不再出屏；图片预览关闭/保存按钮按系统栏 insets 正确避让；发现新版本时主动发系统通知并支持点通知直达更新弹窗，消息守护服务每 6 小时探测一次；关于 PocketAgent 新增「更新历史」，数据来自 latest.json 的 history 字段，断网用内置记录兜底）
- 上一线上版本：`1.1.121` / `versionCode 123`（帖子内商品新增「记录交易」，买卖双方可在「我的交易」确认完成、取消或申诉；服务端隐藏商品影子记录复用 market_orders，确认/取消/后台处理同步帖子商品在售状态；广场闲置交易新增「我的交易」入口）
- 上一线上版本：`1.1.120` / `versionCode 122`（顶栏与聊天页补横向安全区，横屏挖孔/分屏不再压住返回键和右侧按钮，顶栏允许大字号撑高；同版本发布后台食堂营业时间、食堂/楼层 CRUD 与集市交易申诉处理）
- 上一线上版本：`1.1.119` / `versionCode 121`（顶栏与聊天页补横向安全区，横屏挖孔/分屏不再压住返回键和右侧按钮，顶栏允许大字号撑高；同版本发布后台食堂营业时间、食堂/楼层 CRUD 与集市交易申诉处理）
- 上一线上版本：`1.1.118` / `versionCode 120`（后台内容/评论支持多选批量审核；旧内置 API Key 迁移改为 SHA-256 比对，只清旧共享 Key，不再误清用户自带 Key；天翼 ASR 按音频时长估算并补记 AI token 用量）
- 上一线上版本：`1.1.116` / `versionCode 118`（首次在 1.1.117 之前构建；包含 API Key 清理、后台评论审核和筛选持久化基础改动）
- 上一线上版本：`1.1.115` / `versionCode 117`（深色聊天皮肤、引用块主题化；后台用户/内容/举报 CSV 导出）
- 上一线上版本：`1.1.114` / `versionCode 116`（语音录音新增实时计时与 60 秒自动停止发送；录音启动失败不再二次提示“说话时间太短”；文件消息未上传完成或失效时点击给出提示；聊天定位高亮改用主题色，发送中/已读标签提到 11sp；AURA 与经典界面录音发送逻辑收敛到同一处）
- 上一线上版本：`1.1.113` / `versionCode 115`（聊天翻译失败可直接点击重试；表情面板新增按码点删除的退格键；经典聊天输入框补 2000 字上限；小程序卡片失效时提示；消息列表补 `contentType`，聊天顶栏固定高度改最小高度；闲置出价卡橙色/绿色/价格色改用主题语义色）
- 上一线上版本：`1.1.112` / `versionCode 114`（聊天记录首次加载新增“加载中 / 失败重试 / 空态”三态；社交 token 改用 Android Keystore 加密落盘并自动迁移旧明文；冷启动窗口背景跟随持久化主题；发现页图标不再与文字重复朗读，聊天页小助手按钮与头像补无障碍描述；已读标签与表情反应热区放大；空态图标与连点颜色改用主题语义色；移除 `MuseChat` 无效路由，演示资料页改为 Preview 专用）
- 上一线上版本：`1.1.111` / `versionCode 113`（聊天气泡最大宽度由固定 268dp 改为屏宽 70%，长消息不再过早换行；返回键、顶栏图标、我的二维码按钮热区统一 48dp；列表右侧“›”文本箭头改为 `Icons.Outlined.ChevronRight` 矢量图标）
- 上一线上版本：`1.1.110` / `versionCode 112`（消息页新增加载失败状态与重新加载；聊天顶栏小程序/更多按钮补 48dp 热区；语音模式隐藏表情/AI/更多；正文 URL 可直接点击且链接入口显示全部；删除废弃 `ThemeModeCard`）
- 上一线上版本：`1.1.109` / `versionCode 111`（API 配置保存增加防重复与“保存中”状态；灵魂匹配共同话题去掉假点击；隐私政策与无障碍说明改为自建服务端 + 平台 AI 网关的真实数据流；删除客户端已无入口的密码重置方法；保留 1.1.108 的 UI/安全修复）
- 上一线上版本：`1.1.108` / `versionCode 110`（在 1.1.107 基础上补齐角色备忘页底部 FAB 留白；其余包含移除假主题卡、Muse 写死进度、群设置误触置顶与假入口、小程序底部安全区与浅色页状态栏、登录协议默认不勾选、Argon2id 文案、发帖商品行深色配色；后端移除越权 `auth.resetPassword`）
- 上一线上版本：`1.1.107` / `versionCode 109`（移除 API 设置页重复且不生效的假主题卡；消息页 Muse 置顶行不再写死“生成中”；群设置移除无确认置顶和假个性/游戏入口，群文件文案修正；小程序页补底部导航安全区，Muse/小程序浅色页状态栏改深色图标；登录协议默认不勾选、密码说明改 Argon2id；发帖商品行跟随主题；后端移除越权 `auth.resetPassword`）
- 上一线上版本：`1.1.106` / `versionCode 108`（AI 自带密钥直连调用在流结束后异步补记 `ai.report`，平台口径覆盖直连用户；用量页新增近 7 天趋势与最近 5 条调用明细；后端新增 AI 功能用量异常检测和预算已用/告警状态；保留广场真实转发计数与聊天历史修复）
- 上一线上版本：`1.1.105` / `versionCode 107`（广场帖子新增真实转发计数，转发到聊天后同步累加；推荐与最热排序纳入转发热度；用量页接入平台近 7 天趋势与最近调用明细；保留封面同步与聊天历史修复）
- 上一线上版本：`1.1.104` / `versionCode 106`（个人主页封面改为账号级同步，换机后自动恢复；修复聊天记录增量同步覆盖已加载历史；聊天页新增「恢复完整聊天记录」入口并记录本机清空来源；广场纯视频帖保留时长角标）
- 上一线上版本：`1.1.103` / `versionCode 105`（广场纯视频帖封面新增时长角标：本地 `MediaMetadataRetriever` 读取并缓存，不依赖服务端字段；用量页新增「平台用量」卡，接服务端 `ai.usage` 展示今日/本月/累计与按功能 Top3；IM 侧深色选中态、清空/撤销热区、聊天多选返回、群公告关闭热区修复）
- 上一线上版本：`1.1.102` / `versionCode 104`（用量页平台用量卡；IM 深色选中态与热区、聊天多选返回；基于 1.1.101 的 AI 网关端上收口）
- 上一线上版本：`1.1.101` / `versionCode 103`（端上接入 AI 统一网关：`OpenAiClient` 按功能位请求 `/ai/chat`，服务端未配置路由时自动回退自带密钥；已补 `chat / bot_reply / memory / translate / summary` 功能位）
- 上一线上版本：`1.1.100` / `versionCode 102`（修复个人主页展开封面后滚动卡住：封面收放改用同步进度状态，嵌套滚动只消费封面所需距离，剩余手势交还页面滚动，松手回弹读取同步值；AI 统一网关上线，`POST /ai/chat` 流式转发与 token 计量可用；Nginx 补 `/ai/` 反向代理；修复发帖页与设置页闪退）
- 上一线上版本：`1.1.99` / `versionCode 101`（广场页禁止打开左侧栏：广场页关闭整页右滑开栏，隐藏左边缘拖拽带与把手，进入广场自动收起已展开侧栏；横向滑动只用于广场分区翻页，其他页面仍保留左滑开侧栏）
- 上一线上版本：`1.1.98` / `versionCode 100`（修复从 Muse 退出时左侧抽屉一闪：Muse 模式不再挂载抽屉内容，避免退出右滑转场把屏幕外的抽屉带进可视区；Muse 对话记录、新建会话、发送与工具卡片能力保持不变）
- 上一线上版本：`1.1.97` / `versionCode 99`（Muse 入口从静态演示页改为真实 AI 完整对话：新增 `muse_chat` 路由复用 `ChatScreen`；Muse 模式融合浅色悬浮头部、圆形返回/记录/设置按钮与 `MuseAvatar`；移除左侧会话抽屉与右侧小程序侧栏；新增底部「对话记录」面板用于新建和切换会话；发送、附件、工具卡片、角色与模型设置全部保留）
- 上一线上版本：`1.1.96` / `versionCode 98`（修复发帖页与设置页闪退：`PostComposerPage` 的 50 多个局部状态收敛到 `PostComposerState`，媒体区、补充信息与弹窗拆成独立组合方法，规避 ART 校验器 `VerifyError: copy-cat1`；发帖流程与草稿、商品、活动、富卡片、匿名、定时发布逻辑保持不变）
- 上一线上版本：`1.1.95` / `versionCode 97`（移除 QQ 式界面、QQ 皮肤与设置入口；聊天顶栏、气泡、时间标签和输入栏统一保留 AURA 样式；删除 QQ 界面、拉取面板、图标与聊天皮肤残留代码）
- 上一线上版本：`1.1.94` / `versionCode 96`（广场顶部新增「食堂美食」一级分区，与动态、精选、发现同级；食堂首页、食堂详情、菜品详情与加菜页全部接入同一个横向滑动分页；食堂页按返回回到动态分区；动态分类条移除食堂美食，避免重复入口）
- 上一线上版本：`1.1.93` / `versionCode 95`（展开封面个人主页改为整页统一滚动：封面、标题、操作按钮、简介卡与动态一起滚动；顶部下拉展开封面、上滑收起，收起后继续正常滚动；修复上半部分无法滚动或点不到的问题）
- 上一线上版本：`1.1.92` / `versionCode 94`（个人主页样式切换只作用于聊天头像/作者头像入口；经典与展开封面主页底部可直接互切；「我的」页保持原样）
- 上一线上版本：`1.1.91` / `versionCode 93`（发现页真实个人主页入口；聊天头像进入的个人主页支持经典 / 展开封面切换；修正 1.1.90 误把「我的」页作为切换对象）
- 上一线上版本：`1.1.90` / `versionCode 92`（测试阶段关闭身份认证强制校验；发现页真实个人主页入口；展开封面主页补全内容；该版本误把「我的」页接入样式切换）
- 上一线上版本：`1.1.89` / `versionCode 91`（修复聊天点击对方头像自动弹出删除好友弹窗、无法取消或返回；删除好友真正执行；群聊设置改为微信式分组卡片并支持举报群聊；群聊右上角直接进入设置，AI 与聊天工具入口保留）
- 上一线上版本：`1.1.88` / `versionCode 90`（帖子详情页按参考样式重排：作者行、标题正文、标签时间、四宫格操作栏；评论支持按赞数/时间排序、嵌套回复与评论点赞；底部评论栏与内联评论入口重新设计）
- 上一线上版本：`1.1.87` / `versionCode 89`（还原广场主页导航为原 AURA 动态/精选/发现样式，撤销误改的学校论坛式频道栏；`AuraHomeScreen.kt` 已与改动前完全一致）
- 上一线上版本：`1.1.86` / `versionCode 88`（误改版本，曾把广场主页导航改成学校论坛式 44dp 三等分频道栏，已撤回）
- 上一线上版本：`1.1.85` / `versionCode 87`（学校论坛主页：260dp 折叠头图、6 频道吸顶、6 宫格快捷入口、校园快讯、Banner 轮播、热门帖子流；圈子广场：我的圈子、分类标签、推荐圈子、热门榜单；两页均覆盖加载/空/错误/无权限四种状态，圈子无权限直达身份认证；发现页新增学校论坛与圈子广场入口）
- 上一线上版本：`1.1.84` / `versionCode 86`（身份认证：必须绑定学校后提交实名信息与学生证照片；审核通过前发帖、评论、集市发布返回 `NEED_IDENTITY` 并自动跳转认证页；设置-账号与安全与我的页菜单新增入口；运营后台新增身份认证审核区，支持查看私密证件照、通过/驳回）
- 上一线上版本：`1.1.83` / `versionCode 85`（修复精选页浅色模式仍显示深色底；精选页背景、卡片、文字、搜索框、骨架屏与图片占位全部跟随深浅主题，深色主题保留沉浸黑底）
- 上一线上版本：`1.1.82` / `versionCode 84`（广场拆分为「本校广场 / 公共广场」两个独立内容池；公共广场所有学校可看可发、不聚合各校帖子；公共广场不支持商品；帖子返回自身学校，换校后旧帖学校不漂移）
- 上一线上版本：`1.1.81` / `versionCode 83`（广场动态默认只看本校；分类条下方新增「本校 / 所有学校」分段开关；闲置交易与动态共用学校范围）
- 上一线上版本：`1.1.80` / `versionCode 82`（社交 UI 拆分：通讯录、消息页独立文件；新增 24 个 Compose Preview；修复展开封面个人页类型错误）
- 上一线上版本：`1.1.79` / `versionCode 81`（广场精选卡片宽度、间距与方形图片/视频封面调整）
- 上一线上版本：`1.1.78` / `versionCode 80`（重新打包发布当前最新版本，包含广场精选双列卡片加宽、间距收紧、图文与视频封面统一方形小圆角）
- 上一线上版本：`1.1.77` / `versionCode 79`（广场精选双列卡片加宽、间距收紧；图文与视频封面统一为方形、圆角更小；视频小卡与图片卡使用相同放置逻辑）
- 上一线上版本：`1.1.76` / `versionCode 78`（修复我的页顶栏好友/访客/搜索/菜单图标被 SrcIn 涂成白色方块；封面上传账号媒体库并按需释放内存；精选合并双视图；下拉刷新与小程序面板修复）
- 上一线上版本：`1.1.75` / `versionCode 77`（我的页封面上传账号媒体库并按需释放内存；精选页合并图文与视频，视频流/网格双视图；下拉刷新松手回弹与转圈可见；小程序面板惯性、删除确认、键盘/旋转吸附；添加账号进度与错误）
- 上一线上版本：`1.1.74` / `versionCode 76`（精选页合并图文与视频，视频流/网格双视图；下拉刷新松手回弹与转圈可见；小程序面板惯性、删除确认、键盘/旋转吸附；添加账号进度与错误）
- 上一线上版本：`1.1.73` / `versionCode 75`（学校绑定、本校集市、商品学校服务端写入、学校申请审核）
- 上一线上版本：`1.1.72` / `versionCode 74`（广场三类卡片仿图改版：动态卡、图文双列、视频通栏大卡；话题页/看一看/我的动态/我的收藏统一新卡片）
- 上一线上版本：`1.1.71` / `versionCode 73`（远程实时预览修复：同一次授权复用 MediaProjection / ImageReader / VirtualDisplay；含 1.1.70 广场界面整改）
- 上一线上版本：`1.1.70` / `versionCode 72`（广场界面整改：移除演示假帖、统一卡片样式、搜索走服务端、只保留一个搜索入口、匿名分类分页修复、本校区筛选）
- 更早版本：`1.1.69` / `versionCode 71`（手机远程连接支持真实屏幕截图与网页实时预览；适配 Android 14 MediaProjection 前台服务与回调要求）
- 更早版本：`1.1.68` / `versionCode 70`（修复自建机器人聊天头像错误复用内置小助手形象；点击机器人头像或名称改为进入该机器人自己的世界资料页）
- 更早版本：`1.1.67` / `versionCode 69`（广场页面继续优化与细节修正，同步最新内测改动）
- 更早版本：`1.1.66` / `versionCode 68`（广场页面细节修正与布局体验优化；聊天页下拉小程序面板体验优化）
- 更早版本：`1.1.65` / `versionCode 67`（广场审查第二轮 11 项修复：分区跳转、分区顶栏折叠、常驻控件压缩、图文空封面、操作条统一、常驻发帖按钮、发现页搜索、圆角令牌、分页状态、共享滑动下划线）
- 更早版本：`1.1.64` / `versionCode 66`（修复聊天记录消失：增量同步保留已加载历史、进入会话自动补齐首屏、新增“恢复完整聊天记录”入口并记录本机清空水位线来源）
- 更早版本：`1.1.63` / `versionCode 65`（广场顶栏改为参考样式：左侧菜单、中间可滑动分区标签、右侧搜索，下方常驻搜索框；四页左右滑动保留）
- 更早版本：`1.1.62` / `versionCode 64`（广场动态/发现/图文/视频改为左右滑动分页窗口，标签点击与滑动双向同步，各页保留独立滚动位置）
- 更早版本：`1.1.61` / `versionCode 63`（广场顶部四项改为横向滑动标签条，选中项自动滚入视野）
- 更早版本：`1.1.60` / `versionCode 62`（修复我的页封面不显示：全屏遮罩修饰符顺序导致透明度失效；移除重复的换封面胶囊）
- 更早版本：`1.1.59` / `versionCode 61`（重新打包发布广场 UI 审查 SQ-01~SQ-13 修复，并确认帖子九图宫格最多 9 张、3 列方形展示）
- 更早版本：`1.1.58` / `versionCode 60`（广场 UI 审查全量修复：首屏帖子优先、分区去重、作者行与操作条统一、正文折叠、视频分区过滤、长图完整展示）
- 更早版本：`1.1.57` / `versionCode 59`（同步最新广场/AuraChrome/视频卡片改动，并修复其编译问题）
- 更早版本：`1.1.56` / `versionCode 58`（我的页封面修复：Bitmap 直渲染、HEIC 兼容、封面上换封面胶囊）
- 更早版本：`1.1.55` / `versionCode 57`（我的页封面首次修复与广场顶栏动效）
- 更早版本：`1.1.54` / `versionCode 56`（我的页封面背景与更换封面、包含机器人气泡修复）
- 更早版本：`1.1.53` / `versionCode 55`（机器人气泡合并、形象快照、长文本拆分、已读修复）
- 更早版本：`1.1.52` / `versionCode 54`（抖音式「我的」页、喜欢/草稿箱/访客/多账号）
- 更早版本：`1.1.51` / `versionCode 53`（恢复 QQ 式新界面入口；机器人回复链与 AI 失败恢复）
- 更早版本：`1.1.50` / `versionCode 52`（机器人 1:1/群聊回复链、主动消息限额、AI 取消与失败恢复）
- 更早版本：`1.1.49` / `versionCode 51`（设置/我的页分组重构、二级设置页、注销账号独立危险操作）
- 更早版本：`1.1.48` / `versionCode 50`（设置与我的页功能归类、二级工具与收藏页）
- 更早版本：`1.1.47` / `versionCode 49`（液态玻璃底栏/顶栏/吸顶栏、可自定义玻璃参数、AI 球移出底栏）
- 更早版本：`1.1.46` / `versionCode 48`（消息页组件迁移、微信式状态页、状态入口移至「我」页）
- 更早版本：`1.1.45` / `versionCode 47`（冷调霜蓝背景、全屏沉浸式状态栏、图片选择器底部按钮修复）
- 更早版本：`1.1.41` / `versionCode 43`（发现页 IA 收敛与重复入口清理）
- 更早版本：`1.1.40` / `versionCode 42`（图片预览沉浸式状态栏与底部安全区修复）
- 更早版本：`1.1.38` / `versionCode 40`（广场帖子 1–9 图自适应方形网格）
- 更早版本：`1.1.37` / `versionCode 39`（星灵伙伴全站共同培养）
- 更早版本：`1.1.34` / `versionCode 36`（聊天小程序卡片、MIME、断点续传、扫码全屏取景页）
- 更新清单：`http://101.201.51.220/app/latest.json`
- APK：`http://101.201.51.220/app/PocketAgent-latest.apk`
- 版本目录：`/srv/pocketagent/shared/app/`
- 签名私钥：`/srv/pocketagent/shared/update-signing-key.pem`（`chmod 600`，禁止提交）
- 签名脚本：`/srv/pocketagent/shared/sign-update.py`，仓库副本为 `docs/sign-update.py`

> 规则：每次打包后必须按本节流程发布，否则客户端检查更新收不到新版本。

发布新版本时：

1. 先写不带 `signature` 的 `latest.unsigned.json`。
2. 在服务器执行：

   ```bash
   cd /srv/pocketagent/shared/app
   python3 ../sign-update.py latest.unsigned.json > latest.json
   cp -f PocketAgent-<版本>.apk PocketAgent-latest.apk
   chmod 644 latest.json PocketAgent-<版本>.apk PocketAgent-latest.apk
   ```

3. 客户端会校验 ECDSA P-256 签名，签名不匹配时拒绝本次更新。
4. 当前仍是 HTTP 明文；拿到域名后应切 HTTPS。签名只保证清单未被篡改，不替代 TLS。

## 按需下载的静态资源（models）

证件照的抠图模型不打进 APK，放在服务器上按需下载：

- 目录：`/srv/pocketagent/shared/models/`
- 清单：`http://101.201.51.220/models/models.json`
- 模型：`http://101.201.51.220/models/hivision_modnet.onnx`（25,888,609 字节）
- nginx 已在 `sites-enabled/pocketagent` 加 `location /models/ { alias /srv/pocketagent/shared/models/; }`；静态文件支持 Range，客户端可以断点续传。
- 换模型时同步改 `models.json` 的 `size` / `sha256`；客户端校验不通过会删掉半截文件重下。
