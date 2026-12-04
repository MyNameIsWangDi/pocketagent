const path = require('path');
const fs = require('fs');
const os = require('os');
const { app, BrowserWindow, ipcMain, shell, clipboard, Notification, nativeTheme, dialog } = require('electron');

const store = require('./store.cjs');
const llm = require('./llm.cjs');
const agent = require('./agent.cjs');
const mcp = require('./mcp.cjs');
const plugins = require('./plugins.cjs');
const boot = require('./boot.cjs');

/** 内核启动后从这里取服务，避免模块间硬编码依赖 */
let S = null;
let bootError = null;

let win = null;

// Windows 通知需要 AppUserModelID，否则任务栏通知会显示 electron.app.*
if (process.platform === 'win32') app.setAppUserModelId('com.pocketagent.windows');

const ICON_PATH = path.join(__dirname, '..', 'build', 'icon.ico');

/** 调试：POCKET_SHOT=<dir> 时启动后截图各页面。 */
async function captureShots() {
  const dir = process.env.POCKET_SHOT;
  const fsx = require('fs');
  const p = require('path');
  fsx.mkdirSync(dir, { recursive: true });
  const wait = (ms) => new Promise((r) => setTimeout(r, ms));
  await wait(1600);
  const shots = [
    ['01-settings', null],
    ['02-chat', '对话'],
    ['03-tools', '工具'],
    ['04-miniapps', '小程序'],
    ['05-plugins', '插件'],
    ['06-usage', '用量'],
    ['07-kernel', '内核']
  ];
  for (const [name, navLabel] of shots) {
    if (navLabel) {
      await win.webContents.executeJavaScript(`(() => {
        const items = [...document.querySelectorAll('.nav-item')];
        const t = items.find(el => el.textContent.trim().includes(${JSON.stringify(navLabel)}));
        if (t) t.click();
        return !!t;
      })()`);
      await wait(700);
    }
    const img = await win.webContents.capturePage();
    fsx.writeFileSync(p.join(dir, name + '.png'), img.toPNG());
  }
  app.quit();
}

function createWindow() {
  win = new BrowserWindow({
    width: 1360,
    height: 900,
    minWidth: 980,
    minHeight: 640,
    show: false,
    backgroundColor: '#F3F4FC',
    icon: fs.existsSync(ICON_PATH) ? ICON_PATH : undefined,
    titleBarStyle: 'hidden',
    titleBarOverlay: false,
    frame: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false
    }
  });

  const devUrl = process.env.VITE_DEV_SERVER_URL;
  if (devUrl) {
    win.loadURL(devUrl);
  } else {
    win.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  }

  win.once('ready-to-show', () => {
    win.show();
    if (process.env.POCKET_SHOT) captureShots();
  });

  win.webContents.setWindowOpenHandler(({ url }) => {
    shell.openExternal(url);
    return { action: 'deny' };
  });

  win.webContents.on('console-message', (_e, level, message, line, source) => {
    console.log('[renderer]', level, message, source + ':' + line);
  });
  win.webContents.on('render-process-gone', (_e, d) => console.log('[crash]', JSON.stringify(d)));
  win.webContents.on('did-fail-load', (_e, code, desc, url) => console.log('[fail-load]', code, desc, url));
}

app.whenReady().then(async () => {
  const dataDir = app.getPath('userData');

  // 通过内核装配全部插件：runtime → store → mcp → llm → tools → agent → userPlugins
  try {
    await boot.boot({
      dataDir,
      pluginRoot: __dirname,
      onLog: (msg, level) => console.log('[kernel]', level, msg)
    });
    const k = boot.getKernel();
    S = {
      store: k.getService('store'),
      llm: k.getService('llm'),
      agent: k.getService('agent'),
      tools: k.getService('tools'),
      mcp: k.getService('mcp'),
      plugins: k.getService('userPlugins')
    };
    const st = boot.status();
    console.log('[kernel] 装配完成: ' + st.active + '/' + st.total + ' 个插件');
  } catch (e) {
    bootError = e;
    console.error('[kernel] 启动失败:', e.kind || '', e.message);
    // 关键插件失败 → 仍然开窗口，让用户在内核页面看到报错
    const tools = require('./tools.cjs');
    S = { store, llm, agent, plugins, tools, mcp };
    try { await store.init(dataDir); plugins.init(dataDir); } catch { /* ignore */ }
  }

  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

/* ------------------------------------------------------------------ window */

ipcMain.handle('win:minimize', () => win && win.minimize());
ipcMain.handle('win:toggleMaximize', () => {
  if (!win) return false;
  if (win.isMaximized()) win.unmaximize();
  else win.maximize();
  return win.isMaximized();
});
ipcMain.handle('win:close', () => win && win.close());
ipcMain.handle('shell:openExternal', (_e, url) => shell.openExternal(url));

/* ------------------------------------------------------------------- store */

ipcMain.handle('db:snapshot', () => S.store.snapshot());
ipcMain.handle('db:setting', (_e, key, value) => S.store.setSetting(key, value));
ipcMain.handle('db:conversation:create', (_e, payload) => S.store.createConversation(payload));
ipcMain.handle('db:conversation:update', (_e, id, patch) => S.store.updateConversation(id, patch));
ipcMain.handle('db:conversation:delete', (_e, id) => S.store.deleteConversation(id));
ipcMain.handle('db:conversation:clear', (_e, id) => S.store.clearMessages(id));
ipcMain.handle('db:message:delete', (_e, id) => S.store.deleteMessage(id));
ipcMain.handle('db:message:update', (_e, id, patch) => S.store.updateMessage(id, patch));
ipcMain.handle('db:message:insert', (_e, msg) => S.store.insertMessage(msg));
ipcMain.handle('db:profile:save', (_e, profile) => S.store.saveProfile(profile));
ipcMain.handle('db:profile:delete', (_e, id) => S.store.deleteProfile(id));
ipcMain.handle('db:collection:save', (_e, name, item) => S.store.saveCollectionItem(name, item));
ipcMain.handle('db:collection:delete', (_e, name, id) => S.store.deleteCollectionItem(name, id));
ipcMain.handle('db:collection:list', (_e, name) => S.store.listCollection(name));
ipcMain.handle('db:usage:add', (_e, rec) => S.store.addUsage(rec));
ipcMain.handle('db:reset', () => S.store.resetAll());

/* --------------------------------------------------------------------- llm */

ipcMain.handle('llm:test', async (_e, profile) => S.llm.testConnection(profile));
ipcMain.handle('llm:models', async (_e, baseUrl, apiKey) => S.llm.fetchModels(baseUrl, apiKey));

/* -------------------------------------------------------------------- chat */

ipcMain.handle('agent:send', async (event, payload) => {
  return S.agent.send(payload, (evt) => {
    if (event.sender && !event.sender.isDestroyed()) {
      event.sender.send('agent:event', evt);
    }
  });
});
ipcMain.handle('agent:regenerate', async (event, payload) => {
  return S.agent.send({ ...payload, regenerate: true }, (evt) => {
    if (event.sender && !event.sender.isDestroyed()) {
      event.sender.send('agent:event', evt);
    }
  });
});
ipcMain.handle('agent:cancel', (_e, conversationId) => S.agent.cancel(conversationId));
ipcMain.handle('agent:cancelAll', () => S.agent.cancelAll());
ipcMain.handle('agent:running', () => S.agent.runningIds());

/* ------------------------------------------------------------------- tools */

ipcMain.handle('tools:catalog', () => S.tools.toolCatalog());
ipcMain.handle('tools:run', async (_e, name, args) => S.tools.executeTool(name, args));
ipcMain.handle('mini:run', async (_e, appId, action, payload) => {
  const { runMiniApp } = require('./tools.cjs');
  const app2 = S.store.listCollection('miniApps').find((a) => a.id === Number(appId));
  if (!app2) return { ok: false, error: '未找到该小程序' };
  const r = runMiniApp(app2, action || 'init', payload || {}, { bus: { card() {}, plan() {}, miniApp() {} } });
  if (r.error) return { ok: false, error: r.error };
  return { ok: true, view: r.view, state: r.state, logs: r.logs, notifications: r.notifications };
});

/* --------------------------------------------------------------------- mcp */

ipcMain.handle('mcp:listTools', (_e, server) => S.mcp.listTools(server));
ipcMain.handle('mcp:call', (_e, server, tool, args) => S.mcp.callTool(server, tool, args));

/* ------------------------------------------------------------------ kernel */

ipcMain.handle('kernel:status', () => {
  const s = boot.status();
  return {
    ...s,
    bootError: bootError ? { kind: bootError.kind, message: bootError.message } : null
  };
});
ipcMain.handle('kernel:validate', () => boot.validate());
ipcMain.handle('kernel:reload', (_e, id) => boot.reloadPlugin(id));
ipcMain.handle('kernel:stop', (_e, id) => boot.stopPlugin(id));
ipcMain.handle('store:stats', () => S.store.stats());

/* ----------------------------------------------------------------- plugins */

ipcMain.handle('plugins:list', () => S.plugins.list());
ipcMain.handle('plugins:read', (_e, file) => {
  // 仅允许读取插件目录内的文件
  const root = S.plugins.pluginDir();
  const resolved = path.resolve(String(file));
  if (!resolved.startsWith(path.resolve(root))) throw new Error('拒绝访问插件目录以外的文件');
  return fs.readFileSync(resolved, 'utf8');
});
ipcMain.handle('plugins:remove', (_e, id) => S.plugins.remove(id));
ipcMain.handle('plugins:installSample', () => S.plugins.installSample());
ipcMain.handle('plugins:openFolder', () => shell.openPath(S.plugins.pluginDir()));
ipcMain.handle('plugins:dir', () => S.plugins.pluginDir());

/* ------------------------------------------------------------------ native */

ipcMain.handle('native:clipboardRead', () => clipboard.readText());
ipcMain.handle('native:clipboardWrite', (_e, text) => { clipboard.writeText(String(text ?? '')); return true; });
ipcMain.handle('native:notify', (_e, title, body) => {
  if (Notification.isSupported()) new Notification({ title: String(title || 'PocketAgent'), body: String(body || '') }).show();
  return true;
});
ipcMain.handle('native:pickDirectory', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'] });
  return r.canceled ? null : r.filePaths[0];
});
ipcMain.handle('native:theme', (_e, mode) => { nativeTheme.themeSource = mode; return true; });
ipcMain.handle('native:saveText', async (_e, suggested, text) => {
  const r = await dialog.showSaveDialog(win, { defaultPath: suggested });
  if (r.canceled || !r.filePath) return null;
  fs.writeFileSync(r.filePath, text, 'utf8');
  return r.filePath;
});

/* ------------------------------------------- 文件浏览 / 预览（只读，供右侧栏用） */

function defaultWorkspaceDir() {
  const dir = path.join(os.homedir(), 'Documents', 'PocketAgent');
  try { fs.mkdirSync(dir, { recursive: true }); } catch { /* ignore */ }
  return dir;
}

/** 列出目录内容：目录在前、按名排序；只读，绝不写入或删除。 */
function listDirPayload(dir) {
  const target = dir ? path.resolve(String(dir)) : defaultWorkspaceDir();
  try {
    const entries = fs.readdirSync(target, { withFileTypes: true })
      .slice(0, 500)
      .map((e) => {
        const full = path.join(target, e.name);
        let size = 0, mtime = 0;
        try { const st = fs.statSync(full); size = st.size; mtime = st.mtimeMs; } catch { /* ignore */ }
        return { name: e.name, isDir: e.isDirectory(), size, mtime, path: full };
      })
      .sort((a, b) => (a.isDir === b.isDir ? a.name.localeCompare(b.name, 'zh') : a.isDir ? -1 : 1));
    const parent = path.dirname(target);
    return { ok: true, path: target, parent: parent === target ? null : parent, entries };
  } catch (e) {
    return { ok: false, error: e.message, path: target, entries: [] };
  }
}

const TEXT_EXT = new Set([
  '.md', '.markdown', '.txt', '.json', '.js', '.cjs', '.mjs', '.ts', '.tsx', '.jsx',
  '.css', '.scss', '.less', '.html', '.htm', '.xml', '.yaml', '.yml', '.py', '.java',
  '.kt', '.kts', '.c', '.cpp', '.h', '.hpp', '.cs', '.go', '.rs', '.php', '.rb',
  '.sh', '.ps1', '.bat', '.cmd', '.log', '.csv', '.tsv', '.ini', '.conf', '.toml',
  '.env', '.gradle', '.sql', '.vue', '.svelte'
]);
const IMG_MIME = {
  '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.gif': 'image/gif',
  '.webp': 'image/webp', '.bmp': 'image/bmp', '.ico': 'image/x-icon', '.svg': 'image/svg+xml'
};

/** 读取文件用于预览：文本返回 text，图片返回 base64，其余返回二进制 base64。 */
function readFilePayload(file) {
  try {
    const full = path.resolve(String(file));
    const st = fs.statSync(full);
    const ext = path.extname(full).toLowerCase();
    const name = path.basename(full);
    if (TEXT_EXT.has(ext)) {
      let text = fs.readFileSync(full, 'utf8');
      const truncated = text.length > 300000;
      if (truncated) text = text.slice(0, 300000);
      return { ok: true, name, ext, size: st.size, kind: 'text', text, truncated };
    }
    if (IMG_MIME[ext]) {
      const buf = fs.readFileSync(full);
      return { ok: true, name, ext, size: st.size, kind: 'image', mime: IMG_MIME[ext], base64: buf.toString('base64') };
    }
    const buf = fs.readFileSync(full);
    const cap = buf.length > 2097152 ? buf.subarray(0, 2097152) : buf;
    return { ok: true, name, ext, size: st.size, kind: 'binary', mime: 'application/octet-stream', base64: cap.toString('base64') };
  } catch (e) {
    return { ok: false, error: e.message };
  }
}

ipcMain.handle('native:listDir', (_e, dir) => listDirPayload(dir));
ipcMain.handle('native:readFile', (_e, file) => readFilePayload(file));
ipcMain.handle('native:defaultDir', () => defaultWorkspaceDir());

ipcMain.handle('native:pickFiles', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile', 'multiSelections'] });
  if (r.canceled) return [];
  return r.filePaths.map((p) => {
    let size = 0;
    try { size = fs.statSync(p).size; } catch { /* ignore */ }
    return { path: p, name: path.basename(p), size };
  });
});
ipcMain.handle('native:openPath', async (_e, p) => {
  try { const err = await shell.openPath(String(p)); return err || ''; }
  catch (e) { return e.message; }
});
ipcMain.handle('native:revealPath', (_e, p) => {
  try { shell.showItemInFolder(String(p)); return true; } catch { return false; }
});
