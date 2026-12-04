# PocketAgent Windows 端架构梳理

梳理范围：`windows-app/` 全部源码（electron 主进程 + React 渲染层），不含 `node_modules`、`dist`、`release`。
梳理时间：2026-12-03。只做阅读与分析，未改动代码。

## 1. 一句话结论

这是一个 **Electron + React + Vite** 的本地 Agent 桌面端：主进程里用「插件内核 + 服务注册表」装配存储、LLM、工具、Agent，渲染层用「页面即插件」组织 UI，对话数据用追加式事件日志落盘。

整体分层是清楚的，Agent 的 turn/step 事件模型、JSONL 存储、可插拔 UI 都做得比较完整。但内核目前更像“装配层”而不是真正的依赖边界——业务模块之间仍然直接 `require`；同时有几处高风险问题（硬编码密钥、两个可逃逸的沙箱、卡片不落盘）需要优先处理。

## 2. 技术栈与构建

- Electron `^33.2.0`，React `^18.3.1`，Vite `^5.4.11`，TypeScript `^5.7.2`
- 外部 UI 插件在渲染层用 `@babel/standalone` 实时编译 JSX
- 打包：`electron-builder` → NSIS 安装包；`release/PocketAgent-Setup-1.0.0-x64.exe` 已成功产出（约 87 MB）
- 没有任何自动化测试；`scratch/` 下是一批手工验证脚本

构建链路本身是通的：`npm run dist` = 生成图标 → Vite 构建 `dist/` → electron-builder 打包。

## 3. 目录与职责

```
windows-app/
  electron/                  主进程（Node 环境，CommonJS）
    main.cjs                 应用生命周期、BrowserWindow、全部 IPC 路由
    preload.cjs              contextBridge，向渲染层暴露 window.pocket
    boot.cjs                 内核启动器：注册 runtime、扫描 host 插件、启动
    kernel.cjs               插件容器：清单、拓扑排序、服务注册、生命周期
    plugins/host/*.cjs       7 个宿主插件，按文件名顺序注册
    store.cjs                JSONL 事件日志存储 + 元数据
    llm.cjs                  OpenAI 兼容流式客户端
    agent.cjs                Agent turn/step 循环、waterfall、工具编排
    tools.cjs                19 个内置工具 + 自定义 HTTP + MCP 代理 + 小程序沙箱
    mcp.cjs                  极简 MCP JSON-RPC 客户端
    plugins.cjs              外部 UI 插件目录扫描 / 安装 / 删除
  src/                       渲染层（React + TS）
    App.tsx                  插件化外壳：标题栏 + 侧栏 + 当前页面
    Sidebar.tsx              侧栏与自绘标题栏
    ChatView.tsx             对话页：消息、流式、轮次导航、右侧栏
    Pages.tsx                工具 / 小程序 / MCP / 用量 / 数据 / 设置
    PluginPage.tsx           外部插件管理
    KernelPage.tsx           内核依赖图、服务表、装配日志
    Cards.tsx                卡片与小程序 UI 树渲染
    Markdown.tsx             轻量 Markdown 渲染
    store.ts                 单一 React store + Agent 事件流处理
    plugins/                 内置插件注册表、UI 套件、外部插件加载器
```

### 主进程模块关系

```
main.cjs
  └─ boot.boot()
       ├─ kernel.register(runtime)
       ├─ 扫描 electron/plugins/host/*.cjs（按文件名排序）
       │    10-store → 20-mcp → 30-tools → 40-llm → 50-agent
       │    → 60-user-plugins → 70-tool-guard
       ├─ kernel.resolve() 拓扑排序
       └─ kernel.start() 逐个 apply，provide 服务
  └─ S = { store, llm, agent, tools, mcp, plugins }  // 从内核取服务
  └─ createWindow() + 注册 IPC
```

`preload.cjs` 把能力分组暴露成 `window.pocket`：`win / db / llm / agent / tools / mini / mcp / plugins / kernel / store / native`。

## 4. 启动链路

1. `app.whenReady()` 后取 `app.getPath('userData')` 作为数据目录。
2. `boot.boot({ dataDir, pluginRoot })`：
   - 先注册 `runtime` 插件，提供 `dataDir / platform / electron / node`。
   - 扫描 `electron/plugins/host/`，逐个 `require` 并 `kernel.register`。
   - `resolve()` 根据 `inject` / `provide` 建依赖图并做 Kahn 拓扑排序；缺依赖或成环直接抛 `KernelError`。
   - `start()` 按顺序执行每个插件的 `apply(ctx)`，异步插件会被 `await`。
3. 任一 `critical: true` 插件失败会中断启动；`main.cjs` 捕获后走降级分支，直接 `require` 旧模块并重新 `init`，窗口仍然打开，内核页显示错误。
4. 装配完成后从内核取 6 个服务，创建无边框窗口，加载 `dist/index.html` 或 `VITE_DEV_SERVER_URL`。
5. 渲染层启动后 `db.snapshot()` 拉全量数据，并订阅 `agent:event`。

## 5. 一次对话的完整数据流

```
ChatView.doSend()
  → store.send(conversationId, text)
    → window.pocket.agent.send(payload)            [IPC invoke]
      → main.cjs 'agent:send'
        → agent.send(payload, sendEvent)
          → store.insertMessage(user)
          → store.insertMessage(assistant 占位)
          → 循环 step 1..maxSteps:
              buildSystemPrompt()
              store.messages() → deriveMessages()  // 取最近 40 条
              llm.streamChat(profile, messages, tools, onEvent, signal)
                → fetch /chat/completions (SSE)
                → 解析 reasoning_content / content / tool_calls / usage
              → 通过 event.sender.send('agent:event') 推给渲染层
              → 若有 tool_calls:
                  runGuards()                        // 外部守卫
                  waterfall('tools/pre-execute')
                  executeTool() 或 waterfall('tools/execute')
                  waterfall('tools/post-execute')
                  → 记录 tool/result
              → store.updateMessage(assistant, { steps, toolCalls })
          → turn/end + done
      → 渲染层收到 done 后 refresh() 拉全量快照
```

事件分三类：持久事件（`turn/start`、`step/start`、`tool/call`、`tool/result`、`done` 等）、实时事件（`agent/assistant-stream` 的 start/chunk/end）、waterfall（`agent/pre-step`、`llm/stream`、`tools/pre-execute`、`tools/execute`、`tools/post-execute`）。

`agent.cjs` 里对失败/取消的处理是完整的：流中断会给未执行的工具调用补 `TOOL_NOT_STARTED` / `ABORTED_BEFORE_DISPATCH`，取消用 `AbortController`，每个会话同时只允许一个 turn。

## 6. 存储模型

```
<userData>/
  meta.json                         设置、模型、集合（整体重写，原子替换）
  conversations/index.json          会话列表
  conversations/<id>/session.v1.jsonl   只追加事件日志
```

事件类型：`msg`（新增）、`msg.update`（补丁）、`msg.delete`、`conv.clear`。

读路径：`replay()` 逐行解析 JSONL 并投影出消息数组，结果缓存在 `msgCache`；遇到末尾截断行会停止并标记 `truncated`，对应“断电最多丢最后一行”的设计。写路径：`appendFileSync` 同步追加，保证函数返回时已落盘。

这套设计比“每次覆盖写整个 JSON”稳健很多，是这次架构里比较亮的部分。元数据和索引用 120ms 防抖 + `.tmp` 原子 rename。

## 7. 扩展面

- **宿主插件（主进程）**：`kernel.cjs` 支持 `inject / provide / critical / optionalInject`，有拓扑排序、环形依赖报错、服务注册表、单插件 stop/reload、状态快照。界面上有独立「内核」页展示依赖图和服务表。
- **外部 UI 插件（渲染层）**：`%APPDATA%/PocketAgent/plugins/<id>/plugin.js`，可写 JSX，Babel 编译后执行，导出的 `Component` 直接进入侧栏和路由。内置 8 个页面也都是同一种 `PocketPlugin` 结构。
- **自定义 HTTP 工具**：用户在设置里配 URL / 方法 / 参数模板，运行时替换 `{{key}}` 后 `fetch`。
- **MCP**：`mcp_<id>_invoke` 通用入口 + 已缓存工具的直连定义；支持 POST JSON-RPC 与 `text/event-stream` 回退。
- **小程序**：模型生成 JS 代码，存进 `miniApps` 集合，运行时用 Node `vm` 执行，返回 `{ view, state, logs, notifications }` 的 UI 树。
- **卡片**：`show_card` / `show_info` 通过 bus 发 `card` 事件，前端 `Cards.tsx` 渲染 web/list/stat/markdown/links/steps/confirm/ui 等类型。

## 8. 前端结构

`App.tsx` 只做三件事：维护当前页面、合并内置与外部插件、给当前插件注入 `{ store, setPage }`。每个页面用 `ErrorBoundary` 包住，单个插件崩溃不会带崩整个壳。

`store.ts` 是唯一状态源：
- `snap`：主进程全量快照（会话、消息、模型、集合、设置）。
- `liveContent / liveReasoning / liveTools / liveCards / liveMsgIds`：按会话 id 存放的流式缓冲。
- 收到 `agent/assistant-stream` 时增量拼接；收到 `done` 后清空实时缓冲并 `refresh()`。
- `send()` 把当前设置里的模型和工具开关一起传给主进程。

`ChatView` 把每条助手消息渲染成：思考折叠行 → 工具折叠行 → Markdown 正文 → 卡片 → 操作条；流式期间额外渲染一个 `AssistantBlock`。

## 9. 做得好的地方

- **追加式事件日志**：写入 O(1)、崩溃可恢复、可重放，且已提交文件不覆盖，符合 Agent 场景“模型看到的就是已记录的”。
- **turn/step 事件模型**：持久事件、实时事件、waterfall 分层明确，失败时补齐工具结果，取消语义完整。
- **插件化 UI**：内置页和外部插件走同一套接口，外部插件不用重编译主程序。
- **内核可观测**：依赖图、服务表、装配日志、单插件 reload 都能在界面看到。
- **安全基线**：`contextIsolation: true`、`nodeIntegration: false`、preload 白名单式暴露 API，比直接开 Node 集成好很多。
- **构建产物可用**：安装包、便携包、图标、NSIS 自定义脚本都已跑通。

## 10. 问题清单

### P0：建议优先处理

1. **硬编码的真实 API Key**
   `electron/store.cjs:264` 在默认模型里写死了一个 `sk-POs8...` 的 TeleAI 密钥。安装包会把密钥分发给所有用户，存在被盗刷和泄露风险。
   建议：删除默认密钥、改为首次启动引导填写，并立刻在服务商侧轮换该密钥。

2. **卡片 iframe 的 sandbox 组合等于没沙箱**
   `src/Cards.tsx:307`：
   ```tsx
   <iframe srcDoc={card.html} sandbox="allow-scripts allow-same-origin" />
   ```
   `allow-scripts + allow-same-origin` 是已知的危险组合：iframe 与父页面同源，脚本可以访问 `parent.document`，进而拿到 `parent.pocket` 的全部原生能力（读写数据库、写文件、打开程序）。而 `card.html` 直接来自模型输出，提示注入即可触发。
   建议：去掉 `allow-same-origin`（或改用独立 origin / `srcdoc` 前做白名单清洗），并加 CSP。

3. **小程序 `vm` 沙箱可逃逸到主进程**
   `electron/tools.cjs:546-581` 把宿主的 `Object / Function / Array` 等直接放进 sandbox。已用与代码相同的构造方式验证：
   ```js
   Object.constructor('return process')().version   // 返回宿主 Node 版本
   ```
   也就是说，AI 生成的小程序代码可以拿到主进程的 `process`，进而为所欲为。README 里“Node vm 沙箱”的表述会让人误以为安全。
   建议：不要复用宿主内建对象；改用 `isolated-vm`、独立 `utilityProcess` / Worker，或在渲染层的无同源 iframe 里跑；同时限制执行时长与内存。

### P1：功能与安全上的实质问题

4. **卡片没有持久化，刷新即消失**
   `agent.cjs:217` 定义了 `pendingCards = []`，但全文没有任何地方往里 push；`bus.card` 只发实时事件（`agent.cjs:201`），最终 `store.updateMessage(..., { cards: pendingCards })` 写进去的永远是空数组。前端 `ChatView` 在 `done` 后会清空 `liveCards` 并重新拉快照，于是刚展示的卡片全部消失。
   建议：在 `toolCtx.bus.card` 里同时 `pendingCards.push(c)`，或让 `show_card` 工具返回卡片并写入 step。

5. **第一轮请求会带一条空的 assistant 消息**
   `agent.cjs:207-212` 先插入空的 assistant 占位消息，随后 `store.messages()` + `deriveMessages()` 会把它也带进 API 请求。部分 OpenAI 兼容服务会拒绝 `content` 为空且没有 `tool_calls` 的 assistant 消息。
   建议：`deriveMessages` 跳过 `content` 为空且无工具调用的 assistant 记录。

6. **工具守卫可以被绕过，而且规则本身不生效**
   - `main.cjs:192` 的 `tools:run` 直接调 `S.tools.executeTool`，完全不走 `runGuards` / waterfall；渲染层或外部插件可以绕过所有策略。
   - `70-tool-guard.cjs:48-53` 的 `desktop_open` 只在“既不是 URL、也不是文档、且包含 `..`”时才拦截，等于允许打开任意 exe / 绝对路径，和注释里“只允许 http/https 与常见文档”不一致。
   - `SAFE_WRITE_ROOT`（`70-tool-guard.cjs:17`）和 `blocked` 数组（`:32`）都没有真正使用。
   建议：把守卫下沉到 `executeTool` 内部统一执行；`desktop_open` 改为白名单；`desktop_save_file` 在工具内部再次校验目标路径。

7. **没有单实例锁，双开可能写坏数据**
   `main.cjs` 没有 `app.requestSingleInstanceLock()`。两个实例同时追加同一个 `session.v1.jsonl`、同时覆盖 `meta.json`，会造成消息交错或设置丢失。
   建议：启动时申请单实例锁，第二个实例聚焦已有窗口。

8. **退出时没有 flush，最后 120ms 的元数据可能丢**
   `store.flushAll()` 已实现（`store.cjs:392`），但全项目没有调用点，也没有 `before-quit` / `will-quit` 监听。防抖窗口内的设置、索引写入在退出时可能丢失。
   建议：在 `app.on('before-quit')` 调 `store.flushAll()`。

9. **快照是全量的，随数据增长线性变重**
   `store.snapshot()`（`store.cjs:401-425`）会把**所有会话的所有消息**克隆后通过 IPC 发给渲染层；每次 `done`、每次 `error` 都会触发一次。会话和消息一多，IPC 序列化和前端内存都会明显上升。
   建议：快照只带会话列表和当前会话消息；其余按需分页/懒加载。

10. **`updateMessage` 会遍历所有会话并可能触发磁盘重放**
    `store.cjs:529-539` 对每条消息更新都从第一个会话开始找，`cached()` 在冷缓存时会 `replay()` 整个 JSONL。消息越多、会话越多，更新越慢。
    建议：维护 `messageId -> conversationId` 索引，或让调用方直接传 `conversationId`。

11. **会话 id 没有参与 `idSeq` 恢复，重启后可能重复**
    `store.cjs:284-296` 只从消息、模型、集合项里取最大 id，没有遍历 `conversations`。如果最后一个会话还没有消息，重启后 `nextId()` 可能再次发出同一个会话 id，导致索引里出现重复会话。
    建议：把 `conversations` 的 id 也纳入 `maxId` 计算。

### P2：兼容性、健壮性与工程化

12. **MCP 客户端缺少 initialize / session 握手**
    `mcp.cjs` 直接 POST `tools/list`，没有 `initialize`，也不回传 `Mcp-Session-Id`。不少 Streamable HTTP MCP 服务器会因此拒绝请求。工具缓存也只有先手动 `listTools` 后才有，第一轮对话只能看到通用 `invoke` 入口。
    建议：补 `initialize` 与 session header，启动时预拉一次工具列表。

13. **插件目录的路径校验不够严**
    - `main.cjs:224-230` 的 `plugins:read` 用 `startsWith(root)` 判断，没有补路径分隔符，`.../plugins-evil` 这类前缀相同的目录可以绕过；目录内符号链接也能指向外部。
    - `plugins.cjs:47-54` 的 `remove()` 对 id 只做了字符清洗，`.` 或空字符串会解析成插件根目录本身，可能把整个 `plugins/` 删掉。
    建议：统一用 `path.relative` + 分隔符校验，并拒绝 `.`、`..`、空 id；解析真实路径后再判断是否在根目录内。

14. **外部插件拥有完整原生权限**
    `src/plugins/loader.tsx:49` 用 `new Function` 执行插件代码，插件可直接访问 `window.pocket`，没有权限声明或用户授权。作为“本地可信插件”可以接受，但应在文档和 UI 里明确提示，不要把它当成沙箱。

15. **没有 CSP**
    `index.html` 没有 `Content-Security-Policy`。结合卡片 iframe 和远程图片，建议至少限制 `script-src 'self'`、`connect-src` 与 `img-src`。

16. **达到最大步数时没有提示**
    `agent.cjs:222` 的循环跑满 `maxSteps` 后会正常结束，但不会产生 `turnError`，用户看到的是“回答到一半停了”。建议补一个 `MAX_STEPS_REACHED` 的提示事件。

17. **内核的“依赖注入”目前偏装饰性**
    `agent.cjs` 顶部直接 `require('./store.cjs')`、`require('./llm.cjs')`、`require('./tools.cjs')`；`tools.cjs` 也直接 `require('./store.cjs')`、`require('./mcp.cjs')`。内核负责启动顺序和状态展示，但并没有真正隔离依赖。`reload` 也不会清掉这些模块的 `require.cache`，所以热重载只是重新 `apply`，不是重新加载实现。
    建议：要么接受“内核 = 装配 + 可观测”的定位并在文档里写清楚，要么把模块改成 `apply(ctx)` 内取服务。

18. **关键插件失败后的降级路径会重复初始化**
    `main.cjs:121-128` 在内核失败后直接 `require` 并再次 `store.init(dataDir)`、`plugins.init(dataDir)`。如果失败发生在 store 已经启动之后，会二次读取/重写元数据，状态可能不一致。
    建议：降级前先判断哪些服务已经可用，只补缺失的。

19. **一些界面文案是写死的**
    `ChatView.tsx:188` 固定显示 `DeepSeek-V4.1-Flash · WorkBuddy · High`；`:511` 的 tok/s 是用 `sessionTokens / round(sessionTokens/180)` 算出来的，结果恒为约 180。建议改为真实模型名和真实速率，或先隐藏。

20. **流式期间工具行会重复渲染**
    `ChatView.tsx:411` 让已落盘的 assistant 占位消息也渲染 `liveTools`，而 `:420-432` 又渲染了一个流式 `AssistantBlock`，两个块都拿到同一份 `sTools`，所以工具调用进行中会看到两套相同的工具折叠行。建议占位消息在流式期间不渲染工具，或只保留一个流式块。

21. **工程化缺口**
    - `windows-app/` 目前完全没有纳入 git（`git ls-files windows-app` 为 0），而 `.gitignore` 也没有排除它；一旦 `git add .`，`node_modules/` 和 87 MB 的 `release/` 都会进仓库。建议单独加 `windows-app/.gitignore` 并尽快提交源码。
    - 没有单元测试/集成测试；`scratch/` 里的脚本是手工验证，建议把 Agent 循环、store 重放、守卫规则做成可重复的测试。
    - `web_search` 依赖抓取 Bing 结果页的 HTML（`tools.cjs:167-180`），页面结构一变就失效，建议换成正式搜索 API 或至少加解析失败兜底。
    - `desktop_save_file` 的描述说“保存到桌面”，实际写的是 `Documents/PocketAgent`（`tools.cjs:688-696`），文案与行为不一致。

## 11. 建议的处理顺序

1. **先止血**：删除并轮换硬编码密钥；修复卡片 iframe 的 `allow-same-origin`；替换小程序 `vm` 沙箱。
2. **修数据正确性**：卡片落盘、跳过空 assistant 占位、单实例锁、退出 flush、会话 id 恢复。
3. **统一安全边界**：把工具守卫下沉到 `executeTool`，补 `desktop_open` 白名单与插件路径校验，加 CSP。
4. **解决扩展性**：快照按会话裁剪、消息 id 索引、MCP 握手与工具预拉取。
5. **工程化**：把 `windows-app` 纳入版本控制、补测试、清理写死的界面文案。

## 12. 附：验证记录

- 小程序沙箱逃逸：在与 `tools.cjs` 相同的 `vm.createContext({ Object, JSON, ... })` 构造下执行 `Object.constructor('return process')().version`，返回宿主 Node 版本 `v22.23.5`，确认可拿到主进程 `process`。
- 构建产物：`release/PocketAgent-Setup-1.0.0-x64.exe` 存在（87,180,077 字节），说明当前 `dist` 打包链路可用。
- 卡片持久化：`grep pendingCards` 只有定义和读取，没有任何写入点；`store.updateMessage` 写入的 `cards` 恒为空数组。
- 硬编码密钥：`grep -E "sk-[A-Za-z0-9]{20,}"` 仅命中 `electron/store.cjs:264`。
