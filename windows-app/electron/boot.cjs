/**
 * 内核启动器
 * ------------------------------------------------------------------
 * 1. 注册 runtime 服务（最早，所有人可 inject）
 * 2. 扫描 electron/plugins/host/*.cjs，按文件名前缀排序注册
 * 3. 启动内核（拓扑排序后的顺序），暴露 status / reload / validate
 * ------------------------------------------------------------------
 */

const fs = require('fs');
const path = require('path');
const { Kernel, KernelError } = require('./kernel.cjs');

let kernel = null;
let bootResult = null;

function safeRequire(file) {
  try {
    delete require.cache[require.resolve(file)];
    return { ok: true, mod: require(file) };
  } catch (e) {
    return { ok: false, error: e.message };
  }
}

function loadDir(k, dir) {
  const out = [];
  if (!fs.existsSync(dir)) return out;
  const files = fs.readdirSync(dir)
    .filter((f) => f.endsWith('.cjs') || f.endsWith('.js'))
    .sort();

  for (const f of files) {
    const full = path.join(dir, f);
    const r = safeRequire(full);
    if (!r.ok) {
      out.push({ file: f, ok: false, error: r.error });
      continue;
    }
    const defs = Array.isArray(r.mod) ? r.mod : [r.mod];
    for (const def of defs) {
      if (!def || !def.id) { out.push({ file: f, ok: false, error: '缺少 id' }); continue; }
      try {
        k.register(def);
        out.push({ file: f, id: def.id, ok: true });
      } catch (e) {
        out.push({ file: f, id: def.id, ok: false, error: e.message });
      }
    }
  }
  return out;
}

/**
 * @param {object} opts
 * @param {string} opts.dataDir       用户数据目录
 * @param {string} opts.pluginRoot    electron/ 目录
 * @param {(msg, level) => void} [opts.onLog]
 */
async function boot(opts) {
  kernel = new Kernel({ onLog: opts.onLog });

  // ---- runtime：最早注入，谁都能用
  kernel.register({
    id: 'runtime',
    name: '运行时',
    version: process.versions.electron || '1.0.0',
    category: 'core',
    description: `Electron ${process.versions.electron} · Node ${process.versions.node} · ${process.platform}-${process.arch}`,
    provide: ['runtime'],
    critical: true,
    meta: { electron: process.versions.electron, node: process.versions.node },
    apply(ctx) {
      ctx.provide('runtime', {
        dataDir: opts.dataDir,
        pluginRoot: opts.pluginRoot,
        platform: process.platform,
        arch: process.arch,
        electron: process.versions.electron,
        node: process.versions.node
      });
    }
  });

  const hostDir = path.join(opts.pluginRoot, 'plugins', 'host');
  const hostLoaded = loadDir(kernel, hostDir);

  const failures = [];
  kernel.on('kernel:pluginFailed', (p) => failures.push(p));

  let status;
  try {
    status = await kernel.start();
  } catch (e) {
    bootResult = {
      ok: false,
      kind: e.kind || 'failed',
      message: e.message,
      detail: e.detail || {},
      loaded: hostLoaded
    };
    throw e;
  }

  bootResult = { ok: true, loaded: hostLoaded, failed: failures };
  return { kernel, status: kernel.status(), loaded: hostLoaded };
}

function getKernel() { return kernel; }

function status() {
  if (!kernel) return { started: false, total: 0, nodes: [], services: [], log: [] };
  return kernel.status();
}

function validate() {
  if (!kernel) return { ok: false, message: '内核未启动' };
  return kernel.validate();
}

async function reloadPlugin(id) {
  if (!kernel) return { ok: false, error: '内核未启动' };
  return kernel.reload(id);
}

function stopPlugin(id) {
  if (!kernel) return false;
  return kernel.stopOne(id);
}

module.exports = { boot, getKernel, status, validate, reloadPlugin, stopPlugin, KernelError };
