/**
 * 宿主插件 02 · MCP 客户端
 * 只依赖运行时，不依赖 store（配置由 tools 层读）。
 */
module.exports = {
  id: 'host/mcp',
  name: 'MCP 客户端',
  version: '1.0.0',
  category: 'protocol',
  description: 'JSON-RPC over HTTP/SSE，连接远端 MCP 服务器',
  provide: ['mcp'],

  apply(ctx) {
    const mcp = require('../../mcp.cjs');
    ctx.provide('mcp', mcp);
  }
};
