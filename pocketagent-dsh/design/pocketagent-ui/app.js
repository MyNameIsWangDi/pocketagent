/* =============================================================
   PocketAgent — Neon Flow · 交互与动效
   ============================================================= */
(() => {
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---------------- 粒子星链 ---------------- */
  (function particles() {
    const cvs = $('#fx');
    if (!cvs || reduce) { if (cvs) cvs.style.display = 'none'; return; }
    const ctx = cvs.getContext('2d');
    let W = 0, H = 0, pts = [];
    const mouse = { x: -9999, y: -9999 };

    function resize() {
      const dpr = Math.min(2, window.devicePixelRatio || 1);
      W = window.innerWidth; H = window.innerHeight;
      cvs.width = W * dpr; cvs.height = H * dpr;
      cvs.style.width = W + 'px'; cvs.style.height = H + 'px';
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      seed();
    }
    function seed() {
      const n = Math.round(Math.min(58, W / 26));
      pts = Array.from({ length: n }, () => ({
        x: Math.random() * W,
        y: Math.random() * H,
        vx: (Math.random() - .5) * .16,
        vy: (Math.random() - .5) * .16,
        r: Math.random() * 1.2 + .4,
        p: Math.random() * Math.PI * 2
      }));
    }

    let raf = 0;
    function frame(t) {
      ctx.clearRect(0, 0, W, H);
      for (const p of pts) {
        p.x += p.vx; p.y += p.vy;
        if (p.x < -20) p.x = W + 20; if (p.x > W + 20) p.x = -20;
        if (p.y < -20) p.y = H + 20; if (p.y > H + 20) p.y = -20;

        const dx = p.x - mouse.x, dy = p.y - mouse.y;
        const d2 = dx * dx + dy * dy;
        if (d2 < 15000) {
          const d = Math.sqrt(d2) || 1;
          p.x += (dx / d) * .9; p.y += (dy / d) * .9;
        }
        const a = .18 + Math.sin(t / 2600 + p.p) * .1;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(150,168,255,' + a.toFixed(3) + ')';
        ctx.fill();
      }
      for (let i = 0; i < pts.length; i++) {
        for (let j = i + 1; j < pts.length; j++) {
          const a = pts[i], b = pts[j];
          const dx = a.x - b.x, dy = a.y - b.y;
          const d = Math.hypot(dx, dy);
          if (d < 128) {
            ctx.beginPath();
            ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y);
            ctx.strokeStyle = 'rgba(120,142,255,' + ((1 - d / 128) * .14).toFixed(3) + ')';
            ctx.lineWidth = .6;
            ctx.stroke();
          }
        }
      }
      raf = requestAnimationFrame(frame);
    }

    addEventListener('resize', resize, { passive: true });
    addEventListener('pointermove', (e) => { mouse.x = e.clientX; mouse.y = e.clientY; }, { passive: true });
    addEventListener('pointerleave', () => { mouse.x = mouse.y = -9999; });
    document.addEventListener('visibilitychange', () => {
      if (document.hidden) { cancelAnimationFrame(raf); raf = 0; }
      else if (!raf) raf = requestAnimationFrame(frame);
    });
    resize();
    raf = requestAnimationFrame(frame);
  })();

  /* ---------------- 光标聚光 ---------------- */
  (function spotlight() {
    if (reduce) return;
    const bg = $('.bg');
    let queued = false, mx = 0, my = 0;
    addEventListener('pointermove', (e) => {
      mx = e.clientX; my = e.clientY;
      document.body.classList.add('pointer');
      if (queued) return;
      queued = true;
      requestAnimationFrame(() => {
        queued = false;
        bg.style.setProperty('--mx', mx + 'px');
        bg.style.setProperty('--my', my + 'px');
      });
    }, { passive: true });
  })();

  /* ---------------- 输入框 ---------------- */
  const input = $('#input');
  const composer = $('#composer');
  const sendBtn = $('#send');
  const stage = $('#stage');
  const homeView = $('#homeView');
  const chatView = $('#chatView');
  const threadInner = $('#threadInner');
  const thread = $('#thread');

  const phs = $$('#rot span');
  let phIdx = 0;
  function sizePh() {
    if (!phs.length) return;
    const w = Math.max.apply(null, phs.map((s) => s.scrollWidth));
    const rot = $('#rot');
    if (rot) rot.style.width = Math.min(w + 6, Math.max(120, window.innerWidth - 220)) + 'px';
  }
  sizePh();
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(sizePh);
  addEventListener('resize', sizePh, { passive: true });
  if (phs.length > 1 && !reduce) {
    setInterval(() => {
      phs[phIdx].classList.remove('on');
      phIdx = (phIdx + 1) % phs.length;
      phs[phIdx].classList.add('on');
    }, 3600);
  }

  function autosize() {
    input.style.height = 'auto';
    input.style.height = Math.min(input.scrollHeight, 180) + 'px';
  }
  function syncComposer() {
    const has = input.value.trim().length > 0;
    composer.classList.toggle('has-text', has);
    sendBtn.disabled = !has;
    autosize();
  }
  input.addEventListener('input', syncComposer);
  input.addEventListener('focus', () => composer.classList.add('focus'));
  input.addEventListener('blur', () => composer.classList.remove('focus'));
  input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
      e.preventDefault();
      submit();
    }
  });

  const suggestions = [
    '把侧边栏改成可折叠的，并加一条会话搜索，状态存到 localStorage',
    '这个项目 451 个包的依赖关系是怎么组织的？帮我梳理一张图',
    '构建失败了，帮我定位 10 道 gate 里挂掉的那一道',
    '为本地文件系统写一个 MCP 连接器'
  ];
  let sugIdx = 0;

  function submit() {
    const text = input.value.trim();
    if (!text) return;
    sendBtn.classList.add('burst');
    setTimeout(() => sendBtn.classList.remove('burst'), 620);
    input.value = '';
    syncComposer();
    runTask(text);
  }
  sendBtn.addEventListener('click', submit);

  $$('.sug').forEach((el, i) => {
    el.addEventListener('click', () => {
      input.value = suggestions[i] || suggestions[0];
      syncComposer();
      input.focus();
      submit();
    });
    // 磁吸高光
    el.addEventListener('pointermove', (e) => {
      const r = el.getBoundingClientRect();
      el.style.setProperty('--sx', ((e.clientX - r.left) / r.width * 100) + '%');
      el.style.setProperty('--sy', ((e.clientY - r.top) / r.height * 100) + '%');
    });
  });

  /* ---------------- 模式切换滑块 ---------------- */
  (function modeSwitch() {
    const box = $('#modeSwitch');
    const btns = $$('button', box);
    const thumb = $('.thumb', box);
    function move() {
      const b = btns.find((x) => x.getAttribute('aria-selected') === 'true') || btns[0];
      thumb.style.width = b.offsetWidth + 'px';
      thumb.style.transform = 'translateX(' + (b.offsetLeft - 3) + 'px)';
    }
    btns.forEach((b) => b.addEventListener('click', () => {
      btns.forEach((x) => x.setAttribute('aria-selected', String(x === b)));
      move();
    }));
    requestAnimationFrame(move);
    addEventListener('resize', move, { passive: true });
  })();

  /* ---------------- 侧栏 / 面板开关 ---------------- */
  $('#railToggle').addEventListener('click', () => document.body.classList.toggle('no-rail'));
  $('#inspToggle').addEventListener('click', (e) => {
    document.body.classList.toggle('no-insp');
    e.currentTarget.classList.toggle('on', !document.body.classList.contains('no-insp'));
  });

  /* ---------------- 消息渲染 ---------------- */
  const esc = (s) => s.replace(/[&<>]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' }[c]));

  function addUser(text) {
    const el = document.createElement('div');
    el.className = 'msg user';
    el.innerHTML = '<div class="bubble">' + esc(text) + '</div>';
    threadInner.appendChild(el);
    scrollEnd();
  }

  function addAssistant() {
    const el = document.createElement('div');
    el.className = 'msg assistant';
    el.innerHTML =
      '<span class="ava"><svg width="14" height="14" style="color:#fff"><use href="#i-spark"/></svg></span>' +
      '<div class="body"><div class="name"><b>PocketAgent</b><span class="tag">Magpie</span></div>' +
      '<div class="content"></div></div>';
    threadInner.appendChild(el);
    return $('.content', el);
  }

  function addProse(host) {
    const p = document.createElement('div');
    p.className = 'prose';
    p.innerHTML = '<p></p>';
    host.appendChild(p);
    return $('p', p);
  }

  async function typeInto(p, text) {
    const tx = document.createElement('span');
    const caret = document.createElement('span');
    caret.className = 'caret';
    p.append(tx, caret);
    let i = 0;
    while (i < text.length) {
      i += reduce ? 4 : 2;
      tx.textContent = text.slice(0, i);
      scrollEnd();
      await sleep(reduce ? 4 : 14);
    }
    tx.textContent = text;
    caret.remove();
  }

  function scrollEnd() {
    const v = thread.scrollHeight - thread.clientHeight;
    if (v > 0) thread.scrollTop = v;
  }

  /* ---------------- 工具卡 ---------------- */
  const ICON = { file: '#i-file', edit: '#i-edit', term: '#i-term' };

  function makeTool(host, cfg) {
    const el = document.createElement('div');
    el.className = 'tool open';
    el.innerHTML =
      '<div class="tool-head">' +
      '<span class="ic"><svg width="12" height="12"><use href="' + (ICON[cfg.icon] || '#i-file') + '"/></svg></span>' +
      '<b>' + esc(cfg.name) + '</b>' +
      '<span class="meta">' + esc(cfg.meta) + '</span>' +
      '<span class="state"><span class="sp"></span><span class="txt">运行中</span></span>' +
      '</div>' +
      '<div class="tool-body"><div class="bar"><i></i></div><div class="slot"></div></div>';
    host.appendChild(el);
    scrollEnd();
    return el;
  }

  function toolBody(el, html) {
    $('.slot', el).innerHTML = html;
  }

  async function runTool(el) {
    const bar = $('.bar i', el);
    bar.style.width = '100%';
    await sleep(940);
    el.classList.add('done');
    $('.state .txt', el).textContent = '完成';
    scrollEnd();
  }

  /* ---------------- 右栏同步 ---------------- */
  const feed = $('#feed');
  const todos = $$('.todo');
  const pctBar = $('#pctBar');
  const pctText = $('#pctText');
  const taskPct = $('#taskPct');
  const ctxBar = $('#ctxBar');
  const footBar = $('#footBar');
  const footPct = $('#footPct');
  const ctxText = $('#ctxText');
  const runPill = $('#runPill');
  const toolCount = $('#toolCount');

  let feedCount = 0;

  function setProgress(p) {
    pctBar.style.width = p + '%';
    pctText.textContent = p + '%';
    taskPct.textContent = p + '%';
  }

  function feedPush(label, time) {
    if (feedCount === 0) feed.innerHTML = '';
    feedCount++;
    const el = document.createElement('div');
    el.className = 'feed-item';
    el.innerHTML = '<span class="dot"></span><b>' + esc(label) + '</b><span>' + esc(time) + '</span>';
    feed.appendChild(el);
    toolCount.textContent = feedCount;
    feed.scrollTop = feed.scrollHeight;
  }

  function markTodo(i) {
    const el = todos[i];
    if (!el) return;
    el.classList.remove('run');
    el.classList.add('done');
  }

  function setRun(state) {
    const pill = runPill;
    if (state === 'run') { pill.innerHTML = '<i></i> 运行中'; pill.style.color = '#a9d8ff'; pill.style.background = 'rgba(46,167,255,.12)'; pill.style.borderColor = 'rgba(46,167,255,.3)'; }
    if (state === 'done') { pill.innerHTML = '<i></i> 已完成'; pill.style.color = '#9df0e3'; pill.style.background = 'rgba(19,221,196,.1)'; pill.style.borderColor = 'rgba(19,221,196,.22)'; }
    if (state === 'idle') { pill.innerHTML = '<i></i> 待命'; pill.style.color = ''; pill.style.background = ''; pill.style.borderColor = ''; }
  }

  /* ---------------- 主流程 ---------------- */
  let busy = false;

  async function runTask(text) {
    if (busy) return;
    busy = true;
    setRun('run');
    setProgress(8);

    if (stage.dataset.mode !== 'chat') {
      stage.dataset.mode = 'chat';
      chatView.hidden = false;
      chatView.classList.add('in');
      homeView.classList.add('out');
      setTimeout(() => { homeView.hidden = true; chatView.classList.remove('in'); }, 620);
    }

    addUser(text);
    await sleep(340);

    const host = addAssistant();
    const think = document.createElement('div');
    think.className = 'thinking';
    think.innerHTML = '<span class="dots"><i></i><i></i><i></i></span><span>正在读取工作区…</span>';
    host.appendChild(think);
    scrollEnd();
    await sleep(1050);
    think.remove();

    setProgress(14);
    const p1 = addProse(host);
    await typeInto(p1, '先把侧边栏拆成「导航 / 会话列表 / 底部状态」三段，折叠状态写进 localStorage，再补一条 ⌘K 搜索入口。开始动手。');

    /* 工具 1 —— 读取 */
    todos[0].classList.add('run');
    const t1 = makeTool(host, { icon: 'file', name: '读取文件', meta: 'SidebarRoot.tsx · 214 行' });
    await sleep(260);
    toolBody(t1,
      '<div class="diff"><div class="ctx">ui-sidebar/src/client/</div>' +
      '<div class="ctx">├─ SidebarRoot.tsx</div>' +
      '<div class="ctx">├─ SidebarRoot.module.css</div>' +
      '<div class="ctx">└─ panel-pins.ts</div></div>');
    await runTool(t1);
    markTodo(0);
    setProgress(34);
    feedPush('读取 · SidebarRoot.tsx', '0.4s');

    /* 工具 2 —— 编辑 */
    todos[1].classList.add('run');
    const t2 = makeTool(host, { icon: 'edit', name: '编辑 2 个文件', meta: '+68 −21' });
    await sleep(240);
    toolBody(t2,
      '<div class="diff">' +
      '<div class="del">- export function SidebarRoot({ open }) {</div>' +
      '<div class="add">+ export function SidebarRoot({ collapsed }) {</div>' +
      '<div class="add">+   const [q, setQ] = useSessionSearch()</div>' +
      '<div class="ctx">    return &lt;nav data-collapsed={collapsed}&gt;</div>' +
      '<div class="add">+     &lt;SessionSearch value={q} /&gt;</div>' +
      '<div class="ctx">  &lt;/nav&gt;</div></div>');
    await runTool(t2);
    markTodo(1);
    setProgress(68);
    feedPush('编辑 · SidebarRoot.tsx', '1.2s');
    feedPush('编辑 · SidebarRoot.module.css', '0.3s');

    /* 工具 3 —— 构建 */
    todos[2].classList.add('run');
    const t3 = makeTool(host, { icon: 'term', name: '运行命令', meta: 'pnpm run build' });
    await sleep(240);
    toolBody(t3, '<div class="out">$ pnpm run build<br>10 / 10 gates passed · 24.6s</div>');
    await runTool(t3);
    markTodo(2);
    setProgress(100);
    feedPush('构建 · 10 gates 通过', '24.6s');

    await sleep(320);
    const p2 = addProse(host);
    await typeInto(p2, '构建通过。折叠时侧栏收成 64px 图标轨道，⌘K 搜索固定在顶部，hover 用 120ms 缓动回弹。要不要顺手把「自动化」也并入折叠区？');

    const extra = document.createElement('div');
    extra.className = 'mini-sug';
    extra.innerHTML = '<button>并入「自动化」</button><button>加一个快捷键提示层</button><button>导出 diff 补丁</button>';
    host.appendChild(extra);
    $$('button', extra).forEach((b) => b.addEventListener('click', () => {
      input.value = b.textContent;
      syncComposer();
      input.focus();
    }));

    scrollEnd();
    setRun('done');
    busy = false;

    // 上下文占用增长
    ctxBar.style.width = '38%';
    footBar.style.width = '38%';
    footPct.textContent = '38%';
    ctxText.textContent = '76.2k / 200k';
  }

  /* ---------------- 新建会话 ---------------- */
  function newSession() {
    if (busy) return;
    threadInner.innerHTML = '';
    chatView.hidden = true;
    homeView.hidden = false;
    homeView.classList.remove('out');
    homeView.classList.add('in');
    setTimeout(() => homeView.classList.remove('in'), 640);
    stage.dataset.mode = 'home';
    setProgress(0);
    setRun('idle');
    feedCount = 0;
    feed.innerHTML = '<div class="feed-item" style="opacity:.5"><span class="dot" style="background:#4b526e;box-shadow:none"></span><b>等待任务开始</b></div>';
    toolCount.textContent = '0';
    todos.forEach((t) => t.classList.remove('done', 'run'));
    ctxBar.style.width = '6%'; footBar.style.width = '6%'; footPct.textContent = '6%'; ctxText.textContent = '12.4k / 200k';
    input.value = ''; syncComposer(); input.focus();
  }
  $('#newBtn').addEventListener('click', newSession);

  /* ---------------- 命令面板 ---------------- */
  const palette = $('#palette');
  const palInput = $('#palInput');
  const palList = $('#palList');

  const cmds = [
    { ic: 'plus', label: '新建会话', sub: '⌘N', run: newSession },
    { ic: 'spark', label: '用「深度思考」模式重跑', sub: '⌥D' },
    { ic: 'file', label: '打开工作区文件…', sub: '⌘P' },
    { ic: 'plug', label: '管理插件与连接器', sub: '' },
    { ic: 'bolt', label: '查看自动化任务', sub: '' },
    { ic: 'cmd', label: '查看动效规范', sub: 'M', run: () => { openPalette(false); openDrawer(true); } },
    { ic: 'settings', label: '设置', sub: '⌘,' }
  ];
  let palItems = cmds.slice();
  let palSel = 0;

  function renderPal(q) {
    palItems = cmds.filter((c) => c.label.includes(q) || !q);
    palSel = 0;
    palList.innerHTML = palItems.map((c, i) =>
      '<div class="pal-item' + (i === 0 ? ' sel' : '') + '" data-i="' + i + '">' +
      '<span class="ic"><svg width="12" height="12"><use href="#i-' + c.ic + '"/></svg></span>' +
      esc(c.label) + '<span class="sub">' + esc(c.sub) + '</span></div>'
    ).join('');
  }
  function moveSel(d) {
    const items = $$('.pal-item', palList);
    if (!items.length) return;
    palSel = (palSel + d + items.length) % items.length;
    items.forEach((el, i) => el.classList.toggle('sel', i === palSel));
    items[palSel].scrollIntoView({ block: 'nearest' });
  }
  function runSel() {
    const c = palItems[palSel];
    openPalette(false);
    if (c && c.run) c.run();
  }

  function openPalette(open) {
    palette.classList.toggle('open', open);
    if (open) {
      palInput.value = '';
      renderPal('');
      setTimeout(() => palInput.focus(), 60);
    }
  }
  $('#paletteBtn').addEventListener('click', () => openPalette(true));
  $('#searchBtn').addEventListener('click', () => openPalette(true));
  palInput.addEventListener('input', () => renderPal(palInput.value.trim()));
  palInput.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowDown') { e.preventDefault(); moveSel(1); }
    if (e.key === 'ArrowUp') { e.preventDefault(); moveSel(-1); }
    if (e.key === 'Enter') { e.preventDefault(); runSel(); }
  });
  palList.addEventListener('click', (e) => {
    const it = e.target.closest('.pal-item');
    if (!it) return;
    palSel = +it.dataset.i;
    runSel();
  });
  palette.addEventListener('click', (e) => { if (e.target === palette) openPalette(false); });

  /* ---------------- 动效抽屉 ---------------- */
  const drawer = $('#drawer');
  const MOTION = [
    ['环境极光漂移', '青蓝 / 紫罗兰 / 青绿三层径向光晕交替位移与缩放', '16–22s / alternate'],
    ['能量核心呼吸', '渐变球浮动 + 轻微缩放，模拟脉冲节律', '5s / ease-in-out'],
    ['双轨反向旋转', '内层轨道 9s 正向、外层轨道 26s 反向，持续运转', '9s / 26s linear'],
    ['卫星点亮', '青绿亮点沿内层轨道公转并带辉光拖尾', '9s / linear'],
    ['粒子星链', '节点自由漂移，距离 <128px 自动连线，光标靠近排斥', '60fps canvas'],
    ['光标聚光', '径向高光跟随指针，rAF 节流写入 CSS 变量', '320ms'],
    ['输入框流光边', '@property 驱动 conic-gradient 旋转，青蓝→紫→青绿描边', '5s 循环'],
    ['发送按钮', '三色渐变 + 上浮 + 水波扩散', '900ms'],
    ['消息入场', '位移 16px + 模糊 6px 收敛，逐条 60ms 错峰', '620ms'],
    ['工具卡展开', '高度展开 + 进度条 0→100% + 状态灯点亮', '940ms'],
    ['打字机流式', '每 14ms 输出 2 字符，末尾渐隐光标', '14ms/字'],
    ['视图切换', '首页上浮模糊淡出，会话层上浮进入', '620ms'],
    ['右栏联动', '任务勾选、进度条、上下文占用同步推进', '1.2s'],
    ['命令面板与磁吸卡', '面板缩放淡入；指针位置驱动建议卡局部高光', '340ms']
  ];
  $('#drawerBody').innerHTML = MOTION.map((m, i) =>
    '<div class="mrow"><span class="idx">' + String(i + 1).padStart(2, '0') + '</span>' +
    '<div><b>' + m[0] + '</b><span>' + m[1] + '</span></div>' +
    '<span class="meta">' + m[2] + '</span></div>'
  ).join('');

  function openDrawer(open) { drawer.classList.toggle('open', open); document.body.classList.toggle('drawer-open', open); }
  $('#drawerClose').addEventListener('click', () => openDrawer(false));
  $('#motionFab').addEventListener('click', () => openDrawer(!drawer.classList.contains('open')));

  /* ---------------- 快捷键 ---------------- */
  addEventListener('keydown', (e) => {
    const meta = e.metaKey || e.ctrlKey;
    if (meta && e.key.toLowerCase() === 'k') { e.preventDefault(); openPalette(!palette.classList.contains('open')); }
    if (meta && e.key.toLowerCase() === 'n') { e.preventDefault(); newSession(); }
    if (e.key === 'Escape') { openPalette(false); openDrawer(false); }
  });

  /* ---------------- 会话列表 ---------------- */
  $$('.sess').forEach((s, i) => {
    s.style.animationDelay = (80 + i * 45) + 'ms';
    s.addEventListener('click', () => {
      $$('.sess').forEach((x) => x.removeAttribute('aria-current'));
      s.setAttribute('aria-current', 'true');
    });
  });

  /* 首屏入场节奏 */
  $$('.rail-inner > *').forEach((el, i) => {
    if (reduce) return;
    el.style.animation = 'riseIn .7s var(--ease) both';
    el.style.animationDelay = (60 + i * 38) + 'ms';
  });

  if (/palette/.test(location.search)) setTimeout(() => openPalette(true), 120);
  if (/drawer/.test(location.search)) setTimeout(() => openDrawer(true), 120);

  if (/static/.test(location.search)) document.body.classList.add('no-anim');

  input.focus();

  /* 便于演示/截图：?demo=1 自动跑一遍任务 */
  if (/demo/.test(location.search)) {
    setTimeout(() => {
      input.value = suggestions[0];
      syncComposer();
      submit();
    }, 700);
  }
})();
