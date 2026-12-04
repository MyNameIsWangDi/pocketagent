/**
 * OpenAI 兼容流式客户端（与 Android 端 OpenAiClient.kt 行为一致）：
 * - 自动补齐 /chat/completions 与 /models 路径
 * - 解析 reasoning_content / reasoning 思考流
 * - 累积 tool_calls 分片
 * - 非流式的 application/json 兜底
 * - 区分 [DONE] / length 截断 / 异常断流
 */

function resolveChatUrl(baseUrl) {
  const t = String(baseUrl || '').trim().replace(/\/+$/, '');
  return t.endsWith('/chat/completions') ? t : `${t}/chat/completions`;
}

function resolveModelsUrl(baseUrl) {
  const t = String(baseUrl || '').trim().replace(/\/+$/, '');
  if (t.endsWith('/chat/completions')) return t.replace(/\/chat\/completions$/, '/models');
  if (t.endsWith('/models')) return t;
  return `${t}/models`;
}

function extractErrorMessage(raw) {
  if (!raw) return '';
  try {
    const j = JSON.parse(raw);
    return j?.error?.message || j?.message || raw.slice(0, 240);
  } catch {
    return raw.slice(0, 240);
  }
}

async function testConnection(profile) {
  try {
    const url = resolveChatUrl(profile.baseUrl);
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 45000);
    const res = await fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${profile.apiKey || ''}`
      },
      body: JSON.stringify({
        model: profile.model,
        messages: [{ role: 'user', content: 'hi' }],
        temperature: 0.1,
        max_tokens: 8,
        stream: false
      }),
      signal: ctrl.signal
    });
    clearTimeout(timer);
    const raw = await res.text();
    if (!res.ok) {
      return { ok: false, message: `HTTP ${res.status}: ${extractErrorMessage(raw) || res.statusText}` };
    }
    let reply = '';
    try {
      const j = JSON.parse(raw);
      if (j?.error) return { ok: false, message: j.error.message || 'API 错误' };
      reply = (j?.choices?.[0]?.message?.content || '').trim();
    } catch { /* ignore */ }
    return { ok: true, message: reply ? `连接成功！模型回复: ${reply}` : '连接成功！接口响应正常' };
  } catch (e) {
    return { ok: false, message: `连接失败: ${e.message || e}` };
  }
}

async function fetchModels(baseUrl, apiKey) {
  try {
    const res = await fetch(resolveModelsUrl(baseUrl), {
      headers: { Authorization: `Bearer ${apiKey || ''}` }
    });
    const raw = await res.text();
    if (!res.ok) return { ok: false, message: `HTTP ${res.status}: ${extractErrorMessage(raw)}` };
    const j = JSON.parse(raw);
    const models = (j.data || []).map((m) => m.id).sort();
    return { ok: true, models };
  } catch (e) {
    return { ok: false, message: e.message || String(e) };
  }
}

/**
 * 流式对话。
 * @param {object} profile
 * @param {Array} messages
 * @param {Array|null} tools
 * @param {(evt)=>void} onEvent  evt: {type:'content'|'reasoning'|'toolCalls'|'usage'|'error'|'done', ...}
 * @param {AbortSignal} signal
 */
async function streamChat(profile, messages, tools, onEvent, signal) {
  const url = resolveChatUrl(profile.baseUrl);
  const payload = {
    model: profile.model,
    messages,
    temperature: typeof profile.temperature === 'number' ? profile.temperature : 0.7,
    stream: true,
    stream_options: { include_usage: true }
  };
  if (profile.maxTokens > 0) payload.max_tokens = profile.maxTokens;
  if (tools && tools.length && profile.supportsToolCalling !== false) {
    payload.tools = tools;
    payload.tool_choice = 'auto';
  }

  const res = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      Authorization: `Bearer ${profile.apiKey || ''}`
    },
    body: JSON.stringify(payload),
    signal
  });

  if (!res.ok) {
    const raw = await res.text();
    onEvent({ type: 'error', message: `HTTP ${res.status}: ${extractErrorMessage(raw) || res.statusText}` });
    return;
  }

  const contentType = res.headers.get('content-type') || '';
  let content = '';
  let reasoning = '';
  const toolAcc = new Map();
  let finishReason = null;
  let usage = null;

  const pushToolDelta = (idx, tc) => {
    const acc = toolAcc.get(idx) || { id: '', name: '', args: '' };
    if (tc.id) acc.id = tc.id;
    if (tc.function?.name) acc.name += tc.function.name;
    if (tc.function?.arguments) acc.args += tc.function.arguments;
    toolAcc.set(idx, acc);
  };

  // 非流式兜底
  if (contentType.includes('application/json') && !contentType.includes('text/event-stream')) {
    const raw = await res.text();
    let j;
    try { j = JSON.parse(raw); } catch { onEvent({ type: 'error', message: '无法解析服务器响应' }); return; }
    if (j.error) { onEvent({ type: 'error', message: j.error.message || 'API 返回错误' }); return; }
    const choice = j.choices?.[0];
    const msg = choice?.message || {};
    if (msg.reasoning_content) { reasoning += msg.reasoning_content; onEvent({ type: 'reasoning', text: msg.reasoning_content }); }
    if (msg.content) { content += msg.content; onEvent({ type: 'content', text: msg.content }); }
    (msg.tool_calls || []).forEach((tc, i) => pushToolDelta(i, tc));
    if (j.usage) usage = j.usage;
    flushFinal();
    return;
  }

  const reader = res.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let buffer = '';
  let doneReceived = false;

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split('\n');
    buffer = lines.pop() || '';
    for (const line of lines) {
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith(':')) continue;
      if (!trimmed.startsWith('data:')) continue;
      const data = trimmed.slice(5).trim();
      if (data === '[DONE]') { doneReceived = true; break; }
      let chunk;
      try { chunk = JSON.parse(data); } catch { continue; }
      if (chunk.error) { onEvent({ type: 'error', message: chunk.error.message || '流式响应错误' }); return; }
      if (chunk.usage) usage = chunk.usage;
      const choice = chunk.choices?.[0];
      if (!choice) continue;
      if (choice.finish_reason) finishReason = choice.finish_reason;

      const delta = choice.delta;
      if (delta) {
        const r = delta.reasoning_content ?? delta.reasoning;
        if (r) { reasoning += r; onEvent({ type: 'reasoning', text: r }); }
        if (delta.content) { content += delta.content; onEvent({ type: 'content', text: delta.content }); }
        (delta.tool_calls || []).forEach((tc) => pushToolDelta(tc.index ?? 0, tc));
      } else if (choice.message) {
        const msg = choice.message;
        if (msg.reasoning_content) { reasoning += msg.reasoning_content; onEvent({ type: 'reasoning', text: msg.reasoning_content }); }
        if (msg.content) { content += msg.content; onEvent({ type: 'content', text: msg.content }); }
        (msg.tool_calls || []).forEach((tc, i) => pushToolDelta(i, tc));
      }
    }
    if (doneReceived) break;
  }

  const toolCalls = [...toolAcc.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([i, acc]) => ({
      id: acc.id || `call_${Date.now()}_${i}`,
      name: acc.name,
      arguments: acc.args || '{}'
    }))
    .filter((t) => t.name);

  const truncated = finishReason === 'length';
  const abnormalEnd = !doneReceived && !truncated;

  if (abnormalEnd && !content && !reasoning && toolCalls.length === 0) {
    onEvent({ type: 'error', message: '服务器未返回任何数据就断开了连接' });
    return;
  }

  flushFinal();

  function flushFinal() {
    if (usage) {
      onEvent({
        type: 'usage',
        promptTokens: usage.prompt_tokens || 0,
        completionTokens: usage.completion_tokens || 0,
        totalTokens: usage.total_tokens || 0,
        cachedTokens: usage.prompt_tokens_details?.cached_tokens || 0,
        reasoningTokens: usage.completion_tokens_details?.reasoning_tokens || 0
      });
    }
    const calls = [...toolAcc.entries()]
      .sort((a, b) => a[0] - b[0])
      .map(([i, acc]) => ({
        id: acc.id || `call_${Date.now()}_${i}`,
        name: acc.name,
        arguments: acc.args || '{}'
      }))
      .filter((t) => t.name);
    const truncated = finishReason === 'length';
    const abnormalEnd = !doneReceived && !truncated && !content && !reasoning;
    onEvent({
      type: 'done',
      content,
      reasoning,
      toolCalls: calls,
      finishReason: finishReason || (abnormalEnd ? 'interrupted' : 'stop')
    });
  }
}

module.exports = { streamChat, testConnection, fetchModels, resolveChatUrl, resolveModelsUrl };
