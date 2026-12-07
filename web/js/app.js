/* ==========================================================================
   PocketAgent 社交 · Web 前端
   结构对应安卓端 ui/screens/im：
   MessagesScreen(消息/通讯录/广场/发现/我) + ChatThreadScreen + SocialHubPages
   ========================================================================== */
(function () {
  'use strict';

  const appEl = document.getElementById('app');
  const tabEl = document.getElementById('tabbar');
  const sheetLayer = document.getElementById('sheetLayer');
  const toastEl = document.getElementById('toast');

  /* ------------------------------------------------------------------ 图标 */
  const ICON = {
    message: '<path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8z"/>',
    users: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
    globe: '<circle cx="12" cy="12" r="10"/><path d="M2 12h20"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>',
    compass: '<circle cx="12" cy="12" r="10"/><polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>',
    user: '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
    search: '<circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/>',
    plus: '<path d="M12 5v14"/><path d="M5 12h14"/>',
    'chevron-left': '<path d="M15 18l-6-6 6-6"/>',
    'chevron-right': '<path d="M9 18l6-6-6-6"/>',
    more: '<circle cx="12" cy="12" r="1.4"/><circle cx="19" cy="12" r="1.4"/><circle cx="5" cy="12" r="1.4"/>',
    bell: '<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>',
    refresh: '<path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10"/><path d="M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/>',
    heart: '<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>',
    comment: '<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>',
    bookmark: '<path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/>',
    star: '<polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/>',
    share: '<path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><path d="M12 2v13"/>',
    image: '<rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/>',
    mic: '<path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><path d="M12 19v4"/><path d="M8 23h8"/>',
    smile: '<circle cx="12" cy="12" r="10"/><path d="M8 14s1.5 2 4 2 4-2 4-2"/><path d="M9 9h.01"/><path d="M15 9h.01"/>',
    camera: '<path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/>',
    location: '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
    mail: '<rect x="2" y="4" width="20" height="16" rx="2"/><path d="M22 6l-10 7L2 6"/>',
    clock: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
    calendar: '<rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4"/><path d="M8 2v4"/><path d="M3 10h18"/>',
    book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>',
    chart: '<path d="M23 6l-9.5 9.5-5-5L1 18"/><path d="M17 6h6v6"/>',
    fire: '<path d="M12 2s4 4.5 4 8a4 4 0 0 1-8 0c0-1 .3-2 1-3-3 1.5-5 4-5 7a8 8 0 0 0 16 0c0-5-4-9-8-12z"/>',
    sparkles: '<path d="M12 3l1.7 4.3L18 9l-4.3 1.7L12 15l-1.7-4.3L6 9l4.3-1.7L12 3z"/><path d="M18.5 15.5l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8z"/>',
    check: '<path d="M20 6L9 17l-5-5"/>',
    award: '<circle cx="12" cy="8" r="6"/><path d="M8.5 13.5L7 22l5-3 5 3-1.5-8.5"/>',
    gift: '<polyline points="20 12 20 22 4 22 4 12"/><rect x="2" y="7" width="20" height="5"/><path d="M12 22V7"/><path d="M12 7H7.5a2.5 2.5 0 0 1 0-5C11 2 12 7 12 7z"/><path d="M12 7h4.5a2.5 2.5 0 0 0 0-5C13 2 12 7 12 7z"/>',
    eye: '<path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/>',
    tag: '<path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><path d="M7 7h.01"/>',
    wallet: '<path d="M21 12V7H5a2 2 0 0 1 0-4h14v4"/><path d="M3 5v14a2 2 0 0 0 2 2h16v-5"/><path d="M18 12a2 2 0 0 0 0 4h4v-4z"/>',
    grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
    newspaper: '<path d="M4 4h14a2 2 0 0 1 2 2v14H6a2 2 0 0 1-2-2V4z"/><path d="M20 8h2v12h-2"/><path d="M8 8h6"/><path d="M8 12h6"/><path d="M8 16h4"/>',
    qr: '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><path d="M14 14h3v3h-3z"/><path d="M20 14v3"/><path d="M14 20h6"/>',
    settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.6 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.6a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9v.09c0 .68.4 1.29 1 1.51H21a2 2 0 1 1 0 4h-.09c-.6.22-1 .83-1 1.4z"/>',
    shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
    trash: '<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="M19 6l-1 14H6L5 6"/>',
    edit: '<path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.12 2.12 0 0 1 3 3L12 15l-4 1 1-4z"/>',
    x: '<path d="M18 6L6 18"/><path d="M6 6l12 12"/>',
    pin: '<path d="M12 17v5"/><path d="M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z"/>'
  };

  function ico(name, size, sw) {
    size = size || 22; sw = sw || 1.8;
    return '<svg width="' + size + '" height="' + size + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" ' +
      'stroke-width="' + sw + '" stroke-linecap="round" stroke-linejoin="round">' + (ICON[name] || '') + '</svg>';
  }

  /* ---------------------------------------------------------------- 工具 */
  const PALETTES = [
    ['#7DD3B9', '#2FAE7C'], ['#FFC46B', '#EF7E3D'], ['#9DB7FF', '#5C7CFA'],
    ['#F5A9C8', '#D8689B'], ['#B9A6FF', '#7A5AF0'], ['#8ED6EA', '#3C9FC3']
  ];
  const WEEK = ['日', '一', '二', '三', '四', '五', '六'];

  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  const pad = (n) => (n < 10 ? '0' + n : '' + n);
  const $ = (sel, root) => (root || document).querySelector(sel);
  const $$ = (sel, root) => Array.prototype.slice.call((root || document).querySelectorAll(sel));

  // 通讯录字母索引：安卓端用 pinyinInitial，这里用常用字首字母表兜底
  const PY = {
    温: 'W', 宋: 'S', 陆: 'L', 沈: 'S', 陈: 'C', 何: 'H', 李: 'L', 苏: 'S', 许: 'X', 郑: 'Z',
    周: 'Z', 王: 'W', 邓: 'D', 顾: 'G', 林: 'L', 张: 'Z', 刘: 'L', 杨: 'Y', 黄: 'H', 赵: 'Z',
    吴: 'W', 徐: 'X', 孙: 'S', 马: 'M', 朱: 'Z', 胡: 'H', 郭: 'G', 高: 'G', 罗: 'L', 梁: 'L',
    谢: 'X', 唐: 'T', 韩: 'H', 曹: 'C', 冯: 'F', 曾: 'Z', 程: 'C', 蔡: 'C', 彭: 'P', 潘: 'P',
    袁: 'Y', 于: 'Y', 蒋: 'J', 余: 'Y', 杜: 'D', 叶: 'Y', 魏: 'W', 吕: 'L', 丁: 'D', 任: 'R',
    姚: 'Y', 卢: 'L', 姜: 'J', 崔: 'C', 钟: 'Z', 谭: 'T', 汪: 'W', 范: 'F', 金: 'J', 石: 'S',
    廖: 'L', 贾: 'J', 夏: 'X', 韦: 'W', 付: 'F', 方: 'F', 白: 'B', 邹: 'Z', 孟: 'M', 熊: 'X',
    秦: 'Q', 邱: 'Q', 江: 'J', 尹: 'Y', 薛: 'X', 闫: 'Y', 段: 'D', 雷: 'L', 侯: 'H', 龙: 'L',
    史: 'S', 陶: 'T', 黎: 'L', 贺: 'H', 毛: 'M', 郝: 'H', 龚: 'G', 邵: 'S', 万: 'W', 钱: 'Q',
    武: 'W', 戴: 'D', 孔: 'K', 向: 'X', 汤: 'T', 常: 'C'
  };
  function pinyinInitial(name) {
    const c = String(name || '').trim().charAt(0);
    if (!c) return '#';
    if (/[A-Za-z]/.test(c)) return c.toUpperCase();
    return PY[c] || '#';
  }

  function avatarOf(p, size, opts) {
    opts = opts || {};
    const seed = Math.abs((p && p.avatarSeed) || 0) % PALETTES.length;
    const pal = PALETTES[seed];
    const name = String((p && (p.nickName || p.name)) || '?').trim().slice(0, 1) || '?';
    const online = opts.online ? '<i class="dot"></i>' : '';
    return '<span class="av' + (opts.round ? ' round' : '') + '" style="width:' + size + 'px;height:' + size + 'px;' +
      'font-size:' + Math.round(size * 0.4) + 'px;background:linear-gradient(135deg,' + pal[0] + ',' + pal[1] + ')">' +
      esc(name) + online + '</span>';
  }

  function timeAgo(ts) {
    if (!ts) return '';
    const diff = Date.now() - ts;
    const d = new Date(ts), n = new Date();
    if (diff < 60000) return '刚刚';
    if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
    if (d.toDateString() === n.toDateString()) return Math.floor(diff / 3600000) + ' 小时前';
    const y = new Date(n); y.setDate(n.getDate() - 1);
    if (d.toDateString() === y.toDateString()) return '昨天';
    if (d.getFullYear() === n.getFullYear()) return (d.getMonth() + 1) + '月' + d.getDate() + '日';
    return d.getFullYear() + '/' + (d.getMonth() + 1) + '/' + d.getDate();
  }

  function convTime(ts) {
    if (!ts) return '';
    const d = new Date(ts), n = new Date();
    if (d.toDateString() === n.toDateString()) return pad(d.getHours()) + ':' + pad(d.getMinutes());
    const y = new Date(n); y.setDate(n.getDate() - 1);
    if (d.toDateString() === y.toDateString()) return '昨天';
    if ((n - d) / 86400000 < 7) return '星期' + WEEK[d.getDay()];
    return (d.getMonth() + 1) + '/' + d.getDate();
  }

  function msgTime(ts) {
    const d = new Date(ts), n = new Date();
    const hm = pad(d.getHours()) + ':' + pad(d.getMinutes());
    if (d.toDateString() === n.toDateString()) return hm;
    const y = new Date(n); y.setDate(n.getDate() - 1);
    if (d.toDateString() === y.toDateString()) return '昨天 ' + hm;
    return (d.getMonth() + 1) + '月' + d.getDate() + '日 ' + hm;
  }

  function priceText(cents) {
    const yuan = cents / 100;
    return Number.isInteger(yuan) ? String(yuan) : yuan.toFixed(2);
  }

  let toastTimer = null;
  function toast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), 1900);
  }

  /* ---------------------------------------------------------------- 状态 */
  const state = {
    tab: 'messages',
    stack: [],
    me: null,
    convs: [],
    chat: {},
    friends: [],
    requests: [],
    suggestions: [],
    feed: { posts: [], loading: true, sort: 'recommended', category: '全部' },
    notify: 0,
    drafts: {},
    compose: { category: '校园动态', tags: [] },
    booted: false
  };

  const TABS = [
    { key: 'messages', label: '消息', icon: 'message' },
    { key: 'contacts', label: '通讯录', icon: 'users' },
    { key: 'feed', label: '广场', icon: 'globe' },
    { key: 'discover', label: '发现', icon: 'compass' },
    { key: 'me', label: '我', icon: 'user' }
  ];

  function unreadTotal() {
    return state.convs.reduce((sum, c) => sum + (c.unread || 0), 0);
  }

  /* ---------------------------------------------------------------- 导航 */
  function open(screen, params) {
    state.stack.push({ screen: screen, params: params || {} });
    render();
    loadFor(screen, params || {});
  }

  function back() {
    if (sheetLayer.classList.contains('open')) { closeSheet(); return; }
    state.stack.pop();
    render();
  }

  function switchTab(tab) {
    if (state.tab === tab && !state.stack.length) return;
    state.tab = tab;
    state.stack = [];
    render();
    loadFor(tab, {});
  }

  function loadFor(screen, params) {
    if (screen === 'messages') ensureConversations();
    if (screen === 'chat') ensureChat(params.convId);
    if (screen === 'contacts') ensureContacts();
    if (screen === 'feed') ensureFeed();
    if (screen === 'post') ensurePost(params.id);
    if (screen === 'person') ensurePerson(params.uid);
    if (screen === 'me') { ensureContacts(); ensureFeed(); }
  }

  /* ---------------------------------------------------------------- 加载 */
  async function ensureConversations(force) {
    if (state.convs.length && !force) return;
    try {
      state.convs = await SocialApi.conversations();
      render();
    } catch (e) { toast(e.message || '会话加载失败'); }
  }

  async function ensureChat(convId) {
    if (state.chat[convId]) return;
    try {
      state.chat[convId] = await SocialApi.messages(convId);
      render();
    } catch (e) { toast(e.message || '消息加载失败'); }
  }

  async function ensureContacts() {
    if (state.friends.length) return;
    try {
      const [friends, requests, suggestions] = await Promise.all([
        SocialApi.friends(), SocialApi.requests(), SocialApi.suggestions()
      ]);
      state.friends = friends;
      state.requests = requests;
      state.suggestions = suggestions;
      render();
    } catch (e) { toast(e.message || '通讯录加载失败'); }
  }

  async function ensureFeed(force) {
    if (state.feed.posts.length && !force) return;
    state.feed.loading = true;
    if (!state.feed.posts.length) render();
    try {
      state.feed.posts = await SocialApi.feed({ sort: state.feed.sort, category: state.feed.category });
      state.feed.loading = false;
      render();
    } catch (e) {
      state.feed.loading = false;
      render();
      toast(e.message || '广场加载失败');
    }
  }

  async function ensurePost(id) {
    if (!state.feed.posts.find(p => p.id === id)) {
      try { await SocialApi.post(id); } catch (e) {}
    }
  }

  function findPost(id) {
    return state.feed.posts.find(p => p.id === id) || null;
  }

  /* ---------------------------------------------------------------- 渲染 */
  function render() {
    const top = state.stack.length ? state.stack[state.stack.length - 1] : { screen: state.tab, params: {} };
    const html = (SCREENS[top.screen] || SCREENS.messages)(top.params);
    appEl.innerHTML = html;
    tabEl.classList.toggle('hidden', state.stack.length > 0);
    const device = document.getElementById('device');
    if (device) {
      device.dataset.tone = top.screen === 'feed' ? 'square' : top.screen === 'chat' ? 'im' : 'white';
    }
    renderTabbar();
    afterRender(top);
  }

  function renderTabbar() {
    const unread = unreadTotal();
    tabEl.innerHTML = TABS.map(t => {
      const on = (!state.stack.length && state.tab === t.key) ? ' on' : '';
      const badge = (t.key === 'messages' && unread > 0) ? '<span class="badge">' + (unread > 99 ? '99+' : unread) + '</span>' : '';
      return '<button class="tab' + on + '" data-act="tab" data-tab="' + t.key + '">' + ico(t.icon, 24, 1.7) +
        '<span>' + t.label + '</span>' + badge + '</button>';
    }).join('');
  }

  function afterRender(top) {
    const body = $('.body-scroll', appEl) || $('.chat-body', appEl);
    if (top.screen === 'chat') {
      const chatBody = $('.chat-body', appEl);
      if (chatBody) chatBody.scrollTop = chatBody.scrollHeight;
      bindChatInput();
    }
    if (top.screen === 'post') {
      const d = $('.detail-body', appEl);
      if (d) d.scrollTop = 0;
    }
    bindSearch();
  }

  /* ---------------------------------------------------------------- 顶栏 */
  function head(opts) {
    const left = opts.back
      ? '<button class="head-btn" data-act="back">' + ico('chevron-left', 22) + '</button>'
      : '';
    const right = (opts.actions || []).map(a =>
      '<button class="head-btn' + (a.cls ? ' ' + a.cls : '') + '" data-act="' + a.act + '"' +
      (a.id ? ' data-id="' + a.id + '"' : '') + '>' + ico(a.icon, 21) + (a.dot ? '<span class="badge dot"></span>' : '') + '</button>'
    ).join('');
    return '<header class="im-head">' + left +
      '<h1' + (opts.back ? ' class="grow"' : '') + '>' + opts.title + (opts.sub ? '<span class="sub">' + opts.sub + '</span>' : '') + '</h1>' +
      '<span class="grow"></span>' + right + '</header>';
  }

  /* ================================================================= 消息 */
  const SCREENS = {};

  SCREENS.messages = function () {
    const list = state.convs.slice().sort((a, b) => (b.pinned - a.pinned) || (b.lastAt - a.lastAt));
    const rows = state.convs.length ? list.map(c => {
      const group = c.type === 'group';
      return '<div class="conv' + (c.pinned ? ' pinned' : '') + '" data-act="chat" data-id="' + esc(c.id) + '">' +
        avatarOf({ nickName: c.name, avatarSeed: c.avatarSeed }, 48, { online: c.peerOnline }) +
        '<div class="conv-main"><div class="conv-top">' +
        '<span class="conv-name">' + esc(c.name) + '</span>' +
        (c.streakDays ? '<span class="conv-streak">🔥' + c.streakDays + '</span>' : '') +
        (c.muted ? '<span class="conv-mute">' + ico('bell', 13, 1.6) + '</span>' : '') +
        '</div><div class="conv-preview">' +
        (c.hasMention && c.unread ? '<span style="color:var(--im-unread);font-weight:500">[有人@我]</span>' : '') +
        '<span class="txt">' + esc(c.lastText || '还没有消息，打个招呼吧') + '</span>' +
        '</div></div>' +
        '<div class="conv-meta"><span class="conv-time">' + convTime(c.lastAt) + '</span>' +
        (c.unread ? '<span class="badge">' + (c.unread > 99 ? '99+' : c.unread) + '</span>' : '<span class="conv-pin">' + (c.pinned ? '置顶' : '') + '</span>') +
        '</div></div>';
    }).join('') : skeletonRows(6);

    return '<section class="screen">' +
      head({ title: '消息', sub: unreadTotal() ? unreadTotal() + ' 条未读' : '', actions: [{ act: 'search-focus', icon: 'search' }, { act: 'add', icon: 'plus' }] }) +
      '<div class="search-wrap"><div class="search-field">' + ico('search', 15, 2) +
      '<input id="convSearch" placeholder="搜索会话、联系人" autocomplete="off"></div></div>' +
      '<div class="body-scroll">' + rows +
      '<div class="list-hint">— 会话 ' + state.convs.length + ' 个 —</div></div></section>';
  };

  function skeletonRows(n) {
    let out = '';
    for (let i = 0; i < n; i++) {
      out += '<div class="conv"><div class="av skeleton" style="width:48px;height:48px"></div>' +
        '<div class="conv-main"><div class="skeleton" style="width:96px;height:15px"></div>' +
        '<div class="skeleton" style="width:180px;height:12px;margin-top:8px"></div></div></div>';
    }
    return out;
  }

  /* ================================================================= 聊天 */
  SCREENS.chat = function (params) {
    const conv = state.convs.find(c => c.id === params.convId) || { id: params.convId, name: '会话', type: 'single' };
    const msgs = state.chat[params.convId] || [];
    let lastTs = 0;
    const items = msgs.map(m => {
      const showTime = m.createdAt - lastTs > 5 * 60000;
      lastTs = m.createdAt;
      const ai = m.isAi || conv.isAi;
      const bubble = m.kind === 'image'
        ? '<div class="bubble bubble-img"><img src="' + esc(m.imageUrl) + '" alt=""></div>'
        : '<div class="bubble' + (ai ? ' ai' : '') + '">' + esc(m.text) + '</div>';
      return (showTime ? '<div class="chat-time">' + msgTime(m.createdAt) + '</div>' : '') +
        '<div class="msg' + (m.fromMe ? ' me' : '') + '">' +
        avatarOf({ nickName: m.fromMe ? (state.me && state.me.nickName) || '我' : (conv.name), avatarSeed: m.fromMe ? 0 : conv.avatarSeed }, 38) +
        '<div class="msg-main">' + (conv.type === 'group' && !m.fromMe ? '<span class="msg-name">' + esc(m.senderName || conv.name) + '</span>' : '') +
        bubble + '</div></div>';
    }).join('');

    const sub = conv.type === 'group'
      ? (conv.memberCount || 2) + ' 人'
      : (conv.peerOnline ? '在线' : (conv.isAi ? 'AI 助手' : '离线'));

    return '<section class="screen chat-screen is-push">' +
      '<header class="chat-head"><button class="head-btn" data-act="back">' + ico('chevron-left', 22) + '</button>' +
      '<div class="title">' + esc(conv.name) + '<span class="sub">' + esc(sub) + '</span></div>' +
      '<button class="head-btn" data-act="open-person" data-id="' + esc(conv.peerUid || '') + '">' + ico('more', 20) + '</button></header>' +
      '<div class="chat-body" id="chatBody">' +
      '<div class="chat-sys">' + (conv.type === 'group' ? '你已加入群聊' : '你们已经是好友了，开始聊天吧') + '</div>' +
      (msgs.length ? items : '<div class="empty"><b>还没有消息</b><p>打个招呼吧</p></div>') +
      '</div>' +
      '<div class="chat-inputbar">' +
      '<button class="icon-btn" data-act="noop">' + ico('mic', 21) + '</button>' +
      '<textarea class="chat-textarea" id="chatInput" rows="1" placeholder="发消息…">' + esc(state.drafts[conv.id] || '') + '</textarea>' +
      '<button class="icon-btn" data-act="noop">' + ico('smile', 21) + '</button>' +
      '<button class="icon-btn" data-act="noop">' + ico('plus', 21) + '</button>' +
      '<button class="send-btn" id="sendBtn"' + ((state.drafts[conv.id] || '').trim() ? '' : ' disabled') + '>发送</button>' +
      '</div></section>';
  };

  function bindChatInput() {
    const input = $('#chatInput', appEl);
    const btn = $('#sendBtn', appEl);
    if (!input) return;
    const top = state.stack[state.stack.length - 1];
    const convId = top.params.convId;
    input.addEventListener('input', () => {
      state.drafts[convId] = input.value;
      input.style.height = 'auto';
      input.style.height = Math.min(input.scrollHeight, 96) + 'px';
      btn.disabled = !input.value.trim();
    });
    input.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendChat(convId); }
    });
    btn.addEventListener('click', () => sendChat(convId));
    setTimeout(() => input.focus(), 60);
  }

  async function sendChat(convId) {
    const text = (state.drafts[convId] || '').trim();
    if (!text) return;
    state.drafts[convId] = '';
    const conv = state.convs.find(c => c.id === convId);
    const optimistic = { id: 'tmp_' + Date.now(), fromMe: true, kind: 'text', text: text, createdAt: Date.now() };
    (state.chat[convId] = state.chat[convId] || []).push(optimistic);
    render();
    try {
      await SocialApi.sendMessage(convId, text);
      if (conv && conv.type === 'single' && !conv.isAi) {
        setTimeout(() => deliverReply(convId), 1200 + Math.random() * 600);
      }
      if (conv && conv.isAi) {
        setTimeout(() => deliverReply(convId, aiReply(text)), 900);
      }
    } catch (e) { toast(e.message || '发送失败'); }
  }

  function aiReply(text) {
    if (/复习|计划|安排/.test(text)) return '已经排进日历了，明天 8:30 会提醒你，连着两天都有结构力学。';
    if (/吃|饭|食堂/.test(text)) return '三食堂二楼今天有麻辣香锅，人均 18，现在过去排队大约十分钟。';
    if (/在哪|位置/.test(text)) return '你现在在校本部，最近的自习位置是图书馆五楼，走过去 6 分钟。';
    return '记下了。需要我把这件事加进待办或日程吗？';
  }

  function deliverReply(convId, text) {
    if (!state.stack.length || state.stack[state.stack.length - 1].params.convId !== convId) {
      const conv = state.convs.find(c => c.id === convId);
      if (conv) { conv.unread = (conv.unread || 0) + 1; conv.lastText = text || '在呢，你说'; conv.lastAt = Date.now(); }
      return;
    }
    const conv = state.convs.find(c => c.id === convId);
    const replyText = text || '在呢，你说';
    (state.chat[convId] = state.chat[convId] || []).push({
      id: 'r_' + Date.now(), fromUid: conv ? conv.peerUid : '', fromMe: false,
      kind: 'text', text: replyText, createdAt: Date.now(), isAi: conv && conv.isAi
    });
    if (conv) conv.lastText = replyText;
    render();
  }

  /* ============================================================== 通讯录 */
  SCREENS.contacts = function () {
    const friends = state.friends.slice().sort((a, b) =>
      (pinyinInitial(a.profile.nickName) + a.profile.nickName).localeCompare(pinyinInitial(b.profile.nickName) + b.profile.nickName, 'zh'));
    const groups = {};
    friends.forEach(f => {
      const key = pinyinInitial(f.profile.nickName);
      (groups[key] = groups[key] || []).push(f);
    });
    const letters = Object.keys(groups).sort();

    const rows = letters.map(k =>
      '<div class="alpha-head">' + k + '</div>' + groups[k].map(f => {
        const p = f.profile;
        return '<div class="friend-row" data-act="open-person" data-id="' + esc(p.uid) + '">' +
          avatarOf(p, 40) + '<span class="friend-name">' + esc(p.nickName) + '</span>' +
          (p.starred ? '<span class="star">' + ico('star', 14, 1.6) + '</span>' : '') +
          '<span class="friend-tag">' + esc([p.department, p.grade].filter(Boolean).join(' · ')) + '</span></div>';
      }).join('')
    ).join('');

    const suggest = state.suggestions.length ? '<div class="suggest"><div class="suggest-head">可能认识的同学<small>共同好友优先</small></div>' +
      '<div class="suggest-rail">' + state.suggestions.map(s =>
        '<div class="suggest-card" data-act="open-person" data-id="' + esc(s.profile.uid) + '">' +
        '<div class="row">' + avatarOf(s.profile, 38) + '<span class="suggest-name">' + esc(s.profile.nickName) + '</span></div>' +
        '<div class="suggest-why">' + esc(s.reason || '可能认识的同学') + '</div>' +
        '<div class="suggest-meta">' + esc([s.profile.department, s.profile.grade].filter(Boolean).join(' · ') || 'ID：' + s.profile.uid) + '</div>' +
        '</div>').join('') + '</div></div>' : '';

    return '<section class="screen">' +
      head({ title: '通讯录', actions: [{ act: 'add-friend', icon: 'plus' }] }) +
      '<div class="body-scroll">' +
      '<div class="entry-row" data-act="requests">' +
      '<span class="entry-icon" style="background:#FA9D3B">' + ico('user', 19) + '</span>' +
      '<span class="entry-label">新的朋友</span>' +
      (state.requests.length ? '<span class="badge">' + state.requests.length + '</span>' : '') +
      '<span class="entry-chev">' + ico('chevron-right', 18) + '</span></div>' +
      '<div class="entry-row" data-act="groups">' +
      '<span class="entry-icon" style="background:#07C160">' + ico('users', 19) + '</span>' +
      '<span class="entry-label">群聊</span><span class="entry-chev">' + ico('chevron-right', 18) + '</span></div>' +
      '<div class="entry-row" data-act="add-friend">' +
      '<span class="entry-icon" style="background:#3E7BFA">' + ico('plus', 19) + '</span>' +
      '<span class="entry-label">添加朋友</span><span class="entry-chev">' + ico('chevron-right', 18) + '</span></div>' +
      suggest +
      (friends.length ? rows : '<div class="empty"><b>通讯录还是空的</b><p>搜索对方的 ID 或昵称，发个好友申请</p></div>') +
      '<div class="list-hint">— ' + friends.length + ' 位好友 —</div>' +
      '</div></section>';
  };

  /* ============================================================== 好友资料 */
  const EXTRA_PEOPLE = {
    u2001: { uid: 'u2001', nickName: '邓栖', avatarSeed: 2, signature: '结构力学恐惧症患者', campus: '中原工学院', department: '工程造价', grade: '2023级' },
    u2002: { uid: 'u2002', nickName: '顾南', avatarSeed: 4, signature: '在郑州的鹤壁人', campus: '中原工学院', department: '市场营销', grade: '2024级' },
    u3001: { uid: 'u3001', nickName: '温叙', avatarSeed: 3, signature: '', campus: '中原工学院', department: '建筑学', grade: '2023级' },
    u3002: { uid: 'u3002', nickName: '宋亦', avatarSeed: 1, signature: '', campus: '中原工学院', department: '工程造价', grade: '2023级' },
    u3003: { uid: 'u3003', nickName: '陆雪', avatarSeed: 5, signature: '', campus: '中原工学院', department: '软件工程', grade: '2022级' },
    u3004: { uid: 'u3004', nickName: '沈迟', avatarSeed: 0, signature: '', campus: '中原工学院', department: '土木工程', grade: '2023级' }
  };

  function findProfile(uid) {
    if (state.me && state.me.uid === uid) return state.me;
    const f = state.friends.find(x => x.profile.uid === uid);
    if (f) return f.profile;
    const r = state.requests.find(x => x.profile.uid === uid);
    if (r) return r.profile;
    const s = state.suggestions.find(x => x.profile.uid === uid);
    if (s) return s.profile;
    return EXTRA_PEOPLE[uid] || { uid: uid || '-', nickName: '未知用户', avatarSeed: 0 };
  }

  SCREENS.person = function (params) {
    const p = findProfile(params.uid);
    const isFriend = state.friends.some(f => f.profile.uid === p.uid);
    const isRequest = state.requests.find(r => r.profile.uid === p.uid);
    return '<section class="screen is-push">' + head({ title: '', back: true, actions: [{ act: 'noop', icon: 'more' }] }) +
      '<div class="body-scroll">' +
      '<div class="person-hero">' + avatarOf(p, 64) +
      '<div><div class="person-name">' + esc(p.nickName) + '</div>' +
      '<div class="person-id">账号 ID：' + esc(p.uid) + '</div>' +
      '<div class="person-badge">' + esc([p.campus, p.department, p.grade].filter(Boolean).join(' · ')) + '</div></div></div>' +
      (p.signature ? '<div style="background:#fff;padding:0 16px 14px;font-size:13px;color:#888">' + esc(p.signature) + '</div>' : '') +
      '<div class="person-actions">' +
      '<button class="btn-primary" data-act="' + (isFriend ? 'chat-with' : (isRequest ? 'accept-request' : 'add-friend-toast')) + '" data-id="' + esc(p.uid) + '"' +
      (isRequest ? ' data-rid="' + esc(isRequest.id) + '"' : '') + '>' +
      ico('message', 17) + (isFriend ? '发消息' : (isRequest ? '通过验证' : '加为好友')) + '</button>' +
      '<button class="btn-ghost" data-act="noop">' + ico('mic', 17) + '语音</button></div>' +
      '<div class="me-rows" style="margin-top:8px">' +
      row('edit', '设置备注和标签', esc(p.nickName)) +
      row('shield', '朋友权限', '聊天、动态') +
      row('image', '朋友圈', '') +
      row('more', '更多信息', '') +
      '</div></div></section>';
  };

  function row(icon, label, value) {
    return '<div class="me-row" data-act="noop"><span class="ico">' + ico(icon, 18) + '</span>' +
      '<span class="label">' + label + '</span>' +
      (value ? '<span class="val">' + value + '</span>' : '') +
      '<span class="chev">' + ico('chevron-right', 16) + '</span></div>';
  }

  /* =============================================================== 新的朋友 */
  SCREENS.requests = function () {
    const list = state.requests.length ? state.requests.map(r => {
      const p = r.profile;
      return '<div style="display:flex;align-items:center;gap:12px;padding:12px 16px;background:#fff;border-bottom:.5px solid var(--im-hair)">' +
        avatarOf(p, 44) +
        '<div style="flex:1;min-width:0"><div style="font-size:16px">' + esc(p.nickName) + '</div>' +
        '<div style="font-size:12px;color:#949494;margin-top:3px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(r.note || '请求添加你为好友') + '</div></div>' +
        '<button class="send-btn" data-act="accept-request" data-rid="' + esc(r.id) + '" data-id="' + esc(p.uid) + '">接受</button></div>';
    }).join('') : '<div class="empty"><b>暂无新的朋友</b><p>通过搜索 ID 或昵称添加同学</p></div>';

    return '<section class="screen is-push">' + head({ title: '新的朋友', back: true }) +
      '<div class="body-scroll">' + list + '</div></section>';
  };

  /* ================================================================= 群聊 */
  SCREENS.groups = function () {
    const groups = state.convs.filter(c => c.type === 'group');
    const list = groups.length ? groups.map(c =>
      '<div class="entry-row" data-act="chat" data-id="' + esc(c.id) + '">' +
      avatarOf({ nickName: c.name, avatarSeed: c.avatarSeed }, 42) +
      '<div style="flex:1;min-width:0"><div class="entry-label" style="font-size:16px">' + esc(c.name) + '</div>' +
      '<div style="font-size:12px;color:#949494;margin-top:2px">' + (c.memberCount || 2) + ' 人</div></div>' +
      (c.unread ? '<span class="badge">' + c.unread + '</span>' : '') + '</div>'
    ).join('') : '<div class="empty"><b>还没有群聊</b><p>在广场组队或让同学拉你进群</p></div>';
    return '<section class="screen is-push">' + head({ title: '群聊', back: true }) +
      '<div class="body-scroll">' + list + '</div></section>';
  };

  /* ================================================================= 广场 */
  SCREENS.feed = function () {
    const f = state.feed;
    const sorts = [['recommended', '推荐'], ['latest', '最新'], ['following', '关注'], ['hot', '热门']];
    const cats = ['全部', '校园动态', '闲置交易', '求助', '组队', '活动', '学习'];

    const body = f.loading && !f.posts.length
      ? '<div class="feed">' + [1, 2, 3].map(() => '<div class="post"><div class="skeleton" style="height:14px;width:120px"></div>' +
        '<div class="skeleton" style="height:12px;width:80%;margin-top:12px"></div>' +
        '<div class="skeleton" style="height:12px;width:60%;margin-top:8px"></div>' +
        '<div class="skeleton" style="height:150px;margin-top:12px"></div></div>').join('') + '</div>'
      : (f.posts.length
        ? '<div class="feed">' + f.posts.map(p => postCard(p)).join('') + '</div>'
        : '<div class="empty" style="padding-top:64px"><b>这个分类还没有内容</b><p>换个分类，或者发第一条</p></div>');

    return '<section class="screen square-screen">' +
      '<div class="sq-head">' +
      '<div class="sq-head-top"><h1 class="sq-title">广场</h1><span class="sq-subtitle">校园里的新鲜事</span>' +
      '<button class="head-btn" data-act="notify">' + ico('bell', 21) + (state.notify ? '<span class="badge dot"></span>' : '') + '</button>' +
      '<button class="head-btn" data-act="search-focus">' + ico('search', 21) + '</button>' +
      '<button class="head-btn dim" data-act="refresh-feed">' + ico('refresh', 20) + '</button></div>' +
      '<div class="sq-search">' + ico('search', 15, 2) + '<input id="feedSearch" placeholder="搜索帖子、同学、商品" autocomplete="off"></div>' +
      '<div class="sq-tabs">' + sorts.map(s =>
        '<button class="sq-tab' + (f.sort === s[0] ? ' on' : '') + '" data-act="sort" data-sort="' + s[0] + '">' + s[1] + '</button>').join('') + '</div>' +
      '<div class="sq-cats">' + cats.map(c =>
        '<button class="chip' + (f.category === c ? ' on' : '') + '" data-act="cat" data-cat="' + c + '">' + c + '</button>').join('') + '</div>' +
      '</div>' +
      '<div class="body-scroll" id="feedScroll">' + body + '</div>' +
      '<button class="fab" data-act="compose">' + ico('plus', 26, 2.2) + '</button>' +
      '</section>';
  };

  function postCard(p, opts) {
    opts = opts || {};
    const detail = !!opts.detail;
    const author = p.anonymous ? { nickName: p.anonAlias || '匿名', avatarSeed: 4 } : (p.author || {});
    const longText = (p.text || '').length > 120;
    const imgs = (p.images || []).slice(0, 3);
    const gridCls = imgs.length === 1 ? 'n1' : imgs.length === 2 ? 'n2' : 'n3';

    return '<article class="post" data-post="' + esc(p.id) + '">' +
      '<div class="post-head" data-act="open-person" data-id="' + esc(p.anonymous ? '' : (author.uid || '')) + '">' +
      avatarOf(author, 38, { round: true }) +
      '<div class="post-who"><div class="post-name">' + esc(author.nickName || '同学') +
      (p.featured ? '<span class="verified">精选</span>' : '') + '</div>' +
      '<div class="post-meta"><span class="post-cat">' + esc(p.category || '校园动态') + '</span>' +
      '<span>·</span><span>' + timeAgo(p.createdAt) + '</span>' +
      (p.recommendReason ? '<span>·</span><span>' + esc(p.recommendReason) + '</span>' : '') +
      '</div></div>' +
      '<button class="post-more" data-act="post-more" data-id="' + esc(p.id) + '">' + ico('more', 18) + '</button></div>' +

      (p.text ? '<div class="post-text' + (!detail && longText ? ' clamp' : '') + '" data-act="' + (detail ? 'noop' : 'open-post') + '" data-id="' + esc(p.id) + '">' + esc(p.text) + '</div>' : '') +
      (!detail && longText ? '<span class="post-more-link" data-act="open-post" data-id="' + esc(p.id) + '">展开全文</span>' : '') +

      (imgs.length ? '<div class="post-imgs ' + gridCls + '" data-act="' + (detail ? 'noop' : 'open-post') + '" data-id="' + esc(p.id) + '">' +
        imgs.map(src => '<img src="' + esc(src) + '" alt="" loading="lazy">').join('') + '</div>' : '') +

      (p.product ? '<div class="product" data-act="open-post" data-id="' + esc(p.id) + '">' +
        '<div class="thumb">📚</div><div class="p-main"><div class="p-title">' + esc(p.product.title) + '</div>' +
        '<div class="p-sub">' + esc(p.product.condition || '九成新') + ' · ' + esc(p.product.category || '其他') + ' · ' + (p.product.status === 'sold' ? '已售出' : '在售') + '</div></div>' +
        '<div class="p-price"><small>¥</small>' + priceText(p.product.priceCents) + '</div></div>' : '') +

      (p.activity ? '<div class="activity"><div class="a-title">' + ico('users', 14) + esc(p.activity.title) + '</div>' +
        '<div class="a-line">' + ico('clock', 12, 2) + esc(p.activity.timeText) + '</div>' +
        '<div class="a-line">' + ico('location', 12, 2) + esc(p.activity.place || '') + '</div>' +
        '<div class="a-foot"><span class="mini-avs">' + (p.activity.members || []).slice(0, 3).map((uid, i) =>
          avatarOf({ nickName: (p.activity.memberNames || [])[i] || '同', avatarSeed: i + 1 }, 20, { round: true })).join('') + '</span>' +
        '<span style="font-size:11px;color:#8a6a4d">' + (p.activity.members || []).length + '/' + (p.activity.maxMembers || 4) + ' 人</span>' +
        '<button class="join-btn' + (p.activity.joined ? ' on' : '') + '" data-act="join" data-id="' + esc(p.id) + '">' +
        (p.activity.joined ? '已加入' : '加入') + '</button></div></div>' : '') +

      ((p.tags && p.tags.length) ? '<div class="post-tags">' + p.tags.map(t => '<span class="post-tag">#' + esc(t) + '</span>').join('') + '</div>' : '') +

      '<div class="post-actions">' +
      '<button class="act' + (p.liked ? ' on' : '') + '" data-act="like" data-id="' + esc(p.id) + '">' + ico('heart', 18) + '<span class="cnt">' + p.likeCount + '</span></button>' +
      '<button class="act" data-act="open-post" data-id="' + esc(p.id) + '">' + ico('comment', 18) + '<span class="cnt">' + p.commentCount + '</span></button>' +
      '<button class="act fav' + (p.favorited ? ' on' : '') + '" data-act="fav" data-id="' + esc(p.id) + '">' + ico('bookmark', 18) + '<span class="cnt">' + (p.favorited ? '已收藏' : '收藏') + '</span></button>' +
      '<span style="flex:1"></span>' +
      '<button class="act" data-act="share-post" data-id="' + esc(p.id) + '">' + ico('share', 18) + '</button>' +
      '</div></article>';
  }

  /* ============================================================== 帖子详情 */
  SCREENS.post = function (params) {
    const p = findPost(params.id);
    if (!p) {
      return '<section class="screen is-push">' + head({ title: '帖子详情', back: true }) +
        '<div class="empty" style="padding-top:100px"><b>帖子不在了</b><p>可能已被作者删除</p></div></section>';
    }
    const cs = state.comments && state.comments[p.id];
    const cmtHtml = cs
      ? (cs.length ? cs.map(c => {
        const a = c.author || {};
        return '<div class="cmt">' + avatarOf(a, 34) +
          '<div class="cmt-main"><div class="cmt-name">' + esc(a.nickName || '同学') + (c.mine ? '<span class="owner">我</span>' : '') + '</div>' +
          '<div class="cmt-text">' + esc(c.text) + '</div>' +
          '<div class="cmt-foot"><span>' + timeAgo(c.createdAt) + '</span>' +
          '<span class="cmt-like"><button class="act" data-act="cmt-like" data-id="' + esc(c.id) + '">' + ico('heart', 12, 2) + '</button>' + (c.likeCount || '') + '</span></div></div></div>';
      }).join('') : '<div class="empty" style="padding:40px 32px"><b>还没有评论</b><p>来说第一句</p></div>')
      : '<div style="padding:24px"><div class="skeleton" style="height:12px;width:70%"></div><div class="skeleton" style="height:12px;width:50%;margin-top:10px"></div></div>';

    return '<section class="screen detail-screen is-push">' +
      head({ title: '帖子详情', back: true, actions: [{ act: 'share-post', id: p.id, icon: 'share' }] }) +
      '<div class="body-scroll detail-body">' +
      '<div class="post-detail">' + postCard(p, { detail: true }) + '</div>' +
      '<div class="sec-title">评论 <small>' + (cs ? cs.length : p.commentCount) + ' 条</small></div>' +
      cmtHtml + '<div style="height:20px"></div></div>' +
      '<div class="detail-inputbar">' +
      '<input class="field" id="cmtInput" placeholder="说点什么…" autocomplete="off">' +
      '<button class="send-btn" id="cmtSend">发送</button></div></section>';
  };

  /* ================================================================= 发现 */
  SCREENS.discover = function () {
    const sections = [
      ['✨ AI 智能工坊', [
        ['AI 极搜', 'search', '#3E7BFA'], ['每日情报早报', 'newspaper', '#3E7BFA'],
        ['AI 面试口语陪练', 'mic', '#07C160'], ['AI 刷题自测', 'sparkles', '#7D5AF5'],
        ['卡片模板市场', 'grid', '#FA9D3B'], ['校园周报', 'chart', '#7D5AF5']
      ]],
      ['🎓 学习与成长', [
        ['课表与空课搭子', 'calendar', '#FA9D3B'], ['专注自习室', 'clock', '#07C160'],
        ['21天习惯打卡', 'check', '#7D5AF5'], ['悬赏问答', 'message', '#7D5AF5'],
        ['二手教材', 'book', '#FA9D3B'], ['连载专栏', 'book', '#3E7BFA']
      ]],
      ['🔥 校园社区与玩法', [
        ['广场', 'globe', '#07C160'], ['灵魂匹配', 'sparkles', '#7D5AF5'],
        ['校园漂流瓶', 'compass', '#12B7A6'], ['辩论擂台', 'comment', '#FA5151'],
        ['闪约搭子', 'fire', '#FA9D3B'], ['兴趣房间', 'users', '#12B7A6'],
        ['百团大战', 'award', '#FA5151'], ['匿名提问箱', 'message', '#7D5AF5'],
        ['情绪树洞', 'smile', '#12B7A6'], ['时光胶囊', 'mail', '#3E7BFA'],
        ['毕业回忆墙', 'book', '#3E7BFA'], ['心愿助力墙', 'heart', '#12B7A6'],
        ['共创接龙', 'edit', '#7D5AF5'], ['伙伴串门爪印', 'users', '#FA9D3B']
      ]],
      ['🗺️ 生活交易与同城', [
        ['校园拍卖', 'award', '#FA9D3B'], ['消费账本', 'wallet', '#07C160'],
        ['Citywalk 路线', 'pin', '#12B7A6'], ['附近', 'location', '#12B7A6'],
        ['看一看', 'eye', '#F5B50A'], ['扫一扫', 'qr', '#3E7BFA'],
        ['邀请同学', 'gift', '#FA5151']
      ]]
    ];

    const html = sections.map(([title, items]) =>
      '<div class="disc-card"><h3>' + title + '</h3><div class="disc-grid">' +
      items.map(([label, icon, color]) =>
        '<button class="disc-item" data-act="discover" data-name="' + esc(label) + '">' +
        '<span class="disc-icon" style="background:' + color + '">' + ico(icon, 21) + '</span>' +
        '<span class="disc-label">' + label + '</span></button>').join('') +
      '</div></div>').join('');

    return '<section class="screen">' + head({ title: '发现', actions: [{ act: 'noop', icon: 'search' }] }) +
      '<div class="body-scroll"><div class="discover-body">' + html + '</div></div></section>';
  };

  /* =================================================================== 我 */
  SCREENS.me = function () {
    const me = state.me || { nickName: '…', uid: '-', avatarSeed: 0 };
    const api = SocialApi.getState();
    const mineCount = state.feed.posts.filter(p => p.mine).length;
    const favCount = state.feed.posts.filter(p => p.favorited).length;

    const likedSum = state.feed.posts.filter(p => p.mine).reduce((s, p) => s + (p.likeCount || 0), 0);

    return '<section class="screen me-screen">' +
      head({ title: '我', actions: [{ act: 'noop', icon: 'settings' }] }) +
      '<div class="body-scroll me-body">' +
      '<div class="me-head" data-act="noop">' + avatarOf(me, 62) +
      '<div style="flex:1;min-width:0"><div class="me-name">' + esc(me.nickName) + '</div>' +
      '<div class="me-id">账号 ID：' + esc(me.uid) + '</div>' +
      (me.signature ? '<div class="me-sig">' + esc(me.signature) + '</div>' : '') + '</div>' +
      '<button class="head-btn" data-act="qr">' + ico('qr', 22) + '</button>' +
      '<span class="chev" style="color:#c8c8cd;margin-left:2px">' + ico('chevron-right', 18) + '</span></div>' +

      '<div class="stats"><div class="stat"><b>' + mineCount + '</b><span>动态</span></div>' +
      '<div class="stat"><b>' + state.friends.length + '</b><span>好友</span></div>' +
      '<div class="stat"><b>' + likedSum + '</b><span>获赞</span></div></div>' +

      '<div class="me-rows">' + [
        ['sparkles', 'AI 助手 · PocketAgent', '对话', 'open-ai'],
        ['globe', '我的动态', '', 'my-posts'],
        ['bookmark', '我的收藏', favCount ? favCount + ' 篇' : '', 'my-favs'],
        ['book', '消息收藏夹', '聊天摘录', 'noop'],
        ['calendar', '倒数与纪念日', '考试/纪念', 'noop'],
        ['shield', '隐私与安全', '', 'noop']
      ].map(r => '<div class="me-row" data-act="' + r[3] + '"><span class="ico">' + ico(r[0], 19) + '</span>' +
        '<span class="label">' + r[1] + '</span>' + (r[2] ? '<span class="val">' + r[2] + '</span>' : '') +
        '<span class="chev">' + ico('chevron-right', 16) + '</span></div>').join('') +
      '</div>' +

      '<div class="me-rows" style="margin-top:8px">' +
      '<div class="me-row" data-act="toggle-mode"><span class="ico">' + ico('refresh', 19) + '</span>' +
      '<span class="label">数据源</span><span class="val">' + (api.mode === 'mock' ? '本地模拟数据' : 'Go 后端') + '</span>' +
      '<span class="chev">' + ico('chevron-right', 16) + '</span></div>' +
      '<div class="me-row" data-act="reset-demo"><span class="ico">' + ico('trash', 19) + '</span>' +
      '<span class="label">重置本地演示数据</span><span class="chev">' + ico('chevron-right', 16) + '</span></div>' +
      '</div>' +

      '<div class="me-foot">' +
      '<b>前端原型 · 复刻安卓端社交模块</b><br>' +
      '当前数据源：' + (api.mode === 'mock' ? '本地模拟（MockSocial）' : 'Go 后端 ' + api.endpoint) + '<br>' +
      '后端就绪后把数据源切到「Go 后端」即可，接口走 <code>POST /social</code>，协议与安卓端一致。' +
      '</div></div></section>';
  };

  /* ============================================================== 我的动态 */
  SCREENS['my-posts'] = function () {
    const list = state.feed.posts.filter(p => p.mine).sort((a, b) => b.createdAt - a.createdAt);
    return '<section class="screen is-push">' + head({ title: '我的动态', back: true }) +
      '<div class="body-scroll"><div class="feed">' +
      (list.length ? list.map(p => postCard(p)).join('')
        : '<div class="empty"><b>还没有发过动态</b><p>去广场发第一条吧</p></div>') +
      '</div></div></section>';
  };

  SCREENS['my-favs'] = function () {
    const list = state.feed.posts.filter(p => p.favorited);
    return '<section class="screen is-push">' + head({ title: '我的收藏', back: true }) +
      '<div class="body-scroll"><div class="feed">' +
      (list.length ? list.map(p => postCard(p)).join('')
        : '<div class="empty"><b>收藏夹是空的</b><p>看到有用的帖子，点右下角收藏</p></div>') +
      '</div></div></section>';
  };

  /* ------------------------------------------------------------ 发帖弹层 */
  function openCompose() {
    sheetLayer.innerHTML =
      '<div class="sheet-mask" data-act="close-sheet"></div>' +
      '<div class="sheet"><div class="sheet-grip"></div>' +
      '<h2>发条动态</h2>' +
      '<textarea id="composeText" placeholder="此刻在校园里发生什么…">' + esc(state.compose.draft || '') + '</textarea>' +
      '<div class="sheet-row"><span class="lbl">分类</span>' +
      ['校园动态', '闲置交易', '求助', '组队', '活动', '学习'].map(c =>
        '<button class="chip' + (state.compose.category === c ? ' on' : '') + '" data-act="compose-cat" data-cat="' + c + '">' + c + '</button>').join('') +
      '</div>' +
      '<div class="attach-bar">' +
      '<span class="attach">' + ico('image', 20) + '图片</span>' +
      '<span class="attach">' + ico('camera', 20) + '拍摄</span>' +
      '<span class="attach">' + ico('location', 20) + '位置</span>' +
      '<span class="attach">' + ico('tag', 20) + '话题</span>' +
      '</div>' +
      '<div class="sheet-foot"><button class="btn-ghost" data-act="close-sheet">取消</button>' +
      '<button class="btn-primary" data-act="publish">发布</button></div>' +
      '</div>';
    sheetLayer.classList.add('open');
    setTimeout(() => { const t = $('#composeText'); if (t) t.focus(); }, 120);
  }

  function closeSheet() {
    if (state.compose) {
      const t = $('#composeText');
      if (t) state.compose.draft = t.value;
    }
    sheetLayer.classList.remove('open');
    setTimeout(() => { sheetLayer.innerHTML = ''; }, 240);
  }

  async function publishPost() {
    const t = $('#composeText');
    const text = (t ? t.value : '').trim();
    if (!text) { toast('说点什么再发'); return; }
    try {
      const post = await SocialApi.publish({ text: text, category: state.compose.category, tags: [] });
      state.feed.posts.unshift(post);
      state.compose = { category: '校园动态', tags: [] };
      closeSheet();
      render();
      toast('已发布');
    } catch (e) { toast(e.message || '发布失败'); }
  }

  /* ------------------------------------------------------------ 交互动作 */
  document.addEventListener('click', async (e) => {
    const el = e.target.closest('[data-act]');
    if (!el) return;
    const act = el.getAttribute('data-act');
    const id = el.getAttribute('data-id');

    switch (act) {
      case 'tab': switchTab(el.getAttribute('data-tab')); break;
      case 'back': back(); break;
      case 'chat': open('chat', { convId: id }); break;
      case 'chat-with': {
        const conv = state.convs.find(c => c.peerUid === id);
        if (conv) back(), open('chat', { convId: conv.id });
        else toast('会话不存在，先在通讯录里发消息');
        break;
      }
      case 'open-person':
        if (!id) { toast('匿名帖子不展示主页'); break; }
        open('person', { uid: id });
        break;
      case 'requests': open('requests'); break;
      case 'groups': open('groups'); break;
      case 'add-friend': toast('添加朋友：输入 ID 或昵称搜索（原型未接搜索）'); break;
      case 'add-friend-toast': toast('好友申请已发送'); break;
      case 'accept-request': {
        const rid = el.getAttribute('data-rid');
        try {
          await SocialApi.acceptFriend(rid);
          state.requests = state.requests.filter(r => r.id !== rid);
          toast('已添加为好友');
          render();
        } catch (err) { toast(err.message || '操作失败'); }
        break;
      }
      case 'open-post': {
        open('post', { id: id });
        try { state.comments = state.comments || {}; state.comments[id] = await SocialApi.comments(id); render(); } catch (err) {}
        break;
      }
      case 'like': {
        const p = findPost(id); if (!p) break;
        p.liked = !p.liked;
        p.likeCount += p.liked ? 1 : -1;
        render();
        SocialApi.like(id, p.liked).catch(() => {});
        break;
      }
      case 'fav': {
        const p = findPost(id); if (!p) break;
        p.favorited = !p.favorited;
        render();
        toast(p.favorited ? '已收藏' : '已取消收藏');
        SocialApi.favorite(id, p.favorited).catch(() => {});
        break;
      }
      case 'cmt-like': {
        const c = (state.comments && state.comments[findPostFromDetail()] || []).find(x => x.id === id);
        if (!c) break;
        c.liked = !c.liked;
        c.likeCount = (c.likeCount || 0) + (c.liked ? 1 : -1);
        render();
        break;
      }
      case 'join': {
        const p = findPost(id); if (!p || !p.activity) break;
        p.activity.joined = !p.activity.joined;
        const list = p.activity.members || (p.activity.members = []);
        if (p.activity.joined) list.push((state.me && state.me.uid) || 'me');
        else list.splice(list.indexOf((state.me && state.me.uid) || 'me'), 1);
        render();
        toast(p.activity.joined ? '已加入，开始前一天会提醒你' : '已退出');
        break;
      }
      case 'sort': {
        state.feed.sort = el.getAttribute('data-sort');
        state.feed.posts = [];
        ensureFeed(true);
        break;
      }
      case 'cat': {
        state.feed.category = el.getAttribute('data-cat');
        state.feed.posts = [];
        ensureFeed(true);
        break;
      }
      case 'refresh-feed':
        state.feed.posts = [];
        ensureFeed(true);
        toast('正在刷新…');
        break;
      case 'compose': openCompose(); break;
      case 'close-sheet': closeSheet(); break;
      case 'compose-cat':
        state.compose.category = el.getAttribute('data-cat');
        openCompose();
        break;
      case 'publish': publishPost(); break;
      case 'share-post': toast('已生成分享卡片（原型）'); break;
      case 'post-more': toast('举报 / 不感兴趣 / 屏蔽作者（原型）'); break;
      case 'discover': {
        const name = el.getAttribute('data-name');
        if (name === '广场') { switchTab('feed'); } else { toast('「' + name + '」在安卓端已上线，Web 版接入后端后开放'); }
        break;
      }
      case 'my-posts': open('my-posts'); break;
      case 'my-favs': open('my-favs'); break;
      case 'open-ai': {
        const conv = state.convs.find(c => c.isAi);
        if (conv) open('chat', { convId: conv.id }); else toast('AI 助手会话未加载');
        break;
      }
      case 'toggle-mode': {
        const s = SocialApi.getState();
        if (s.mode === 'mock') {
          SocialApi.setMode('live');
          toast('已切到 Go 后端（' + s.endpoint + '），后端未就绪时会失败');
        } else {
          SocialApi.setMode('mock');
          toast('已切回本地模拟数据');
        }
        render();
        break;
      }
      case 'reset-demo':
        if (window.MockSocial) window.MockSocial.reset();
        state.chat = {}; state.comments = {}; state.feed.posts = []; state.convs = [];
        toast('本地演示数据已重置');
        ensureConversations(true); ensureFeed(true);
        break;
      case 'notify': toast('互动消息：3 条新点赞'); break;
      case 'qr': toast('我的二维码（原型）'); break;
      case 'search-focus': {
        const inp = $('#convSearch') || $('#feedSearch');
        if (inp) inp.focus();
        break;
      }
      case 'noop': break;
    }
  });

  /* 评论发送 */
  document.addEventListener('click', async (e) => {
    if (!e.target.closest('#cmtSend')) return;
    const input = $('#cmtInput');
    const text = (input && input.value || '').trim();
    if (!text) return;
    const top = state.stack[state.stack.length - 1];
    const postId = top && top.params && top.params.id;
    if (!postId) return;
    try {
      const c = await SocialApi.comment(postId, text);
      (state.comments[postId] = state.comments[postId] || []).push(c || { id: 'x', text: text, createdAt: Date.now(), author: state.me, likeCount: 0 });
      const p = findPost(postId);
      if (p) p.commentCount += 1;
      render();
    } catch (err) { toast(err.message || '评论失败'); }
  });

  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Enter') return;
    if (e.target && e.target.id === 'cmtInput') {
      e.preventDefault();
      const btn = $('#cmtSend');
      if (btn) btn.click();
    }
  });

  function findPostFromDetail() {
    const top = state.stack[state.stack.length - 1];
    return top && top.params ? top.params.id : '';
  }

  /* 搜索过滤 */
  function bindSearch() {
    const convSearch = $('#convSearch');
    if (convSearch) {
      convSearch.addEventListener('input', () => {
        const q = convSearch.value.trim().toLowerCase();
        $$('.conv', appEl).forEach(row => {
          const name = ($('.conv-name', row) || {}).textContent || '';
          row.style.display = !q || name.toLowerCase().includes(q) ? '' : 'none';
        });
      });
    }
    const feedSearch = $('#feedSearch');
    if (feedSearch) {
      feedSearch.addEventListener('input', () => {
        const q = feedSearch.value.trim().toLowerCase();
        $$('.post', appEl).forEach(card => {
          const text = card.textContent.toLowerCase();
          card.style.display = !q || text.includes(q) ? '' : 'none';
        });
      });
    }
  }

  /* ---------------------------------------------------------------- 启动 */
  async function boot() {
    const d = new Date();
    const t = $('.sb-time');
    if (t) t.textContent = pad(d.getHours()) + ':' + pad(d.getMinutes());

    render();
    try {
      const [me, convs, feed, notify] = await Promise.all([
        SocialApi.me(), SocialApi.conversations(), SocialApi.feed({ sort: 'recommended', category: '全部' }), SocialApi.notifications()
      ]);
      state.me = me;
      state.convs = convs;
      state.feed.posts = feed;
      state.feed.loading = false;
      state.notify = notify;
    } catch (e) {
      state.feed.loading = false;
      toast(e.message || '加载失败，检查后端或切回模拟数据');
    }

    // 深链接：#feed / #contacts / #chat:c_suwan / #post:p1，便于分享与本地调试
    const hash = decodeURIComponent((location.hash || '').replace(/^#/, ''));
    if (hash) {
      const parts = hash.split(':');
      const key = parts[0], arg = parts[1];
      if (TABS.some(t => t.key === key)) {
        state.tab = key;
        loadFor(key, {});
      } else if (key === 'chat' && arg) {
        open('chat', { convId: arg });
      } else if (key === 'post' && arg) {
        open('post', { id: arg });
        try {
          state.comments = state.comments || {};
          state.comments[arg] = await SocialApi.comments(arg);
          render();
        } catch (err) {}
      } else if (key === 'my-posts' || key === 'my-favs') {
        state.tab = 'me';
        loadFor('me', {});
        open(key, {});
      }
    }

    render();
  }

  boot();
})();