# PocketAgent · Windows 桌面版

把 Android 的 PocketAgent 搬到 Windows：同一个 Agent 循环、同一套工具、同一套「霜蓝」设计语言，界面按桌面重新设计。

## 快速开始

### 方式一：装 exe（推荐）

双击 `release\PocketAgent-Setup-1.0.0-x64.exe`（83 MB）：

- 安装向导可选安装目录（默认 `%LOCALAPPDATA%\Programs\PocketAgent`）
- 自动创建**桌面快捷方式** + **开始菜单项**
- 装完可勾选「立即运行」
- 控制面板「应用和功能」里可正常卸载，卸载会保留你的对话数据

如需静默部署（企业批量）：

```powershell
.\PocketAgent-Setup-1.0.0-x64.exe /S /D=C:\Apps\PocketAgent
```

### 方式二：源码运行

```powershell
cd windows-app
npm install
npm run dev            # 开发模式（Vite 热更新）
npm start              # 生产模式
```

### 重新生成安装包

```powershell
cd windows-app
npm run dist           # 生成 release\PocketAgent-Setup-<版本>-x64.exe
npm run dist:portable  # 生成免安装单文件 exe
```

> [!NOTE]
> 打包首次运行会从镜像下载 electron / winCodeSign / NSIS。若在无管理员权限的机器上遇到
> `Cannot create symbolic link ... darwin\...`，先用 7za 预解压一次（排除 macOS 符号链接）：
> `7za x winCodeSign-2.6.0.7z -o<Cache>\winCodeSign-2.6.0 -y -snld`

首次启动没有模型时，会自动进入「设置 → 添加模型」，内置 DeepSeek / OpenAI / 硅基流动 / TeleAI / 本地 Ollama 预设。

## 功能对照

| 能力 | Android | Windows |
|---|---|---|
| 流式对话（含思考流） | ✅ | ✅ 同样解析 `reasoning_content` |
| Agent 多步循环 + 工具编排 | ✅ | ✅ 快速 12 / 专家 12·24·48 / 极速 6 步 |
| 实用工具 13 个 | ✅ | ✅ 时间、计算、搜索、抓网页、备忘、记账、提醒、计划、卡片、小程序 |
| 手机操控 6 个 | ✅ 无障碍 | ↔ 换成 **桌面能力**：打开程序、剪贴板、通知、系统信息、列文件、存文件 |
| MCP 远端工具 | ✅ | ✅ Streamable HTTP / SSE 回退 |
| 小程序（JS 沙箱 + UI 树） | ✅ Rhino | ✅ Node `vm` 沙箱，同一套 45+ 组件 UI 树 |
| 卡片渲染（show_card / show_info） | ✅ | ✅ web/list/stat/markdown/links/steps/confirm/ui |
| 用量统计 | ✅ | ✅ 按模型聚合 + 最近记录 |
| 角色 / 技能 / 流程钩子 | ✅ | 精简（角色提示词可后续接入） |
| **可插拔 UI** | — | ✅ **外部 `plugin.js` 直接增加页面，无需重新编译** |

## 可插拔 UI（本版新增）

每个页面都是一个插件。内置 8 个：对话、小程序、工具、MCP、用量、本地数据、设置、插件。

外部插件目录：`%APPDATA%\PocketAgent\plugins\<id>\`

```
plugins/
  hello/
    plugin.js       # 必须：ES 模块，可写 JSX
    manifest.json   # 可选：id / name / icon / order / nav
```

最小插件：

```jsx
export default {
  id: 'hello',
  name: '你好插件',
  icon: '👋',
  order: 200,
  nav: true,
  description: '示例',
  Component: ({ store, ui }) => {
    const [n, setN] = React.useState(0);
    return (
      <div className="page"><div className="page-inner">
        <ui.Title sub="来自外部插件">你好，PocketAgent</ui.Title>
        <ui.Panel>
          <ui.Text>对话数：{store.snap.conversations.length}</ui.Text>
          <ui.Row style={{ marginTop: 12 }}>
            <ui.Btn variant="primary" onClick={() => setN(n + 1)}>点我 {n}</ui.Btn>
          </ui.Row>
        </ui.Panel>
      </div></div>
    );
  }
};
```

在 App 内「插件」页可一键安装示例、打开目录、启用/禁用、删除。插件 JSX 由内置 Babel 实时编译，`ui.*` 组件自动继承霜蓝主题与深浅色。

## 目录

```
windows-app/
  electron/
    main.cjs       # 主进程：窗口、IPC、截图调试
    preload.cjs    # 安全桥 window.pocket
    store.cjs      # JSON 单文件数据库
    llm.cjs        # OpenAI 兼容流式客户端
    agent.cjs      # Agent 循环
    tools.cjs      # 19 个内置工具 + 小程序沙箱 + MCP/自定义
    mcp.cjs        # MCP JSON-RPC 客户端
    plugins.cjs    # 插件扫描 / 安装 / 删除
  src/
    App.tsx        # 插件化外壳
    Sidebar.tsx    # 侧栏 + 标题栏
    ChatView.tsx   # 对话页
    Pages.tsx      # 工具 / 小程序 / MCP / 用量 / 数据 / 设置
    PluginPage.tsx # 插件管理
    Cards.tsx      # 卡片 + 小程序 UI 树渲染
    Markdown.tsx   # 轻量 Markdown
    plugins/       # 插件注册表 + UI 套件 + 加载器
    styles.css     # 霜蓝设计令牌
```

## 设计

沿用 `docs/霜蓝UI设计规范.md`：`#F3F4FC` 冷白底 + 左上冷蓝光晕、`#4A5FE0` 品牌蓝、`#FF7A5C` 珊瑚点缀；shell 32 / card 22 / inner 12 圆角；玻璃胶囊顶栏与侧栏。桌面版新增：自绘标题栏、可收起侧栏、双栏对话宽度约束、深色模式全套令牌。

## 调试

```powershell
$env:POCKET_SHOT="F:\shots"; npx electron .   # 启动后自动截图 6 个页面并退出
$env:VITE_DEV_SERVER_URL="http://localhost:5199/"; npx electron .
```
