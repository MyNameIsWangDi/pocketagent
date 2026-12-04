import React, { useMemo, useState } from 'react';
import type { Store } from './store';
import { relTime } from './store';
import {
  IcPlus, IcSearch, IcChat, IcSettings, IcSidebar, IcMore, IcPin, IcTrash,
  IcSpark, IcMinimize, IcMaximize, IcX, IcFolder, IcChevronDown, IcChevron, IcLayers
} from './icons';

export function TitleBar({ store }: { store: Store }) {
  const collapsed = store.snap.settings.sidebarCollapsed;
  return (
    <div className="titlebar">
      <button className="tb-icon" title={collapsed ? '展开侧栏' : '收起侧栏'}
        onClick={() => store.setSetting('sidebarCollapsed', !collapsed)}>
        <IcSidebar size={15} />
      </button>
      <div className="tb-menu">
        <button className="tb-menu-item">应用</button>
        <button className="tb-menu-item">编辑</button>
      </div>
      <div className="tb-spacer" />
      <div className="tb-controls">
        <button className="tb-btn" onClick={() => window.pocket.win.minimize()} title="最小化"><IcMinimize size={14} /></button>
        <button className="tb-btn" onClick={() => window.pocket.win.toggleMaximize()} title="最大化"><IcMaximize size={13} /></button>
        <button className="tb-btn close" onClick={() => window.pocket.win.close()} title="关闭"><IcX size={15} /></button>
      </div>
    </div>
  );
}

interface SidebarProps {
  store: Store;
  page: string;
  setPage: (p: string) => void;
  plugins: any[];
}

export function Sidebar({ store, page, setPage, plugins }: SidebarProps) {
  const { snap, setSetting } = store;
  const [q, setQ] = useState('');
  const [searchOpen, setSearchOpen] = useState(false);
  const [menuFor, setMenuFor] = useState<number | null>(null);
  const [wsCollapsed, setWsCollapsed] = useState(false);

  const collapsed = snap.settings.sidebarCollapsed;

  const filtered = useMemo(() => {
    return snap.conversations
      .filter((c) => !c.archived)
      .filter((c) => !q || c.title.toLowerCase().includes(q.toLowerCase()))
      .sort((a, b) => b.updatedAt - a.updatedAt);
  }, [snap.conversations, q]);

  const newSession = async () => { await store.newConversation(); setPage('chat'); };

  const openConv = async (id: number) => {
    await setSetting('activeConversationId', id);
    setPage('chat');
  };

  /* 导航：来自插件注册表；前 5 个常显，其余收进「更多」 */
  const navPlugins = useMemo(() => (plugins || []).filter((p: any) => p.nav !== false), [plugins]);
  const primaryNav: any[] = navPlugins.slice(0, 5);
  const moreNav: any[] = navPlugins.slice(5);
  const [showMore, setShowMore] = useState(false);

  const renderConv = (c: any) => {
    const active = page === 'chat' && c.id === snap.settings.activeConversationId;
    const running = !!store.busy[c.id];
    return (
      <div
        key={c.id}
        className={`conv-item ${active ? 'active' : ''} ${c.pinned ? 'pinned' : ''}`}
        onClick={() => openConv(c.id)}
        title={c.title}
      >
        <span className="conv-dot">{running ? <span className="running-pulse" /> : null}</span>
        <span className="conv-title">{c.title}</span>
        <span className="conv-time">{relTime(c.updatedAt)}</span>
        <button className="more" onClick={(e) => { e.stopPropagation(); setMenuFor(menuFor === c.id ? null : c.id); }}>
          <IcMore size={13} />
        </button>
        {menuFor === c.id && (
          <>
            <div style={{ position: 'fixed', inset: 0, zIndex: 39 }} onClick={(e) => { e.stopPropagation(); setMenuFor(null); }} />
            <div className="dsh-menu" style={{ position: 'absolute', left: 34, top: 26 }}>
              <button className="dsh-menu-item" onClick={async (e) => {
                e.stopPropagation(); await window.pocket.db.updateConversation(c.id, { pinned: !c.pinned }); setMenuFor(null); store.refresh();
              }}><IcPin size={13} /> {c.pinned ? '取消置顶' : '置顶对话'}</button>
              <div className="dsh-menu-sep" />
              <button className="dsh-menu-item danger" onClick={async (e) => {
                e.stopPropagation(); await store.deleteConversation(c.id); setMenuFor(null);
              }}><IcTrash size={13} /> 删除对话</button>
            </div>
          </>
        )}
      </div>
    );
  };

  const profile = snap.profiles.find((p) => p.id === snap.settings.activeProfileId);

  return (
    <div className={`sidebar ${collapsed ? 'collapsed' : ''}`}>
      <div className="sb-top">
        {/* 品牌行：鲸鱼 logo + wordmark + HARNESS 徽标 */}
        <div className={'sb-brand' + (collapsed ? ' is-toggle' : '')} title={collapsed ? '展开侧栏' : 'PocketAgent'}
          onClick={() => { if (collapsed) setSetting('sidebarCollapsed', false); }}>
          <span className="sb-mark" aria-hidden="true">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="currentColor">
              <path d="M3.5 13c0-3 2.4-5.3 5.4-5.3 1.2 0 2.2.3 3 .9l3-2.2-.1 2.6c1 .9 1.7 2.2 1.7 3.6h2.6l-2 1.7c-.6 2.6-2.9 4.4-5.8 4.4-3.3 0-6-2.5-6-5.7 0-.4 0-.8.1-1.1" />
              <circle cx="8.6" cy="12" r="0.9" fill="var(--ds-bg-base, #000)" />
            </svg>
          </span>
          <span className="sb-word">pocketagent</span>
          <span className="sb-badge">HARNESS</span>
        </div>

        {/* 新会话：灰底圆角，居中 */}
        <button className="sb-new" onClick={newSession} title="新会话">
          <IcPlus size={15} />
          <span className="lbl">新会话</span>
        </button>
      </div>

      {/* 面板导航 */}
      <div className="sb-nav">
        {primaryNav.map((n) => (
          <div key={n.id} className={`nav-item ${page === n.id ? 'active' : ''}`} onClick={() => setPage(n.id)} title={n.name}>
            <span className="ico">{n.icon}</span>
            <span className="lbl">{n.name}</span>
          </div>
        ))}
        <div className={`nav-item more-item ${showMore ? 'active' : ''}`} onClick={() => setShowMore((s) => !s)}>
          <span className="ico"><IcMore size={15} /></span>
          <span className="lbl">更多</span>
          <IcChevronDown size={11} className="chev" style={{ marginLeft: 'auto', transform: showMore ? 'rotate(180deg)' : 'none', transition: 'transform .16s' }} />
        </div>
        {showMore && moreNav.map((n) => (
          <div key={n.id} className={`nav-item ${page === n.id ? 'active' : ''}`} onClick={() => setPage(n.id)} title={n.name} style={{ paddingLeft: 22 }}>
            <span className="ico">{n.icon}</span>
            <span className="lbl">{n.name}</span>
          </div>
        ))}
      </div>

      {/* 工作区：标题 + 搜索/筛选/新建 + 文件夹→会话树 */}
      <div className="sb-ws">
        <div className="sb-ws-head">
          <span className="sb-ws-title">工作区</span>
          <span className="sb-ws-tools">
            <button title="搜索会话" onClick={() => setSearchOpen((s) => !s)}><IcSearch size={13} /></button>
            <button title="筛选" onClick={() => setShowMore(true)}><IcLayers size={13} /></button>
            <button title="新建会话" onClick={newSession}><IcPlus size={13} /></button>
          </span>
        </div>
        {searchOpen && (
          <div className="sb-ws-search">
            <IcSearch size={12} />
            <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="搜索会话" />
            {q ? <button onClick={() => setQ('')} title="清除"><IcX size={11} /></button> : null}
          </div>
        )}
        <div className="ws-scroll">
          <div className="ws-folder" onClick={() => setWsCollapsed((v) => !v)}>
            <IcChevronDown size={11} className={'chev' + (wsCollapsed ? ' collapsed' : '')} />
            <span className="fi"><IcFolder size={14} /></span>
            <span className="nm">默认工作区</span>
            <span className="ct">{filtered.length}</span>
          </div>
          {!wsCollapsed && (
            <div className="ws-body">
              {filtered.length === 0
                ? <div className="ws-empty">{q ? '没有匹配的会话' : '还没有会话，点上方「新会话」'}</div>
                : filtered.map(renderConv)}
            </div>
          )}
        </div>
      </div>

      {/* 底部：账号 + 设置 */}
      <div className="sb-foot">
        <div className="avatar">{(profile?.name || 'U').slice(0, 1).toUpperCase()}</div>
        <div className="who">
          <div className="n">{profile?.name || '未配置模型'}</div>
          <div className="m">{profile?.model || '点击设置配置 API'}</div>
        </div>
        <button className="icon-btn" title="切换深浅色"
          onClick={() => setSetting('themeMode', snap.settings.themeMode === 'light' ? 'dark' : 'light')}>
          <IcSpark size={13} />
        </button>
        <button className="icon-btn" onClick={() => setPage('settings')} title="设置">
          <IcSettings size={13} />
        </button>
      </div>
    </div>
  );
}
