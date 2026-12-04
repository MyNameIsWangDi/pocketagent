import React, { useEffect, useState } from 'react';
import type { Store } from './store';
import { ui } from './plugins/uikit';
import { IcFolder, IcRefresh, IcPlus, IcWand, IcTrash, IcCheck, IcX } from './icons';

const SAMPLE = `// 示例插件：<userData>/plugins/hello/plugin.js
export default {
  id: 'hello',
  name: '你好插件',
  icon: '👋',
  order: 200,
  nav: true,
  description: '一个最小可用的 UI 插件示例',
  Component: ({ store, ui }) => {
    const [n, setN] = React.useState(0);
    return (
      <div className="page"><div className="page-inner">
        <ui.Title sub="这个页面来自外部插件，不需要重新编译主程序">
          你好，PocketAgent 插件
        </ui.Title>
        <ui.Panel>
          <ui.Text>当前对话数：{store.snap.conversations.length}</ui.Text>
          <ui.Row style={{ marginTop: 12 }}>
            <ui.Btn variant="primary" onClick={() => setN(n + 1)}>点我 {n}</ui.Btn>
          </ui.Row>
        </ui.Panel>
      </div></div>
    );
  }
};`;

export function PluginManagerPage({ store }: { store: Store }) {
  const [list, setList] = useState<any[]>([]);
  const [sample, setSample] = useState(false);

  const reload = async () => {
    const l = await window.pocket.plugins.list();
    setList(l);
  };

  useEffect(() => { reload(); }, []);

  const enabled = store.snap.settings.enabledPlugins || {};

  const toggle = async (id: string, on: boolean) => {
    const next = { ...enabled, [id]: on };
    await store.setSetting('enabledPlugins', next);
    store.toast(on ? '已启用插件，刷新后出现在侧栏' : '已禁用插件', 'ok');
  };

  const installSample = async () => {
    await window.pocket.plugins.installSample();
    await reload();
    store.toast('示例插件已安装到插件目录', 'ok');
  };

  return (
    <div className="page">
      <div className="page-inner">
        <div className="row between" style={{ alignItems: 'flex-start' }}>
          <div>
            <div className="page-title">可插拔 UI</div>
            <div className="page-desc">
              每个页面都是一个插件。把 <span className="mono">plugin.js</span> 丢进插件目录即可增加新页面，无需重新编译。
            </div>
          </div>
          <div className="row" style={{ gap: 6 }}>
            <button className="btn outline" onClick={() => window.pocket.plugins.openFolder()}>
              <IcFolder size={15} /> 打开目录
            </button>
            <button className="btn outline" onClick={async () => { await reload(); window.location.reload(); }}>
              <IcRefresh size={15} /> 重载
            </button>
          </div>
        </div>

        <div className="section">
          <div className="section-head"><div className="st">内置插件</div><div className="sd">随程序提供</div></div>
          <div className="grid-2">
            {((window as any).__POCKET_PLUGINS__?.builtin || []).map((p: any) => (
              <div className="item-card" key={p.id}>
                <div className="ic-top">
                  <div className="ic-ico" style={{ fontSize: 15 }}>{typeof p.icon === 'string' ? p.icon : p.icon}</div>
                  <div style={{ minWidth: 0, flex: 1 }}>
                    <div className="ic-name">{p.name}</div>
                    <div className="ic-desc">{p.description}</div>
                  </div>
                  <span className="pill green">内置</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="section">
          <div className="section-head">
            <div className="st">外部插件</div>
            <div className="sd">{list.length} 个</div>
          </div>
          {!list.length ? (
            <div className="empty-hint">
              还没有外部插件。点击「安装示例」生成一个，或把插件文件夹放进插件目录。
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {list.map((p) => {
                const on = enabled[p.id] !== false;
                return (
                  <div className="panel" key={p.id} style={{ padding: 13 }}>
                    <div className="row between">
                      <div className="row" style={{ gap: 10 }}>
                        <div className="ic-ico">{typeof p.icon === 'string' ? p.icon : <IcWand size={16} />}</div>
                        <div>
                          <div className="row" style={{ gap: 6 }}>
                            <span style={{ fontWeight: 640, fontSize: 13.5 }}>{p.name}</span>
                            {p.error ? <span className="pill red">加载失败</span> : <span className="pill blue">v{p.version || '1.0'}</span>}
                          </div>
                          <div className="small muted mono">{p.file || p.dir}</div>
                          {p.error && <div className="small" style={{ color: 'var(--danger)', marginTop: 4 }}>{p.error}</div>}
                        </div>
                      </div>
                      <div className="row" style={{ gap: 6 }}>
                        <div className={`switch ${on ? 'on' : ''}`} onClick={() => toggle(p.id, !on)} />
                        <button className="btn danger sm" onClick={async () => {
                          if (confirm(`删除插件 ${p.name}？`)) { await window.pocket.plugins.remove(p.id); await reload(); }
                        }}><IcTrash size={13} /></button>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
          <div className="row" style={{ gap: 8, marginTop: 10 }}>
            <button className="btn primary" onClick={installSample}><IcPlus size={15} /> 安装示例插件</button>
            <button className="btn outline" onClick={() => setSample(true)}>查看插件模板</button>
          </div>
        </div>

        <div className="section">
          <div className="section-head"><div className="st">快速开始</div></div>
          <div className="panel">
            <div className="small" style={{ lineHeight: 1.85 }}>
              <div>1. 点「打开目录」，在 <span className="mono">plugins/</span> 下新建文件夹，例如 <span className="mono">plugins/hello/</span>。</div>
              <div>2. 放入 <span className="mono">plugin.js</span>（ES 模块，导出 <span className="mono">Component</span> 与元信息）。</div>
              <div>3. 回到本页点「重载」，侧栏就会出现新页面。</div>
              <div className="muted" style={{ marginTop: 8 }}>
                插件里可以使用 <span className="mono">ui.*</span> 组件（Panel / Row / Grid / Btn / Input / Stat …），
                样式自动跟随霜蓝主题与深浅色。
              </div>
            </div>
          </div>
        </div>
      </div>

      {sample && (
        <div className="overlay" onClick={() => setSample(false)}>
          <div className="modal wide" onClick={(e) => e.stopPropagation()}>
            <div className="modal-head">
              <div className="mt">插件模板</div>
              <button className="icon-btn" onClick={() => setSample(false)}><IcX size={16} /></button>
            </div>
            <div className="modal-body">
              <pre style={{
                background: 'var(--surface-2)', border: '1px solid var(--border-soft)',
                borderRadius: 12, padding: 14, fontSize: 12, overflowX: 'auto', fontFamily: 'var(--mono)'
              }}>{SAMPLE}</pre>
            </div>
            <div className="modal-foot">
              <button className="btn outline" onClick={async () => {
                await window.pocket.native.clipboardWrite(SAMPLE); store.toast('已复制模板', 'ok');
              }}>复制</button>
              <button className="btn primary" onClick={() => setSample(false)}>知道了</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
