import React, { useEffect, useMemo, useRef, useState } from 'react';
import type { Store } from './store';
import { Markdown } from './Markdown';
import { CardView } from './Cards';
import { TurnNavigator, type TurnItem } from './TurnNavigator';
import {
  IcSend, IcStop, IcSpark, IcCopy, IcChevronDown, IcWand, IcZap, IcBrain,
  IcGlobe, IcCode, IcNote, IcWrench, IcFolder, IcChat, IcTools, IcChart,
  IcPlus, IcPin, IcShield, IcThumbUp, IcThumbDown, IcRefresh,
  IcLayers, IcBook, IcCheck, IcClock, IcTrash, IcX, IcChevron, IcSidebar, IcSettings, IcSearch, IcMaximize
} from './icons';

/* ============================================================
   照 dsh 的 ChatView / MessageItem / TurnNavigator 重写
     · 用户消息右对齐，宽 min(748*0.702, 82%)
     · 助手消息左对齐、无气泡
     · 思考 / 工具 = 折叠行
     · 流式等待 = 13px + 0.5px 分隔线 + 28px 高
     · 右侧轮次导航条（20×2px 标记 + hover 预览）
     · 回到底部按钮
     · 右侧栏（会话信息 / 文件 / 历史）
     · composer 附加：附件 + 模型选择 + 字数
   ============================================================ */

const SUGGESTIONS = [
  { icon: IcWand, title: '把这段数据整理成信息卡', hint: '粘贴内容，我帮你排版' },
  { icon: IcGlobe, title: '联网查一下最新的进展', hint: '搜索 · 汇总 · 结构化输出' },
  { icon: IcCode, title: '做一个小程序', hint: '能交互、会保存状态' },
  { icon: IcNote, title: '记一条备忘', hint: '本地保存，随时可查' },
  { icon: IcZap, title: '算一笔账', hint: '精确计算，不靠模型猜' },
  { icon: IcBrain, title: '帮我拆解一个复杂任务', hint: '多步计划 · 逐条执行' },
];

function DisclosureRow({
  glyph, label, summary, state = 'done', children,
}: {
  glyph: React.ReactNode;
  label: string;
  summary?: string;
  state?: 'running' | 'done' | 'error';
  children?: React.ReactNode;
}) {
  const [open, setOpen] = useState(false);
  return (
    <div className="dsh-disclosure" data-state={state}>
      <button type="button" className="dsh-disclosure-row" onClick={() => setOpen((o) => !o)}>
        <span className="dsh-disclosure-glyph">{glyph}</span>
        <span className="dsh-disclosure-label">{label}</span>
        {summary && <span className="dsh-disclosure-summary">{summary}</span>}
        <IcChevronDown size={12} className={'dsh-disclosure-chev' + (open ? ' open' : '')} />
      </button>
      {open && children && <div className="dsh-disclosure-body">{children}</div>}
    </div>
  );
}

const clock = (ts: number) =>
  new Date(ts).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });

/* -------------------------------------------------------------- 首页 */

export function EmptyHero({ onPick }: { onPick: (p: string) => void }) {
  return (
    <div className="dsh-home">
      <div className="dsh-home-inner">
        <div className="dsh-home-mark">
          <span className="glyph">✦</span>
          <span className="word">POCKETAGENT</span>
        </div>

        <h1 className="dsh-home-title">今天想让我<em>做点什么</em></h1>

        <div className="dsh-home-list">
          {SUGGESTIONS.map((s, i) => (
            <button key={i} type="button" className="dsh-home-item" onClick={() => onPick(s.title)}>
              <span className="ico"><s.icon size={15} /></span>
              <span className="tx">
                <span className="t1">{s.title}</span>
                <span className="t2">{s.hint}</span>
              </span>
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------ 消息 */

/** 把用户消息里内联的附件块拆出来：正文只显示文本，附件名单独用 chip 展示。 */
function splitUserContent(content: string) {
  const attachments: string[] = [];
  let text = String(content || '');
  text = text.replace(/\n\n【附件：([^】]+)】\n```[\s\S]*?```/g, (_m, name) => { attachments.push(name); return ''; });
  text = text.replace(/\n\n【附件：([^】]+)】（[^）]*）/g, (_m, name) => { attachments.push(name); return ''; });
  return { text: text.trim(), attachments };
}

function UserBubble({ content, at }: { content: string; at: number }) {
  const [copied, setCopied] = useState(false);
  const { text, attachments } = splitUserContent(content);
  return (
    <div className="dsh-user-row">
      <div className="dsh-user-stack">
        {text ? <div className="dsh-user-bubble">{text}</div> : null}
        {attachments.length > 0 && (
          <div className="dsh-user-attach">
            {attachments.map((n, i) => (
              <span className="dsh-attach-chip" key={i}><IcNote size={11} /> <span className="nm">{n}</span></span>
            ))}
          </div>
        )}
      </div>
      <div className="dsh-user-actions">
        <button className="dsh-mini" title="复制"
          onClick={async () => {
            await window.pocket?.native?.clipboardWrite?.(content);
            setCopied(true); setTimeout(() => setCopied(false), 1200);
          }}>
          {copied ? <span className="ok">已复制</span> : <IcCopy size={13} />}
        </button>
        <span className="dsh-time">{clock(at)}</span>
      </div>
    </div>
  );
}

function AssistantBlock({
  content, reasoning, tools, cards, streaming, error, runningText, onPrompt, at, modelName, onRegenerate,
}: {
  content: string;
  reasoning?: string;
  tools?: any[];
  cards?: any[];
  streaming?: boolean;
  error?: boolean;
  runningText?: string;
  onPrompt?: (t: string) => void;
  at?: number;
  modelName?: string;
  onRegenerate?: () => void;
}) {
  const [vote, setVote] = useState<0 | 1 | -1>(0);
  const hasBody = content || reasoning || tools?.length || cards?.length;

  // 交付物：从 desktop_save_file 的工具结果里提取已保存的文件路径
  const deliverables = (tools || [])
    .filter((t: any) => t && t.name === 'desktop_save_file' && !t.running && typeof t.result === 'string')
    .map((t: any) => {
      const s = String(t.result);
      const m = s.match(/已保存到\s*(.+?)\s*$/m) || s.match(/[A-Za-z]:\\[^\n]+/);
      return m ? m[1].trim() : null;
    })
    .filter(Boolean) as string[];

  return (
    <div className="dsh-assistant">
      {reasoning ? (
        <DisclosureRow
          glyph={<IcBrain size={13} />}
          label={streaming ? '正在思考' : '思考过程'}
          summary={streaming ? undefined : reasoning.length + ' 字'}
          state={streaming ? 'running' : 'done'}
        >
          <div className="dsh-reasoning">{reasoning}</div>
        </DisclosureRow>
      ) : null}

      {!!tools?.length && (
        <div>
          {tools.map((t: any, i: number) => (
            <DisclosureRow
              key={i}
              glyph={<IcWrench size={13} />}
              label={t.name || '工具'}
              summary={t.running ? '执行中' : t.ok === false ? '失败' : '完成'}
              state={t.running ? 'running' : t.ok === false ? 'error' : 'done'}
            >
              {t.result ? <pre className="dsh-tool-pre">{String(t.result).slice(0, 1500)}</pre> : null}
            </DisclosureRow>
          ))}
        </div>
      )}

      {content ? (
        <div className="dsh-content">
          <Markdown text={content} className="md dsh-md" />
          {streaming && <span className="dsh-caret" />}
        </div>
      ) : null}

      {streaming && !hasBody && (
        <div className="dsh-running">
          <div className="dsh-running-divider" />
          <div className="dsh-running-content">
            <span className="dsh-running-icon"><IcSpark size={14} /></span>
            <span className="dsh-running-text">{runningText || '正在思考…'}</span>
          </div>
        </div>
      )}

      {cards?.map((c: any, i: number) => (
        <div className="dsh-card-host" key={i}>
          <CardView card={c} onPrompt={onPrompt} />
        </div>
      ))}

      {!!deliverables.length && (
        <div className="dsh-deliverables">
          <div className="dsh-dlv-head"><IcFolder size={13} /> 产出文件 · {deliverables.length}</div>
          {deliverables.map((p, i) => (
            <div className="dsh-dlv-row" key={i}>
              <span className="ic"><IcNote size={13} /></span>
              <span className="nm" title={p}>{p.split(/[\\/]/).pop()}</span>
              <button className="dsh-dlv-btn" title="打开" onClick={() => window.pocket?.native?.openPath?.(p)}>打开</button>
              <button className="dsh-dlv-btn" title="定位" onClick={() => window.pocket?.native?.revealPath?.(p)}>定位</button>
            </div>
          ))}
        </div>
      )}

      {/* 消息操作行：点赞 / 点踩 / 复制 / 重新生成 + 模型名 + 时间
          —— 对齐截图里每条回答底部的工具条 */}
      {!streaming && hasBody && (
        <div className="dsh-msg-actions">
          <button className={'dsh-act' + (vote === 1 ? ' on' : '')} title="有帮助"
            onClick={() => setVote((v) => (v === 1 ? 0 : 1))}><IcThumbUp size={12} /></button>
          <button className={'dsh-act' + (vote === -1 ? ' on' : '')} title="没帮助"
            onClick={() => setVote((v) => (v === -1 ? 0 : -1))}><IcThumbDown size={12} /></button>
          <button className="dsh-act" title="复制"
            onClick={() => window.pocket?.native?.clipboardWrite?.(content || '')}>
            <IcCopy size={12} />
          </button>
          <button className="dsh-act" title="重新生成" onClick={() => onRegenerate?.()}><IcRefresh size={12} /></button>
          <span className="dsh-act-meta">{modelName || '模型'}</span>
          <span className="dsh-act-time">{at ? clock(at) : ''}</span>
        </div>
      )}

      {error && (
        <div className="dsh-turn-error">
          <span className="dot" />
          <span className="msg">本轮出现错误，可重试</span>
        </div>
      )}
    </div>
  );
}

/* ------------------------------------------------------------ 右侧栏（多面板：会话 / 文件 / 预览 / 计划） */

const fmtSize = (n: number) => {
  if (!n) return '';
  if (n < 1024) return n + ' B';
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB';
  return (n / 1024 / 1024).toFixed(1) + ' MB';
};

function ChatAside({ store, open, onClose }: { store: Store; open: boolean; onClose: () => void }) {
  const snap = store.snap;
  const convId = snap.settings.activeConversationId;
  const conv = snap.conversations.find((c: any) => c.id === convId);
  const profile = snap.profiles.find((p: any) => p.id === snap.settings.activeProfileId);
  const msgCount = snap.messages.filter((m: any) => m.conversationId === convId).length;

  const [tab, setTab] = useState<'info' | 'files' | 'preview' | 'plan'>('info');
  const [listing, setListing] = useState<any>(null);
  const [loading, setLoading] = useState(false);
  const [file, setFile] = useState<any>(null);
  const [preview, setPreview] = useState<any>(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [full, setFull] = useState(false);
  const [width, setWidth] = useState(300);
  const [q, setQ] = useState('');

  const loadDir = async (dir?: string | null) => {
    setLoading(true);
    try {
      const r = await window.pocket?.native?.listDir?.(dir ?? listing?.path ?? null);
      setListing(r);
    } catch (e: any) {
      setListing({ ok: false, error: String(e?.message || e), entries: [] });
    }
    setLoading(false);
  };

  useEffect(() => {
    if (open && !listing) loadDir(null);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const openFileEntry = async (entry: any) => {
    setFile(entry);
    setTab('preview');
    setPreview(null);
    setPreviewLoading(true);
    try {
      const r = await window.pocket?.native?.readFile?.(entry.path);
      setPreview(r);
    } catch (e: any) {
      setPreview({ ok: false, error: String(e?.message || e) });
    }
    setPreviewLoading(false);
  };

  const pickDir = async () => {
    try {
      const d = await window.pocket?.native?.pickDirectory?.();
      if (d) { setListing(null); await loadDir(d); }
    } catch { /* ignore */ }
  };

  // 当前会话进行中的计划（goal 工具写入 goals 集合）
  const activeGoal = (() => {
    const list = (snap.goals || []).filter((g: any) => g.conversationId === convId && !g.finished);
    list.sort((a: any, b: any) => b.id - a.id);
    return list[0];
  })();
  const steps: any[] = activeGoal?.steps || [];
  const planDone = steps.filter((s: any) => s.done).length;
  const planPct = steps.length ? Math.round((planDone / steps.length) * 100) : 0;

  const allEntries: any[] = listing?.entries || [];
  const entries = q.trim()
    ? allEntries.filter((e) => e.name.toLowerCase().includes(q.trim().toLowerCase()))
    : allEntries;

  return (
    <aside className={'dsh-aside' + (open ? ' open' : '') + (full ? ' full' : '')} style={open && !full ? { width } : undefined}>
      {open && !full && (
        <div className="dsh-aside-resizer" title="拖动调整宽度"
          onPointerDown={(e) => {
            e.preventDefault();
            const startX = e.clientX; const startW = width;
            const move = (ev: PointerEvent) => setWidth(Math.min(560, Math.max(240, startW + (startX - ev.clientX))));
            const up = () => { window.removeEventListener('pointermove', move); window.removeEventListener('pointerup', up); };
            window.addEventListener('pointermove', move); window.addEventListener('pointerup', up);
          }} />
      )}
      <div className="dsh-aside-head">
        <div className="dsh-aside-tabs">
          <button className={'dsh-aside-tab' + (tab === 'info' ? ' on' : '')} onClick={() => setTab('info')}><IcSpark size={12} /> 会话</button>
          <button className={'dsh-aside-tab' + (tab === 'files' ? ' on' : '')} onClick={() => { setTab('files'); if (!listing) loadDir(null); }}><IcFolder size={12} /> 文件</button>
          <button className={'dsh-aside-tab' + (tab === 'preview' ? ' on' : '')} onClick={() => setTab('preview')}><IcCode size={12} /> 预览</button>
          <button className={'dsh-aside-tab' + (tab === 'plan' ? ' on' : '')} onClick={() => setTab('plan')}><IcBook size={12} /> 计划</button>
        </div>
        <div className="dsh-aside-ctrls">
          <button className="dsh-aside-ctrl" title={full ? '退出全屏' : '全屏'} onClick={() => setFull((f) => !f)}><IcMaximize size={12} /></button>
          <button className="dsh-aside-ctrl" title="收起" onClick={onClose}><IcX size={12} /></button>
        </div>
      </div>

      <div className="dsh-aside-body">
        {tab === 'info' && (
          <>
            <div className="dsh-info-row">
              <span className="dsh-info-key">标题</span>
              <span className="dsh-info-val">{conv?.title || '新会话'}</span>
            </div>
            <div className="dsh-info-row">
              <span className="dsh-info-key">消息数</span>
              <span className="dsh-info-val">{msgCount}</span>
            </div>
            <div className="dsh-info-row">
              <span className="dsh-info-key">模型</span>
              <span className="dsh-info-val">{profile?.model || '未配置'}</span>
            </div>
            <div className="dsh-info-row">
              <span className="dsh-info-key">接口</span>
              <span className="dsh-info-val mono">{profile?.baseUrl || '—'}</span>
            </div>
            <div className="dsh-info-row">
              <span className="dsh-info-key">创建时间</span>
              <span className="dsh-info-val">
                {conv?.createdAt ? new Date(conv.createdAt).toLocaleString('zh-CN') : '—'}
              </span>
            </div>
            <div className="dsh-info-row">
              <span className="dsh-info-key">存储</span>
              <span className="dsh-info-val mono">session.v1.jsonl</span>
            </div>
          </>
        )}

        {tab === 'files' && (
          <div className="dsh-files">
            <div className="dsh-files-bar">
              <button className="dsh-files-btn" title="上一级" disabled={!listing?.parent} onClick={() => loadDir(listing?.parent)}>
                <IcChevron size={13} className="dsh-chev-up" />
              </button>
              <span className="dsh-files-path" title={listing?.path || ''}>{listing?.path || '（默认目录）'}</span>
              <button className="dsh-files-btn" title="选择文件夹" onClick={pickDir}><IcFolder size={13} /></button>
              <button className="dsh-files-btn" title="刷新" onClick={() => loadDir(listing?.path || null)}><IcRefresh size={13} /></button>
            </div>
            <div className="dsh-files-search">
              <IcSearch size={12} />
              <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="筛选文件" />
              {q ? <button onClick={() => setQ('')} title="清除"><IcX size={11} /></button> : null}
            </div>
            {loading ? (
              <div className="dsh-aside-empty">读取中…</div>
            ) : listing && listing.ok === false ? (
              <div className="dsh-aside-empty">无法读取：{listing.error}<br />可点上方文件夹图标换个目录。</div>
            ) : allEntries.length === 0 ? (
              <div className="dsh-aside-empty">这个目录是空的。<br />AI 用 desktop_save_file 保存的文件默认在 文档/PocketAgent。</div>
            ) : entries.length === 0 ? (
              <div className="dsh-aside-empty">没有匹配「{q}」的文件。</div>
            ) : (
              <div className="dsh-file-list">
                {entries.map((e) => (
                  <button key={e.path} className="dsh-file-row" onClick={() => (e.isDir ? loadDir(e.path) : openFileEntry(e))}>
                    <span className={'dsh-file-ico' + (e.isDir ? ' dir' : '')}>{e.isDir ? <IcFolder size={14} /> : <IcNote size={14} />}</span>
                    <span className="dsh-file-name" title={e.name}>{e.name}</span>
                    <span className="dsh-file-meta">{e.isDir ? '' : fmtSize(e.size)}</span>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {tab === 'preview' && (
          !file ? (
            <div className="dsh-aside-empty">在「文件」里点一个文件即可预览。<br />支持 Markdown / 文本 / 图片。</div>
          ) : previewLoading ? (
            <div className="dsh-aside-empty">载入中…</div>
          ) : preview && preview.ok === false ? (
            <div className="dsh-aside-empty">无法预览：{preview.error}</div>
          ) : (
            <div className="dsh-preview">
              <div className="dsh-preview-head">
                <span className="dsh-preview-name" title={file.name}>{file.name}</span>
                <span className="dsh-preview-meta">{fmtSize(preview?.size || file.size)}</span>
              </div>
              {preview?.kind === 'image' ? (
                <div className="dsh-preview-imgwrap"><img alt={file.name} src={`data:${preview.mime};base64,${preview.base64}`} /></div>
              ) : preview?.kind === 'text' ? (
                /\.(md|markdown)$/i.test(file.name)
                  ? <div className="dsh-preview-md"><Markdown text={preview.text || ''} className="md dsh-md" /></div>
                  : <pre className="dsh-preview-text">{preview.text || ''}</pre>
              ) : (
                <div className="dsh-aside-empty">该类型（{String(file.name).split('.').pop()}）不支持内嵌预览。</div>
              )}
              {preview?.truncated && <div className="dsh-preview-note">文件较大，仅显示前 300KB。</div>}
            </div>
          )
        )}

        {tab === 'plan' && (
          !activeGoal ? (
            <div className="dsh-aside-empty">当前会话还没有进行中的计划。<br />让 AI 用 goal 工具排计划后会出现在这里。</div>
          ) : (
            <div className="dsh-plan">
              <div className="dsh-plan-title">{activeGoal.emoji || '🎯'} {activeGoal.title}</div>
              <div className="dsh-plan-progress">
                <div className="bar"><i style={{ width: planPct + '%' }} /></div>
                <span>{planDone}/{steps.length}</span>
              </div>
              {steps.map((s: any, i: number) => (
                <div className={'dsh-plan-step' + (s.done ? ' done' : '')} key={i}>
                  <span className="mk">{s.done ? <IcCheck size={11} /> : i + 1}</span>
                  <span className="tx">{s.title}{s.note ? <em> · {s.note}</em> : null}</span>
                </div>
              ))}
            </div>
          )
        )}
      </div>
    </aside>
  );
}

/* -------------------------------------------------------- 输入区堆叠卡 */

function DockCard({
  icon, title, summary, children,
}: {
  icon: React.ReactNode;
  title: string;
  summary?: string;
  children?: React.ReactNode;
}) {
  const [open, setOpen] = useState(true);
  return (
    <div className="dsh-dock-card">
      <button type="button" className="dsh-dock-head" onClick={() => setOpen((o) => !o)}>
        <span className="ic">{icon}</span>
        <span className="tt">{title}</span>
        {summary && <span className="sm">{summary}</span>}
        <IcChevronDown size={11} className={'chev' + (open ? ' open' : '')} />
      </button>
      {open && children && <div className="dsh-dock-body">{children}</div>}
    </div>
  );
}

/* ------------------------------------------------------------ 主体 */

export function ChatView({ store, setPage }: { store: Store; setPage?: (p: string) => void }) {
  const { snap, messages, busy, status, liveContent, liveReasoning, liveTools, liveCards,
    liveMsgIds, sessionTokens } = store;
  const convId = snap.settings.activeConversationId;
  const conv = snap.conversations.find((c) => c.id === convId);
  const msgList = messages.filter((m) => m.conversationId === convId);
  const running = !!busy[convId];
  const profile = snap.profiles.find((p) => p.id === snap.settings.activeProfileId);

  const [text, setText] = useState('');
  const [asideOpen, setAsideOpen] = useState(false);
  const [modelMenu, setModelMenu] = useState(false);
  const [jobsMenu, setJobsMenu] = useState(false);
  const [attachments, setAttachments] = useState<any[]>([]);
  const [trigger, setTrigger] = useState<{ kind: '/' | '@'; query: string; start: number } | null>(null);
  const [triggerSel, setTriggerSel] = useState(0);
  const [atFiles, setAtFiles] = useState<any[]>([]);
  const [showToBottom, setShowToBottom] = useState(false);
  const taRef = useRef<HTMLTextAreaElement>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const stick = useRef(true);

  const sContent = liveContent[convId];
  const sReasoning = liveReasoning[convId];
  const sTools = liveTools[convId] || [];
  const sCards = liveCards[convId] || [];
  const liveId = liveMsgIds[convId];

  useEffect(() => {
    const el = scrollRef.current;
    if (el && stick.current) el.scrollTop = el.scrollHeight;
  }, [msgList.length, sContent, sTools.length, sCards.length, running]);

  const onScroll = () => {
    const el = scrollRef.current;
    if (!el) return;
    const near = el.scrollHeight - el.scrollTop - el.clientHeight < 80;
    stick.current = near;
    setShowToBottom(!near);
  };

  const doSend = async () => {
    const t = text.trim();
    if (!t && attachments.length === 0) return;
    let full = t;
    if (attachments.length) {
      let block = '';
      for (const a of attachments) {
        try {
          const r = await window.pocket?.native?.readFile?.(a.path);
          if (r?.ok && r.kind === 'text' && r.text) {
            block += `\n\n【附件：${a.name}】\n\`\`\`\n${String(r.text).slice(0, 20000)}\n\`\`\``;
          } else {
            block += `\n\n【附件：${a.name}】（${r?.kind === 'image' ? '图片' : '文件'}，路径：${a.path}）`;
          }
        } catch {
          block += `\n\n【附件：${a.name}】（路径：${a.path}）`;
        }
      }
      full = (t + block).trim();
    }
    setText('');
    setAttachments([]);
    if (taRef.current) taRef.current.style.height = 'auto';
    stick.current = true;
    await store.send(convId, full);
  };

  const autoGrow = () => {
    const el = taRef.current;
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = Math.min(el.scrollHeight, 200) + 'px';
  };

  const pick = (p: string) => {
    setText(p);
    taRef.current?.focus();
  };

  /* ---- composer：/ 命令 与 @ 引用 触发 ---- */
  const onInputChange = (val: string) => {
    setText(val);
    autoGrow();
    const el = taRef.current;
    const pos = el ? (el.selectionStart ?? val.length) : val.length;
    const before = val.slice(0, pos);
    const m = before.match(/(?:^|\s)([/@])([^\s/@]*)$/);
    if (m) setTrigger({ kind: m[1] as '/' | '@', query: m[2], start: pos - m[2].length - 1 });
    else setTrigger(null);
  };

  const pickAttach = async () => {
    try {
      const files = await window.pocket?.native?.pickFiles?.();
      if (files?.length) setAttachments((a) => [...a, ...files]);
    } catch { /* ignore */ }
  };

  const commandList = [
    { key: 'new', icon: <IcPlus size={13} />, title: '新建对话', desc: '开启一个新会话', run: async () => { await store.newConversation(); setPage?.('chat'); } },
    { key: 'clear', icon: <IcTrash size={13} />, title: '清空对话', desc: '清空当前会话的消息', run: async () => { await window.pocket?.db?.clearMessages?.(convId); await store.refresh(); } },
    { key: 'plan', icon: <IcNote size={13} />, title: '切换计划模式', desc: '自动 → 总是 → 关闭', run: async () => { const order = ['AUTO', 'ALWAYS', 'OFF']; const cur = snap.settings.planMode || 'AUTO'; const next = order[(order.indexOf(cur) + 1) % order.length]; await store.setSetting('planMode', next); store.toast('计划模式：' + next, 'ok'); } },
    { key: 'speed', icon: <IcBrain size={13} />, title: '切换专家/快速', desc: '更强推理或更快响应', run: async () => { await store.setSetting('speedMode', snap.settings.speedMode === 'EXPERT' ? 'FAST' : 'EXPERT'); } },
    { key: 'settings', icon: <IcSettings size={13} />, title: '打开设置', desc: '配置模型与运行方式', run: async () => { setPage?.('settings'); } },
  ];

  const menuItems: any[] = (() => {
    if (!trigger) return [];
    const q = trigger.query.toLowerCase();
    if (trigger.kind === '/') return commandList.filter((c) => c.title.toLowerCase().includes(q) || c.key.includes(q));
    const files = (atFiles || [])
      .filter((e: any) => !e.isDir && e.name.toLowerCase().includes(q))
      .slice(0, 8)
      .map((e: any) => ({ key: 'f:' + e.path, icon: <IcNote size={13} />, title: e.name, desc: e.path, insert: '@' + e.name }));
    const convs = snap.conversations
      .filter((c: any) => c.title.toLowerCase().includes(q))
      .slice(0, 6)
      .map((c: any) => ({ key: 'c:' + c.id, icon: <IcChat size={13} />, title: c.title, desc: '对话引用', insert: '@[' + c.title + ']' }));
    return [...convs, ...files];
  })();

  const applyMenuItem = (c: any) => {
    if (!c || !trigger) return;
    const before = text.slice(0, trigger.start);
    if (trigger.kind === '/') {
      setText(before);
      c.run?.();
    } else {
      setText(before + (c.insert || ''));
    }
    setTrigger(null);
    setTriggerSel(0);
    requestAnimationFrame(() => taRef.current?.focus());
  };

  useEffect(() => {
    if (trigger?.kind === '@' && atFiles.length === 0) {
      window.pocket?.native?.listDir?.(null).then((r: any) => setAtFiles(r?.entries || [])).catch(() => {});
    }
  }, [trigger, atFiles.length]);

  useEffect(() => { setTriggerSel(0); }, [trigger?.kind, trigger?.query]);

  const scrollToBottom = () => {
    const el = scrollRef.current;
    if (el) { el.scrollTop = el.scrollHeight; stick.current = true; setShowToBottom(false); }
  };

  /* 轮次导航数据：每对 用户提问 + 助手回答 = 一轮 */
  const turns: TurnItem[] = useMemo(() => {
    const out: TurnItem[] = [];
    let cur: TurnItem | null = null;
    for (const m of msgList) {
      if (m.role === 'user') {
        if (cur) out.push(cur);
        cur = { index: out.length, prompt: m.content, response: '' };
      } else if (cur) {
        cur.response = (cur.response ? cur.response + '\n' : '') + (m.content || '');
      }
    }
    if (cur) out.push(cur);
    if (running && out.length) out[out.length - 1].busy = true;
    if (out.length) out[out.length - 1].active = true;
    return out;
  }, [msgList, running]);

  const empty = msgList.length === 0 && !running && !sContent;
  const modeLabel = snap.settings.speedMode === 'EXPERT' ? '专家模式'
    : snap.settings.speedMode === 'TURBO' ? '极速模式' : '标准模式';

  // 当前会话进行中的计划 / 目标（goal 工具写入 goals 集合）
  const activeGoal = useMemo(() => {
    const gs = (snap.goals || []).filter((g: any) => g.conversationId === convId && !g.finished);
    gs.sort((a: any, b: any) => b.id - a.id);
    return gs[0];
  }, [snap.goals, convId]);
  const planSteps: any[] = activeGoal?.steps || [];
  const planDone = planSteps.filter((s: any) => s.done).length;
  const queuedHere = store.queued[convId] || [];
  const runningConvs = useMemo(
    () => Object.entries(busy).filter(([, v]) => v).map(([id]) => snap.conversations.find((c: any) => c.id === Number(id))).filter(Boolean) as any[],
    [busy, snap.conversations]
  );

  return (
    <div className="dsh-frame">
      <div className="dsh-head">
        <div className="dsh-head-main">
          <div className="dsh-head-title">{conv?.title || '新会话'}</div>
          <button className="dsh-mode-chip"
            onClick={() => store.setSetting('speedMode', snap.settings.speedMode === 'EXPERT' ? 'FAST' : 'EXPERT')}
            title="切换模式">
            <IcBrain size={12} /> {modeLabel}
          </button>
          {runningConvs.length > 0 && (<div className="dsh-head-menu-wrap">
            <button className="dsh-jobs-inline" onClick={() => { setJobsMenu((v) => !v); setModelMenu(false); }} title="后台任务">
              <span className="dsh-jobs-ring" /> {runningConvs.length} 个后台任务
            </button>
            {jobsMenu && (<>
              <div className="dsh-menu-mask" onClick={() => setJobsMenu(false)} />
              <div className="dsh-menu dsh-jobs-menu" style={{ left: 0, top: 30 }}>
                <div className="dsh-menu-label">后台任务</div>
                {runningConvs.length === 0 && <div className="dsh-menu-item" style={{ color: 'var(--ds-label-caption)' }}>当前没有运行中的任务</div>}
                {runningConvs.map((c: any) => (
                  <div key={c.id} className="dsh-job-row">
                    <button className="dsh-job-main" onClick={async () => { await store.setSetting('activeConversationId', c.id); setJobsMenu(false); }}>
                      <span className="dsh-job-dot" />
                      <span className="dsh-job-txt">
                        <span className="t">{c.title || ('对话 ' + c.id)}</span>
                        <span className="s">{c.id === snap.settings.activeConversationId && status?.text ? status.text : '运行中…'}</span>
                      </span>
                    </button>
                    <button className="dsh-job-stop" title="停止" onClick={() => store.cancel(c.id)}><IcStop size={12} /></button>
                  </div>
                ))}
              </div>
            </>)}
          </div>)}
          {running && status?.text ? <span className="dsh-head-run">{status.text}</span> : null}
        </div>
        <div className="dsh-head-actions">
          {/* 右栏开合 */}
          <button className={'icon-only' + (asideOpen ? ' on' : '')}
            onClick={() => setAsideOpen((o) => !o)}
            title="右侧栏">
            <IcSidebar size={14} />
          </button>
        </div>
      </div>

      <div style={{ display: 'flex', flex: 1, minHeight: 0, position: 'relative' }}>
        <div style={{ flex: 1, minWidth: 0, position: 'relative', display: 'flex', flexDirection: 'column' }}>
          <TurnNavigator items={turns} />

          <div className="dsh-scroll" ref={scrollRef} onScroll={onScroll}>
            {empty ? (
              <EmptyHero onPick={pick} />
            ) : (
              <div className="dsh-column">
                {msgList.map((m) =>
                  m.role === 'user' ? (
                    <div key={m.id} className="is-user">
                      <UserBubble content={m.content} at={m.createdAt} />
                    </div>
                  ) : (
                    <div key={m.id} className="is-response">
                      <AssistantBlock
                        content={m.content}
                        reasoning={m.reasoning}
                        tools={m.id === liveId && sTools.length ? sTools : (m.toolCalls as any)}
                        cards={m.cards as any}
                        error={m.isError}
                        onPrompt={pick}
                        at={m.createdAt}
                        modelName={profile?.model}
                        onRegenerate={() => store.regenerate(convId)}
                      />
                    </div>
                  )
                )}

                {running && (
                  <div className="is-response">
                    <AssistantBlock
                      content={sContent || ''}
                      reasoning={sReasoning || undefined}
                      tools={sTools}
                      cards={sCards}
                      streaming
                      runningText={status?.text}
                      onPrompt={pick}
                    />
                  </div>
                )}
              </div>
            )}
          </div>

          {showToBottom && !empty && (
            <div className="dsh-to-bottom-slot">
              <button className="dsh-to-bottom" onClick={scrollToBottom} title="回到底部">
                <IcChevronDown size={15} />
              </button>
            </div>
          )}

          <div className="dsh-composer-outer">
            {(activeGoal || queuedHere.length > 0) && (
              <div className="dsh-dock">
                {activeGoal && (
                  <DockCard icon={<IcSpark size={12} />} title="目标" summary={activeGoal.title}>
                    <div className="dsh-goal-line">
                      <span className="dsh-goal-name">{activeGoal.emoji || '🎯'} {activeGoal.title}</span>
                      <span className="dsh-goal-prog">{planDone}/{planSteps.length}</span>
                    </div>
                  </DockCard>
                )}
                {activeGoal && planSteps.length > 0 && (
                  <DockCard icon={<IcCheck size={12} />} title="计划" summary={`${planDone}/${planSteps.length} 步`}>
                    {planSteps.map((s: any, i: number) => (
                      <div className={'dsh-dock-step' + (s.done ? ' done' : '')} key={i}>
                        <span className="mk">{s.done ? <IcCheck size={10} /> : i + 1}</span>
                        <span className="tx">{s.title}{s.note ? ` · ${s.note}` : ''}</span>
                      </div>
                    ))}
                  </DockCard>
                )}
                {queuedHere.length > 0 && (
                  <DockCard icon={<IcClock size={12} />} title="排队" summary={`${queuedHere.length} 条`}>
                    {queuedHere.map((qq: any) => (
                      <div className="dsh-dock-queue" key={qq.id}>
                        <span className="tx">{qq.text}</span>
                        <button className="dsh-dock-remove" title="移除" onClick={() => store.removeQueued(convId, qq.id)}><IcX size={11} /></button>
                      </div>
                    ))}
                  </DockCard>
                )}
              </div>
            )}
            {trigger && menuItems.length > 0 && (
              <div className="dsh-trigger-menu">
                <div className="dsh-trigger-head">{trigger.kind === '/' ? '命令' : '引用'}</div>
                {menuItems.map((c: any, i: number) => (
                  <button key={c.key} className={'dsh-trigger-item' + (i === triggerSel ? ' on' : '')}
                    onMouseEnter={() => setTriggerSel(i)} onClick={() => applyMenuItem(c)}>
                    <span className="ic">{c.icon}</span>
                    <span className="tx"><span className="t">{c.title}</span><span className="d">{c.desc}</span></span>
                  </button>
                ))}
              </div>
            )}
            <div className="dsh-composer-wrap">
              <div className="dsh-composer">
                {attachments.length > 0 && (
                  <div className="dsh-attach-chips">
                    {attachments.map((a: any) => (
                      <span className="dsh-attach-chip" key={a.path}>
                        <IcNote size={11} /> <span className="nm" title={a.name}>{a.name}</span>
                        <button className="x" title="移除" onClick={() => setAttachments((list) => list.filter((x) => x.path !== a.path))}><IcX size={10} /></button>
                      </span>
                    ))}
                  </div>
                )}
                <textarea
                  ref={taRef}
                  rows={1}
                  value={text}
                  placeholder="给 PocketAgent 发消息… 输入 / 命令 或 @ 引用"
                  onChange={(e) => onInputChange(e.target.value)}
                  onKeyDown={(e) => {
                    if (menuItems.length) {
                      if (e.key === 'ArrowDown') { e.preventDefault(); setTriggerSel((s) => (s + 1) % menuItems.length); return; }
                      if (e.key === 'ArrowUp') { e.preventDefault(); setTriggerSel((s) => (s - 1 + menuItems.length) % menuItems.length); return; }
                      if (e.key === 'Enter') { e.preventDefault(); applyMenuItem(menuItems[triggerSel] || menuItems[0]); return; }
                      if (e.key === 'Escape') { e.preventDefault(); setTrigger(null); return; }
                    }
                    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); doSend(); }
                  }}
                />
                <div className="dsh-composer-row">
                  <button className="dsh-tool" title="添加附件" onClick={pickAttach}>
                    <IcPlus size={13} /> 附件
                  </button>
                  <button className={'dsh-tool' + (snap.settings.enableUtilityTools ? ' on' : '')}
                    onClick={() => store.setSetting('enableUtilityTools', !snap.settings.enableUtilityTools)}>
                    <IcWrench size={13} /> 工具
                  </button>
                  <button className={'dsh-tool' + (snap.settings.enableDesktopTools ? ' on' : '')}
                    onClick={() => store.setSetting('enableDesktopTools', !snap.settings.enableDesktopTools)}>
                    <IcGlobe size={13} /> 桌面
                  </button>
                  <button className={'dsh-tool' + (snap.settings.enableMcpTools ? ' on' : '')}
                    onClick={() => store.setSetting('enableMcpTools', !snap.settings.enableMcpTools)}>
                    <IcSpark size={13} /> MCP
                  </button>
                  <div style={{ flex: 1 }} />
                  {running && (
                    <button className="dsh-send stop" onClick={() => store.cancel(convId)} title="停止">
                      <IcStop size={15} />
                    </button>
                  )}
                  {text.trim() && (
                    <button className="dsh-send" onClick={doSend} title={running ? '加入队列' : '发送'}>
                      <IcSend size={15} />
                    </button>
                  )}
                </div>

                {/* 第二行：安全权限 + 模型选择 + 字数（对齐截图） */}
                <div className="dsh-composer-extra">
                  <button className="dsh-tool" title="安全与权限（待接入）">
                    <IcShield size={12} /> 安全权限
                  </button>
                  <button className="dsh-model-pick" title="切换模型（去设置）">
                    <span className="nm">{profile?.model || '未配置模型'}</span>
                    <span style={{ opacity: .6, fontSize: 10 }}>High</span>
                    <IcChevronDown size={10} />
                  </button>
                  <span className="dsh-char-count">{text.length || 0}</span>
                </div>
              </div>
              <div className="dsh-composer-foot">
                点 + 添加任务 / 代理任务 / 命令 / 文件或对话
              </div>
            </div>
          </div>

          {/* 底部状态条：连接 · 生成速度 · 保存 · 缩放 */}
          <div className="dsh-statusbar">
            <span className="sys"><span className="dot" /> 已连接</span>
            <span className="sys">
              <IcZap size={10} />
              <span className="val">{running ? '生成中' : '就绪'}</span>
            </span>
            {sessionTokens > 0 && (
              <span className="sys">
                <span className="val">{Math.round(sessionTokens / Math.max(1, Math.round(sessionTokens / 180)))}</span> tok/s
              </span>
            )}
            <span className="spacer" />
            <span className="sys">已保存 <span className="val">100%</span></span>
            <span className="sys">缩放 <span className="val">100%</span></span>
          </div>
        </div>

        <ChatAside store={store} open={asideOpen} onClose={() => setAsideOpen(false)} />
      </div>
    </div>
  );
}
