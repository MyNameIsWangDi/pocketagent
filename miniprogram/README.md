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
| 广场 | `pages/index` | 分类切换、下拉刷新、上拉加载、点赞、进详情 |
| 动态详情 | `pages/post` | 全文、图片预览、评论列表、发评论、点赞 |
| 发布 | `pages/publish` | 文字 + 最多 9 图（先 `media.prepare` 再 PUT 上传）+ 分类 + 匿名 |
| 消息 | `pages/messages` | 会话列表、未读数、底部 tab 红点 |
| 聊天 | `pages/chat` | 取历史、3.5 秒轮询、发文字、发图片、已读上报 |
| 通讯录 | `pages/contacts` | 好友列表 / 群聊列表，一键开会话 |
| 我的 | `pages/profile` | 资料卡、我的动态、改签名、退出登录 |

## 接口

统一走 `utils/api.js` 的 `request(action, data)`：

- 统一 `POST {API_BASE}/social`，body 里带 `action` 和 `token`
- 返回 `{ ok: true, ... }` 视为成功；`ok: false` 用 `message` 提示
- `401 / NOT_LOGGED_IN` 自动清本地 token 并跳登录页
- 图片上传封装在 `uploadFile()`：`media.prepare` → `PUT uploadUrl` → 拿到 `fileId`

## 当前没做的

- 用户主页、树洞、食堂、拍卖、远控等模块只在 App 端
- 语音、视频、文件消息（后端支持，小程序端未接录音与文件选择）
- 收藏列表、编辑更多资料字段

后续按「App 加了什么，小程序跟上」的规则补。
