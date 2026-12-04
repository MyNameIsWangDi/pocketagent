import { useCallback, useEffect, useRef, useState } from 'react';
import type { AgentEvent, Conversation, Message, Snapshot } from './types';
import { api } from './api';

const EMPTY: Snapshot = {
  conversations: [], messages: [], profiles: [], tools: [], mcpServers: [], miniApps: [],
  notes: [], ledger: [], reminders: [], goals: [], skills: [], personas: [], usage: [],
  settings: {
    themeMode: 'dark', activeProfileId: 0, activeConversationId: 0, expertMode: false,
    expertMaxSteps: 24, speedMode: 'FAST', planMode: 'AUTO',
    enableUtilityTools: true, enableDesktopTools: true, enableCustomTools: true, enableMcpTools: true,
    sidebarCollapsed: false
  }
};

export function useStore() {
  const [snap, setSnap] = useState<Snapshot>(EMPTY);
  const [ready, setReady] = useState(false);
  const [busy, setBusy] = useState<Record<number, boolean>>({});
  const [status, setStatus] = useState<{ text: string; step?: number; maxSteps?: number } | null>(null);
  const [liveContent, setLiveContent] = useState<Record<number, string>>({});
  const [liveReasoning, setLiveReasoning] = useState<Record<number, string>>({});
  const [liveTools, setLiveTools] = useState<Record<number, any[]>>({});
  const [liveCards, setLiveCards] = useState<Record<number, any[]>>({});
  const [liveMsgIds, setLiveMsgIds] = useState<Record<number, number>>({});
  const [sessionTokens, setSessionTokens] = useState(0);
  const [toasts, setToasts] = useState<{ id: number; text: string; kind: string }[]>([]);
  const toastId = useRef(1);

  /* 同一个对话正在跑时，新消息进入本地队列（对齐 dsh 的 Queue） */
  const [queued, setQueued] = useState<Record<number, { id: number; text: string }[]>>({});
  const qid = useRef(1);
  const busyRef = useRef<Record<number, boolean>>({});
  const queuedRef = useRef(queued);
  const sendRef = useRef<((cid: number, text: string) => Promise<boolean>) | null>(null);

  const toast = useCallback((text: string, kind = 'info') => {
    const id = toastId.current++;
    setToasts((t) => [...t, { id, text, kind }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 3200);
  }, []);

  useEffect(() => { queuedRef.current = queued; }, [queued]);
  useEffect(() => { busyRef.current = busy; }, [busy]);

  const enqueue = useCallback((conversationId: number, text: string) => {
    const id = qid.current++;
    setQueued((q) => ({ ...q, [conversationId]: [...(q[conversationId] || []), { id, text }] }));
  }, []);

  const removeQueued = useCallback((conversationId: number, id: number) => {
    setQueued((q) => ({ ...q, [conversationId]: (q[conversationId] || []).filter((x) => x.id !== id) }));
  }, []);

  /** 一轮结束后自动发出队列里的下一条（等 80ms 让 agent 释放 running 锁）。 */
  const flushQueue = useCallback((conversationId: number) => {
    const q = queuedRef.current[conversationId] || [];
    if (!q.length) return;
    const [head, ...rest] = q;
    setQueued((all) => ({ ...all, [conversationId]: rest }));
    setTimeout(() => { sendRef.current?.(conversationId, head.text); }, 80);
  }, []);

  const refresh = useCallback(async () => {
    const s = await api().db.snapshot();
    setSnap(s);
    setReady(true);
    return s;
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  /* agent event stream */
  useEffect(() => {
    if (!api()?.agent?.onEvent) return;
    const off = api().agent.onEvent((evt: AgentEvent) => {
      const cid = evt.conversationId;
      switch (evt.type) {
        /* ---- 持久事件 ---- */
        case 'turn/start':
          setBusy((b) => ({ ...b, [cid]: true }));
          setLiveContent((c) => ({ ...c, [cid]: '' }));
          setLiveReasoning((r) => ({ ...r, [cid]: '' }));
          setLiveTools((t) => ({ ...t, [cid]: [] }));
          setLiveCards((c) => ({ ...c, [cid]: [] }));
          // 乐观插入用户消息：不等本轮结束再刷新，发送后立刻显示出来
          if (evt.userMessageId && evt.input && typeof evt.input.text === 'string') {
            setSnap((prev) => {
              if (prev.messages.some((m) => m.id === evt.userMessageId)) return prev;
              const msg: Message = {
                id: evt.userMessageId,
                conversationId: cid,
                role: 'user',
                content: evt.input.text,
                createdAt: evt.at || Date.now()
              };
              return { ...prev, messages: [...prev.messages, msg] };
            });
          }
          break;

        case 'assistant/created':
          setLiveMsgIds((m) => ({ ...m, [cid]: evt.messageId }));
          break;

        case 'step/start':
          setStatus({
            text: evt.stepNo === 1 ? '正在思考…' : `第 ${evt.stepNo} 步`,
            step: evt.stepNo,
            maxSteps: evt.maxSteps
          });
          break;

        /* ---- 实时事件：三段式 assistant-stream ---- */
        case 'agent/assistant-stream':
          if (evt.phase === 'start') {
            // 新一步开始：重置本步的实时缓冲，避免叠加
            setLiveContent((c) => ({ ...c, [cid]: '' }));
            setLiveReasoning((r) => ({ ...r, [cid]: '' }));
          } else if (evt.phase === 'chunk') {
            if (evt.kind === 'content') {
              setLiveContent((c) => ({ ...c, [cid]: (c[cid] || '') + evt.text }));
            } else {
              setLiveReasoning((r) => ({ ...r, [cid]: (r[cid] || '') + evt.text }));
            }
          }
          break;

        case 'tool/call':
          setLiveTools((t) => ({
            ...t,
            [cid]: [...(t[cid] || []), { name: evt.name, args: evt.arguments, running: true }]
          }));
          break;

        case 'tool/result':
          setLiveTools((t) => {
            const arr = (t[cid] || []).slice();
            for (let i = arr.length - 1; i >= 0; i--) {
              if (arr[i].name === evt.name && arr[i].running) {
                arr[i] = { ...arr[i], running: false, ok: evt.ok, result: evt.result };
                break;
              }
            }
            return { ...t, [cid]: arr };
          });
          break;

        case 'card':
          setLiveCards((c) => ({ ...c, [cid]: [...(c[cid] || []), evt.card] }));
          break;

        case 'plan':
          break;

        case 'usage':
          setSessionTokens(evt.sessionTokens || 0);
          break;

        case 'status':
          setStatus({ text: evt.text, step: evt.step, maxSteps: evt.maxSteps });
          break;

        case 'turn/error':
          if (evt.code !== 'CANCELLED') toast(evt.message || '本轮出错', 'err');
          break;

        case 'error':
          toast(evt.message || '出错了', 'err');
          setBusy((b) => ({ ...b, [cid]: false }));
          refresh();
          break;

        case 'done':
          setBusy((b) => ({ ...b, [cid]: false }));
          setStatus(null);
          flushQueue(cid);
          refresh().then(() => {
            setLiveContent((c) => { const n = { ...c }; delete n[cid]; return n; });
            setLiveReasoning((r) => { const n = { ...r }; delete n[cid]; return n; });
            setLiveTools((t) => { const n = { ...t }; delete n[cid]; return n; });
            setLiveCards((c) => { const n = { ...c }; delete n[cid]; return n; });
          });
          break;

        default:
          break;
      }
    });
    return off;
  }, [refresh, toast, flushQueue]);

  const setSetting = useCallback(async (key: string, value: any) => {
    setSnap((s) => ({ ...s, settings: { ...s.settings, [key]: value } }));
    await api().db.setSetting(key, value);
  }, []);

  const newConversation = useCallback(async () => {
    const conv: Conversation = await api().db.createConversation({ title: '新的对话' });
    await refresh();
    await setSetting('activeConversationId', conv.id);
    return conv;
  }, [refresh, setSetting]);

  const deleteConversation = useCallback(async (id: number) => {
    await api().db.deleteConversation(id);
    await refresh();
  }, [refresh]);

  const send = useCallback(async (conversationId: number, text: string) => {
    const profile = snap.profiles.find((p) => p.id === snap.settings.activeProfileId) || snap.profiles[0];
    if (!profile) { toast('请先在「设置」里配置 API 模型', 'err'); return false; }
    if (busyRef.current[conversationId]) { enqueue(conversationId, text); return true; }
    const s = snap.settings;
    // 自动命名：默认标题的会话用首条消息命名（对齐 dsh 会话标题）
    const conv = snap.conversations.find((c) => c.id === conversationId);
    if (conv && /^(新的对话|新会话|你好)$/.test((conv.title || '').trim())) {
      const nt = text.trim().slice(0, 24);
      if (nt) { try { await window.pocket.db.updateConversation(conversationId, { title: nt }); } catch { /* ignore */ } }
    }
    setBusy((b) => ({ ...b, [conversationId]: true }));
    api().agent.send({
      conversationId,
      userText: text,
      profile,
      flags: {
        expertMode: s.expertMode,
        expertMaxSteps: s.expertMaxSteps,
        speedMode: s.speedMode,
        planMode: s.planMode,
        enableUtilityTools: s.enableUtilityTools,
        enableDesktopTools: s.enableDesktopTools,
        enableCustomTools: s.enableCustomTools,
        enableMcpTools: s.enableMcpTools
      }
    });
    return true;
  }, [snap.profiles, snap.settings, toast, enqueue]);
  sendRef.current = send;

  const regenerate = useCallback(async (conversationId: number) => {
    const profile = snap.profiles.find((p) => p.id === snap.settings.activeProfileId) || snap.profiles[0];
    if (!profile) { toast('请先配置模型', 'err'); return false; }
    if (busyRef.current[conversationId]) return false;
    const s = snap.settings;
    setBusy((b) => ({ ...b, [conversationId]: true }));
    // 乐观移除本轮旧的助手回复，避免重生成时旧答案还挂在界面上
    setSnap((prev) => {
      const conv = prev.messages.filter((m) => m.conversationId === conversationId);
      let lastUserIdx = -1;
      for (let i = conv.length - 1; i >= 0; i--) { if (conv[i].role === 'user') { lastUserIdx = i; break; } }
      if (lastUserIdx < 0) return prev;
      const keep = new Set(conv.slice(0, lastUserIdx + 1).map((m) => m.id));
      return { ...prev, messages: prev.messages.filter((m) => m.conversationId !== conversationId || keep.has(m.id)) };
    });
    api().agent.regenerate({
      conversationId,
      profile,
      flags: {
        expertMode: s.expertMode,
        expertMaxSteps: s.expertMaxSteps,
        speedMode: s.speedMode,
        planMode: s.planMode,
        enableUtilityTools: s.enableUtilityTools,
        enableDesktopTools: s.enableDesktopTools,
        enableCustomTools: s.enableCustomTools,
        enableMcpTools: s.enableMcpTools
      }
    });
    return true;
  }, [snap.profiles, snap.settings, toast]);

  const cancel = useCallback((conversationId: number) => {
    api().agent.cancel(conversationId);
    setBusy((b) => ({ ...b, [conversationId]: false }));
    setStatus(null);
  }, []);

  const messages = snap.messages;

  return {
    snap, setSnap, ready, refresh, busy, status, liveContent, liveReasoning, liveTools,
    liveCards, liveMsgIds, sessionTokens, toasts, toast, setSetting,
    newConversation, deleteConversation, send, regenerate, cancel, messages,
    queued, enqueue, removeQueued
  };
}

export type Store = ReturnType<typeof useStore>;

export function groupConversations(convs: Conversation[]) {
  const pinned = convs.filter((c) => c.pinned);
  const now = Date.now();
  const day = 86400000;
  const recent = convs.filter((c) => !c.pinned && now - c.updatedAt < day);
  const earlier = convs.filter((c) => !c.pinned && now - c.updatedAt >= day);
  return { pinned, recent, earlier };
}

export function relTime(ts: number) {
  const d = Date.now() - ts;
  if (d < 60000) return '刚刚';
  if (d < 3600000) return `${Math.floor(d / 60000)} 分钟前`;
  if (d < 86400000) return `${Math.floor(d / 3600000)} 小时前`;
  if (d < 604800000) return `${Math.floor(d / 86400000)} 天前`;
  return new Date(ts).toLocaleDateString('zh-CN');
}
