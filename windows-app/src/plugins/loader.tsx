import React from 'react';
import ReactDOM from 'react-dom';
import * as Babel from '@babel/standalone';
import type { PocketPlugin } from './builtin';
import { ui } from './uikit';

/**
 * 外部 UI 插件加载器（支持 JSX / ES 模块）
 * -----------------------------------------------------------
 * 插件目录：<userData>/plugins/<id>/
 *   plugin.js      —— 源码（可写 JSX、import React、export default）
 *   manifest.json  —— 可选：{ id, name, icon, version, order, nav, description }
 *
 * 写法 A：
 *   export default {
 *     id: 'hello', name: '你好', icon: '👋', nav: true,
 *     Component: ({ store, ui }) => <div>...</div>
 *   }
 * 写法 B：
 *   export default function Hello({ store, ui }) { return <div>...</div> }
 * -----------------------------------------------------------
 */

let cache: PocketPlugin[] = [];
const errors: Record<string, string> = {};

export function loadedPlugins(): PocketPlugin[] {
  return cache;
}
export function pluginErrors() { return { ...errors }; }

function evaluateModule(code: string) {
  const compiled = Babel.transform(code, {
    presets: [
      ['react', { runtime: 'classic' }],
      ['env', { modules: 'commonjs', targets: { chrome: '100' } }]
    ],
    filename: 'plugin.js',
    sourceType: 'module'
  }).code;

  const module = { exports: {} as any };
  const req = (name: string) => {
    if (name === 'react') return React;
    if (name === 'react-dom') return ReactDOM;
    throw new Error(`插件不能引入 "${name}"，只允许 react / react-dom`);
  };
  // eslint-disable-next-line no-new-func
  const fn = new Function('module', 'exports', 'require', 'React', 'ui', compiled);
  fn(module, module.exports, req, React, ui);
  return module.exports;
}

export async function loadExternalPlugins(): Promise<PocketPlugin[]> {
  const bridge = window.pocket;
  if (!bridge?.plugins) return [];
  let list: any[] = [];
  try { list = await bridge.plugins.list(); } catch { return []; }

  cache = [];
  Object.keys(errors).forEach((k) => delete errors[k]);

  for (const meta of list) {
    try {
      const source = await bridge.plugins.read(meta.file);
      if (typeof source !== 'string' || !source.trim()) throw new Error('插件文件为空');
      const exportsObj = evaluateModule(source);
      const def = exportsObj?.default ?? exportsObj?.plugin ?? exportsObj;

      let Component: any;
      let info: any = {};
      if (typeof def === 'function') { Component = def; }
      else if (def && typeof def === 'object') {
        Component = def.Component || def.component;
        info = def;
      }
      if (!Component && typeof exportsObj?.Component === 'function') Component = exportsObj.Component;
      if (!Component) throw new Error('没有导出 Component 组件');

      cache.push({
        id: String(info.id || meta.id),
        name: info.name || meta.name || meta.id,
        icon: info.icon ?? meta.icon ?? '🧩',
        order: Number(info.order ?? meta.order ?? 500),
        nav: info.nav !== false,
        external: true,
        description: info.description || meta.description || '',
        Component: ({ store }) => React.createElement(Component, { store, ui, plugin: info })
      });
    } catch (e: any) {
      errors[meta.id] = e?.message || String(e);
      console.warn('[plugin] 加载失败', meta.id, e);
    }
  }
  return cache;
}
