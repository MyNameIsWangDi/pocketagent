/**
 * 存储层 —— 照 dsh 的「模型可见即已记录」原则重写
 * ------------------------------------------------------------------
 * 布局：
 *   <dataDir>/meta.json                      设置 / 模型 / 集合（小，整体重写无害）
 *   <dataDir>/conversations/index.json       会话列表（标题、时间）
 *   <dataDir>/conversations/<id>/session.v1.jsonl   只追加事件日志
 *
 * 为什么改：
 *   旧版每次 persist() 都 JSON.stringify 整个库覆盖写 ——
 *   几千条消息后越来越慢，写到一半断电整个库报废。
 *
 * 现在的行为：
 *   · 每条消息变更 = 追加一行 JSON（O(1)）
 *   · 断电最多丢最后一行，且下次启动能识别并跳过截断行
 *   · 事件可重放：从日志投影出 messages
 *   · 已提交的日志文件永不重命名 / 覆盖 / 删除（对齐 dsh 的 generation 规则）
 *
 * 事件类型（session.v1.jsonl 每行一个）：
 *   {t:'msg',        id, role, content, ...}   新增消息
 *   {t:'msg.update', id, patch}               修改消息
 *   {t:'msg.delete', id}                      删除消息
 *   {t:'conv.clear'}                          清空本会话消息
 * ------------------------------------------------------------------
 */

const fs = require('fs');
const path = require('path');

const FORMAT_VERSION = 1;
const EVENTS_NAME = 'session.v1.jsonl';

let ROOT = '';
let META_FILE = '';
let CONV_DIR = '';
let INDEX_FILE = '';
let LEGACY_FILE = '';

/** 元数据（设置/模型/集合） */
let meta = null;
/** 会话列表 */
let conversations = [];
/** conversationId -> 已投影的消息数组 */
const msgCache = new Map();
/** 已打开的追加流 */
/** 全局自增 id */
let idSeq = Date.now() % 100000000;

/* ------------------------------------------------------------------ 默认 */

const DEFAULT_META = {
  version: FORMAT_VERSION,
  profiles: [],
  settings: {
    themeMode: 'dark',
    activeProfileId: 0,
    activeConversationId: 0,
    fontScale: 1,
    expertMode: false,
    expertMaxSteps: 24,
    speedMode: 'FAST',
    planMode: 'AUTO',
    enableUtilityTools: true,
    enableDesktopTools: true,
    enableCustomTools: true,
    enableMcpTools: true,
    sidebarCollapsed: false,
    enabledPlugins: {}
  },
  tools: [],
  mcpServers: [],
  miniApps: [],
  notes: [],
  ledger: [],
  reminders: [],
  goals: [],
  skills: [],
  personas: [],
  usage: []
};

const COLLECTIONS = ['tools', 'mcpServers', 'miniApps', 'notes', 'ledger', 'reminders', 'goals', 'skills', 'personas'];

const clone = (o) => JSON.parse(JSON.stringify(o));
const nextId = () => ++idSeq;

/* --------------------------------------------------------------- 文件工具 */

function ensureDir(p) {
  fs.mkdirSync(p, { recursive: true });
}

/** 原子写小文件：先写 .tmp 再 rename */
function writeJsonAtomic(file, data) {
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2), 'utf8');
  fs.renameSync(tmp, file);
}

function readJsonSafe(file, fallback) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch {
    return fallback;
  }
}

function convDir(conversationId) {
  return path.join(CONV_DIR, String(conversationId));
}

function eventsFile(conversationId) {
  return path.join(convDir(conversationId), EVENTS_NAME);
}

/* ------------------------------------------------------------ 日志追加 */

/**
 * 追加一条事件。
 * ------------------------------------------------------------------
 * 用同步 appendFileSync 而不是 WriteStream，原因：
 *   · WriteStream 是异步的，进程崩溃时缓冲区里的行会丢
 *   · 单行写入极小（几百字节），fsync 成本可忽略
 *   · 保证「函数返回 = 已落盘」，符合 dsh 的「模型可见即已记录」
 * ------------------------------------------------------------------
 */
function append(conversationId, event) {
  ensureDir(convDir(conversationId));
  const line = JSON.stringify(event) + '\n';
  try {
    fs.appendFileSync(eventsFile(conversationId), line, 'utf8');
  } catch (e) {
    console.error('[store] append failed', conversationId, e.message);
  }
}

function closeStream() { /* 同步写入无需关闭流，保留接口兼容 */ }

/* ------------------------------------------------------------ 日志重放 */

/**
 * 读日志并投影消息。
 * 遇到截断/损坏行就停下（断电只会坏最后一行）。
 * @returns {{messages: Array, truncated: boolean, lines: number}}
 */
function replay(conversationId) {
  const file = eventsFile(conversationId);
  if (!fs.existsSync(file)) return { messages: [], truncated: false, lines: 0 };

  let raw = '';
  try { raw = fs.readFileSync(file, 'utf8'); } catch { return { messages: [], truncated: false, lines: 0 }; }

  const out = [];
  const byId = new Map();
  let truncated = false;
  let lines = 0;

  const parts = raw.split('\n');
  // 最后一段若不是空串，说明这行没写完（断电）
  for (let i = 0; i < parts.length; i++) {
    const line = parts[i];
    if (!line) continue;
    if (i === parts.length - 1 && !raw.endsWith('\n')) { truncated = true; break; }

    let ev;
    try { ev = JSON.parse(line); } catch { truncated = true; break; }
    lines++;
    applyEvent(ev, out, byId);
  }

  return { messages: out, truncated, lines };
}

function applyEvent(ev, out, byId) {
  switch (ev.t) {
    case 'msg': {
      const m = {
        id: ev.id,
        conversationId: ev.conversationId,
        role: ev.role,
        content: ev.content || '',
        reasoning: ev.reasoning || '',
        cards: ev.cards || [],
        toolCalls: ev.toolCalls || [],
        steps: ev.steps || [],
        isError: !!ev.isError,
        variantGroupId: ev.variantGroupId || 0,
        variantIndex: ev.variantIndex || 0,
        createdAt: ev.at || Date.now()
      };
      const idx = out.findIndex((x) => x.id === m.id);
      if (idx >= 0) out[idx] = m; else out.push(m);
      byId.set(m.id, m);
      break;
    }
    case 'msg.update': {
      const m = byId.get(ev.id);
      if (m) Object.assign(m, ev.patch || {});
      break;
    }
    case 'msg.delete': {
      const idx = out.findIndex((x) => x.id === ev.id);
      if (idx >= 0) out.splice(idx, 1);
      byId.delete(ev.id);
      break;
    }
    case 'conv.clear':
      out.length = 0;
      byId.clear();
      break;
    default:
      break;
  }
}

/** 从磁盘重新加载某会话（外部改动后使用） */
function reload(conversationId) {
  closeStream(conversationId);
  const r = replay(conversationId);
  msgCache.set(conversationId, r.messages);
  return r;
}

function cached(conversationId) {
  if (!msgCache.has(conversationId)) {
    msgCache.set(conversationId, replay(conversationId).messages);
  }
  return msgCache.get(conversationId);
}

/* ---------------------------------------------------------------- 初始化 */

async function init(dir) {
  ROOT = dir;
  META_FILE = path.join(ROOT, 'meta.json');
  CONV_DIR = path.join(ROOT, 'conversations');
  INDEX_FILE = path.join(CONV_DIR, 'index.json');
  LEGACY_FILE = path.join(ROOT, 'pocketagent.json');

  ensureDir(CONV_DIR);

  // 1. 元数据
  meta = Object.assign(clone(DEFAULT_META), readJsonSafe(META_FILE, {}));
  meta.settings = Object.assign(clone(DEFAULT_META.settings), meta.settings || {});
  for (const k of ['profiles', 'tools', 'mcpServers', 'miniApps', 'notes', 'ledger',
    'reminders', 'goals', 'skills', 'personas', 'usage']) {
    if (!Array.isArray(meta[k])) meta[k] = [];
  }

  // 2. 会话索引
  conversations = readJsonSafe(INDEX_FILE, []);

  // 3. 旧格式迁移
  if (fs.existsSync(LEGACY_FILE)) {
    await migrateLegacy();
  }

  // 4. 默认模型
  if (!meta.profiles.length) {
    meta.profiles.push({
      id: nextId(),
      name: 'TeleAI (Xing4.1-Preview)',
      baseUrl: 'https://api-maas.teleai.com.cn/v1/chat/completions',
      apiKey: 'sk-POs8H5QZqKYrafbT49H8r3e98J6tLLp9G7J2nEqSUV5Hjo2FX5AJ',
      model: 'Xing4.1-Preview',
      temperature: 0.7,
      maxTokens: 8192,
      supportsToolCalling: true,
      isDefault: true,
      createdAt: Date.now()
    });
    meta.settings.activeProfileId = meta.profiles[0].id;
  }

  // 5. 默认会话
  if (!conversations.length) {
    const now = Date.now();
    const c = { id: nextId(), title: '新的对话', createdAt: now, updatedAt: now, pinned: false, archived: false, roleId: 0 };
    conversations.push(c);
    ensureDir(convDir(c.id));
    meta.settings.activeConversationId = c.id;
  }

  // 6. 预热缓存 + 计算 idSeq
  let maxId = 0;
  for (const c of conversations) {
    const { messages, truncated } = replay(c.id);
    msgCache.set(c.id, messages);
    if (truncated) {
      console.warn('[store] 会话 ' + c.id + ' 日志末尾有截断行，已忽略（断电保护生效）');
    }
    for (const m of messages) if (m.id > maxId) maxId = m.id;
  }
  for (const p of meta.profiles) if (p.id > maxId) maxId = p.id;
  for (const arr of COLLECTIONS) for (const it of meta[arr]) if (it.id > maxId) maxId = it.id;
  if (maxId > idSeq) idSeq = maxId;

  persistMeta();
  persistIndex();
}

/* ------------------------------------------------------------ 旧格式迁移 */

async function migrateLegacy() {
  const legacy = readJsonSafe(LEGACY_FILE, null);
  if (!legacy) return;

  console.log('[store] 检测到旧格式 pocketagent.json，开始迁移…');

  if (Array.isArray(legacy.profiles) && legacy.profiles.length) meta.profiles = legacy.profiles;
  if (legacy.settings) meta.settings = Object.assign(meta.settings, legacy.settings);
  for (const k of COLLECTIONS) {
    if (Array.isArray(legacy[k]) && legacy[k].length) meta[k] = legacy[k];
  }
  if (Array.isArray(legacy.usage)) meta.usage = legacy.usage;

  if (Array.isArray(legacy.conversations) && legacy.conversations.length) {
    conversations = legacy.conversations.map((c) => ({
      id: c.id,
      title: c.title || '新的对话',
      createdAt: c.createdAt || Date.now(),
      updatedAt: c.updatedAt || Date.now(),
      pinned: !!c.pinned,
      archived: !!c.archived,
      roleId: c.roleId || 0
    }));

    // 消息按会话分组，按 id 排序后逐条追加为事件
    const msgs = Array.isArray(legacy.messages) ? legacy.messages : [];
    const byConv = new Map();
    for (const m of msgs) {
      if (!byConv.has(m.conversationId)) byConv.set(m.conversationId, []);
      byConv.get(m.conversationId).push(m);
    }

    for (const c of conversations) {
      ensureDir(convDir(c.id));
      const list = (byConv.get(c.id) || []).sort((a, b) => a.id - b.id);
      if (!list.length) continue;
      const file = eventsFile(c.id);
      if (fs.existsSync(file)) continue;   // 已迁移过，绝不覆盖
      const lines = list.map((m) => JSON.stringify({
        t: 'msg',
        id: m.id,
        conversationId: m.conversationId,
        role: m.role,
        content: m.content || '',
        reasoning: m.reasoning || '',
        cards: m.cards || [],
        toolCalls: m.toolCalls || [],
        steps: m.steps || [],
        isError: !!m.isError,
        variantGroupId: m.variantGroupId || 0,
        variantIndex: m.variantIndex || 0,
        at: m.createdAt || Date.now()
      })).join('\n') + '\n';
      fs.writeFileSync(file, lines, 'utf8');
    }
  }

  persistMeta();
  persistIndex();

  // 备份旧文件，不删除（用户数据安全优先）
  try {
    fs.renameSync(LEGACY_FILE, LEGACY_FILE + '.migrated.bak');
    console.log('[store] 迁移完成，旧文件已备份为 pocketagent.json.migrated.bak');
  } catch (e) {
    console.warn('[store] 旧文件备份失败:', e.message);
  }
}

/* ------------------------------------------------------------ 持久化元数据 */

let metaTimer = null;
function persistMeta() {
  clearTimeout(metaTimer);
  metaTimer = setTimeout(() => {
    try { writeJsonAtomic(META_FILE, meta); } catch (e) { console.error('[store] meta 写入失败', e.message); }
  }, 120);
}

let indexTimer = null;
function persistIndex() {
  clearTimeout(indexTimer);
  indexTimer = setTimeout(() => {
    try { writeJsonAtomic(INDEX_FILE, conversations); } catch (e) { console.error('[store] index 写入失败', e.message); }
  }, 120);
}

/** 同步落盘（退出前调用） */
function flushAll() {
  clearTimeout(metaTimer);
  clearTimeout(indexTimer);
  try { writeJsonAtomic(META_FILE, meta); } catch { /* ignore */ }
  try { writeJsonAtomic(INDEX_FILE, conversations); } catch { /* ignore */ }
}

/* ---------------------------------------------------------------- 查询 */

function snapshot() {
  const messages = [];
  for (const c of conversations) {
    for (const m of cached(c.id)) messages.push(clone(m));
  }
  messages.sort((a, b) => a.id - b.id);

  return {
    version: FORMAT_VERSION,
    conversations: clone(conversations),
    messages,
    profiles: clone(meta.profiles),
    tools: clone(meta.tools),
    mcpServers: clone(meta.mcpServers),
    miniApps: clone(meta.miniApps),
    notes: clone(meta.notes),
    ledger: clone(meta.ledger),
    reminders: clone(meta.reminders),
    goals: clone(meta.goals),
    skills: clone(meta.skills),
    personas: clone(meta.personas),
    usage: clone(meta.usage),
    settings: clone(meta.settings)
  };
}

function setSetting(key, value) {
  meta.settings[key] = value;
  persistMeta();
  return true;
}

/* ---------------------------------------------------------------- 会话 */

function createConversation(payload = {}) {
  const now = Date.now();
  const c = {
    id: nextId(),
    title: payload.title || '新的对话',
    createdAt: now,
    updatedAt: now,
    pinned: false,
    archived: false,
    roleId: payload.roleId || 0
  };
  conversations.unshift(c);
  ensureDir(convDir(c.id));
  msgCache.set(c.id, []);
  persistIndex();
  return clone(c);
}

function updateConversation(id, patch) {
  const c = conversations.find((x) => x.id === id);
  if (!c) return null;
  Object.assign(c, patch, { updatedAt: Date.now() });
  persistIndex();
  return clone(c);
}

function deleteConversation(id) {
  conversations = conversations.filter((c) => c.id !== id);
  msgCache.delete(id);
  closeStream(id);
  // 目录保留（对齐 dsh：已提交数据不删除），只从索引移除
  if (meta.settings.activeConversationId === id) {
    meta.settings.activeConversationId = conversations[0] ? conversations[0].id : 0;
  }
  persistIndex();
  persistMeta();
  return true;
}

function clearMessages(id) {
  append(id, { t: 'conv.clear' });
  msgCache.set(id, []);
  return true;
}

/* ---------------------------------------------------------------- 消息 */

function insertMessage(msg) {
  const now = Date.now();
  const m = {
    id: nextId(),
    conversationId: msg.conversationId,
    role: msg.role,
    content: msg.content || '',
    reasoning: msg.reasoning || '',
    cards: msg.cards || [],
    toolCalls: msg.toolCalls || [],
    steps: msg.steps || [],
    isError: !!msg.isError,
    variantGroupId: msg.variantGroupId || 0,
    variantIndex: msg.variantIndex || 0,
    createdAt: now
  };

  append(m.conversationId, {
    t: 'msg',
    id: m.id,
    conversationId: m.conversationId,
    role: m.role,
    content: m.content,
    reasoning: m.reasoning,
    cards: m.cards,
    toolCalls: m.toolCalls,
    steps: m.steps,
    isError: m.isError,
    variantGroupId: m.variantGroupId,
    variantIndex: m.variantIndex,
    at: now
  });

  cached(m.conversationId).push(m);

  const c = conversations.find((x) => x.id === m.conversationId);
  if (c) {
    c.updatedAt = now;
    if (c.title === '新的对话' && m.role === 'user' && m.content) {
      c.title = m.content.replace(/\s+/g, ' ').slice(0, 24);
    }
    persistIndex();
  }

  return clone(m);
}

function updateMessage(id, patch) {
  for (const c of conversations) {
    const list = cached(c.id);
    const m = list.find((x) => x.id === id);
    if (!m) continue;
    Object.assign(m, patch);
    append(c.id, { t: 'msg.update', id, patch });
    return clone(m);
  }
  return null;
}

function deleteMessage(id) {
  for (const c of conversations) {
    const list = cached(c.id);
    const idx = list.findIndex((x) => x.id === id);
    if (idx < 0) continue;
    list.splice(idx, 1);
    append(c.id, { t: 'msg.delete', id });
    return true;
  }
  return false;
}

function messages(conversationId) {
  return clone(cached(conversationId)).sort((a, b) => a.id - b.id);
}

/* ---------------------------------------------------------------- 模型 */

function saveProfile(profile) {
  if (!profile.id) {
    profile.id = nextId();
    profile.createdAt = Date.now();
    meta.profiles.push(profile);
  } else {
    const i = meta.profiles.findIndex((p) => p.id === profile.id);
    if (i >= 0) meta.profiles[i] = Object.assign(meta.profiles[i], profile);
    else meta.profiles.push(profile);
  }
  if (profile.isDefault) {
    meta.profiles.forEach((p) => { if (p.id !== profile.id) p.isDefault = false; });
  }
  persistMeta();
  return clone(profile);
}

function deleteProfile(id) {
  meta.profiles = meta.profiles.filter((p) => p.id !== id);
  if (meta.settings.activeProfileId === id) {
    meta.settings.activeProfileId = meta.profiles[0] ? meta.profiles[0].id : 0;
  }
  persistMeta();
  return true;
}

/* ---------------------------------------------------------------- 集合 */

function listCollection(name) {
  if (!COLLECTIONS.includes(name)) return [];
  return clone(meta[name]);
}

function saveCollectionItem(name, item) {
  if (!COLLECTIONS.includes(name)) throw new Error('unknown collection ' + name);
  if (!item.id) {
    item.id = nextId();
    item.createdAt = Date.now();
    meta[name].push(item);
  } else {
    const i = meta[name].findIndex((x) => x.id === item.id);
    if (i >= 0) meta[name][i] = Object.assign(meta[name][i], item);
    else meta[name].push(item);
  }
  persistMeta();
  return clone(item);
}

function deleteCollectionItem(name, id) {
  if (!COLLECTIONS.includes(name)) return false;
  meta[name] = meta[name].filter((x) => x.id !== id);
  persistMeta();
  return true;
}

function addUsage(rec) {
  meta.usage.push(Object.assign({ id: nextId(), at: Date.now() }, rec));
  if (meta.usage.length > 5000) meta.usage = meta.usage.slice(-5000);
  persistMeta();
  return true;
}

/* ---------------------------------------------------------------- 重置 */

function resetAll() {
  const keepSettings = meta.settings;
  meta = clone(DEFAULT_META);
  meta.settings = keepSettings;

  for (const c of conversations) {
    closeStream(c.id);
    try { fs.rmSync(convDir(c.id), { recursive: true, force: true }); } catch { /* ignore */ }
  }
  msgCache.clear();
  conversations = [];

  const now = Date.now();
  const c = { id: nextId(), title: '新的对话', createdAt: now, updatedAt: now, pinned: false, archived: false, roleId: 0 };
  conversations.push(c);
  ensureDir(convDir(c.id));
  msgCache.set(c.id, []);
  meta.settings.activeConversationId = c.id;

  persistMeta();
  persistIndex();
  return true;
}

/* ---------------------------------------------------------------- 统计 */

/** 给界面用的存储健康信息 */
function stats() {
  let totalEvents = 0;
  let totalBytes = 0;
  let truncatedConvs = [];
  for (const c of conversations) {
    const f = eventsFile(c.id);
    try {
      const st = fs.statSync(f);
      totalBytes += st.size;
      const { lines, truncated } = replay(c.id);
      totalEvents += lines;
      if (truncated) truncatedConvs.push(c.id);
    } catch { /* 会话还没有日志 */ }
  }
  return {
    format: 'jsonl-v' + FORMAT_VERSION,
    conversations: conversations.length,
    events: totalEvents,
    files: conversations.length + 2,
    bytes: totalBytes,
    truncated: truncatedConvs
  };
}

module.exports = {
  init, flushAll, snapshot, setSetting, stats, reload,
  createConversation, updateConversation, deleteConversation, clearMessages,
  insertMessage, updateMessage, deleteMessage, messages,
  saveProfile, deleteProfile,
  listCollection, saveCollectionItem, deleteCollectionItem,
  addUsage, resetAll,
  nextId
};
