import React, { useEffect, useMemo, useState } from 'react';
import { useStore } from './store';
import { TitleBar, Sidebar } from './Sidebar';
import { ui as pluginUi } from './plugins/uikit';
import { builtinPlugins, type PocketPlugin, type PluginCtx } from './plugins/builtin';
import { loadExternalPlugins } from './plugins/loader';
import { ErrorBoundary } from './ErrorBoundary';
import { IcCheck, IcX, IcSpark } from './icons';

export type { PocketPlugin };

export default function App() {
  const store = useStore();
  const [page, setPage] = useState('chat');
  const [external, setExternal] = useState<PocketPlugin[]>([]);
  const theme = store.snap.settings.themeMode || 'dark';

  useEffect(() => {
    // 明确写到 <html data-theme>，让所有 [data-theme="dark"] / [data-theme="light"] 规则生效
    const t = theme === 'light' ? 'light' : 'dark';
    document.documentElement.setAttribute('data-theme', t);
    document.documentElement.style.colorScheme = t;
    document.documentElement.style.background = t === 'light' ? '#ffffff' : 'rgb(21,21,23)';
    try { localStorage.setItem('pa-theme', t); } catch { /* ignore */ }
    try { window.pocket?.native?.setTheme?.(t); } catch { /* 浏览器调试环境无桥 */ }
  }, [theme]);

  const reloadPlugins = async () => {
    const list = await loadExternalPlugins();
    setExternal(list);
  };
  useEffect(() => { reloadPlugins(); }, []);

  useEffect(() => {
    if (store.ready && !store.snap.profiles.length && page === 'chat') {
      setPage('settings');
    }
    // eslint-disable-next-line
  }, [store.ready]);

  const enabledPlugins = store.snap.settings.enabledPlugins || {};

  const plugins: PocketPlugin[] = useMemo(() => {
    (window as any).__POCKET_PLUGINS__ = { builtin: builtinPlugins, external };
    const ext = external.filter((p) => enabledPlugins[p.id] !== false);
    return [...builtinPlugins, ...ext].sort((a, b) => (a.order || 500) - (b.order || 500));
  }, [external, enabledPlugins]);

  const navPlugins = plugins.filter((p) => p.nav !== false);
  const active = plugins.find((p) => p.id === page) || plugins[0];

  const ctx: PluginCtx = { store, setPage };
  const Comp: any = active?.Component;

  return (
    <div className="app">
      <TitleBar store={store} />
      <div className="workspace">
        <Sidebar store={store} page={page} setPage={setPage} plugins={navPlugins} />
        <div className="main">
          {Comp ? (
            <ErrorBoundary key={active?.id}>
              <Comp {...ctx} />
            </ErrorBoundary>
          ) : (
            <div className="page">
              <div className="page-inner">
                <div className="empty-hint">页面不存在</div>
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="toast-host">
        {store.toasts.map((t) => (
          <div className={`toast ${t.kind}`} key={t.id}>
            <span style={{ color: t.kind === 'err' ? 'var(--danger)' : t.kind === 'ok' ? 'var(--success)' : 'var(--brand)' }}>
              {t.kind === 'err' ? <IcX size={15} /> : t.kind === 'ok' ? <IcCheck size={15} /> : <IcSpark size={15} />}
            </span>
            <span>{t.text}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
