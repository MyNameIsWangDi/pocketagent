/**
 * 宿主插件 04 · LLM 接入
 * 纯网络层，不依赖任何业务服务。
 */
module.exports = {
  id: 'host/llm',
  name: 'LLM 接入',
  version: '1.0.0',
  category: 'core',
  description: 'OpenAI 兼容流式客户端，解析 reasoning / tool_calls',
  provide: ['llm'],
  critical: true,
  meta: { file: 'electron/llm.cjs' },

  apply(ctx) {
    const llm = require('../../llm.cjs');
    ctx.provide('llm', llm);
  }
};
