# PocketAgent 社交 · Web 前端

把安卓端社交模块（`app/src/main/java/com/pocketagent/app/ui/screens/im/`）按同一套信息架构和配色复刻成 Web 版，先跑本地模拟数据，Go 后端 `/social` 就绪后直接切换数据源。

## 跑起来

纯静态，没有构建步骤。直接双击 `index.html`，或者在项目根目录起个静态服务：

```powershell
python -m http.server 8899 --directory web
```

然后访问 `http://127.0.0.1:8899`。手机宽度下是全屏，桌面上会套一个 390×844 的设备框。

## 目录

```
web/
  index.html        设备外壳 + 状态栏 + 三块挂载点
  css/app.css       设计令牌与全部样式
  js/mock.js        模拟数据（字段名对齐 SocialModels.kt）+ 本地持久化
  js/api.js         协议客户端，mock / live 双模式
  js/app.js         路由、五个 Tab、聊天页、帖子详情、发帖弹层
  assets/feed/      广场示例配图
  preview/          各页面截图（375×812 视口渲染）
```

## 已复刻的功能

- **消息**：会话列表（置顶、未读角标、免打扰、连续聊天天数、草稿提示）、会话内搜索、聊天页（气泡、时间分隔、系统提示、AI 助手淡紫气泡、回车发送、输入法自适应高度、对方回消息模拟）
- **通讯录**：新的朋友、群聊、添加朋友、可能认识的同学横滑卡、按拼音首字母分组的字母索引、好友资料页（发消息 / 通过验证 / 备注 / 权限）
- **广场**：推荐/最新/关注/热门排序、7 个分类筛选、帖子卡（匿名、精选、图片九宫格、商品卡、组队卡、话题标签）、点赞 / 收藏 / 加入组队、发帖弹层、关键词过滤
- **帖子详情**：全文、评论列表、评论点赞、发评论
- **发现**：四个分区共 33 个入口，图标色与安卓端 `ImColors.icon*` 一致
- **我**：资料卡、动态/好友/获赞统计、我的动态、我的收藏、数据源切换、重置演示数据

配色直接取自代码：聊天/通讯录用 `ImUi.kt` 的 `ImColors`（`#07C160` / `#95EC69` / `#EDEDED` / `#FA5151`），广场用 `SquareUi.kt` 的 `SquareColors`（`#0EAD69` / `#17211C` / `#F3F6F4`），圆角与间距参考 `PocketTokens.kt`。

## 接后端

协议与安卓端完全一致：`POST { endpoint }`，body 是 `{ action, token, ...参数 }`，返回 `{ ok: true, ... }` 或 `{ ok: false, reason, message }`。

切换方式：「我 → 数据源」点一下，或控制台执行：

```js
SocialApi.setMode('live');
SocialApi.setEndpoint('http://101.201.51.220/social');
localStorage.setItem('pa.social.token', '<auth.register 拿到的 token>');
```

`js/api.js` 已经把 action 包成了语义方法（`conversations()`、`messages()`、`feed()`、`like()`…），后端字段或命名有出入时只改这一层，界面层不动。

已对齐的 action：

| 界面 | action |
| --- | --- |
| 我的资料 | `auth.me` |
| 会话 / 消息 / 发送 | `chat.list` `chat.messages` `chat.send` |
| 通讯录 / 好友申请 / 推荐 | `friend.list` `friend.requests` `friend.suggestions` `friend.accept` |
| 广场 / 详情 / 互动 | `feed.list` `feed.detail` `feed.like` `feed.favorite` `feed.comments` `feed.comment` `feed.publish` |
| 互动消息 | `notify.list` |

mock 模式的数据写在 `localStorage` 的 `pa.social.mock.v1`，随时可以在「我 → 重置本地演示数据」清空。

## 还没做的

- 音视频通话、语音消息、图片/视频上传（`media.prepare` / `media.upload` 未接）
- 群管理（成员、公告、慢速模式、精华消息）
- 灵魂匹配、漂流瓶、辩论擂台、时光胶囊等「发现」页里的玩法页，目前点击只给提示
- 桌面端宽屏双栏布局（安卓平板端有 `wideDetailSlide`，Web 版暂时只做单栏）——桌面版已单独做成 `desktop.html`，见下节

## 桌面版 desktop.html

`index.html` 是手机宽度的设备壳；`desktop.html` 是面向电脑的宽屏版（1440×900 三栏），单独一个文件，不依赖 `css/`、`js/`。

- **布局**：左导轨 76（消息 / 广场 / 通讯录 / 发现 + 未读角标 + 深色开关）/ 中栏列表 348 / 主区弹性 + 右栏 300
- **四个视图**：广场（帖子列表 → 正文阅读 + 评论）、消息（会话列表 + 聊天线程 + 群资料）、通讯录（字母索引 + 联系人 + 新朋友申请）、发现（主推横条 + 12 个入口 + 本周活动）
- **深浅双主题**：右下角月亮图标切换，`[data-theme="dark"]` 覆盖 token，结构不变
- **hash 入口**：`desktop.html#msg` / `#contacts` / `#explore` / `#dark`，方便截图与直接跳转
- **配图**：`assets/feed/` 复用广场示例图，`assets/desktop/` 是另外四张校园实拍

数据目前是页面内的示例数据；接后端时按上面同一套 `action` 协议替换，布局层不用改。

```powershell
python -m http.server 8899 --directory web
# 打开 http://127.0.0.1:8899/desktop.html
```