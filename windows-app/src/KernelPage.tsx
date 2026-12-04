import React, { useEffect, useState, useCallback } from 'react';
import type { Store } from './store';
import {
  IcRefresh, IcCheck, IcX, IcSpark, IcBolt, IcLayers, IcTools, IcPlug, IcCode
} from './icons';

interface KNode {
  id: string;
  name: string;
  version: string;
  description: string;
  category: string;
  state: 'registered' | 'active' | 'failed' | 'stopped';
  error: string | null;
  startedAt: number;
  provide: string[];
  inject: string[];
  deps: string[];
  critical: boolean;
}

interface KStatus {
  version: number;
  started: boolean;
  total: number;
  active: number;
  failed: number;
  services: { name: string; provider: string }[];
  nodes: KNode[];
  log: { at: number; level: string; message: string }[];
  bootError: { kind: string; message: string } | null;
}

const CAT_LABEL: Record<string, string> = {
  core: '内核', protocol: '协议', plugin: '插件', tool: '工具', ui: '界面', other: '其他'
};

const STATE_STYLE: Record<string, { color: string; label: string }> = {
  active: { color: 'var(--success)', label: '运行中' },
  registered: { color: 'var(--text-3)', label: '已注册' },
  failed: { color: 'var(--danger)', label: '失败' },
  stopped: { color: 'var(--warn)', label: '已停止' }
};

export function KernelPage({ store }: { store: Store }) {
  const [st, setSt] = useState<KStatus | null>(null);
  const [valid, setValid] = useState<any>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [storeStats, setStoreStats] = useState<any>(null);

  const load = useCallback(async () => {
    const p = (window as any).pocket;
    if (!p?.kernel) return;
    setSt(await p.kernel.status());
    setValid(await p.kernel.validate());
    if (p.store?.stats) setStoreStats(await p.store.stats());
  }, []);

  useEffect(() => { load(); }, [load]);

  const reload = async (id: string) => {
    setBusy(id);
    const r = await (window as any).pocket.kernel.reload(id);
    setBusy(null);
    store.toast(r.ok ? `${id} 已重载` : `${id} 重载失败：${r.error}`, r.ok ? 'ok' : 'err');
    await load();
  };

  const stop = async (id: string) => {
    await (window as any).pocket.kernel.stop(id);
    await load();
    store.toast(`${id} 已停止`, 'info');
  };

  if (!st) {
    return (
      <div className="page"><div className="page-inner">
        <div className="empty-hint">内核未就绪</div>
      </div></div>
    );
  }

  const byCat = st.nodes.reduce<Record<string, KNode[]>>((m, n) => {
    (m[n.category] = m[n.category] || []).push(n);
    return m;
  }, {});

  return (
    <div className="page">
      <div className="page-inner">
        <div className="row between" style={{ alignItems: 'flex-start' }}>
          <div>
            <div className="page-title">插件内核</div>
            <div className="page-desc">
              依赖图驱动的装配容器。插件声明 <span className="mono">inject</span> 与 <span className="mono">provide</span>，
              内核做拓扑排序后依次启动。
            </div>
          </div>
          <div className="row" style={{ gap: 6 }}>
            <button className="btn outline sm" onClick={load}><IcRefresh size={13} /> 刷新</button>
          </div>
        </div>

        {st.bootError && (
          <div className="panel" style={{ borderColor: 'var(--danger)', background: 'var(--danger-soft)', marginBottom: 14 }}>
            <div className="row" style={{ gap: 8 }}>
              <IcX size={16} />
              <div>
                <div style={{ fontWeight: 650, color: 'var(--danger)', fontSize: 13 }}>
                  内核启动失败 · {st.bootError.kind}
                </div>
                <div className="small mono" style={{ marginTop: 4, color: 'var(--danger)' }}>{st.bootError.message}</div>
              </div>
            </div>
          </div>
        )}

        {/* KPI */}
        <div className="kpis" style={{ marginBottom: 16 }}>
          <div className="kpi">
            <div className="kl">插件总数</div>
            <div className="kv">{st.total}</div>
            <div className="ks">{st.started ? '内核已启动' : '未启动'}</div>
          </div>
          <div className="kpi">
            <div className="kl">已激活</div>
            <div className="kv" style={{ color: 'var(--success)' }}>{st.active}</div>
            <div className="ks">正常运行</div>
          </div>
          <div className="kpi">
            <div className="kl">失败</div>
            <div className="kv" style={{ color: st.failed ? 'var(--danger)' : 'var(--text-3)' }}>{st.failed}</div>
            <div className="ks">启动异常</div>
          </div>
          <div className="kpi">
            <div className="kl">服务</div>
            <div className="kv">{st.services.length}</div>
            <div className="ks">可注入</div>
          </div>
        </div>

        {/* 依赖校验 */}
        <div className="section">
          <div className="section-head">
            <div className="st">存储健康</div>
            <div className="sd">{storeStats?.format || '—'}</div>
          </div>
          <div className="panel">
            {storeStats ? (
              <>
                <div className="kpis" style={{ marginBottom: 10 }}>
                  <div className="kpi" style={{ padding: 12 }}>
                    <div className="kl">会话数</div>
                    <div className="kv" style={{ fontSize: 18 }}>{storeStats.conversations}</div>
                  </div>
                  <div className="kpi" style={{ padding: 12 }}>
                    <div className="kl">事件行数</div>
                    <div className="kv" style={{ fontSize: 18 }}>{storeStats.events}</div>
                  </div>
                  <div className="kpi" style={{ padding: 12 }}>
                    <div className="kl">磁盘占用</div>
                    <div className="kv" style={{ fontSize: 18 }}>{(storeStats.bytes / 1024).toFixed(1)} KB</div>
                  </div>
                  <div className="kpi" style={{ padding: 12 }}>
                    <div className="kl">截断文件</div>
                    <div className="kv" style={{
                      fontSize: 18,
                      color: storeStats.truncated?.length ? 'var(--warn)' : 'var(--success)'
                    }}>{storeStats.truncated?.length || 0}</div>
                  </div>
                </div>
                <div className="small muted" style={{ lineHeight: 1.8 }}>
                  <div>· 只追加 JSONL：每次写入 O(1)，不重写整个库</div>
                  <div>· 断电保护：最多丢最后一行，启动时自动识别截断</div>
                  <div>· 已提交日志永不重命名 / 覆盖 / 删除</div>
                  {storeStats.truncated?.length > 0 && (
                    <div style={{ color: 'var(--warn)', marginTop: 6 }}>
                      会话 {storeStats.truncated.join(', ')} 末尾有截断行，已安全忽略
                    </div>
                  )}
                </div>
              </>
            ) : (
              <div className="muted small">存储信息不可用</div>
            )}
          </div>
        </div>

        {/* 依赖校验 */}
        <div className="section">
          <div className="section-head">
            <div className="st">依赖图校验</div>
            <div className="sd">{valid?.ok ? '无环' : '有问题'}</div>
          </div>
          <div className="panel">
            {valid?.ok ? (
              <div className="row" style={{ gap: 8, color: 'var(--success)' }}>
                <IcCheck size={15} />
                <span className="small">依赖图有效，拓扑排序 {valid.order.length} 个插件</span>
              </div>
            ) : (
              <div style={{ color: 'var(--danger)' }}>
                <div className="row" style={{ gap: 8 }}>
                  <IcX size={15} />
                  <span className="small" style={{ fontWeight: 600 }}>{valid?.kind || '错误'}</span>
                </div>
                <div className="small mono" style={{ marginTop: 6 }}>{valid?.message}</div>
                {valid?.detail?.cycle && (
                  <div className="small" style={{ marginTop: 8, color: 'var(--text-2)' }}>
                    环路：{valid.detail.cycle.join(' → ')}
                  </div>
                )}
              </div>
            )}
            {valid?.ok && (
              <div className="row wrap" style={{ gap: 4, marginTop: 10 }}>
                {valid.order.map((id: string, i: number) => (
                  <React.Fragment key={id}>
                    <span className="pill blue mono" style={{ fontSize: 10.5 }}>{id}</span>
                    {i < valid.order.length - 1 && <span className="muted small">→</span>}
                  </React.Fragment>
                ))}
              </div>
            )}
          </div>
        </div>

        {/* 服务表 */}
        <div className="section">
          <div className="section-head">
            <div className="st">服务注册表</div>
            <div className="sd">谁提供什么</div>
          </div>
          <div className="panel" style={{ padding: 0 }}>
            <table className="tbl">
              <thead><tr><th>服务名</th><th>提供者</th><th>使用者</th></tr></thead>
              <tbody>
                {st.services.map((s) => {
                  const users = st.nodes.filter((n) => n.inject.includes(s.name)).map((n) => n.id);
                  return (
                    <tr key={s.name}>
                      <td className="mono small" style={{ fontWeight: 600 }}>{s.name}</td>
                      <td className="mono small" style={{ color: 'var(--brand)' }}>{s.provider}</td>
                      <td className="small muted">{users.length ? users.join(', ') : '—'}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>

        {/* 插件卡片 */}
        {Object.entries(byCat).map(([cat, list]) => (
          <div className="section" key={cat}>
            <div className="section-head">
              <div className="st">{CAT_LABEL[cat] || cat}</div>
              <div className="sd">{list.length} 个</div>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {list.map((n) => {
                const stl = STATE_STYLE[n.state] || STATE_STYLE.registered;
                return (
                  <div className="panel" key={n.id} style={{ padding: 13 }}>
                    <div className="row between" style={{ alignItems: 'flex-start' }}>
                      <div className="row" style={{ gap: 10, minWidth: 0, flex: 1 }}>
                        <div className="ic-ico" style={{ color: stl.color }}>
                          {n.critical ? <IcBolt size={16} /> : <IcLayers size={16} />}
                        </div>
                        <div style={{ minWidth: 0, flex: 1 }}>
                          <div className="row wrap" style={{ gap: 6 }}>
                            <span style={{ fontWeight: 640, fontSize: 13.5 }}>{n.name}</span>
                            {n.critical && <span className="pill orange" style={{ fontSize: 9.5 }}>关键</span>}
                            <span className="pill" style={{
                              fontSize: 9.5,
                              background: n.state === 'active' ? 'var(--success-soft)' : n.state === 'failed' ? 'var(--danger-soft)' : 'var(--surface-3)',
                              color: stl.color
                            }}>{stl.label}</span>
                          </div>
                          <div className="small muted mono" style={{ marginTop: 2 }}>{n.id} · v{n.version}</div>
                          <div className="small muted" style={{ marginTop: 4 }}>{n.description}</div>

                          <div className="row wrap" style={{ gap: 4, marginTop: 8 }}>
                            {n.provide.map((s) => (
                              <span key={s} className="pill blue mono" style={{ fontSize: 10 }} title="提供">→ {s}</span>
                            ))}
                            {n.inject.map((s) => (
                              <span key={s} className="pill mono" style={{ fontSize: 10, background: 'var(--surface-3)' }} title="依赖">← {s}</span>
                            ))}
                          </div>

                          {n.error && (
                            <div className="small mono" style={{ marginTop: 8, color: 'var(--danger)' }}>{n.error}</div>
                          )}
                        </div>
                      </div>
                      <div className="row" style={{ gap: 4, flexShrink: 0 }}>
                        <button className="btn outline sm" disabled={busy === n.id} onClick={() => reload(n.id)}>
                          <IcRefresh size={12} /> {busy === n.id ? '…' : '重载'}
                        </button>
                        {n.state === 'active' && (
                          <button className="btn ghost sm" onClick={() => stop(n.id)}>停止</button>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        ))}

        {/* 内核日志 */}
        <div className="section">
          <div className="section-head">
            <div className="st">内核日志</div>
            <div className="sd">最近 {st.log.length} 条</div>
          </div>
          <div className="panel" style={{ padding: 0, maxHeight: 300, overflowY: 'auto' }}>
            {!st.log.length ? <div className="muted small" style={{ padding: 14 }}>暂无日志</div> :
              st.log.slice().reverse().map((l, i) => (
                <div key={i} className="row" style={{
                  gap: 8, padding: '7px 12px', borderBottom: '1px solid var(--border-soft)',
                  fontSize: 11.5, fontFamily: 'var(--mono)'
                }}>
                  <span className="muted" style={{ flexShrink: 0 }}>
                    {new Date(l.at).toLocaleTimeString('zh-CN')}
                  </span>
                  <span style={{ color: l.level === 'error' ? 'var(--danger)' : l.level === 'ok' ? 'var(--success)' : 'var(--text-2)' }}>
                    {l.message}
                  </span>
                </div>
              ))}
          </div>
        </div>

        <div className="section">
          <div className="section-head"><div className="st">怎么写插件</div></div>
          <div className="panel">
            <div className="small" style={{ lineHeight: 1.9 }}>
              <div>在 <span className="mono">electron/plugins/host/</span> 下新建 <span className="mono">NN-name.cjs</span>：</div>
              <pre style={{
                background: 'var(--surface-2)', border: '1px solid var(--border-soft)',
                borderRadius: 10, padding: 12, marginTop: 8, fontSize: 11.5,
                fontFamily: 'var(--mono)', overflowX: 'auto', lineHeight: 1.7
              }}>{`module.exports = {
  id: 'host/myPlugin',
  name: '我的插件',
  category: 'tool',
  inject: ['store', 'llm'],     // 依赖的服务
  provide: ['myService'],        // 提供的服务
  critical: false,               // 失败是否阻断启动
  apply(ctx) {
    ctx.provide('myService', { hello: () => 'hi' });
    ctx.onDispose(() => { /* 清理 */ });
  }
};`}</pre>
              <div className="muted" style={{ marginTop: 8 }}>
                内核会解析依赖 → 拓扑排序 → 按序 apply。环形依赖或缺少服务会直接报错并给出具体路径。
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
