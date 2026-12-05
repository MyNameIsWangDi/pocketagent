package com.pocketagent.app.data.script

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 小程序模板生成器。
 *
 * 用户填「名称 + 字段」后直接产出一段可运行的 JS，不经过大模型：
 * 立即可用、离线可用，之后也能让 AI 在此基础上改。
 *
 * 生成的界面：标题 + 条目列表 + 输入框 + 添加/清空按钮，数据存在 ctx.state 里。
 */
object MiniAppTemplates {

    /** 三种常用形态。 */
    enum class Kind(val label: String, val emoji: String) {
        LIST("清单 / 记录", "📋"),
        COUNTER("计数器", "🔢"),
        LEDGER("记账", "💰")
    }

    /**
     * @param name      小程序名称
     * @param emoji     图标
     * @param fields    字段名（清单用；留空则只有一个「内容」）
     * @param kind      形态
     * @param webMode   true = 生成完整 HTML（网页模式）；false = 生成 JS（原生模式）
     */
    fun build(
        name: String,
        emoji: String,
        fields: List<String>,
        kind: Kind,
        webMode: Boolean = false
    ): String {
        val safeName = name.ifBlank { "我的小程序" }
        val cols = fields.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("内容") }
        return if (webMode) buildWeb(safeName, cols, kind) else buildNative(safeName, cols, kind)
    }

    private fun buildNative(name: String, cols: List<String>, kind: Kind): String {
        val safeName = jsString(name)
        return when (kind) {
            Kind.LIST -> listApp(safeName, cols)
            Kind.COUNTER -> counterApp(safeName)
            Kind.LEDGER -> ledgerApp(safeName, cols)
        }
    }

    // ------------------------------------------------------------ 网页模式模板

    private fun buildWeb(name: String, fields: List<String>, kind: Kind): String {
        val title = name.replace("<", "&lt;").replace(">", "&gt;")
        val fieldInputs = fields.mapIndexed { i, f ->
            """<label>${f.replace("<", "&lt;")}
                <input id="f$i" placeholder="请输入${f.replace("<", "&lt;")}"></label>"""
        }.joinToString("\n")

        val body = when (kind) {
            Kind.COUNTER -> """
                <div class="card">
                  <div class="hint">$title</div>
                  <div class="counter" id="num">0</div>
                  <div class="row">
                    <button class="btn ghost" onclick="step(-1)">－</button>
                    <button class="btn" onclick="step(1)">＋</button>
                  </div>
                  <button class="btn ghost wide" onclick="reset()">归零</button>
                </div>
            """.trimIndent()

            Kind.LEDGER -> """
                <div class="card">
                  <div class="stats">
                    <div><span id="income">0</span><small>收入</small></div>
                    <div><span id="expense">0</span><small>支出</small></div>
                    <div><span id="balance">0</span><small>结余</small></div>
                  </div>
                  $fieldInputs
                  <button class="btn wide" onclick="add()">记一笔</button>
                  <ul id="list" class="list"></ul>
                </div>
            """.trimIndent()

            else -> """
                <div class="card">
                  <div class="hint">$title</div>
                  $fieldInputs
                  <button class="btn wide" onclick="add()">添加</button>
                  <ul id="list" class="list"></ul>
                  <button class="btn ghost wide" onclick="clearAll()">清空</button>
                </div>
            """.trimIndent()
        }

        val script = when (kind) {
            Kind.COUNTER -> """
                let n = Number(localStorage.getItem('n') || 0);
                function render(){ document.getElementById('num').textContent = n;
                  localStorage.setItem('n', n); }
                function step(d){ n += d; render(); PocketAgent.vibrate(15); }
                function reset(){ n = 0; render(); }
                render();
            """.trimIndent()

            Kind.LEDGER -> """
                const FIELDS = ${fields.joinToString(",", "[", "]") { safeJsString(it) }};
                let entries = JSON.parse(localStorage.getItem('entries') || '[]');
                function money(v){ return (v>=0?'+':'') + v; }
                function render(){
                  let inc=0, exp=0;
                  const ul = document.getElementById('list'); ul.innerHTML='';
                  entries.slice().reverse().forEach(function(e,i){
                    if(e.amount>=0) inc+=e.amount; else exp+=-e.amount;
                    const li=document.createElement('li');
                    const span=document.createElement('span'); span.textContent=e.name;
                    const bold=document.createElement('b'); bold.className=e.amount>=0?'up':'down'; bold.textContent=money(e.amount);
                    li.appendChild(span); li.appendChild(bold);
                    const del=document.createElement('button'); del.textContent='删'; del.className='mini';
                    del.onclick=function(){ entries.splice(entries.length-1-i,1); save(); };
                    li.appendChild(del); ul.appendChild(li);
                  });
                  document.getElementById('income').textContent=inc;
                  document.getElementById('expense').textContent=exp;
                  document.getElementById('balance').textContent=inc-exp;
                  localStorage.setItem('entries', JSON.stringify(entries));
                }
                function add(){
                  const nm=document.getElementById('f0').value.trim();
                  const amt=Number(document.getElementById('f1').value||0);
                  if(!nm||!amt) { PocketAgent.notify('请填写项目和金额'); return; }
                  entries.push({name:nm, amount:amt});
                  document.getElementById('f0').value=''; document.getElementById('f1').value='';
                  render(); PocketAgent.vibrate(20);
                }
                function save(){ render(); }
                function clearAll(){ entries=[]; render(); }
                render();
            """.trimIndent()

            else -> """
                const FIELDS = ${fields.joinToString(",", "[", "]") { safeJsString(it) }};
                let items = JSON.parse(localStorage.getItem('items') || '[]');
                function render(){
                  const ul=document.getElementById('list'); ul.innerHTML='';
                  if(!items.length){ ul.innerHTML='<li class="empty">还没有记录</li>'; }
                  items.slice().reverse().forEach(function(it,i){
                    const li=document.createElement('li');
                    const head = it[FIELDS[0]] || '(空)';
                    const rest = FIELDS.slice(1).map(function(f){return it[f];}).filter(Boolean).join(' · ');
                    const box=document.createElement('div');
                    const b=document.createElement('b'); b.textContent=head; box.appendChild(b);
                    if(rest){ const sm=document.createElement('small'); sm.textContent=rest; box.appendChild(sm); }
                    li.appendChild(box);
                    const del=document.createElement('button'); del.textContent='删'; del.className='mini';
                    del.onclick=function(){ items.splice(items.length-1-i,1); save(); };
                    li.appendChild(del); ul.appendChild(li);
                  });
                  localStorage.setItem('items', JSON.stringify(items));
                }
                function add(){
                  const row={};
                  FIELDS.forEach(function(f,i){ row[f]=(document.getElementById('f'+i).value||'').trim(); });
                  if(!row[FIELDS[0]]) { PocketAgent.notify('请填写'+FIELDS[0]); return; }
                  items.push(row);
                  FIELDS.forEach(function(_,i){ document.getElementById('f'+i).value=''; });
                  render(); PocketAgent.vibrate(20);
                }
                function save(){ render(); }
                function clearAll(){ items=[]; render(); }
                render();
            """.trimIndent()
        }

        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"><title>$title</title></head>
            <body>
              <div class="wrap">
                $body
              </div>
              <script>
              $script
              </script>
              <style>
                .wrap { padding: 16px; padding-top: 56px; }
                .card { background: #fff; border-radius: 20px; padding: 18px;
                        box-shadow: 0 8px 28px rgba(58,64,130,.10); }
                .hint { font-size: 13px; color: #6A6E8C; margin-bottom: 6px; }
                .counter { font-size: 56px; font-weight: 800; text-align: center;
                           color: #1B1D2E; margin: 8px 0 18px; letter-spacing: -2px; }
                .row { display: flex; gap: 10px; margin-bottom: 10px; }
                .btn { flex: 1; border: 0; border-radius: 999px; padding: 13px;
                       font-size: 15px; font-weight: 600; color: #fff;
                       background: linear-gradient(135deg,#FF8F74,#FF6A4C); }
                .btn:active { transform: scale(.97); }
                .btn.ghost { background: #F4F5FE; color: #4A5FE0; }
                .btn.wide { width: 100%; margin-top: 10px; }
                label { display: block; font-size: 12px; color: #6A6E8C; margin: 10px 0 4px; }
                input { width: 100%; border: 1px solid #E2E4F1; border-radius: 12px;
                        padding: 11px 13px; font-size: 15px; outline: none;
                        background: #F7F8FD; color: #1B1D2E; }
                input:focus { border-color: #4A5FE0; background: #fff; }
                .list { list-style: none; padding: 0; margin: 14px 0 0; }
                .list li { display: flex; align-items: center; gap: 8px;
                           padding: 11px 0; border-bottom: 1px solid #EEF0F8; }
                .list li div { flex: 1; display: flex; flex-direction: column; }
                .list li b { font-size: 14px; color: #1B1D2E; }
                .list li small { font-size: 11px; color: #9CA0BA; }
                .list li .empty { justify-content: center; color: #9CA0BA; font-size: 13px; }
                .mini { border: 0; background: #FDEDEA; color: #E0533F;
                        border-radius: 8px; padding: 6px 9px; font-size: 12px; }
                .stats { display: flex; gap: 8px; margin-bottom: 14px; }
                .stats div { flex: 1; background: #F7F8FD; border-radius: 12px;
                             padding: 11px; text-align: center; }
                .stats span { display: block; font-size: 18px; font-weight: 700; color: #1B1D2E; }
                .stats small { font-size: 11px; color: #6A6E8C; }
                .up { color: #2E9C7E; } .down { color: #FF7A5C; }
              </style>
            </body>
            </html>
        """.trimIndent()
    }

    // ------------------------------------------------------------ 清单

    private fun listApp(nameLit: String, fields: List<String>): String {
        val fieldArr = fields.joinToString(",") { jsString(it) }
        val firstField = jsString(fields.first())

        return """
            // 由模板生成：清单 / 记录
            const s = ctx.state || {};
            let items = s.items || [];
            const act = (ctx.action || '').trim();
            const FIELDS = [$fieldArr];

            if (act.indexOf('add') === 0) {
              const raw = act.slice(3).trim();
              if (raw) {
                const parts = raw.split('|');
                const row = {};
                FIELDS.forEach(function (f, i) {
                  row[f] = (parts[i] || '').trim();
                });
                if (row[$firstField]) items.push(row);
              }
            }
            if (act.indexOf('del:') === 0) {
              const idx = Number(act.slice(4));
              items = items.filter(function (_, i) { return i !== idx; });
            }
            if (act === 'clear') items = [];

            // 每条记录渲染成列表项：主字段 + 其余字段 + 删除按钮
            const rows = items.map(function (it, i) {
              const head = it[$firstField] || '(空)';
              const rest = FIELDS.slice(1).map(function (f) { return it[f]; })
                .filter(function (v) { return v; }).join(' · ');
              return {
                label: head,
                hint: rest || undefined,
                action: 'del:' + i
              };
            });

            const inputs = FIELDS.map(function (f, i) {
              return { type: 'input', key: 'f' + i, label: f, placeholder: '请输入' + f };
            });
            const addAction = 'add ' + FIELDS.map(function (_, i) { return '{{f' + i + '}}'; }).join('|');

            const body = items.length
              ? [{ type: 'list', title: '记录', items: rows }]
              : [{ type: 'empty', emoji: '📭', title: '还没有记录', label: '填写上方内容后点「添加」' }];

            return JSON.stringify({
              state: { items: items },
              view: {
                type: 'column',
                gap: 16,
                children: [
                  { type: 'title', variant: 'h1', text: $nameLit },
                  { type: 'stats', items: [
                    { label: '条目数', value: String(items.length) }
                  ] },
                  { type: 'card', children: inputs.concat([
                    { type: 'button', variant: 'primary', text: '添加', action: addAction }
                  ]) }
                ].concat(body).concat(items.length ? [
                  { type: 'button', variant: 'ghost', text: '清空全部', action: 'clear' }
                ] : [])
              }
            });
        """.trimIndent()
    }

    // ------------------------------------------------------------ 计数器

    private fun counterApp(nameLit: String): String {
        return """
            // 由模板生成：计数器
            const s = ctx.state || {};
            let n = Number(s.n || 0);
            let step = Number(s.step || 1);
            const act = (ctx.action || '').trim();

            if (act === 'inc') n = n + step;
            if (act === 'dec') n = n - step;
            if (act === 'reset') n = 0;
            if (act.indexOf('step:') === 0) {
              const v = Number(act.slice(5));
              if (v > 0) step = v;
            }

            return JSON.stringify({
              state: { n: n, step: step },
              view: {
                type: 'column',
                gap: 16,
                children: [
                  { type: 'title', variant: 'h2', text: $nameLit },
                  { type: 'card', gap: 12, children: [
                    { type: 'text', variant: 'h1', text: String(n), textAlign: 'center' },
                    { type: 'label', variant: 'caption', text: '步长 ' + step, textAlign: 'center' },
                    { type: 'row', gap: 8, children: [
                      { type: 'button', flex: 1, variant: 'ghost', text: '－', action: 'dec' },
                      { type: 'button', flex: 1, variant: 'primary', text: '＋', action: 'inc' }
                    ] },
                    { type: 'row', gap: 8, children: [
                      { type: 'button', flex: 1, variant: 'secondary', text: '步长 1', action: 'step:1' },
                      { type: 'button', flex: 1, variant: 'secondary', text: '步长 5', action: 'step:5' }
                    ] }
                  ] },
                  { type: 'button', variant: 'ghost', text: '归零', action: 'reset' }
                ]
              }
            });
        """.trimIndent()
    }

    // ------------------------------------------------------------ 记账

    private fun ledgerApp(nameLit: String, fields: List<String>): String {
        val nameKey = jsString(fields.getOrElse(0) { "项目" })
        val amountKey = jsString(fields.getOrElse(1) { "金额" })
        return """
            // 由模板生成：记账
            const s = ctx.state || {};
            let entries = s.entries || [];
            const act = (ctx.action || '').trim();

            if (act.indexOf('add') === 0) {
              const raw = act.slice(3).trim();
              if (raw) {
                const parts = raw.split('|');
                const name = (parts[0] || '').trim();
                const amount = Number(parts[1] || 0);
                if (name && !isNaN(amount) && amount !== 0) {
                  entries.push({ name: name, amount: amount, at: Date.now() });
                }
              }
            }
            if (act.indexOf('del:') === 0) {
              const idx = Number(act.slice(4));
              entries = entries.filter(function (_, i) { return i !== idx; });
            }
            if (act === 'clear') entries = [];

            let income = 0, expense = 0;
            entries.forEach(function (e) {
              if (e.amount >= 0) income += e.amount; else expense += -e.amount;
            });

            const rows = entries.slice().reverse().map(function (e, i) {
              const realIdx = entries.length - 1 - i;
              return {
                label: e.name,
                value: (e.amount >= 0 ? '+' : '') + e.amount,
                color: e.amount >= 0 ? '#2E9C7E' : '#E0533F',
                action: 'del:' + realIdx
              };
            });

            return JSON.stringify({
              state: { entries: entries },
              view: {
                type: 'column',
                gap: 16,
                children: [
                  { type: 'title', variant: 'h1', text: $nameLit },
                  { type: 'stats', items: [
                    { label: '收入', value: String(income) },
                    { label: '支出', value: String(expense) },
                    { label: '结余', value: String(income - expense) }
                  ] },
                  { type: 'card', gap: 10, children: [
                    { type: 'input', key: 'nm', label: $nameKey, placeholder: '例如：午饭' },
                    { type: 'input', key: 'amt', label: $amountKey, placeholder: '正数收入，负数支出' },
                    { type: 'button', variant: 'primary', text: '记一笔', action: 'add {{nm}}|{{amt}}' }
                  ] },
                  { type: 'list', title: '明细', items: rows.length
                    ? rows
                    : [{ label: '还没有账目', hint: '在上方填一笔试试' }] }
                ].concat(entries.length ? [
                  { type: 'button', variant: 'danger', text: '清空全部', action: 'clear' }
                ] : [])
              }
            });
        """.trimIndent()
    }

    // ------------------------------------------------------------ 工具

    /** 用 JSON 转义保证名字进入 JS 字符串安全。 */
    private fun jsString(raw: String): String =
        JsonPrimitive(raw).toString() // 已包含双引号与转义

    /** 写入内联 `<script>` 时的安全 JS 字符串（额外防 `</script>` 闭合注入）。 */
    private fun safeJsString(raw: String): String =
        jsString(raw).replace("</", "<\\/")

    /** 供测试：确认模板能被运行时正常执行。 */
    fun sampleCode(): String = build("示例清单", "📋", listOf("事项", "备注"), Kind.LIST)

    /** 供测试：三种形态都取一份原生代码。 */
    fun samplesForTest(): List<String> = listOf(
        build("示例清单", "📋", listOf("事项", "备注"), Kind.LIST),
        build("示例计数", "🔢", emptyList(), Kind.COUNTER),
        build("示例记账", "💰", listOf("项目", "金额"), Kind.LEDGER)
    )

    @Suppress("unused")
    private fun emptyView(): JsonObject = buildJsonObject {
        put("type", "column")
        put("children", JsonArray(emptyList()))
    }
}
