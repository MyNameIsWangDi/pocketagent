/**
 * PocketAgent Windows 工具系统。
 * 对齐 Android 端 19 个内置工具；设备类工具改为「桌面能力」：
 *  打开程序 / 列窗口 / 剪贴板 / 通知 / 截图路径 等。
 */
const fs = require('fs');
const path = require('path');
const os = require('os');
const { clipboard, Notification, shell } = require('electron');
const store = require('./store.cjs');
const mcp = require('./mcp.cjs');
const vm = require('vm');

const UTILITY = 'UTILITY';
const DESKTOP = 'DESKTOP';
const CUSTOM = 'CUSTOM';
const MCP = 'MCP';
const MINI_APP = 'MINI_APP';

/* ------------------------------------------------------------------ schema */

function schema(properties = {}, required = []) {
  return { type: 'object', properties, required };
}

function p(type, description, extra = {}) {
  return Object.assign({ type, description }, extra);
}

/* --------------------------------------------------------------- registry */

const TOOLS = [];

function tool(def) { TOOLS.push(def); return def; }

/* ------------------------------------------------------------ math engine */

/** 安全数学求值：不依赖 eval，支持 + - * / % ^ 括号与常见函数。 */
function evalMath(expr) {
  const src = String(expr).trim();
  if (!src) throw new Error('表达式为空');
  let i = 0;
  const s = src.replace(/\s+/g, '');
  const constants = { pi: Math.PI, e: Math.E };
  const funcs = {
    sqrt: Math.sqrt, abs: Math.abs, sin: Math.sin, cos: Math.cos, tan: Math.tan,
    ln: Math.log, log: Math.log10, exp: Math.exp, floor: Math.floor,
    ceil: Math.ceil, round: (x) => Math.round(x), asin: Math.asin, acos: Math.acos, atan: Math.atan
  };

  function peek() { return s[i]; }
  function eat(ch) { if (s[i] === ch) { i++; return true; } return false; }

  function parseExpr() {
    let v = parseTerm();
    while (true) {
      if (eat('+')) v += parseTerm();
      else if (eat('-')) v -= parseTerm();
      else break;
    }
    return v;
  }
  function parseTerm() {
    let v = parseUnary();
    while (true) {
      if (eat('*')) v *= parseUnary();
      else if (eat('/')) v /= parseUnary();
      else if (eat('%')) v %= parseUnary();
      else break;
    }
    return v;
  }
  function parseUnary() {
    if (eat('+')) return parseUnary();
    if (eat('-')) return -parseUnary();
    return parsePower();
  }
  function parsePower() {
    const base = parseAtom();
    if (eat('^')) return Math.pow(base, parseUnary());
    return base;
  }
  function parseAtom() {
    if (eat('(')) {
      const v = parseExpr();
      if (!eat(')')) throw new Error('缺少右括号');
      return v;
    }
    const num = /^[0-9.]+/.exec(s.slice(i));
    if (num) { i += num[0].length; return parseFloat(num[0]); }
    const id = /^[a-zA-Z]+/.exec(s.slice(i));
    if (id) {
      i += id[0].length;
      const name = id[0].toLowerCase();
      if (name in constants) return constants[name];
      if (eat('(')) {
        const arg = parseExpr();
        if (!eat(')')) throw new Error('缺少右括号');
        if (!(name in funcs)) throw new Error('未知函数 ' + name);
        return funcs[name](arg);
      }
      if (name in funcs) return funcs[name](parseUnary());
      throw new Error('未知标识符 ' + name);
    }
    throw new Error('无法解析字符 "' + (peek() ?? '结尾') + '"');
  }

  const out = parseExpr();
  if (i < s.length) throw new Error('表达式多余内容: ' + s.slice(i));
  if (!Number.isFinite(out)) throw new Error('结果不是有限数值');
  return out;
}

/* ------------------------------------------------------------------ UTILITY */

tool({
  name: 'get_current_time',
  category: UTILITY,
  description: '获取当前日期、星期、精确时间和时区信息。',
  parameters: schema(),
  run() {
    const now = new Date();
    const week = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'][now.getDay()];
    const pad = (n) => String(n).padStart(2, '0');
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
    return `当前时间: ${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())} ${week} (时区: ${tz})`;
  }
});

tool({
  name: 'calculate',
  category: UTILITY,
  description: '精确计算数学表达式，支持 + - * / % ^ 括号以及 sqrt, abs, sin, cos, tan, ln, log, round, floor, ceil, pi, e。',
  parameters: schema({ expression: p('string', '数学表达式，如 (12+8)*3/2') }, ['expression']),
  run(args) {
    try {
      const v = evalMath(args.expression);
      return `${args.expression} = ${Number.isInteger(v) ? v : Number(v.toFixed(10))}`;
    } catch (e) {
      return `计算失败: ${e.message}`;
    }
  }
});

function stripHtml(html) {
  return html
    .replace(/<script[\s\S]*?<\/script>/gi, ' ')
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\s+/g, ' ')
    .trim();
}

tool({
  name: 'web_search',
  category: UTILITY,
  description: '用搜索引擎检索互联网实时信息，返回标题、链接、摘要。',
  parameters: schema({ query: p('string', '搜索关键词') }, ['query']),
  async run(args) {
    const q = encodeURIComponent(args.query || '');
    const res = await fetch(`https://cn.bing.com/search?q=${q}`, {
      headers: { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) PocketAgent/1.0' }
    });
    if (!res.ok) return `搜索请求失败: HTTP ${res.status}`;
    const html = await res.text();
    const out = [];
    const re = /<li class="b_algo"[\s\S]*?<h2><a href="([^"]+)"[^>]*>([\s\S]*?)<\/a><\/h2>([\s\S]*?)<\/li>/g;
    let m;
    while ((m = re.exec(html)) && out.length < 8) {
      const url = m[1];
      const title = stripHtml(m[2]);
      const snippet = stripHtml(m[3]).slice(0, 220);
      out.push(`${out.length + 1}. ${title}\n   ${url}\n   ${snippet}`);
    }
    return out.length ? out.join('\n\n') : '未找到搜索结果。';
  }
});

tool({
  name: 'web_fetch',
  category: UTILITY,
  description: '抓取指定 HTTP/HTTPS 网页的正文文本内容。',
  parameters: schema({ url: p('string', '完整网页地址，例如 https://example.com') }, ['url']),
  async run(args) {
    const url = String(args.url || '');
    if (!/^https?:\/\//i.test(url)) return '错误: url 必须以 http:// 或 https:// 开头';
    try {
      const res = await fetch(url, {
        headers: { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) PocketAgent/1.0' }
      });
      if (!res.ok) return `抓取失败: HTTP ${res.status} ${res.statusText}`;
      const html = await res.text();
      const text = stripHtml(html);
      return text.length > 8000 ? text.slice(0, 8000) + '\n…(内容已截断)' : text;
    } catch (e) {
      return `抓取失败: ${e.message}`;
    }
  }
});

/* -------------------------------------------------------------- 本地数据 */

tool({
  name: 'notes_manage',
  category: UTILITY,
  description: '读取、搜索、新增或删除本地备忘录。',
  parameters: schema({
    action: p('string', 'list / search / add / delete', { enum: ['list', 'search', 'add', 'delete'] }),
    title: p('string', '笔记标题（add 用）'),
    content: p('string', '笔记内容（add 用）'),
    query: p('string', '搜索词（search 用）'),
    id: p('integer', '笔记 id（delete 用）')
  }, ['action']),
  run(args) {
    const list = store.listCollection('notes');
    switch (args.action) {
      case 'list':
        if (!list.length) return '暂无备忘录。';
        return list.map((n) => `#${n.id} ${n.title}\n${n.content}`).join('\n\n');
      case 'search': {
        const q = String(args.query || '');
        const hit = list.filter((n) => (n.title + ' ' + n.content).includes(q));
        return hit.length ? hit.map((n) => `#${n.id} ${n.title}\n${n.content}`).join('\n\n') : `没有找到包含「${q}」的笔记。`;
      }
      case 'add': {
        const item = store.saveCollectionItem('notes', { title: args.title || '无标题', content: args.content || '' });
        return `已保存备忘录 #${item.id}：${item.title}`;
      }
      case 'delete': {
        store.deleteCollectionItem('notes', args.id);
        return `已删除备忘录 #${args.id}`;
      }
      default:
        return '错误: 未知 action';
    }
  }
});

tool({
  name: 'ledger',
  category: UTILITY,
  description: '记账。增删查、按月汇总。',
  parameters: schema({
    action: p('string', 'add / summary / list / delete', { enum: ['add', 'summary', 'list', 'delete'] }),
    amount: p('number', '金额'),
    type: p('string', 'expense 支出 / income 收入', { enum: ['expense', 'income'] }),
    category: p('string', '分类（餐饮/交通/购物…）'),
    note: p('string', '备注'),
    id: p('integer', '记录 id（delete 用）'),
    year: p('integer', '汇总年份'),
    month: p('integer', '汇总月份')
  }, ['action']),
  run(args) {
    const rows = store.listCollection('ledger');
    switch (args.action) {
      case 'add': {
        const item = store.saveCollectionItem('ledger', {
          amount: Number(args.amount) || 0,
          type: args.type === 'income' ? 'income' : 'expense',
          category: args.category || '其他',
          note: args.note || '',
          at: Date.now()
        });
        return `已记录 #${item.id}：${item.type === 'income' ? '收入' : '支出'} ${item.amount} 元（${item.category}）`;
      }
      case 'list': {
        if (!rows.length) return '暂无账目。';
        return rows.slice(-40).map((r) => {
          const d = new Date(r.at).toLocaleDateString('zh-CN');
          return `#${r.id} ${d} ${r.type === 'income' ? '+' : '-'}${r.amount} ${r.category} ${r.note}`;
        }).join('\n');
      }
      case 'summary': {
        const now = new Date();
        const y = Number(args.year) || now.getFullYear();
        const m = Number(args.month) || now.getMonth() + 1;
        const inMonth = rows.filter((r) => {
          const d = new Date(r.at);
          return d.getFullYear() === y && d.getMonth() + 1 === m;
        });
        const income = inMonth.filter((r) => r.type === 'income').reduce((s, r) => s + r.amount, 0);
        const expense = inMonth.filter((r) => r.type === 'expense').reduce((s, r) => s + r.amount, 0);
        const byCat = {};
        inMonth.filter((r) => r.type === 'expense').forEach((r) => { byCat[r.category] = (byCat[r.category] || 0) + r.amount; });
        const catLines = Object.entries(byCat).sort((a, b) => b[1] - a[1]).map(([k, v]) => `  · ${k}: ${v.toFixed(2)} 元`).join('\n');
        return `${y} 年 ${m} 月汇总\n收入: ${income.toFixed(2)} 元\n支出: ${expense.toFixed(2)} 元\n结余: ${(income - expense).toFixed(2)} 元\n${catLines ? '支出分类:\n' + catLines : ''}`;
      }
      case 'delete':
        store.deleteCollectionItem('ledger', args.id);
        return `已删除账目 #${args.id}`;
      default:
        return '错误: 未知 action';
    }
  }
});

tool({
  name: 'reminder',
  category: UTILITY,
  description: '创建提醒/待办/日程，可列出、取消、勾选完成。',
  parameters: schema({
    action: p('string', 'create / list / cancel / toggle', { enum: ['create', 'list', 'cancel', 'toggle'] }),
    title: p('string', '标题'),
    note: p('string', '备注'),
    time: p('string', 'HH:mm / yyyy-MM-dd HH:mm / in 30m'),
    repeat: p('string', 'none / daily / weekly / monthly'),
    reminder_id: p('integer', '提醒 id')
  }, ['action']),
  run(args) {
    const rows = store.listCollection('reminders');
    switch (args.action) {
      case 'create': {
        const item = store.saveCollectionItem('reminders', {
          title: args.title || '提醒', note: args.note || '',
          time: args.time || '', repeat: args.repeat || 'none', done: false
        });
        if (Notification.isSupported()) {
          new Notification({ title: '已创建提醒', body: `${item.title} ${item.time || ''}` }).show();
        }
        return `已创建提醒 #${item.id}：${item.title} ${item.time || ''}`;
      }
      case 'list':
        return rows.length
          ? rows.map((r) => `#${r.id} ${r.done ? '✅' : '⬜'} ${r.title} ${r.time || ''} ${r.repeat !== 'none' ? '（' + r.repeat + '）' : ''}`).join('\n')
          : '暂无提醒。';
      case 'cancel':
        store.deleteCollectionItem('reminders', args.reminder_id);
        return `已取消提醒 #${args.reminder_id}`;
      case 'toggle': {
        const r = rows.find((x) => x.id === Number(args.reminder_id));
        if (!r) return '未找到该提醒';
        store.saveCollectionItem('reminders', { id: r.id, done: !r.done });
        return `提醒 #${r.id} 已标记为${!r.done ? '完成' : '未完成'}`;
      }
      default:
        return '错误: 未知 action';
    }
  }
});

/* --------------------------------------------------------------------- goal */

tool({
  name: 'goal',
  category: UTILITY,
  description: '给自己（AI）排执行计划：set_plan / step_done / finish / plan_status。',
  parameters: schema({
    action: p('string', 'set_plan / step_done / finish / plan_status'),
    title: p('string', '本次任务目标'),
    steps: p('string', '步骤列表，换行或 | 分隔'),
    step: p('integer', '第几步（从 1 开始）'),
    note: p('string', '该步结果备注')
  }, ['action']),
  run(args, ctx) {
    const convId = ctx.conversationId;
    const goals = store.listCollection('goals');
    const active = goals.filter((g) => g.conversationId === convId && !g.finished).sort((a, b) => b.id - a.id)[0];
    switch (args.action) {
      case 'set_plan': {
        if (active) store.saveCollectionItem('goals', { id: active.id, finished: true });
        const steps = String(args.steps || '').split(/\n|\|/).map((s) => s.trim()).filter(Boolean);
        const g = store.saveCollectionItem('goals', {
          conversationId: convId,
          title: args.title || '任务',
          steps: steps.map((t) => ({ title: t, done: false })),
          finished: false
        });
        ctx.bus.plan({ goalId: g.id, title: g.title, steps: g.steps });
        return `已创建计划「${g.title}」，共 ${steps.length} 步：\n` + steps.map((s, i) => `${i + 1}. ${s}`).join('\n');
      }
      case 'step_done': {
        if (!active) return '当前没有进行中的计划，请先 set_plan。';
        const idx = (Number(args.step) || 1) - 1;
        const steps = active.steps.slice();
        if (!steps[idx]) return `第 ${args.step} 步不存在（共 ${steps.length} 步）`;
        steps[idx] = { ...steps[idx], done: true, note: args.note || '' };
        store.saveCollectionItem('goals', { id: active.id, steps });
        ctx.bus.plan({ goalId: active.id, title: active.title, steps });
        const done = steps.filter((s) => s.done).length;
        return `第 ${args.step} 步已完成（${done}/${steps.length}）${args.note ? '：' + args.note : ''}`;
      }
      case 'finish': {
        if (!active) return '当前没有进行中的计划。';
        store.saveCollectionItem('goals', { id: active.id, finished: true });
        ctx.bus.plan({ goalId: active.id, title: active.title, steps: active.steps, finished: true });
        return `计划「${active.title}」已全部完成。`;
      }
      case 'plan_status': {
        if (!active) return '当前没有进行中的计划。';
        const done = active.steps.filter((s) => s.done).length;
        return `计划「${active.title}」（${done}/${active.steps.length}）\n` +
          active.steps.map((s, i) => `${s.done ? '✅' : '⬜'} ${i + 1}. ${s.title}${s.note ? ' — ' + s.note : ''}`).join('\n');
      }
      default:
        return '错误: 未知 action';
    }
  }
});

/* ------------------------------------------------------- 子代理 / 工作流 */

tool({
  name: 'subagent',
  category: UTILITY,
  description: '把一个独立子任务交给子代理执行：子代理有自己的上下文和工具，完成后返回结论。适合拆分调研、独立子问题、并行可分离的工作。',
  parameters: schema({
    task: p('string', '要交给子代理完成的具体子任务'),
    context: p('string', '可选：补充背景或已知信息'),
    maxSteps: p('integer', '最多步数（默认 6，上限 8）')
  }, ['task']),
  run() { return '（subagent 由 Agent 内核执行）'; }
});

tool({
  name: 'workflow',
  category: UTILITY,
  description: '把一个复杂任务拆成有序子任务，依次交给子代理执行并汇总结果。适合需要分阶段的复杂任务。',
  parameters: schema({
    title: p('string', '工作流名称'),
    tasks: p('array', '子任务字符串数组（按顺序执行）'),
    context: p('string', '可选：整体背景')
  }, ['tasks']),
  run() { return '（workflow 由 Agent 内核执行）'; }
});

/* --------------------------------------------------------------- show_card */

tool({
  name: 'show_card',
  category: UTILITY,
  description: '把结果渲染成卡片（比纯文字直观）。type: web / list / stat / markdown / links / steps / confirm / ui。',
  parameters: schema({
    type: p('string', 'web / list / stat / markdown / links / steps / confirm / ui'),
    title: p('string', '标题'),
    subtitle: p('string', '副标题'),
    emoji: p('string', '图标'),
    accent: p('string', '强调色 hex'),
    markdown: p('string', '富文本正文'),
    url: p('string', '网页卡地址'),
    html: p('string', '网页卡内嵌 HTML'),
    items: p('array', '列表项 {label, value, hint, url}'),
    stats: p('array', '数据项 {label, value}'),
    confirm_label: p('string', '确认按钮文字'),
    action_prompt: p('string', '点确认后发回给 AI 的指令'),
    ui: p('object', '任意 UI 树（type=ui 时）')
  }, ['type']),
  run(args, ctx) {
    const card = {
      type: args.type || 'markdown',
      title: args.title || '',
      subtitle: args.subtitle || '',
      emoji: args.emoji || '',
      accent: args.accent || '',
      markdown: args.markdown || '',
      url: args.url || '',
      html: args.html || '',
      items: Array.isArray(args.items) ? args.items : [],
      stats: Array.isArray(args.stats) ? args.stats : [],
      confirmLabel: args.confirm_label || '确认',
      actionPrompt: args.action_prompt || '',
      ui: args.ui || null,
      standalone: false
    };
    ctx.bus.card(card);
    return '卡片已展示给用户。';
  }
});

tool({
  name: 'show_info',
  category: UTILITY,
  description: '用结构化信息卡展示结果：title / summary / stats / items / sections / table / links / images / actions，排版自动完成。',
  parameters: schema({
    title: p('string', '标题'),
    summary: p('string', '一句话摘要'),
    emoji: p('string', '图标 emoji'),
    accent: p('string', '强调色 hex'),
    stats: p('array', '数据项 {label, value}'),
    items: p('array', '列表项 {label, value, hint, url, image}'),
    table: p('object', '表格 {columns:[], rows:[[]]}'),
    links: p('array', '链接 {label, url}'),
    images: p('array', '图片地址数组')
  }),
  run(args, ctx) {
    const card = {
      type: 'info',
      title: args.title || '',
      subtitle: args.summary || '',
      emoji: args.emoji || '',
      accent: args.accent || '',
      stats: Array.isArray(args.stats) ? args.stats : [],
      items: Array.isArray(args.items) ? args.items : [],
      table: args.table || null,
      links: Array.isArray(args.links) ? args.links : [],
      images: Array.isArray(args.images) ? args.images : [],
      standalone: false
    };
    ctx.bus.card(card);
    return '信息卡已展示给用户。';
  }
});

/* ---------------------------------------------------------------- 小程序 */

tool({
  name: 'mini_app',
  category: UTILITY,
  description: '创建/修改/运行小程序（完整界面 + 状态 + 交互，本机运行）。action: create / update / list / delete / run。',
  parameters: schema({
    action: p('string', 'create / update / list / delete / run'),
    app_id: p('integer', '小程序 id'),
    name: p('string', '名称'),
    emoji: p('string', '图标'),
    description: p('string', '功能说明'),
    code: p('string', '完整 JS 源码')
  }, ['action']),
  run(args, ctx) {
    const apps = store.listCollection('miniApps');
    switch (args.action) {
      case 'create': {
        const app = store.saveCollectionItem('miniApps', {
          name: args.name || '小程序',
          emoji: args.emoji || '🧩',
          description: args.description || '',
          code: args.code || '',
          enabled: true,
          stateJson: '{}',
          kv: {}
        });
        return `已创建小程序 #${app.id}「${app.name}」，可用 action=run 运行查看。`;
      }
      case 'update': {
        const app = apps.find((a) => a.id === Number(args.app_id));
        if (!app) return '未找到该小程序。';
        store.saveCollectionItem('miniApps', {
          id: app.id,
          name: args.name ?? app.name,
          emoji: args.emoji ?? app.emoji,
          description: args.description ?? app.description,
          code: args.code ?? app.code
        });
        return `已更新小程序 #${app.id}。`;
      }
      case 'list':
        return apps.length
          ? apps.map((a) => `#${a.id} ${a.emoji} ${a.name} — ${a.description}`).join('\n')
          : '还没有小程序。';
      case 'delete':
        store.deleteCollectionItem('miniApps', args.app_id);
        return `已删除小程序 #${args.app_id}。`;
      case 'run': {
        const app = apps.find((a) => a.id === Number(args.app_id));
        if (!app) return '未找到该小程序。';
        const r = runMiniApp(app, 'init', {}, ctx);
        if (r.error) return `运行出错: ${r.error}`;
        ctx.bus.miniApp({ appId: app.id, name: app.name, emoji: app.emoji, view: r.view, state: r.state });
        return `小程序「${app.name}」已运行并展示。`;
      }
      default:
        return '错误: 未知 action';
    }
  }
});

/** 运行小程序脚本（Rhino 风格的简化沙箱，使用 Node vm）。 */
function runMiniApp(app, action, payload, ctx) {
  let state = {};
  try { state = JSON.parse(app.stateJson || '{}'); } catch { state = {}; }
  const kvStore = Object.assign({}, app.kv || {});
  const logs = [];
  const notifications = [];
  const sandbox = {
    ctx: { action, payload, state },
    JSON, Math, Date, String, Number, Boolean, Array, Object, parseInt, parseFloat, isNaN,
    console: { log: (...a) => logs.push(a.join(' ')) },
    log: (...a) => logs.push(a.join(' ')),
    notify: (m) => { notifications.push(String(m)); },
    toast: (m) => { notifications.push(String(m)); },
    copyText: () => true,
    setAlarm: () => true,
    vibrate: () => true,
    share: () => true,
    openUrl: () => true,
    round: (n, d = 0) => Number(Number(n).toFixed(d)),
    pad: (v, n) => String(v).padStart(n, '0'),
    random: (n) => Math.floor(Math.random() * n),
    uuid: () => require('crypto').randomUUID(),
    date: (fmt) => new Date().toLocaleString('zh-CN'),
    kv: {
      set: (k, v) => { kvStore[k] = v; },
      get: (k) => kvStore[k],
      remove: (k) => { delete kvStore[k]; },
      all: () => ({ ...kvStore })
    }
  };
  try {
    // 用户脚本按 Rhino 语义可写顶层 return，这里包一层函数体实现同样效果
    const wrapped = '(function(){\n' + app.code + '\n})()';
    const script = new vm.Script(wrapped, { timeout: 2200 });
    const context = vm.createContext(sandbox);
    const out = script.runInContext(context, { timeout: 2200 });
    let parsed = null;
    try { parsed = typeof out === 'string' ? JSON.parse(out) : out; } catch { parsed = null; }
    const newState = parsed?.state !== undefined ? parsed.state : state;
    store.saveCollectionItem('miniApps', {
      id: app.id,
      stateJson: JSON.stringify(newState ?? {}),
      kv: kvStore
    });
    return { view: parsed?.view || null, state: newState ?? {}, logs, notifications };
  } catch (e) {
    return { error: e.message };
  }
}

/* --------------------------------------------------------------- 桌面能力 */

tool({
  name: 'desktop_open',
  category: DESKTOP,
  description: '在 Windows 上打开程序、文件、文件夹或网址。',
  parameters: schema({ target: p('string', '程序名 / 路径 / 网址') }, ['target']),
  async run(args) {
    const t = String(args.target || '').trim();
    if (!t) return '错误: target 不能为空';
    try {
      if (/^https?:\/\//i.test(t)) { await shell.openExternal(t); return `已在默认浏览器打开 ${t}`; }
      if (fs.existsSync(t)) { await shell.openPath(t); return `已打开 ${t}`; }
      await shell.openExternal(t);
      return `已尝试用系统打开 ${t}`;
    } catch (e) {
      return `打开失败: ${e.message}`;
    }
  }
});

tool({
  name: 'desktop_read_clipboard',
  category: DESKTOP,
  description: '读取 Windows 剪贴板中的文本。',
  parameters: schema(),
  run() {
    const t = clipboard.readText();
    return t ? `剪贴板内容:\n${t.slice(0, 4000)}` : '剪贴板为空。';
  }
});

tool({
  name: 'desktop_write_clipboard',
  category: DESKTOP,
  description: '把文本写入 Windows 剪贴板。',
  parameters: schema({ text: p('string', '要复制的文字') }, ['text']),
  run(args) {
    clipboard.writeText(String(args.text ?? ''));
    return '已写入剪贴板。';
  }
});

tool({
  name: 'desktop_notify',
  category: DESKTOP,
  description: '弹出 Windows 系统通知。',
  parameters: schema({ title: p('string', '标题'), body: p('string', '正文') }, ['title']),
  run(args) {
    if (Notification.isSupported()) new Notification({ title: String(args.title), body: String(args.body || '') }).show();
    return '通知已发送。';
  }
});

tool({
  name: 'desktop_system_info',
  category: DESKTOP,
  description: '读取本机系统信息：系统版本、CPU、内存、主机名、当前目录。',
  parameters: schema(),
  run() {
    const total = (os.totalmem() / 1024 ** 3).toFixed(1);
    const free = (os.freemem() / 1024 ** 3).toFixed(1);
    return [
      `主机名: ${os.hostname()}`,
      `系统: ${os.type()} ${os.release()} (${process.arch})`,
      `CPU: ${os.cpus()[0]?.model || '未知'} × ${os.cpus().length}`,
      `内存: ${free} GB 可用 / ${total} GB 总计`,
      `用户目录: ${os.homedir()}`,
      `时间: ${new Date().toLocaleString('zh-CN')}`
    ].join('\n');
  }
});

tool({
  name: 'desktop_list_files',
  category: DESKTOP,
  description: '列出指定文件夹下的文件与子目录（只读）。',
  parameters: schema({ dir: p('string', '文件夹路径'), limit: p('integer', '最多条数') }, ['dir']),
  run(args) {
    const dir = String(args.dir || os.homedir());
    try {
      const entries = fs.readdirSync(dir, { withFileTypes: true }).slice(0, Number(args.limit) || 60);
      return entries.map((e) => `${e.isDirectory() ? '📁' : '📄'} ${e.name}`).join('\n') || '（空目录）';
    } catch (e) {
      return `读取失败: ${e.message}`;
    }
  }
});

tool({
  name: 'desktop_save_file',
  category: DESKTOP,
  description: '把文本保存到桌面上的文件（保存到用户文档目录，返回路径）。',
  parameters: schema({ filename: p('string', '文件名'), content: p('string', '文件内容') }, ['filename', 'content']),
  run(args) {
    try {
      const dir = path.join(os.homedir(), 'Documents', 'PocketAgent');
      fs.mkdirSync(dir, { recursive: true });
      const file = path.join(dir, String(args.filename || 'output.txt'));
      fs.writeFileSync(file, String(args.content ?? ''), 'utf8');
      return `已保存到 ${file}`;
    } catch (e) {
      return `保存失败: ${e.message}`;
    }
  }
});

/* ------------------------------------------------------------------- custom */

function customToolDefs() {
  return store.listCollection('tools')
    .filter((t) => t.enabled !== false)
    .map((t) => ({
      name: t.name,
      category: CUSTOM,
      description: t.description || `自定义 HTTP 工具 ${t.name}`,
      parameters: t.parameters || schema(),
      async run(args) {
        try {
          const url = String(t.url || '').replace(/\{\{(\w+)\}\}/g, (_, k) => encodeURIComponent(args[k] ?? ''));
          const method = (t.method || 'GET').toUpperCase();
          const headers = { 'Content-Type': 'application/json' };
          try { Object.assign(headers, JSON.parse(t.headers || '{}')); } catch { /* ignore */ }
          const opts = { method, headers };
          if (method !== 'GET') opts.body = JSON.stringify(args);
          const res = await fetch(url, opts);
          const text = await res.text();
          return `HTTP ${res.status}\n${text.slice(0, 4000)}`;
        } catch (e) {
          return `自定义工具执行失败: ${e.message}`;
        }
      }
    }));
}

/* ---------------------------------------------------------------------- MCP */

function mcpToolDefs(servers) {
  const defs = [];
  for (const s of servers.filter((x) => x.enabled !== false)) {
    defs.push({
      name: `mcp_${s.id}_invoke`,
      category: MCP,
      description: `[MCP·${s.name}] 通用调用入口：先留空 tool 获取工具清单，再带 tool 与 arguments 重试。`,
      parameters: schema({
        tool: p('string', '远端工具名，留空则列出全部工具'),
        arguments: p('object', '传给远端工具的参数')
      }),
      async run(args) {
        if (!args.tool) {
          const r = await mcp.listTools(s);
          if (!r.ok) return `列出工具失败: ${r.error}`;
          return `可用工具:\n` + r.tools.map((x) => `- ${x.name}: ${x.description || ''}`).join('\n');
        }
        const r = await mcp.callTool(s, args.tool, args.arguments || {});
        if (!r.ok) return `调用失败: ${r.error}`;
        return typeof r.result === 'string' ? r.result : JSON.stringify(r.result, null, 2);
      }
    });
    const cached = mcp.cachedTools(s.id);
    for (const ct of cached) {
      defs.push({
        name: `mcp_${s.id}_${ct.name}`.slice(0, 64).replace(/[^a-zA-Z0-9_-]/g, '_'),
        category: MCP,
        description: `[MCP·${s.name}] ${ct.description || ct.name}`,
        parameters: ct.inputSchema && ct.inputSchema.type ? ct.inputSchema : schema(),
        async run(args) {
          const r = await mcp.callTool(s, ct.name, args);
          if (!r.ok) return `调用失败: ${r.error}`;
          return typeof r.result === 'string' ? r.result : JSON.stringify(r.result, null, 2);
        }
      });
    }
  }
  defs.push({
    name: 'mcp_status',
    category: MCP,
    description: '查看已安装 MCP 服务器的连接状态。',
    parameters: schema(),
    async run() {
      const servers = store.listCollection('mcpServers');
      if (!servers.length) return '当前没有已启用的 MCP 服务器。';
      const lines = [];
      for (const s of servers) {
        const r = await mcp.listTools(s);
        lines.push(`- ${s.name} (${s.endpoint || 'stdio'}): ${r.ok ? r.tools.length + ' 个工具' : '未连接 — ' + r.error}`);
      }
      return lines.join('\n');
    }
  });
  return defs;
}

/* ------------------------------------------------------------------ exports */

function allTools(flags = {}) {
  const list = TOOLS.filter((t) => {
    if (t.category === UTILITY) return flags.enableUtility !== false;
    if (t.category === DESKTOP) return flags.enableDesktop !== false;
    return true;
  });
  if (flags.enableCustom !== false) list.push(...customToolDefs());
  if (flags.enableMcp !== false) list.push(...mcpToolDefs(store.listCollection('mcpServers')));
  return list;
}

function definitions(flags, allowed, denied) {
  return allTools(flags)
    .filter((t) => {
      if (denied && denied.includes(t.name)) return false;
      if (allowed && allowed.length && !allowed.includes(t.name)) return false;
      return true;
    })
    .map((t) => ({
      type: 'function',
      function: { name: t.name, description: t.description, parameters: t.parameters || schema() }
    }));
}

function findTool(name, flags) {
  return allTools(flags).find((t) => t.name === name);
}

async function executeTool(name, args, ctx = {}) {
  const t = findTool(name, ctx.flags || {});
  if (!t) return { ok: false, text: `错误: 未知工具 "${name}"` };
  try {
    const text = await t.run(args || {}, ctx);
    return { ok: true, text: typeof text === 'string' ? text : JSON.stringify(text, null, 2) };
  } catch (e) {
    return { ok: false, text: `工具执行异常 (${name}): ${e.message}` };
  }
}

function toolCatalog() {
  return TOOLS.map((t) => ({ name: t.name, description: t.description, category: t.category }));
}

module.exports = { definitions, executeTool, toolCatalog, allTools, runMiniApp };
