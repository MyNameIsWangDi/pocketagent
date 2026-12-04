/**
 * 宿主插件 03 · 工具注册表
 * 依赖 store（读自定义工具/小程序/笔记）+ mcp（远端工具）。
 */
module.exports = {
  id: 'host/tools',
  name: '工具注册表',
  version: '1.0.0',
  category: 'core',
  description: '19 个内置工具 + 小程序沙箱 + 自定义 HTTP 工具 + MCP 代理',
  inject: ['store', 'mcp'],
  provide: ['tools'],
  critical: true,
  meta: { file: 'electron/tools.cjs' },

  apply(ctx) {
    const tools = require('../../tools.cjs');
    ctx.provide('tools', tools);

    const catalog = tools.toolCatalog();
    const byCat = catalog.reduce((m, t) => {
      m[t.category] = (m[t.category] || 0) + 1;
      return m;
    }, {});
    ctx.log('注册工具', Object.entries(byCat).map(([k, v]) => `${k}:${v}`).join(' '));
    return { count: catalog.length, byCat };
  }
};
