'use strict';

/* PocketAgent 后台：零构建单页，所有数据来自同源的 /admin/api。 */

const SECTIONS = [
  { id: 'overview', label: '概览', icon: '◎' },
  { id: 'users', label: '用户', icon: '☰' },
  { id: 'posts', label: '内容', icon: '▤' },
  { id: 'reports', label: '举报', icon: '⚑' },
  { id: 'identity', label: '认证', icon: '✓' },
  { id: 'schools', label: '学校', icon: '⌂' },
  { id: 'canteen', label: '食堂', icon: '◍' },
  { id: 'market', label: '集市', icon: '▦' },
  { id: 'system', label: '系统', icon: '⚙' },
];

const state = { me: null, section: 'overview' };
const ui = {}; // 每个栏目的筛选 / 分页状态

const appEl = document.getElementById('app');
const toastEl = document.getElementById('toast');

/* ---------------------------------------------------------------- 基础工具 */

const esc = (value) => String(value === undefined || value === null ? '' : value)
  .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

const num = (value) => Number(value || 0).toLocaleString('zh-CN');

const money = (cents) => {
  const v = Number(cents || 0) / 100;
  return '¥' + (v % 1 === 0 ? v.toFixed(0) : v.toFixed(2));
};

const pad = (n) => (n < 10 ? '0' + n : '' + n);

const time = (ms) => {
  const value = Number(ms || 0);
  if (!value) return '<span class="muted">-</span>';
  const d = new Date(value);
  return pad(d.getMonth() + 1) + '-' + pad(d.getDate()) + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
};

const dateTime = (ms) => {
  const value = Number(ms || 0);
  if (!value) return '-';
  const d = new Date(value);
  return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) +
    ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
};

const pill = (text, cls) => '<span class="pill' + (cls ? ' ' + cls : '') + '">' + esc(text) + '</span>';

let toastTimer = 0;
function toast(message, isError) {
  toastEl.textContent = message;
  toastEl.className = 'toast show' + (isError ? ' error' : '');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { toastEl.className = 'toast'; }, 2600);
}

async function api(path, options) {
  const opts = options || {};
  const init = { method: opts.method || 'GET', credentials: 'same-origin', headers: {} };
  if (opts.body !== undefined) {
    init.headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(opts.body);
  }
  const res = await fetch('/admin/api/' + path, init);
  let data = {};
  try { data = await res.json(); } catch (e) { data = {}; }
  if (res.status === 401) {
    state.me = null;
    showLogin();
    throw new Error('登录已失效');
  }
  if (!res.ok || data.ok === false) {
    throw new Error(data.message || ('请求失败 ' + res.status));
  }
  return data;
}

function pageState(key) {
  if (!ui[key]) ui[key] = { q: '', filter: 'all', page: 1, size: 20 };
  return ui[key];
}

function pager(key, total, size) {
  const st = pageState(key);
  const pages = Math.max(1, Math.ceil((total || 0) / size));
  return '<div class="pager">' +
    '<span>共 ' + num(total) + ' 条 · 第 ' + st.page + '/' + pages + ' 页</span>' +
    '<button data-act="page" data-key="' + key + '" data-page="' + Math.max(1, st.page - 1) + '"' + (st.page <= 1 ? ' disabled' : '') + '>上一页</button>' +
    '<button data-act="page" data-key="' + key + '" data-page="' + Math.min(pages, st.page + 1) + '"' + (st.page >= pages ? ' disabled' : '') + '>下一页</button>' +
    '</div>';
}

function pagerSimple(key) {
  const st = pageState(key);
  return '<div class="pager">' +
    '<span>第 ' + st.page + ' 页</span>' +
    '<button data-act="page" data-key="' + key + '" data-page="' + Math.max(1, st.page - 1) + '"' + (st.page <= 1 ? ' disabled' : '') + '>上一页</button>' +
    '<button data-act="page" data-key="' + key + '" data-page="' + (st.page + 1) + '">下一页</button>' +
    '</div>';
}

function table(headers, rows) {
  if (!rows.length) return '<div class="empty">暂无数据</div>';
  const head = headers.map((h) => '<th>' + h + '</th>').join('');
  const body = rows.map((cells) => '<tr>' + cells.join('') + '</tr>').join('');
  return '<table><thead><tr>' + head + '</tr></thead><tbody>' + body + '</tbody></table>';
}

const cell = (html) => '<td>' + html + '</td>';
const cellNum = (html) => '<td class="num">' + html + '</td>';
const cellActions = (html) => '<td class="actions">' + html + '</td>';

/* ---------------------------------------------------------------- 登录 */

function showLogin(message) {
  appEl.innerHTML =
    '<div class="login-wrap"><form class="login-card" id="loginForm">' +
    '<h1>PocketAgent 后台</h1>' +
    '<p>' + (message ? esc(message) : '使用管理员账号登录') + '</p>' +
    '<div class="field"><label>账号</label><input type="text" id="account" autocomplete="username" required></div>' +
    '<div class="field"><label>密码</label><input type="password" id="password" autocomplete="current-password" required></div>' +
    '<button class="primary" type="submit">登录</button>' +
    '</form></div>';

  document.getElementById('loginForm').addEventListener('submit', async (event) => {
    event.preventDefault();
    const account = document.getElementById('account').value.trim();
    const password = document.getElementById('password').value;
    const button = event.target.querySelector('button');
    button.disabled = true;
    try {
      await api('login', { method: 'POST', body: { account, password } });
      const me = await api('me');
      state.me = me;
      renderShell();
      navigate('overview');
    } catch (err) {
      button.disabled = false;
      toast(err.message || '登录失败', true);
    }
  });
}

/* ---------------------------------------------------------------- 框架 */

function renderShell() {
  const nav = SECTIONS.map((s) =>
    '<a href="#/' + s.id + '" data-nav="' + s.id + '"><i>' + s.icon + '</i>' + s.label +
    '<span class="badge" id="badge-' + s.id + '" hidden></span></a>').join('');

  appEl.innerHTML =
    '<div class="shell">' +
    '<aside>' +
    '<div class="brand"><span class="dot"></span>PocketAgent</div>' +
    '<nav>' + nav + '</nav>' +
    '<div class="who">' + esc(state.me ? (state.me.nick || state.me.account) : '') +
    '<button data-act="logout">退出登录</button></div>' +
    '</aside>' +
    '<main id="main"></main>' +
    '</div>';

  document.querySelector('nav').addEventListener('click', () => {});
  window.addEventListener('hashchange', () => route());
}

function navigate(id) {
  if (location.hash === '#/' + id) {
    route();
  } else {
    location.hash = '#/' + id;
  }
}

function route() {
  if (!state.me) return;
  const hash = (location.hash || '').replace(/^#\/?/, '');
  const id = SECTIONS.some((s) => s.id === hash) ? hash : 'overview';
  state.section = id;
  document.querySelectorAll('nav a').forEach((a) => {
    a.classList.toggle('active', a.dataset.nav === id);
  });
  const main = document.getElementById('main');
  const section = sections[id];
  main.innerHTML = '<div class="empty">加载中…</div>';
  Promise.resolve(section.render(main)).catch((err) => {
    main.innerHTML = '<div class="empty">' + esc(err.message || '加载失败') + '</div>';
  });
}

/* ---------------------------------------------------------------- 操作分发 */

document.addEventListener('click', async (event) => {
  const btn = event.target.closest('[data-act]');
  if (!btn) return;
  const act = btn.dataset.act;
  const id = btn.dataset.id || '';
  try {
    switch (act) {
      case 'logout':
        await api('logout', { method: 'POST' });
        state.me = null;
        showLogin('已退出登录');
        return;
      case 'page': {
        const st = pageState(btn.dataset.key);
        st.page = Number(btn.dataset.page) || 1;
        route();
        return;
      }
      case 'refresh':
        route();
        return;
      case 'goto':
        navigate(btn.dataset.target);
        return;
      case 'user.ban': {
        const days = Number(prompt('封禁天数', '7'));
        if (!days || days <= 0) return;
        const reason = prompt('封禁原因（会展示给用户）', '违反社区规范') || '';
        await api('users/' + id + '/ban', { method: 'POST', body: { days, reason } });
        toast('已封禁');
        route();
        return;
      }
      case 'user.unban':
        if (!confirm('确认解封这个账号？')) return;
        await api('users/' + id + '/unban', { method: 'POST' });
        toast('已解封');
        route();
        return;
      case 'post.action': {
        const op = btn.dataset.op;
        const labels = {
          approve: '通过审核', reject: '驳回', delete: '下架删除', restore: '恢复',
          pin: '置顶', unpin: '取消置顶', feature: '加精', unfeature: '取消加精',
        };
        let reason = '';
        if (op === 'reject' || op === 'delete') {
          reason = prompt('填写原因（会写进帖子的审核原因）', '内容不符合社区规范');
          if (reason === null) return;
        }
        if (!confirm('确认对这条内容执行「' + labels[op] + '」？')) return;
        await api('posts/' + id + '/action', { method: 'POST', body: { action: op, reason } });
        toast('已' + labels[op]);
        route();
        return;
      }
      case 'report.handle': {
        const action = btn.dataset.op;
        const takeDown = action === 'resolve' ? confirm('同时下架被举报的内容？') : false;
        const note = prompt('处理备注', action === 'resolve' ? '已处理' : '不构成违规');
        if (note === null) return;
        await api('reports/' + id + '/handle', { method: 'POST', body: { action, note, takeDown } });
        toast('已处理');
        route();
        return;
      }
      case 'identity.review': {
        const approve = btn.dataset.op === 'approve';
        const reason = approve ? '' : (prompt('驳回原因', '证件信息不清晰') || '');
        if (!confirm(approve ? '确认通过这条实名认证？' : '确认驳回这条实名认证？')) return;
        await api('identity/' + id + '/review', { method: 'POST', body: { approve, reason } });
        toast(approve ? '已通过' : '已驳回');
        route();
        return;
      }
      case 'school.resolve': {
        const approve = btn.dataset.op === 'approve';
        if (!confirm(approve ? '确认通过并创建这所学校？' : '确认驳回这条申请？')) return;
        const note = prompt('备注', approve ? '已建校' : '学校名称不规范') || '';
        await api('school-requests/' + id + '/resolve', { method: 'POST', body: { approve, note } });
        toast('已处理');
        route();
        return;
      }
      case 'dish.status': {
        const status = btn.dataset.status;
        if (status !== 'active' && !confirm('确认执行该操作？')) return;
        await api('canteen/dishes/' + id + '/status', { method: 'POST', body: { status } });
        toast('已更新');
        route();
        return;
      }
      case 'market.status': {
        const status = btn.dataset.status;
        if (status !== 'active' && !confirm('确认执行该操作？')) return;
        await api('market/items/' + id + '/status', { method: 'POST', body: { status } });
        toast('已更新');
        route();
        return;
      }
      case 'announce.publish': {
        const input = document.getElementById('announceText');
        const text = (input.value || '').trim();
        if (!text) { toast('先写点内容', true); return; }
        await api('announcements', { method: 'POST', body: { text, active: true } });
        input.value = '';
        toast('已发布');
        route();
        return;
      }
      default:
        return;
    }
  } catch (err) {
    toast(err.message || '操作失败', true);
  }
});

document.addEventListener('input', (event) => {
  const box = event.target.closest('[data-search]');
  if (!box) return;
  const key = box.dataset.search;
  const st = pageState(key);
  clearTimeout(box._timer);
  box._timer = setTimeout(() => {
    st.q = box.value.trim();
    st.page = 1;
    if (state.section === key) route();
  }, 280);
});

document.addEventListener('change', (event) => {
  const box = event.target.closest('[data-filter]');
  if (!box) return;
  const key = box.dataset.filter;
  const st = pageState(key);
  st.filter = box.value;
  st.page = 1;
  if (state.section === key) route();
});

/* ---------------------------------------------------------------- 概览 */

function barChart(series) {
  if (!series || !series.length) return '<div class="empty">暂无数据</div>';
  const max = Math.max(1, ...series.map((d) => Math.max(d.users, d.posts, d.reports)));
  const columns = series.map((d) => {
    const h = (v) => Math.max(2, Math.round((v / max) * 100));
    return '<div class="col">' +
      '<div class="bars">' +
      '<div class="bar" style="height:' + h(d.users) + '%" title="新增用户 ' + d.users + '"></div>' +
      '<div class="bar b" style="height:' + h(d.posts) + '%" title="发帖 ' + d.posts + '"></div>' +
      '<div class="bar c" style="height:' + h(d.reports) + '%" title="举报 ' + d.reports + '"></div>' +
      '</div><div class="lbl">' + esc(d.day) + '</div></div>';
  }).join('');
  return '<div class="chart">' + columns + '</div>' +
    '<div class="legend">' +
    '<span><i style="background:var(--brand)"></i>新增用户</span>' +
    '<span><i style="background:var(--iris)"></i>发帖</span>' +
    '<span><i style="background:var(--warn)"></i>举报</span></div>';
}

const sections = {};

sections.overview = {
  async render(main) {
    const data = await api('overview');
    const c = data.counters;
    const card = (label, value, sub, cls) =>
      '<div class="card' + (cls ? ' ' + cls : '') + '"><div class="k">' + label + '</div>' +
      '<div class="v">' + value + '</div>' + (sub ? '<div class="s">' + sub + '</div>' : '') + '</div>';

    main.innerHTML =
      '<div class="page-head"><h2>概览</h2><span class="hint">业务库实时统计</span></div>' +
      '<div class="cards">' +
      card('用户总数', num(c.usersTotal), '今日 +' + num(c.usersToday) + ' · 7 天 +' + num(c.usersWeek)) +
      card('帖子', num(c.postsTotal), '今日 +' + num(c.postsToday)) +
      card('待审内容', num(c.postsPending), '需要处理', c.postsPending > 0 ? 'warn' : '') +
      card('待处理举报', num(c.reportsOpen), '按时间倒序排队', c.reportsOpen > 0 ? 'danger' : '') +
      card('待审认证', num(c.identityPending), '实名材料') +
      card('学校申请', num(c.schoolPending), '待建校') +
      card('评论', num(c.commentsTotal)) +
      card('食堂菜品', num(c.dishes), num(c.canteens) + ' 个食堂 · ' + num(c.reviews) + ' 条点评') +
      card('媒体文件', num(c.mediaFiles), (Number(c.mediaBytes || 0) / 1048576).toFixed(1) + ' MB') +
      card('今日 AI 调用', num(c.aiToday)) +
      '</div>' +
      '<div class="panel"><h3>最近 7 天</h3>' + barChart(data.series) + '</div>' +
      '<div class="panel"><h3>快捷处理</h3>' +
      '<div class="toolbar">' +
      '<button data-act="goto" data-target="reports">处理举报（' + num(c.reportsOpen) + '）</button>' +
      '<button data-act="goto" data-target="posts">审核内容（' + num(c.postsPending) + '）</button>' +
      '<button data-act="goto" data-target="identity">实名认证（' + num(c.identityPending) + '）</button>' +
      '</div></div>';
  },
};

/* ---------------------------------------------------------------- 用户 */

sections.users = {
  async render(main) {
    const st = pageState('users');
    const data = await api('users?q=' + encodeURIComponent(st.q) + '&filter=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((u) => {
      const status = u.banned
        ? pill('已封禁至 ' + dateTime(u.bannedUntil), 'danger')
        : (u.isAdmin ? pill('管理员', 'info') : pill('正常', 'ok'));
      const identity = u.identityVerified ? pill('已实名', 'ok')
        : (u.identityStatus === 'pending' ? pill('审核中', 'warn') : '<span class="muted">未认证</span>');
      const actions = u.banned
        ? '<button data-act="user.unban" data-id="' + esc(u.id) + '">解封</button>'
        : '<button class="danger" data-act="user.ban" data-id="' + esc(u.id) + '">封禁</button>';
      return [
        cell('<div>' + esc(u.nickName || '(无昵称)') + '</div><div class="mono">' + esc(u.account) + '</div>'),
        cell(esc(u.school || '-')),
        cell(identity),
        cellNum(num(u.creditScore)),
        cell(status),
        cell(time(u.createdAt)),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>用户</h2><span class="hint">封禁会同时踢掉该账号所有登录态</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<input type="search" placeholder="搜账号 / 昵称 / UID" value="' + esc(st.q) + '" data-search="users">' +
      '<select data-filter="users">' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '<option value="banned"' + (st.filter === 'banned' ? ' selected' : '') + '>已封禁</option>' +
      '<option value="unverified"' + (st.filter === 'unverified' ? ' selected' : '') + '>未实名</option>' +
      '<option value="admin"' + (st.filter === 'admin' ? ' selected' : '') + '>管理员</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['用户', '学校', '实名', '信用分', '状态', '注册时间', '操作'], rows) +
      pager('users', data.total, data.size) +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 内容 */

sections.posts = {
  async render(main) {
    const st = pageState('posts');
    const data = await api('posts?q=' + encodeURIComponent(st.q) + '&status=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((p) => {
      let status = pill('正常', 'ok');
      if (p.deleted) status = pill('已删除', 'danger');
      else if (p.reviewStatus === 'rejected') status = pill('已驳回', 'danger');
      else if (p.reviewStatus === 'pending') status = pill('待审', 'warn');
      if (p.pinned) status += ' ' + pill('置顶', 'info');
      if (p.featured) status += ' ' + pill('加精', 'info');

      const actions =
        (p.reviewStatus === 'pending' ? '<button data-act="post.action" data-op="approve" data-id="' + esc(p.id) + '">通过</button>' : '') +
        (p.deleted
          ? '<button data-act="post.action" data-op="restore" data-id="' + esc(p.id) + '">恢复</button>'
          : '<button class="danger" data-act="post.action" data-op="delete" data-id="' + esc(p.id) + '">下架</button>') +
        '<button data-act="post.action" data-op="' + (p.pinned ? 'unpin' : 'pin') + '" data-id="' + esc(p.id) + '">' + (p.pinned ? '取消置顶' : '置顶') + '</button>' +
        '<button data-act="post.action" data-op="' + (p.featured ? 'unfeature' : 'feature') + '" data-id="' + esc(p.id) + '">' + (p.featured ? '取消加精' : '加精') + '</button>';

      return [
        cell('<span class="clip">' + (esc(p.text) || '<span class="muted">(无正文)</span>') + '</span>' +
          '<div class="mono">' + esc(p.id) + (p.imageCount ? ' · ' + p.imageCount + ' 图' : '') + '</div>'),
        cell(esc(p.authorName || p.authorUid)),
        cell(esc(p.category || '-')),
        cell(status),
        cellNum(num(p.likeCount) + ' / ' + num(p.commentCount)),
        cell(time(p.createdAt)),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>内容</h2><span class="hint">下架与驳回都会写入审核原因</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<input type="search" placeholder="搜正文 / 帖子 ID" value="' + esc(st.q) + '" data-search="posts">' +
      '<select data-filter="posts">' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '<option value="pending"' + (st.filter === 'pending' ? ' selected' : '') + '>待审</option>' +
      '<option value="removed"' + (st.filter === 'removed' ? ' selected' : '') + '>已下架</option>' +
      '<option value="pinned"' + (st.filter === 'pinned' ? ' selected' : '') + '>置顶</option>' +
      '<option value="featured"' + (st.filter === 'featured' ? ' selected' : '') + '>加精</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['内容', '作者', '分类', '状态', '赞 / 评', '时间', '操作'], rows) +
      pager('posts', data.total, data.size) +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 举报 */

sections.reports = {
  async render(main) {
    const st = pageState('reports');
    if (!st.init) { st.filter = 'open'; st.type = ''; st.init = true; }
    const data = await api('reports?status=' + st.filter + '&type=' + st.type + '&page=' + st.page);

    const rows = data.items.map((r) => {
      const status = r.status === 'open' ? pill('待处理', 'warn')
        : (r.status === 'resolved' ? pill('已处理', 'ok') : pill('已忽略', ''));
      const actions = r.status === 'open'
        ? '<button data-act="report.handle" data-op="resolve" data-id="' + esc(r.id) + '">处理</button>' +
          '<button data-act="report.handle" data-op="dismiss" data-id="' + esc(r.id) + '">忽略</button>'
        : '<span class="muted">' + esc(r.handling || '') + '</span>';
      return [
        cell(pill(r.targetType, 'info')),
        cell('<span class="mono">' + esc(r.targetId || '-') + '</span>'),
        cell(esc(r.reason || '-') + (r.detail ? '<div class="muted">' + esc(r.detail) + '</div>' : '')),
        cell(esc(r.reporter || '-')),
        cell(time(r.createdAt)),
        cell(status),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>举报</h2><span class="hint">统一收件箱：帖子 / 评论 / 菜品 / 用户</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<select data-filter="reports">' +
      '<option value="open"' + (st.filter === 'open' ? ' selected' : '') + '>待处理</option>' +
      '<option value="resolved"' + (st.filter === 'resolved' ? ' selected' : '') + '>已处理</option>' +
      '<option value="dismissed"' + (st.filter === 'dismissed' ? ' selected' : '') + '>已忽略</option>' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '</select>' +
      '<select id="reportType">' +
      '<option value="">全部类型</option>' +
      '<option value="post"' + (st.type === 'post' ? ' selected' : '') + '>帖子</option>' +
      '<option value="comment"' + (st.type === 'comment' ? ' selected' : '') + '>评论</option>' +
      '<option value="dish"' + (st.type === 'dish' ? ' selected' : '') + '>菜品</option>' +
      '<option value="user"' + (st.type === 'user' ? ' selected' : '') + '>用户</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['类型', '对象', '原因', '举报人', '时间', '状态', '操作'], rows) +
      pager('reports', data.total, data.size) +
      '</div>';

    const typeSelect = document.getElementById('reportType');
    typeSelect.addEventListener('change', () => {
      st.type = typeSelect.value;
      st.page = 1;
      route();
    });
  },
};

/* ---------------------------------------------------------------- 认证 */

sections.identity = {
  async render(main) {
    const st = pageState('identity');
    if (!st.init) { st.filter = 'pending'; st.init = true; }
    const data = await api('identity?status=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((v) => {
      const status = v.status === 'pending' ? pill('待审', 'warn')
        : (v.status === 'approved' ? pill('已通过', 'ok') : pill('已驳回', 'danger'));
      const actions = v.status === 'pending'
        ? '<button data-act="identity.review" data-op="approve" data-id="' + esc(v.id) + '">通过</button>' +
          '<button class="danger" data-act="identity.review" data-op="reject" data-id="' + esc(v.id) + '">驳回</button>'
        : '<span class="muted">' + esc(v.reason || '') + '</span>';
      const photo = v.photoFileId
        ? '<a href="/media/' + encodeURIComponent(v.photoFileId) + '" target="_blank" rel="noopener">证件</a>'
        : '<span class="muted">无</span>';
      return [
        cell('<div>' + esc(v.realName) + '</div><div class="mono">' + esc(v.studentNo) + '</div>'),
        cell(esc(v.schoolName || '-')),
        cell(esc(v.department || '-') + '<div class="muted">' + esc(v.campusRole || '') + (v.enrollYear ? ' · ' + v.enrollYear + ' 级' : '') + '</div>'),
        cell(esc(v.nickName || '') + '<div class="mono">' + esc(v.account) + '</div>'),
        cell(photo),
        cell(time(v.createdAt)),
        cell(status),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>认证</h2><span class="hint">通过后账号即可在校内发言</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<select data-filter="identity">' +
      '<option value="pending"' + (st.filter === 'pending' ? ' selected' : '') + '>待审</option>' +
      '<option value="approved"' + (st.filter === 'approved' ? ' selected' : '') + '>已通过</option>' +
      '<option value="rejected"' + (st.filter === 'rejected' ? ' selected' : '') + '>已驳回</option>' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['姓名 / 学号', '学校', '院系', '账号', '证件', '提交时间', '状态', '操作'], rows) +
      pagerSimple('identity') +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 学校 */

sections.schools = {
  async render(main) {
    const st = pageState('schools');
    if (!st.init) { st.filter = 'pending'; st.init = true; }
    const data = await api('school-requests?status=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((q) => {
      const status = q.status === 'pending' ? pill('待处理', 'warn')
        : (q.status === 'approved' ? pill('已建校', 'ok') : pill('已驳回', 'danger'));
      const actions = q.status === 'pending'
        ? '<button data-act="school.resolve" data-op="approve" data-id="' + esc(q.id) + '">通过</button>' +
          '<button class="danger" data-act="school.resolve" data-op="reject" data-id="' + esc(q.id) + '">驳回</button>'
        : '<span class="muted">已处理</span>';
      return [
        cell(esc(q.name)),
        cell(esc(q.city || '-')),
        cell(esc(q.nickName || q.requester)),
        cell(esc(q.note || '-')),
        cell(time(q.createdAt)),
        cell(status),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>学校</h2><span class="hint">通过后自动在 schools 表建校</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<select data-filter="schools">' +
      '<option value="pending"' + (st.filter === 'pending' ? ' selected' : '') + '>待处理</option>' +
      '<option value="approved"' + (st.filter === 'approved' ? ' selected' : '') + '>已建校</option>' +
      '<option value="rejected"' + (st.filter === 'rejected' ? ' selected' : '') + '>已驳回</option>' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['学校', '城市', '申请人', '备注', '时间', '状态', '操作'], rows) +
      pagerSimple('schools') +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 食堂 */

sections.canteen = {
  async render(main) {
    const st = pageState('canteen');
    const data = await api('canteen/dishes?q=' + encodeURIComponent(st.q) + '&status=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((d) => {
      const status = d.deleted ? pill('已删除', 'danger')
        : (d.status === 'hidden' ? pill('已隐藏', 'warn') : pill('正常', 'ok'));
      const rating = d.ratingCount ? (d.ratingSum / d.ratingCount).toFixed(1) + ' / 5' : '-';
      const actions =
        (d.status === 'active'
          ? '<button data-act="dish.status" data-status="hidden" data-id="' + esc(d.id) + '">隐藏</button>'
          : '<button data-act="dish.status" data-status="active" data-id="' + esc(d.id) + '">恢复</button>') +
        '<button class="danger" data-act="dish.status" data-status="deleted" data-id="' + esc(d.id) + '">删除</button>';
      return [
        cell(esc(d.name)),
        cell(esc(d.canteen || '-')),
        cell(esc(d.floor || '-') + (d.stall ? '<div class="muted">' + esc(d.stall) + '</div>' : '')),
        cellNum(money(d.priceCents)),
        cell(rating + '<div class="muted">' + num(d.ratingCount) + ' 人评</div>'),
        cellNum(num(d.photoCount)),
        cellNum(String(d.reportCount)),
        cell(status),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>食堂</h2><span class="hint">菜品来自学生自建，举报多的会被自动隐藏</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<input type="search" placeholder="搜菜名" value="' + esc(st.q) + '" data-search="canteen">' +
      '<select data-filter="canteen">' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '<option value="active"' + (st.filter === 'active' ? ' selected' : '') + '>正常</option>' +
      '<option value="hidden"' + (st.filter === 'hidden' ? ' selected' : '') + '>已隐藏</option>' +
      '<option value="pending"' + (st.filter === 'pending' ? ' selected' : '') + '>待审</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['菜品', '食堂', '楼层 / 窗口', '价格', '评分', '图片', '举报', '状态', '操作'], rows) +
      pagerSimple('canteen') +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 集市 */

sections.market = {
  async render(main) {
    const st = pageState('market');
    const data = await api('market/items?q=' + encodeURIComponent(st.q) + '&status=' + st.filter + '&page=' + st.page);

    const rows = data.items.map((m) => {
      const status = m.deleted ? pill('已下架', 'danger')
        : (m.status === 'sold' ? pill('已售出', '') : pill('在售', 'ok'));
      const actions = (m.status === 'active' && !m.deleted)
        ? '<button class="danger" data-act="market.status" data-status="removed" data-id="' + esc(m.id) + '">下架</button>'
        : '<button data-act="market.status" data-status="active" data-id="' + esc(m.id) + '">恢复</button>';
      return [
        cell(esc(m.title)),
        cell(esc(m.nickName || m.seller)),
        cellNum(money(m.priceCents)),
        cell(esc(m.category || '-') + '<div class="muted">' + esc(m.condition || '') + '</div>'),
        cell(status),
        cell(time(m.createdAt)),
        cellActions(actions),
      ];
    });

    main.innerHTML =
      '<div class="page-head"><h2>集市</h2><span class="hint">二手 / 拍卖商品</span></div>' +
      '<div class="panel">' +
      '<div class="toolbar">' +
      '<input type="search" placeholder="搜标题" value="' + esc(st.q) + '" data-search="market">' +
      '<select data-filter="market">' +
      '<option value="all"' + (st.filter === 'all' ? ' selected' : '') + '>全部</option>' +
      '<option value="active"' + (st.filter === 'active' ? ' selected' : '') + '>在售</option>' +
      '<option value="removed"' + (st.filter === 'removed' ? ' selected' : '') + '>已下架</option>' +
      '</select>' +
      '<span class="grow"></span>' +
      '<button data-act="refresh">刷新</button>' +
      '</div>' +
      table(['商品', '卖家', '价格', '分类', '状态', '时间', '操作'], rows) +
      pagerSimple('market') +
      '</div>';
  },
};

/* ---------------------------------------------------------------- 系统 */

sections.system = {
  async render(main) {
    const st = pageState('system');
    if (!st.q) st.q = 'usage';
    const [usage, announcements, feedback, audit] = await Promise.all([
      api('usage'),
      api('announcements'),
      api('feedback?page=1'),
      api('audit?page=1'),
    ]);

    const tiles =
      '<div class="cards">' +
      '<div class="card"><div class="k">今日 AI 调用</div><div class="v">' + num(usage.aiToday) + '</div><div class="s">近 7 天 ' + num(usage.aiWeek) + '</div></div>' +
      '<div class="card"><div class="k">媒体占用</div><div class="v">' + (Number(usage.mediaBytes || 0) / 1048576).toFixed(1) + ' MB</div><div class="s">' + num(usage.mediaFiles) + ' 个文件</div></div>' +
      '<div class="card"><div class="k">在线会话</div><div class="v">' + num(usage.sessions) + '</div><div class="s">未过期 token</div></div>' +
      '</div>';

    const tableRows = (usage.tables || []).map((t) => [
      cell(esc(t.name)), cellNum(num(t.count)),
    ]);

    const aiRows = (usage.aiSeries || []).map((d) => [cell(esc(d.day)), cellNum(num(d.count))]);

    const annRows = announcements.items.map((a) => [
      cell(esc(a.text)),
      cell(a.active ? pill('生效中', 'ok') : pill('已停用', '')),
      cell(time(a.createdAt)),
    ]);

    const fbRows = feedback.items.map((f) => [
      cell(esc(f.content)),
      cell(esc(f.contact || '-')),
      cell('<span class="mono">' + esc(f.userId) + '</span>'),
      cell(time(f.createdAt)),
    ]);

    const auditRows = audit.items.map((a) => [
      cell(esc(a.action)),
      cell(esc(a.targetType || '-') + '<div class="mono">' + esc(a.targetId || '') + '</div>'),
      cell(esc(a.adminName || a.adminUid)),
      cell('<span class="clip">' + esc(a.detail) + '</span>'),
      cell(time(a.createdAt)),
    ]);

    main.innerHTML =
      '<div class="page-head"><h2>系统</h2><span class="hint">用量、公告、反馈与操作审计</span></div>' +
      tiles +
      '<div class="panel"><h3>分布</h3>' +
      '<div style="display:grid;grid-template-columns:1fr 1fr;gap:18px">' +
      '<div>' + table(['数据表', '行数'], tableRows) + '</div>' +
      '<div>' + table(['日期', 'AI 调用'], aiRows) + '</div>' +
      '</div></div>' +
      '<div class="panel"><h3>发布公告</h3>' +
      '<div class="toolbar">' +
      '<input type="text" id="announceText" placeholder="公告内容，200 字以内" style="max-width:520px">' +
      '<button class="primary" data-act="announce.publish">发布</button>' +
      '</div>' +
      table(['公告', '状态', '时间'], annRows) +
      '</div>' +
      '<div class="panel"><h3>用户反馈</h3>' + table(['内容', '联系方式', '用户', '时间'], fbRows) + '</div>' +
      '<div class="panel"><h3>操作日志</h3>' + table(['动作', '对象', '管理员', '详情', '时间'], auditRows) + '</div>';
  },
};

/* ---------------------------------------------------------------- 启动 */

(async function boot() {
  try {
    const me = await api('me');
    state.me = me;
    renderShell();
    route();
  } catch (err) {
    if (!state.me) showLogin();
  }
})();