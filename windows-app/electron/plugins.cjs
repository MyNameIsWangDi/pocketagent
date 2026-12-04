const fs = require('fs');
const path = require('path');

let ROOT = '';

function init(userDataDir) {
  ROOT = path.join(userDataDir, 'plugins');
  fs.mkdirSync(ROOT, { recursive: true });
}

function pluginDir() { return ROOT; }

/** 扫描 plugins/<id>/plugin.js */
function list() {
  if (!ROOT) return [];
  let dirs = [];
  try { dirs = fs.readdirSync(ROOT, { withFileTypes: true }); } catch { return []; }
  const out = [];
  for (const d of dirs) {
    if (!d.isDirectory()) continue;
    const dir = path.join(ROOT, d.name);
    const candidates = ['plugin.js', 'plugin.mjs', 'index.js', 'index.mjs'];
    const file = candidates.map((c) => path.join(dir, c)).find((f) => fs.existsSync(f));
    if (!file) continue;

    // 读取 manifest.json（可选）
    let manifest = {};
    const mf = path.join(dir, 'manifest.json');
    if (fs.existsSync(mf)) {
      try { manifest = JSON.parse(fs.readFileSync(mf, 'utf8')); } catch { manifest = {}; }
    }
    out.push({
      id: manifest.id || d.name,
      name: manifest.name || d.name,
      icon: manifest.icon || '🧩',
      description: manifest.description || '',
      version: manifest.version || '1.0.0',
      dir,
      file,
      order: manifest.order ?? 500,
      nav: manifest.nav !== false
    });
  }
  return out;
}

function remove(id) {
  const dir = path.join(ROOT, String(id).replace(/[^\w.-]/g, ''));
  if (dir.startsWith(ROOT) && fs.existsSync(dir)) {
    fs.rmSync(dir, { recursive: true, force: true });
    return true;
  }
  return false;
}

const SAMPLE_PLUGIN = `export default {
  id: 'hello',
  name: '你好插件',
  icon: '👋',
  order: 200,
  nav: true,
  description: '一个最小可用的 UI 插件示例',
  Component: ({ store, ui }) => {
    const [n, setN] = React.useState(0);
    return (
      <div className="page"><div className="page-inner">
        <ui.Title sub="这个页面来自外部插件，不需要重新编译主程序">
          你好，PocketAgent 插件
        </ui.Title>
        <ui.Panel>
          <ui.Text>当前对话数：{store.snap.conversations.length}</ui.Text>
          <ui.Row style={{ marginTop: 12 }}>
            <ui.Btn variant="primary" onClick={() => setN(n + 1)}>点我 {n}</ui.Btn>
          </ui.Row>
        </ui.Panel>
      </div></div>
    );
  }
};
`;

function installSample() {
  const dir = path.join(ROOT, 'hello');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, 'plugin.js'), SAMPLE_PLUGIN, 'utf8');
  fs.writeFileSync(path.join(dir, 'manifest.json'), JSON.stringify({
    id: 'hello', name: '你好插件', icon: '👋', version: '1.0.0',
    description: '一个最小可用的 UI 插件示例', order: 200, nav: true
  }, null, 2), 'utf8');
  // README
  fs.writeFileSync(path.join(dir, 'README.md'),
    '# 你好插件\n\n这是一个 PocketAgent 外部 UI 插件示例。\n\n- `plugin.js`：ES 模块，导出 Component 与元信息\n- `manifest.json`：侧栏名称、图标、排序\n\n修改后回到「插件」页点「重载」即可。\n', 'utf8');
  return { ok: true, dir };
}

module.exports = { init, list, remove, installSample, pluginDir };
