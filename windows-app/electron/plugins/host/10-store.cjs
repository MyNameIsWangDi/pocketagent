/**
 * 宿主插件 01 · 数据存储
 * 最底层，所有人依赖它。
 */
module.exports = {
  id: 'host/store',
  name: '数据存储',
  version: '1.0.0',
  category: 'core',
  description: '单文件 JSON 数据库：对话、消息、模型、插件数据',
  provide: ['store', 'dataDir'],
  critical: true,
  meta: { file: 'electron/store.cjs' },

  apply(ctx) {
    const store = require('../../store.cjs');
    const dataDir = ctx.service('runtime').dataDir;
    return store.init(dataDir).then(() => {
      ctx.provide('store', store);
      ctx.provide('dataDir', dataDir);
      ctx.log('数据目录', dataDir);
      return { dataDir };
    });
  }
};
