/**
 * 极简 MCP 客户端：支持 Streamable HTTP（POST JSON-RPC）与 SSE 回退。
 * 每个服务器地址独立维护 session id 与工具缓存。
 */

const cache = new Map(); // `${id}` -> { tools, at }

function headers(server) {
  const h = {
    'Content-Type': 'application/json',
    Accept: 'application/json, text/event-stream'
  };
  if (server.apiKey) h.Authorization = `Bearer ${server.apiKey}`;
  if (server.headers) {
    try { Object.assign(h, JSON.parse(server.headers)); } catch { /* ignore */ }
  }
  return h;
}

function sessionKey(server) { return String(server.id || server.endpoint); }

let rpcId = 1;

async function rpc(server, method, params) {
  const url = String(server.endpoint || '').trim();
  if (!url) return { ok: false, error: '未配置 MCP 服务器地址' };
  const body = { jsonrpc: '2.0', id: rpcId++, method, params };
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 20000);
  try {
    const res = await fetch(url, {
      method: 'POST',
      headers: headers(server),
      body: JSON.stringify(body),
      signal: ctrl.signal
    });
    clearTimeout(timer);
    const contentType = res.headers.get('content-type') || '';
    if (!res.ok) {
      return { ok: false, error: `HTTP ${res.status} ${await res.text().catch(() => '')}`.slice(0, 400) };
    }
    let payload = null;
    if (contentType.includes('text/event-stream')) {
      const text = await res.text();
      const lines = text.split('\n').filter((l) => l.startsWith('data:'));
      for (const line of lines) {
        try {
          const j = JSON.parse(line.slice(5).trim());
          if (j.id === body.id || j.result || j.error) { payload = j; break; }
        } catch { /* ignore */ }
      }
    } else {
      payload = await res.json();
    }
    if (!payload) return { ok: false, error: '服务器返回为空' };
    if (payload.error) return { ok: false, error: payload.error.message || 'MCP 错误' };
    return { ok: true, result: payload.result };
  } catch (e) {
    clearTimeout(timer);
    return { ok: false, error: e.message || String(e) };
  }
}

async function listTools(server) {
  const r = await rpc(server, 'tools/list', {});
  if (!r.ok) return r;
  const tools = (r.result?.tools || []).map((t) => ({
    name: t.name,
    description: t.description || '',
    inputSchema: t.inputSchema || { type: 'object', properties: {} }
  }));
  cache.set(sessionKey(server), { tools, at: Date.now() });
  return { ok: true, tools };
}

function cachedTools(id) {
  for (const [k, v] of cache) {
    if (k === String(id)) return v.tools;
  }
  return [];
}

async function callTool(server, tool, args) {
  const r = await rpc(server, 'tools/call', { name: tool, arguments: args || {} });
  if (!r.ok) return r;
  const content = r.result?.content || [];
  const texts = content.filter((c) => c.type === 'text').map((c) => c.text);
  return { ok: true, result: texts.length ? texts.join('\n') : r.result };
}

module.exports = { listTools, callTool, cachedTools };
