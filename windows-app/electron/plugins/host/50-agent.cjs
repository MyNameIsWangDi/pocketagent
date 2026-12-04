/**
 * 宿主插件 05 · Agent 循环
 * 业务顶点：依赖 store / llm / tools 三个服务。
 */
module.exports = {
  id: 'host/agent',
  name: 'Agent 循环',
  version: '1.0.0',
  category: 'core',
  description: '多步推理 + 工具编排 + 流式事件推送',
  inject: ['store', 'llm', 'tools'],
  provide: ['agent'],
  critical: true,
  meta: { file: 'electron/agent.cjs' },

  apply(ctx) {
    const agent = require('../../agent.cjs');
    ctx.provide('agent', agent);

    /**
     * 把守卫插件挂到 agent 的 waterfall 上。
     * 用 setTimeout(0) 让 agent 与 guard 都先启动完（依赖顺序已由内核保证，
     * 但 guard 用 inject 声明了 agent，所以这里只做「若已注册则立刻挂」）。
     */
    const attach = () => {
      const guard = ctx.tryService('toolGuard');
      if (guard && typeof agent.addToolGuard === 'function') {
        agent.addToolGuard(guard);
        ctx.log('已把工具守卫挂到 tools/pre-execute');
      }
    };
    attach();
    // guard 可能稍后启动（依赖解析顺序），下一轮再试
    setTimeout(attach, 0);

    ctx.on('kernel:pluginFailed', (p) => {
      ctx.log('插件失败', p.id, p.error);
    });
  }
};
