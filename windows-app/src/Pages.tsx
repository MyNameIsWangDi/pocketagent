import React, { useEffect, useMemo, useState } from 'react';
import type { Store } from './store';
import type { ApiProfile } from './types';
import {
  IcPlus, IcTrash, IcRefresh, IcCheck, IcX, IcPlug, IcTools, IcGrid, IcChart,
  IcSpark, IcWallet, IcNote, IcBell, IcFolder, IcGlobe, IcBolt, IcBrain, IcZap
} from './icons';
import { UiNodeView } from './Cards';

/* ==================================================================== tools */

export function ToolsPage({ store }: { store: Store }) {
  const [catalog, setCatalog] = useState<any[]>([]);
  useEffect(() => {
    const p = (window as any).pocket;
    if (!p?.tools?.catalog) return;
    p.tools.catalog().then((list: any[]) => setCatalog(list || [])).catch(() => setCatalog([]));
  }, []);

  const groups: Record<string, any[]> = {};
  catalog.forEach((t) => { (groups[t.category] = groups[t.category] || []).push(t); });
  const label: Record<string, string> = {
    UTILITY: '实用工具', DESKTOP: '桌面能力', CUSTOM: '自定义工具', MCP: 'MCP 工具'
  };

  return (
    <div className="page">
      <div className="page-inner">
        <div className="page-title">工具</div>
        <div className="page-desc">AI 可以调用的能力。桌面版把 Android 的设备操作换成了 Windows 的桌面能力。</div>

        <div className="section">
          <div className="section-head">
            <div className="st">开关</div>
          </div>
          <div className="panel">
            {[
              ['enableUtilityTools', '实用工具', '时间、计算、搜索、网页抓取、备忘、记账、提醒、卡片、小程序'],
              ['enableDesktopTools', '桌面能力', '打开程序、读写剪贴板、系统通知、系统信息、列文件、存文件'],
              ['enableCustomTools', '自定义工具', '你在下面配置的 HTTP 接口工具'],
              ['enableMcpTools', 'MCP 工具', '远端 MCP 服务器提供的工具']
            ].map(([k, n, d]) => (
              <div className="toggle-row" key={k}>
                <div className="tl"><div className="n">{n}</div><div className="d">{d}</div></div>
                <div className={`switch ${(store.snap.settings as any)[k] ? 'on' : ''}`}
                  onClick={() => store.setSetting(k, !(store.snap.settings as any)[k])} />
              </div>
            ))}
          </div>
        </div>

        {Object.entries(groups).map(([cat, list]) => (
          <div className="section" key={cat}>
            <div className="section-head">
              <div className="st">{label[cat] || cat}</div>
              <div className="sd">{list.length} 个</div>
            </div>
            <div className="grid-2">
              {list.map((t) => (
                <div className="item-card" key={t.name}>
                  <div className="ic-top">
                    <div className="ic-ico"><IcTools size={16} /></div>
                    <div style={{ minWidth: 0 }}>
                      <div className="ic-name mono" style={{ fontSize: 12.5 }}>{t.name}</div>
                      <div className="ic-desc">{t.description}</div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

/* ================================================================ mini apps */

export function MiniAppsPage({ store }: { store: Store }) {
  const apps = store.snap.miniApps;
  const [running, setRunning] = useState<any>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const run = async (app: any) => {
    setBusyId(app.id);
    const r = await window.pocket.mini.run(app.id, 'init', {});
    setBusyId(null);
    if (!r.ok) { store.toast(r.error, 'err'); return; }
    setRunning({ app, view: r.view, state: r.state });
  };

  return (
    <div className="page">
      <div className="page-inner">
        <div className="row between" style={{ alignItems: 'flex-start' }}>
          <div>
            <div className="page-title">小程序</div>
            <div className="page-desc">AI 用 mini_app 工具创建的小应用，在本地沙箱运行，状态自动保存。</div>
          </div>
          <button className="btn primary" onClick={() => store.setSetting('activeConversationId', store.snap.settings.activeConversationId)}>
            <IcSpark size={15} /> 让 AI 做一个
          </button>
        </div>

        {!apps.length ? (
          <div className="empty-hint">还没有小程序。在对话里说「帮我做一个记账小程序」试试。</div>
        ) : (
          <div className="grid-2">
            {apps.map((a: any) => (
              <div className="item-card" key={a.id}>
                <div className="ic-top">
                  <div className="ic-ico">{a.emoji || '🧩'}</div>
                  <div style={{ minWidth: 0, flex: 1 }}>
                    <div className="ic-name">{a.name}</div>
                    <div className="ic-desc">{a.description || '无描述'}</div>
                  </div>
                </div>
                <div className="ic-foot">
                  <button className="btn primary sm" disabled={busyId === a.id} onClick={() => run(a)}>
                    {busyId === a.id ? '运行中…' : '运行'}
                  </button>
                  <button className="btn outline sm" onClick={async () => {
                    await window.pocket.db.deleteItem('miniApps', a.id); store.refresh();
                  }}><IcTrash size={13} /> 删除</button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {running && (
        <div className="overlay" onClick={() => setRunning(null)}>
          <div className="modal wide" onClick={(e) => e.stopPropagation()} style={{ maxWidth: 460 }}>
            <div className="modal-head">
              <div className="mt">{running.app.emoji} {running.app.name}</div>
              <button className="icon-btn" onClick={() => setRunning(null)}><IcX size={16} /></button>
            </div>
            <div className="modal-body" style={{ display: 'flex', justifyContent: 'center' }}>
              <MiniAppFrame app={running.app} view={running.view} />
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function MiniAppFrame({ app, view }: { app: any; view: any }) {
  const [node, setNode] = useState<any>(view);
  const [busy, setBusy] = useState(false);

  const act = async (action: string, payload?: any) => {
    setBusy(true);
    const r = await window.pocket.mini.run(app.id, action, payload ?? {});
    setBusy(false);
    if (r.ok) {
      if (r.notifications?.length) r.notifications.forEach(() => {});
      setNode(r.view);
    }
  };

  return (
    <div className="stage">
      {node ? <UiNodeView node={node} onAction={act} /> : (
        <div style={{ textAlign: 'center', padding: '34px 10px' }}>
          <div style={{ fontSize: 42, marginBottom: 10 }}>{app.emoji || '🧩'}</div>
          <div style={{ fontWeight: 650 }}>{app.name}</div>
          <div className="muted small" style={{ marginTop: 6 }}>这个小程序没有返回界面。</div>
        </div>
      )}
      {busy && <div className="small muted" style={{ textAlign: 'center', marginTop: 8 }}>运行中…</div>}
    </div>
  );
}

/* ===================================================================== mcp */

export function McpPage({ store }: { store: Store }) {
  const servers = store.snap.mcpServers;
  const [editing, setEditing] = useState<any>(null);
  const [checking, setChecking] = useState<Record<number, string>>({});

  const check = async (s: any) => {
    setChecking((c) => ({ ...c, [s.id]: '连接中…' }));
    const r = await window.pocket.mcp.listTools(s);
    setChecking((c) => ({ ...c, [s.id]: r.ok ? `已连接 · ${r.tools.length} 个工具` : `失败：${r.error}` }));
  };

  return (
    <div className="page">
      <div className="page-inner">
        <div className="row between" style={{ alignItems: 'flex-start' }}>
          <div>
            <div className="page-title">MCP 服务器</div>
            <div className="page-desc">接入远端 MCP（Model Context Protocol）服务，AI 就能调用它们的工具。</div>
          </div>
          <button className="btn primary" onClick={() => setEditing({ name: '', endpoint: '', apiKey: '', headers: '', enabled: true })}>
            <IcPlus size={15} /> 添加服务器
          </button>
        </div>

        {!servers.length ? (
          <div className="empty-hint">还没有 MCP 服务器。点击「添加服务器」，填入 Streamable HTTP 端点地址即可。</div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {servers.map((s: any) => (
              <div className="panel" key={s.id}>
                <div className="row between">
                  <div className="row" style={{ gap: 10 }}>
                    <div className="ic-ico"><IcPlug size={16} /></div>
                    <div>
                      <div style={{ fontWeight: 640, fontSize: 13.5 }}>{s.name}</div>
                      <div className="mono small muted">{s.endpoint}</div>
                    </div>
                  </div>
                  <div className="row" style={{ gap: 6 }}>
                    <button className="btn outline sm" onClick={() => check(s)}><IcRefresh size={13} /> 测试</button>
                    <button className="btn ghost sm" onClick={() => setEditing(s)}>编辑</button>
                    <button className="btn danger sm" onClick={async () => { await window.pocket.db.deleteItem('mcpServers', s.id); store.refresh(); }}>
                      <IcTrash size={13} />
                    </button>
                  </div>
                </div>
                {checking[s.id] && <div className="small" style={{ marginTop: 8, color: checking[s.id].startsWith('失败') ? 'var(--danger)' : 'var(--success)' }}>{checking[s.id]}</div>}
              </div>
            ))}
          </div>
        )}
      </div>

      {editing && (
        <div className="overlay" onClick={() => setEditing(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-head"><div className="mt">{editing.id ? '编辑 MCP 服务器' : '添加 MCP 服务器'}</div></div>
            <div className="modal-body">
              <div className="field"><label>名称</label>
                <input className="input" value={editing.name} onChange={(e) => setEditing({ ...editing, name: e.target.value })} placeholder="例如 GitHub" /></div>
              <div className="field"><label>端点地址（Streamable HTTP）</label>
                <input className="input mono" value={editing.endpoint} onChange={(e) => setEditing({ ...editing, endpoint: e.target.value })} placeholder="https://example.com/mcp" /></div>
              <div className="field"><label>API Key（可选）</label>
                <input className="input mono" value={editing.apiKey || ''} onChange={(e) => setEditing({ ...editing, apiKey: e.target.value })} placeholder="Bearer token" /></div>
              <div className="field"><label>额外 Headers（JSON，可选）</label>
                <textarea className="textarea" value={editing.headers || ''} onChange={(e) => setEditing({ ...editing, headers: e.target.value })} placeholder='{"X-Foo":"bar"}' /></div>
            </div>
            <div className="modal-foot">
              <button className="btn ghost" onClick={() => setEditing(null)}>取消</button>
              <button className="btn primary" onClick={async () => {
                await window.pocket.db.saveItem('mcpServers', editing);
                setEditing(null); store.refresh(); store.toast('已保存 MCP 服务器', 'ok');
              }}>保存</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

/* =================================================================== usage */

export function UsagePage({ store }: { store: Store }) {
  const usage = store.snap.usage || [];
  const total = usage.reduce((s, u) => s + (u.totalTokens || 0), 0);
  const prompt = usage.reduce((s, u) => s + (u.promptTokens || 0), 0);
  const completion = usage.reduce((s, u) => s + (u.completionTokens || 0), 0);
  const today = usage.filter((u) => new Date(u.at).toDateString() === new Date().toDateString());
  const todayTokens = today.reduce((s, u) => s + (u.totalTokens || 0), 0);

  const byModel: Record<string, number> = {};
  usage.forEach((u) => { byModel[u.model || '未知'] = (byModel[u.model || '未知'] || 0) + (u.totalTokens || 0); });
  const maxModel = Math.max(1, ...Object.values(byModel));

  return (
    <div className="page">
      <div className="page-inner">
        <div className="page-title">用量</div>
        <div className="page-desc">记录每次请求的 Token 消耗，帮助你了解成本。</div>

        <div className="kpis" style={{ marginBottom: 16 }}>
          <div className="kpi"><div className="kl">总 Token</div><div className="kv">{total.toLocaleString()}</div><div className="ks">{usage.length} 次请求</div></div>
          <div className="kpi"><div className="kl">今日消耗</div><div className="kv">{todayTokens.toLocaleString()}</div><div className="ks">{today.length} 次请求</div></div>
          <div className="kpi"><div className="kl">输入 Token</div><div className="kv">{prompt.toLocaleString()}</div><div className="ks">prompt</div></div>
          <div className="kpi"><div className="kl">输出 Token</div><div className="kv">{completion.toLocaleString()}</div><div className="ks">completion</div></div>
        </div>

        <div className="section">
          <div className="section-head"><div className="st">按模型</div></div>
          <div className="panel">
            {!Object.keys(byModel).length ? <div className="muted small">暂无数据</div> : Object.entries(byModel).sort((a, b) => b[1] - a[1]).map(([m, v]) => (
              <div key={m} style={{ marginBottom: 12 }}>
                <div className="row between" style={{ marginBottom: 5 }}>
                  <span className="small mono">{m}</span>
                  <span className="small muted">{v.toLocaleString()}</span>
                </div>
                <div className="bar"><i style={{ width: `${(v / maxModel) * 100}%` }} /></div>
              </div>
            ))}
          </div>
        </div>

        <div className="section">
          <div className="section-head"><div className="st">最近记录</div></div>
          <div className="panel" style={{ padding: 0 }}>
            {!usage.length ? <div className="muted small" style={{ padding: 16 }}>暂无数据</div> : (
              <table className="tbl">
                <thead><tr><th>时间</th><th>模型</th><th>输入</th><th>输出</th><th>总计</th></tr></thead>
                <tbody>
                  {usage.slice(-30).reverse().map((u, i) => (
                    <tr key={i}>
                      <td className="small muted">{new Date(u.at).toLocaleString('zh-CN')}</td>
                      <td className="small mono">{u.model}</td>
                      <td className="small">{u.promptTokens}</td>
                      <td className="small">{u.completionTokens}</td>
                      <td className="small"><b>{u.totalTokens}</b></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

/* ==================================================================== data */

export function DataPage({ store }: { store: Store }) {
  const { notes, ledger, reminders } = store.snap;
  const [tab, setTab] = useState<'notes' | 'ledger' | 'reminders'>('notes');

  return (
    <div className="page">
      <div className="page-inner">
        <div className="page-title">本地数据</div>
        <div className="page-desc">AI 通过这些工具读写的数据，都保存在本机。</div>

        <div className="row" style={{ gap: 6, marginBottom: 16 }}>
          <button className={`chip ${tab === 'notes' ? 'on' : ''}`} onClick={() => setTab('notes')}><IcNote size={13} /> 备忘录 {notes.length}</button>
          <button className={`chip ${tab === 'ledger' ? 'on' : ''}`} onClick={() => setTab('ledger')}><IcWallet size={13} /> 账本 {ledger.length}</button>
          <button className={`chip ${tab === 'reminders' ? 'on' : ''}`} onClick={() => setTab('reminders')}><IcBell size={13} /> 提醒 {reminders.length}</button>
        </div>

        {tab === 'notes' && (
          <div className="grid-2">
            {!notes.length ? <div className="empty-hint" style={{ gridColumn: '1/-1' }}>还没有备忘。跟 AI 说「记一条备忘」。</div> :
              notes.map((n: any) => (
                <div className="item-card" key={n.id}>
                  <div className="row between" style={{ marginBottom: 6 }}>
                    <div className="ic-name">{n.title}</div>
                    <button className="icon-btn" onClick={async () => { await window.pocket.db.deleteItem('notes', n.id); store.refresh(); }}><IcTrash size={14} /></button>
                  </div>
                  <div className="small muted" style={{ whiteSpace: 'pre-wrap' }}>{n.content}</div>
                </div>
              ))}
          </div>
        )}

        {tab === 'ledger' && (
          <div className="panel">
            {!ledger.length ? <div className="muted small">还没有账目。跟 AI 说「记一笔 20 元午餐」。</div> : (
              <table className="tbl">
                <thead><tr><th>日期</th><th>类型</th><th>分类</th><th>金额</th><th>备注</th><th></th></tr></thead>
                <tbody>
                  {ledger.slice().reverse().map((r: any) => (
                    <tr key={r.id}>
                      <td className="small muted">{new Date(r.at).toLocaleDateString('zh-CN')}</td>
                      <td><span className={`pill ${r.type === 'income' ? 'green' : 'orange'}`}>{r.type === 'income' ? '收入' : '支出'}</span></td>
                      <td className="small">{r.category}</td>
                      <td className="small"><b>{r.amount}</b></td>
                      <td className="small muted">{r.note}</td>
                      <td><button className="icon-btn" onClick={async () => { await window.pocket.db.deleteItem('ledger', r.id); store.refresh(); }}><IcTrash size={13} /></button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}

        {tab === 'reminders' && (
          <div className="panel">
            {!reminders.length ? <div className="muted small">还没有提醒。跟 AI 说「明天 9 点提醒我开会」。</div> :
              reminders.map((r: any) => (
                <div className="toggle-row" key={r.id}>
                  <div className={`switch ${r.done ? 'on' : ''}`} onClick={async () => {
                    await window.pocket.db.saveItem('reminders', { id: r.id, done: !r.done }); store.refresh();
                  }} />
                  <div className="tl"><div className="n" style={{ textDecoration: r.done ? 'line-through' : 'none' }}>{r.title}</div><div className="d">{r.time}</div></div>
                  <button className="icon-btn" onClick={async () => { await window.pocket.db.deleteItem('reminders', r.id); store.refresh(); }}><IcTrash size={14} /></button>
                </div>
              ))}
          </div>
        )}
      </div>
    </div>
  );
}

/* ================================================================= settings */

const PRESETS = [
  { name: 'DeepSeek', baseUrl: 'https://api.deepseek.com/v1', model: 'deepseek-chat', hint: '支持 deepseek-chat / deepseek-reasoner' },
  { name: 'OpenAI', baseUrl: 'https://api.openai.com/v1', model: 'gpt-4o-mini', hint: 'OpenAI 官方接口' },
  { name: '硅基流动', baseUrl: 'https://api.siliconflow.cn/v1', model: 'deepseek-ai/DeepSeek-V3', hint: '国内聚合平台' },
  { name: 'TeleAI (星景)', baseUrl: 'https://api-maas.teleai.com.cn/v1/chat/completions', model: 'Xing4.1-Preview', hint: '默认星景大模型接口' },
  { name: '本地 Ollama', baseUrl: 'http://localhost:11434/v1', model: 'qwen2.5:7b', hint: '本机 Ollama，无需 Key' },
  { name: '自定义', baseUrl: '', model: '', hint: '任何 OpenAI 兼容接口' }
];

export function SettingsPage({ store }: { store: Store }) {
  const { snap } = store;
  const [edit, setEdit] = useState<ApiProfile | null>(null);
  const [testing, setTesting] = useState(false);
  const [testMsg, setTestMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [models, setModels] = useState<string[]>([]);
  const [fetching, setFetching] = useState(false);

  const profiles = snap.profiles;

  const jump = (id: string) => {
    const el = document.getElementById(id);
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  const test = async () => {
    if (!edit) return;
    setTesting(true); setTestMsg(null);
    const r = await window.pocket.llm.test(edit);
    setTestMsg({ ok: r.ok, text: r.message });
    setTesting(false);
  };

  const fetchModels = async () => {
    if (!edit) return;
    setFetching(true);
    const r = await window.pocket.llm.models(edit.baseUrl, edit.apiKey);
    if (r.ok) { setModels(r.models); store.toast(`已获取 ${r.models.length} 个模型`, 'ok'); }
    else store.toast(r.message, 'err');
    setFetching(false);
  };

  const save = async () => {
    if (!edit) return;
    await window.pocket.db.saveProfile(edit);
    await store.refresh();
    const s = await window.pocket.db.snapshot();
    if (!s.settings.activeProfileId) await store.setSetting('activeProfileId', s.profiles[0].id);
    setEdit(null); setTestMsg(null); setModels([]);
    store.toast('已保存模型配置', 'ok');
  };

  return (
    <div className="page">
      <div className="page-inner">
        <div className="page-title">设置</div>
        <div className="page-desc">配置模型、界面和运行方式。</div>

        <div className="settings-layout">
          <nav className="settings-nav">
            <button className="settings-nav-item" onClick={() => jump('set-models')}><IcBolt size={13} /> 模型</button>
            <button className="settings-nav-item" onClick={() => jump('set-run')}><IcZap size={13} /> 运行方式</button>
            <button className="settings-nav-item" onClick={() => jump('set-data')}><IcTrash size={13} /> 数据</button>
            <button className="settings-nav-item" onClick={() => jump('set-about')}><IcSpark size={13} /> 关于</button>
          </nav>
          <div className="settings-body">

        <div className="section" id="set-models">
          <div className="section-head">
            <div className="st">API 模型</div>
            <button className="btn primary sm" onClick={() => setEdit({ id: 0, name: '', baseUrl: '', apiKey: '', model: '', temperature: 0.7, maxTokens: 8192, supportsToolCalling: true })}>
              <IcPlus size={13} /> 添加
            </button>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {!profiles.length && <div className="empty-hint">还没配置模型。点「添加」选一个预设即可。</div>}
            {profiles.map((p) => (
              <div className="panel" key={p.id} style={{ padding: 13 }}>
                <div className="row between">
                  <div className="row" style={{ gap: 10 }}>
                    <div className="ic-ico"><IcBolt size={16} /></div>
                    <div>
                      <div className="row" style={{ gap: 6 }}>
                        <span style={{ fontWeight: 640, fontSize: 13.5 }}>{p.name}</span>
                        {p.id === snap.settings.activeProfileId && <span className="pill blue">当前</span>}
                      </div>
                      <div className="small muted mono">{p.model} · {p.baseUrl}</div>
                    </div>
                  </div>
                  <div className="row" style={{ gap: 6 }}>
                    {p.id !== snap.settings.activeProfileId && (
                      <button className="btn outline sm" onClick={() => store.setSetting('activeProfileId', p.id)}>使用</button>
                    )}
                    <button className="btn ghost sm" onClick={() => setEdit({ ...p })}>编辑</button>
                    <button className="btn danger sm" onClick={async () => {
                      await window.pocket.db.deleteProfile(p.id); store.refresh();
                    }}><IcTrash size={13} /></button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="section" id="set-run">
          <div className="section-head"><div className="st">运行方式</div></div>
          <div className="panel">
            <div className="field">
              <label>响应档位</label>
              <div className="row" style={{ gap: 6 }}>
                {[['TURBO', '极速', IcBolt], ['FAST', '快速', IcZap], ['EXPERT', '专家', IcBrain]].map(([v, n, I]: any) => (
                  <button key={v} className={`chip ${snap.settings.speedMode === v ? 'on' : ''}`}
                    onClick={() => store.setSetting('speedMode', v)} style={{ height: 32 }}>
                    <I size={13} /> {n}
                  </button>
                ))}
              </div>
            </div>
            {snap.settings.speedMode === 'EXPERT' && (
              <div className="field">
                <label>专家模式最大步数</label>
                <div className="row" style={{ gap: 6 }}>
                  {[12, 24, 48].map((n) => (
                    <button key={n} className={`chip ${snap.settings.expertMaxSteps === n ? 'on' : ''}`}
                      onClick={() => store.setSetting('expertMaxSteps', n)}>{n} 步</button>
                  ))}
                </div>
              </div>
            )}
            <div className="field" style={{ marginBottom: 0 }}>
              <label>界面主题</label>
              <div className="row" style={{ gap: 6 }}>
                <button className={`chip ${snap.settings.themeMode === 'light' ? 'on' : ''}`}
                  onClick={() => store.setSetting('themeMode', 'light')}>浅色</button>
                <button className={`chip ${snap.settings.themeMode === 'dark' ? 'on' : ''}`}
                  onClick={() => store.setSetting('themeMode', 'dark')}>深色</button>
              </div>
            </div>
          </div>
        </div>

        <div className="section" id="set-data">
          <div className="section-head"><div className="st">数据</div></div>
          <div className="panel">
            <div className="toggle-row">
              <div className="tl"><div className="n">清空所有数据</div><div className="d">删除所有对话、消息、模型配置与本地数据</div></div>
              <button className="btn danger sm" onClick={async () => {
                if (confirm('确定要清空所有数据吗？此操作不可撤销。')) {
                  await window.pocket.db.reset(); await store.refresh(); store.toast('已清空', 'ok');
                }
              }}>清空</button>
            </div>
          </div>
        </div>

        <div className="section" id="set-about">
          <div className="section-head"><div className="st">关于</div></div>
          <div className="panel">
            <div className="dsh-info-row"><span className="dsh-info-key">产品</span><span className="dsh-info-val">PocketAgent · Windows 桌面版</span></div>
            <div className="dsh-info-row"><span className="dsh-info-key">版本</span><span className="dsh-info-val mono">v1.0.0</span></div>
            <div className="dsh-info-row"><span className="dsh-info-key">内核</span><span className="dsh-info-val mono">Electron · React · Cordis 插件</span></div>
            <div className="dsh-info-row"><span className="dsh-info-key">数据目录</span><span className="dsh-info-val mono">%APPDATA%\PocketAgent</span></div>
          </div>
        </div>
          </div>
        </div>
      </div>

      {edit && (
        <div className="overlay" onClick={() => setEdit(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-head"><div className="mt">{edit.id ? '编辑模型' : '添加模型'}</div></div>
            <div className="modal-body">
              <div className="field">
                <label>快速预设</label>
                <div className="row wrap" style={{ gap: 6 }}>
                  {PRESETS.map((p) => (
                    <button key={p.name} className="quick-pill" onClick={() => setEdit({
                      ...edit, name: p.name, baseUrl: p.baseUrl, model: p.model
                    })}>{p.name}</button>
                  ))}
                </div>
              </div>
              <div className="field"><label>显示名称</label>
                <input className="input" value={edit.name} onChange={(e) => setEdit({ ...edit, name: e.target.value })} placeholder="例如 DeepSeek" /></div>
              <div className="field"><label>Base URL</label>
                <input className="input mono" value={edit.baseUrl} onChange={(e) => setEdit({ ...edit, baseUrl: e.target.value })} placeholder="https://api.deepseek.com/v1" /></div>
              <div className="field"><label>API Key</label>
                <input className="input mono" type="password" value={edit.apiKey} onChange={(e) => setEdit({ ...edit, apiKey: e.target.value })} placeholder="sk-..." /></div>
              <div className="field"><label>模型</label>
                <div className="row" style={{ gap: 6 }}>
                  <input className="input mono" value={edit.model} onChange={(e) => setEdit({ ...edit, model: e.target.value })} placeholder="deepseek-chat" />
                  <button className="btn outline sm" onClick={fetchModels} disabled={fetching} style={{ flexShrink: 0 }}>
                    <IcRefresh size={13} /> {fetching ? '获取中' : '获取'}
                  </button>
                </div>
                {!!models.length && (
                  <div className="row wrap" style={{ gap: 4, marginTop: 6, maxHeight: 110, overflowY: 'auto' }}>
                    {models.map((m) => <button key={m} className="quick-pill mono" style={{ fontSize: 11 }} onClick={() => setEdit({ ...edit, model: m })}>{m}</button>)}
                  </div>
                )}
              </div>
              <div className="row" style={{ gap: 10 }}>
                <div className="field" style={{ flex: 1 }}>
                  <label>温度 {edit.temperature}</label>
                  <input type="range" min={0} max={2} step={0.1} value={edit.temperature}
                    onChange={(e) => setEdit({ ...edit, temperature: Number(e.target.value) })} style={{ width: '100%' }} />
                </div>
                <div className="field" style={{ flex: 1 }}>
                  <label>最大 Token</label>
                  <input className="input" type="number" value={edit.maxTokens}
                    onChange={(e) => setEdit({ ...edit, maxTokens: Number(e.target.value) })} />
                </div>
              </div>
              <div className="toggle-row">
                <div className="tl"><div className="n">支持工具调用</div><div className="d">模型支持 function calling 时开启</div></div>
                <div className={`switch ${edit.supportsToolCalling ? 'on' : ''}`}
                  onClick={() => setEdit({ ...edit, supportsToolCalling: !edit.supportsToolCalling })} />
              </div>
              {testMsg && (
                <div className="row small" style={{ marginTop: 10, color: testMsg.ok ? 'var(--success)' : 'var(--danger)', gap: 6 }}>
                  {testMsg.ok ? <IcCheck size={14} /> : <IcX size={14} />} {testMsg.text}
                </div>
              )}
            </div>
            <div className="modal-foot">
              <button className="btn outline" onClick={test} disabled={testing || !edit.baseUrl}>
                {testing ? '测试中…' : '测试连接'}
              </button>
              <div className="spacer" />
              <button className="btn ghost" onClick={() => setEdit(null)}>取消</button>
              <button className="btn primary" onClick={save} disabled={!edit.name || !edit.baseUrl || !edit.model}>保存</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
