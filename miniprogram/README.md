# PocketAgent 微信小程序版

原生小程序（无框架、无云开发），直接复用 App 的 Go 后端 `/social` action 协议，不引入第二套服务端。

## 打开方式

1. 微信开发者工具 → 导入项目 → 选择本目录 `miniprogram/`。
2. AppID 选「测试号」即可（`project.config.json` 里是 `touristappid`）。
3. 详情 → 本地设置 → 勾选「不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书」。
4. 运行时先登录：账号密码与 App 完全一致（同一套 token）。

## 后端地址

`config.js` 里的 `API_BASE` 默认 `http://101.201.51.220`。换成正式域名后要：

- 备案 + HTTPS
- 在小程序后台「开发管理 → 服务器域名」把 request、uploadFile 合法域名都加上
- 图片走 `http(s)://域名/media/xxx`，需要把图片域名也加进去

## 页面

| 页面 | 路径 | 说明 |
| --- | --- | --- |
| 广场 | `pages/index` | 分类切换、下拉刷新、上拉加载、点赞、进详情、右上通知铃铛（带未读数） |
| 动态详情 | `pages/post` | 全文、图片预览、收藏、评论楼中楼（父评论 + 回复折叠「查看 N 条回复」）、评论点赞、长按删自己的评论、点评论回复、点赞 |
| 发布 | `pages/publish` | 文字 + 最多 9 图（先 `media.prepare` 再 PUT 上传）+ 分类 + 匿名 |
| 消息 | `pages/messages` | 会话列表、未读数、底部 tab 红点 |
| 聊天 | `pages/chat` | 取历史、3.5 秒轮询、发文字/图片/视频/语音/文件、长按复制·回复·表情回应·置顶·精华·撤回、已读上报 |
| 通讯录 | `pages/contacts` | 新的朋友 / 发现群聊入口，好友列表、群聊列表 |
| 我的 | `pages/profile` | 资料卡、我的主页/收藏/通知入口、改签名、退出登录 |
| 消息通知 | `pages/notify` | 全部 / 评论 / 点赞 / @我 四个分类筛选，头像角标区分类型，单条点击已读、一键全部已读 |
| 我的收藏 | `pages/favorites` | 收藏的动态，长按取消收藏 |
| 同学主页 | `pages/user` | 资料卡（签名/院系/校区/徽章）+ 加好友 + 发消息 + TA 的动态 |
| 新的朋友 | `pages/people` | 搜索同学并发起申请、处理收到的好友申请 |
| 发现群聊 | `pages/rooms` | 搜索公开群、按群号/邀请码加入 |
| 创建群聊 | `pages/groupcreate` | 填群名 + 勾选好友建群 |
| 群资料 | `pages/group` | 群号复制、群介绍/公告/改名（群主）、成员网格、长按成员转让/踢人、邀请好友、退出/解散 |
| 食堂美食 | `pages/canteen` | 绑学校、食堂列表、本周热门菜、添加食堂 |
| 食堂详情 | `pages/canteendetail` | 楼层筛选、推荐/评分/便宜/最新排序、菜品列表、加菜入口 |
| 菜品详情 | `pages/dish` | 封面、价格、评分分布、星级+文字+最多 9 图点评、全部评价、举报 |
| 加一道菜 | `pages/dishcreate` | 菜名查重（同名直接跳已有菜）、楼层、档口、价格、标签、3 张图 |
| 树洞漂流瓶 | `pages/bottle` | 捞瓶子、扔瓶子（选心情）、我的瓶子列表 |
| 漂流瓶对话 | `pages/bottledetail` | 匿名往来消息、双方解锁、丢瓶子、解锁后进单聊 |
| 时光胶囊 | `pages/capsule` | 列表（全部/等待中/可开启/已开启）、到期开启看内容 |
| 封存胶囊 | `pages/capsulecreate` | 标题、正文、开启期限（7 天~3 年）、寄给自己或好友 |
| 聊天搜索 | `pages/chatsearch` | 全局搜消息（我发的/别人发的/图片文件），从聊天页进入则只搜当前会话 |
| 编辑资料 | `pages/profileedit` | 头像上传、昵称、签名、校区/院系/年级、MBTI、兴趣标签、交友手册 |
| 群精华 | `pages/groupessence` | 查看群精华列表、复制内容、群主可移出 |
| 话题广场 | `pages/topics` | 搜话题、我关注的话题（长按取消）、最近 7 天热门话题榜 |
| 话题详情 | `pages/topic` | 话题帖子流、最新/最热切换、关注话题、上拉加载、转发 |
| 我的点赞 | `pages/liked` | 我点过赞的动态，再点♥ 取消赞（会从列表移除） |
| 群成员 | `pages/groupmembers` | 群成员全量列表、按昵称/院系/校区搜索、私聊、群主长按转让或移出 |
| 附近的人 | `pages/nearby` | 上报定位后看最近 24 小时在线位置的同学，按距离排序，可私聊 |

## 接口

统一走 `utils/api.js` 的 `request(action, data)`：

- 统一 `POST {API_BASE}/social`，body 里带 `action` 和 `token`
- 返回 `{ ok: true, ... }` 视为成功；`ok: false` 用 `message` 提示
- `401 / NOT_LOGGED_IN` 自动清本地 token 并跳登录页
- 图片上传封装在 `uploadFile()`：`media.prepare` → `PUT uploadUrl` → 拿到 `fileId`

## 当前没做的

- 树洞漂流瓶、时光胶囊已做；拍卖、远控只在 App 端
- 会话置顶/免打扰走服务端 `chat.flag`（`pinned` / `muted`），多端同步；`utils/store.js` 只在接口失败时兜底本地
- 语音、视频、文件消息都已接（`wx.getRecorderManager` 录音上传、`chooseMedia` 选视频 ≤60 秒/≤80MB、`chooseMessageFile` 选文件、`downloadFile + openDocument` 打开）
- 消息支持表情回应（长按 → 表情回应 → 选 8 个快捷表情，`chat.react`）；已发消息的气泡下方展示反应条，点自己的反应可取消
- 广场和帖子支持转发到聊天/朋友圈（`onShareAppMessage`）
- 话题体系已接：发动态可加最多 3 个话题（`tags`），帖子卡片上的 `#话题` 可点进话题页，话题可关注（`feed.topicFollow`）
- 我的点赞、话题广场入口在「我的」菜单里
- 附近的人需要定位权限：`wx.getLocation` → `user.location` 上报 → `user.nearby` 拉距离；`app.json` 已配 `permission.scope.userLocation` 和 `requiredPrivateInfos`
- 群成员页从群资料「全部成员」进入，支持搜索和群主管理，避免在群资料页长列表里翻人
- 食堂菜品不能编辑/删除（只能举报，累计 3 次自动转待审）
- 修改资料已支持头像/昵称/签名/校区/院系/年级/MBTI/兴趣/交友手册；还没做封面图与学校绑定入口
- 聊天页已支持撤回（2 小时内）、复制、引用回复、表情面板、群内 @ 提醒、聊天记录搜索、消息反应；群置顶消息与群精华已接（群主可操作）
- 评论支持楼中楼与点赞，通知中心按 评论 / 点赞 / @我 分类；还没做「关注」类通知（服务端只下发 `like` / `comment` / `mention` 三种 type）

## 已知坑

- 聊天里发的图片/视频/语音是私密媒体，直接拿 `imageUrl` 打开会 403；必须调 `media.url` 换带 `exp/sig` 的临时地址。`pages/chat` 已经这么做了（按 fileId 缓存，避免重复请求）。
- 小程序 `wx.request` 里 `PUT` 上传走的是 `media.prepare` 返回的 `uploadUrl`，query 里已带 token，不需要再加 header。
- 列表页统一用 `components/skeleton` 兜底首屏加载（`kind=feed|list`、`theme=dark` 用于树洞深色页），只在「首次加载且列表为空」时显示，刷新时不闪。
- 撤回后服务端返回 `recalled:true` 且 `text` 被清空，前端要把「自己撤回」和「对方撤回」区分显示；轮询里也要就地更新已存在的消息，否则撤回状态不会刷新。
- 语音、图片、视频都是私密媒体：播放/显示前要 `media.url` 换签名地址；文件要先 `downloadFile` 到本地再 `openDocument`，且下载域名必须在小程序后台白名单里。
- 消息表情回应存在消息 payload 的 `reactions`（emoji → uid 数组），轮询里要比较 `reactionKey` 才知有没有变化，只比 `recalled` 不会更新反应。
- 录音临时文件不一定带扩展名，`uploadFile(path, kind, mime, ext)` 第四个参数可以强制指定扩展名（语音传 `mp3`），否则服务端会存成奇怪后缀。

后续按「App 加了什么，小程序跟上」的规则补。
