/**
 * 宿主插件 06 · 用户插件加载器
 * 扫描 <dataDir>/plugins/*，把外部插件挂进内核。
 */
module.exports = {
  id: 'host/userPlugins',
  name: '用户插件加载器',
  version: '1.0.0',
  category: 'plugin',
  description: '扫描用户目录，加载外部 UI 插件与工具插件',
  inject: ['runtime', 'store'],
  provide: ['userPlugins'],

  apply(ctx) {
    const plugins = require('../../plugins.cjs');
    const dataDir = ctx.service('dataDir');
    plugins.init(dataDir);
    ctx.provide('userPlugins', plugins);

    const list = plugins.list();
    ctx.log('发现用户插件', `${list.length} 个`);
    return { count: list.length };
  }
};
