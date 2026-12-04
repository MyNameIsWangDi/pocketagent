import React, { useMemo } from 'react';
import type { Store } from './store';
import { IcStop, IcClock, IcWrench, IcCheck, IcX, IcChat } from './icons';

/**
 * 「任务」页 —— 对齐 dsh 的后台任务 / 运行观测。
 * 展示：运行中的对话、排队消息、以及最近的工具调用记录。
 * 说明：真正的子代理递归 / 工作流引擎属于 Agent 内核能力，这里先提供可观测量面。
 */
export function TaskPage({ store }: { store: Store }) {
  const { snap, busy, status, queued } = store;

  const running = useMemo(
    () =>
      Object.entries(busy)
        .filter(([, v]) => v)
        .map(([id]) => ({ id: Number(id), conv: snap.conversations.find((c) => c.id === Number(id)) }))
        .filter((x) => x.conv),
    [busy, snap.conversations]
  );

  const queuedFlat = useMemo(
    () =>
      Object.entries(queued).flatMap(([cid, list]) =>
        list.map((q) => ({
          ...q,
          cid: Number(cid),
          title: snap.conversations.find((c) => c.id === Number(cid))?.title || `对话 ${cid}`,
        }))
      ),
    [queued, snap.conversations]
  );

  const activity = useMemo(() => {
    const rows: any[] = [];
    for (const m of snap.messages) {
      if (m.role !== 'assistant' || !m.toolCalls?.length) continue;
      const title = snap.conversations.find((c) => c.id === m.conversationId)?.title || `对话 ${m.conversationId}`;
      for (const t of m.toolCalls) {
        rows.push({ key: m.id + '-' + (t.id || t.name), name: t.name, ok: t.ok, title, at: m.createdAt, result: t.result });
      }
    }
    rows.sort((a, b) => b.at - a.at);
    return rows.slice(0, 40);
  }, [snap.messages, snap.conversations]);

  const fmtTime = (ts: number) => new Date(ts).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' });

  return (
    <div className="page">
      <div className="page-inner">
        <div className="page-title">任务</div>
        <div className="page-desc">后台运行、排队消息与最近的工具调用记录。</div>

        <div className="section">
          <div className="section-head">
            <div className="st">正在运行</div>
            <span className="pill blue">{running.length}</span>
          </div>
          {running.length === 0 ? (
            <div className="empty-hint">当前没有运行中的任务。</div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {running.map((r: any) => (
                <div className="panel" key={r.id} style={{ padding: 12 }}>
                  <div className="row between">
                    <div className="row" style={{ gap: 10 }}>
                      <span className="task-dot" />
                      <div>
                        <div style={{ fontWeight: 620, fontSize: 13.5 }}>{r.conv.title || `对话 ${r.id}`}</div>
                        <div className="small muted">
                          {r.id === snap.settings.activeConversationId && status?.text ? status.text : '运行中…'}
                        </div>
                      </div>
                    </div>
                    <button className="btn danger sm" onClick={() => store.cancel(r.id)}>
                      <IcStop size={12} /> 停止
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="section">
          <div className="section-head">
            <div className="st">排队中</div>
            <span className="pill">{queuedFlat.length}</span>
          </div>
          {queuedFlat.length === 0 ? (
            <div className="empty-hint">没有排队消息。对话进行中再发消息会自动排队并依次发送。</div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {queuedFlat.map((q: any) => (
                <div className="panel" key={q.cid + '-' + q.id} style={{ padding: 10 }}>
                  <div className="row between" style={{ gap: 10 }}>
                    <div style={{ minWidth: 0 }}>
                      <div className="small muted">{q.title}</div>
                      <div style={{ fontSize: 13, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{q.text}</div>
                    </div>
                    <button className="btn ghost sm" title="移除" onClick={() => store.removeQueued(q.cid, q.id)}><IcX size={13} /></button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="section">
          <div className="section-head">
            <div className="st">最近工具调用</div>
            <span className="pill">{activity.length}</span>
          </div>
          {activity.length === 0 ? (
            <div className="empty-hint">还没有工具调用记录。</div>
          ) : (
            <div className="panel" style={{ padding: 0, overflow: 'hidden' }}>
              {activity.map((a: any) => (
                <div className="task-act-row" key={a.key}>
                  <span className={'task-act-ok' + (a.ok === false ? ' bad' : '')}>
                    {a.ok === false ? <IcX size={12} /> : <IcCheck size={12} />}
                  </span>
                  <span className="task-act-ico"><IcWrench size={12} /></span>
                  <span className="task-act-name mono">{a.name}</span>
                  <span className="task-act-title">{a.title}</span>
                  <span className="task-act-time"><IcClock size={10} /> {fmtTime(a.at)}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="empty-hint" style={{ marginTop: 8 }}>
          <IcChat size={12} /> 子代理 / 工作流已接入内核：模型可调用 subagent / workflow 工具，本页用于观测运行与工具记录。
        </div>
      </div>
    </div>
  );
}
