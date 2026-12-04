/**
 * Agent 循环 —— 照 DeepSeek Harness 的 turn/step 模型重写
 * ------------------------------------------------------------------
 * 来源：packages/core/agent-loop/README.zh.md + docs/architecture.zh.md
 *
 * dsh 的定义：
 *   step = 一次模型请求 + 它调用的工具
 *   turn = 零或多个 step；在领取首条输入前打开，在不再欠工作时关闭
 *
 * 事件分三类（对齐 dsh）：
 *   1. 持久事件：turn/start · step/start · user/message · assistant/message
 *                tool/call · tool/result · step/end · turn/end
 *   2. 实时事件：agent/assistant-stream { start | chunk | end }
 *   3. waterfall：agent/pre-step · llm/stream
 *                tools/pre-execute · tools/execute · tools/post-execute
 *
 * 照抄的关键行为：
 *   · 每步开始「快照」模型选择与 ToolStep，重试保留快照
 *   · 失败/取消时，为每个无结果的工具调用补错误结果
 *     TOOL_OUTCOME_UNKNOWN / TOOL_NOT_STARTED / ABORTED_BEFORE_DISPATCH
 *   · 工具结果按模型顺序保留
 *   · assistant/message 内嵌产生它的完整流
 * ------------------------------------------------------------------
 */

const store = require('./store.cjs');
const llm = require('./llm.cjs');
const os = require('os');
const { definitions, executeTool } = require('./tools.cjs');

const MAX_HISTORY = 40;
const MAX_STEPS_FAST = 12;
const MAX_STEPS_TURBO = 6;

/** conversationId -> AbortController */
const running = new Map();

/** 外部注册的工具守卫（插件通过 addToolGuard 挂上来） */
const toolGuards = [];

function addToolGuard(g) {
  if (g && typeof g.check === 'function' && !toolGuards.includes(g)) {
    toolGuards.push(g);
  }
}

/** 依次执行守卫，任一拦截即返回原因 */
function runGuards(tool, args) {
  for (const g of toolGuards) {
    try {
      const r = g.check(tool, args);
      if (r) return r;
    } catch { /* 守卫自身出错不影响执行 */ }
  }
  return null;
}

/* ------------------------------------------------------------ waterfall */

/**
 * waterfall：监听器必须调 next() 才继续；可 halt 阻断。
 * 没有监听器时直接放行。
 */
async function waterfall(bus, event, payload) {
  const handlers = bus.handlers.get(event);
  if (!handlers || !handlers.length) return { ok: true, payload };

  let index = 0;
  let result = { ok: true, payload };

  const step = async (p) => {
    if (index >= handlers.length) { result = { ok: true, payload: p }; return; }
    const h = handlers[index++];
    let advanced = false;
    const next = (np) => { advanced = true; return step(np === undefined ? p : np); };
    const halt = (reason) => { result = { ok: false, reason, payload: p }; };
    try {
      await h(p, next, halt);
      if (!advanced && result.ok) await step(p);
    } catch (e) {
      result = { ok: false, reason: { error: e.message }, payload: p };
    }
  };

  await step(payload);
  return result;
}

function makeBus(sendEvent, conversationId) {
  return {
    handlers: new Map(),
    on(event, fn) {
      if (!this.handlers.has(event)) this.handlers.set(event, []);
      this.handlers.get(event).push(fn);
    },
    emit(type, data) {
      sendEvent(Object.assign({ type, conversationId }, data));
    }
  };
}

/* -------------------------------------------------------------- 提示词 */

/**
 * 系统提示词：按 dsh 的 section 模型分层组装（identity → persona → 引导 → 工具 → 子代理 → 交付物 → 模式），
 * 各 section 之间以空行连接（对齐 dsh renderPrompt 的 '\n\n' 拼接）。
 */
function buildSystemPrompt(flags) {
  const sections = [];

  // harness:identity —— dsh 原文
  sections.push('You are an AI agent, powered by DeepSeek Harness.');

  // deployment persona
  sections.push('你在「PocketAgent · Windows 桌面版」中运行，是一个能调用工具完成真实任务的桌面智能体。使用简体中文回答，简洁、直接、可执行。');

  // first-party guidance
  sections.push([
    '## 工作原则',
    '1. 需要真实数据或执行动作时，优先调用工具，不要凭记忆编造。',
    '2. 只要回答包含列表、多项数据、对比、表格、步骤、统计、链接集合或图片，先用 show_info 或 show_card 渲染成卡片，再用一句话说明。',
    '3. 卡片已经呈现的内容不要在正文重复。',
    '4. 需要用户在多个选项中拍板、或涉及高风险操作时，用 show_card 的 confirm 卡询问，然后结束本轮等待用户。',
    '5. 完成任务后给出清晰结论；不确定时说明假设，绝不伪造结果。'
  ].join('\n'));

  // PLAN_POLICY
  sections.push('## 计划策略\n复杂任务（3 步以上或需要多个工具协作）先用 goal 的 set_plan 声明步骤，每完成一步调用 step_done，全部完成调用 finish；简单问答不要建计划。');

  // 工具说明（对应 dsh 的 TOOL_* section）
  sections.push([
    '## 工具使用',
    '- 桌面能力：desktop_open 打开程序、desktop_read_clipboard / desktop_write_clipboard 读写剪贴板、desktop_notify 系统通知、desktop_system_info 查系统信息、desktop_list_files 列目录、desktop_save_file 保存文件（保存到 文档/PocketAgent，会在回答下方生成“产出文件”卡片）。',
    '- 实用工具：web_search 检索实时信息、web_fetch 抓网页正文、calculate 精确计算、get_current_time 取当前时间、notes_manage 备忘、ledger 记账、reminder 提醒。',
    '- 小程序：mini_app 创建 / 运行本地小程序（JS 沙箱返回界面树）。',
    '- 端到端原则：先用工具拿到真实结果再作答；工具失败时如实说明并尝试替代方案。'
  ].join('\n'));

  // TEAM_POLICY / TOOL_SUBAGENT / TOOL_WORKFLOW
  sections.push([
    '## 子代理与工作流',
    '- 子任务相互独立、可分离调研时，用 subagent 把子任务交给子代理（它有独立上下文与工具，返回结论）。',
    '- 多阶段复杂任务可用 workflow 按顺序编排多个子任务并汇总。',
    '- 子代理的结论可作为你继续推理的依据，但你仍对最终回答负责。'
  ].join('\n'));

  // DELIVERABLE_FILE_REFERENCES
  sections.push('## 交付物\n用 desktop_save_file 生成文件时，系统会在回答下方展示“产出文件”，用户可直接打开或定位。');

  // 运行模式
  if (flags.speedMode === 'EXPERT' || flags.expertMode) {
    sections.push('## 运行模式：专家\n先在脑内完整拆解任务，再逐步执行；允许连续多步工具调用与自我校验。本轮最多 ' + (flags.expertMaxSteps || 24) + ' 步。');
  } else if (flags.speedMode === 'TURBO') {
    sections.push('## 运行模式：极速\n优先最快直出，跳过冗长思考。');
  } else {
    sections.push('## 运行模式：快速\n平衡速度与质量，一般 1-3 步内完成。');
  }

  if (flags.extraPrompt) sections.push(String(flags.extraPrompt).trim());
  return sections.filter(Boolean).join('\n\n');
}

/** 运行时上下文快照（对齐 dsh 的 runtime-context：以 user 角色快照、声明“取代旧快照”）。 */
function runtimeContextText(flags) {
  const f = flags || {};
  return [
    'Current runtime context. This snapshot supersedes earlier runtime-context snapshots.',
    '',
    '- platform: Windows (' + process.arch + ')',
    '- date: ' + new Date().toLocaleString('zh-CN'),
    '- working directory: ' + (f.cwd || os.homedir()),
    '- approval policy: ' + (f.approvalPolicy || '危险操作前征得用户同意'),
    '- tools enabled: utility=' + (f.enableUtilityTools !== false) + ', desktop=' + (f.enableDesktopTools !== false) + ', custom=' + (f.enableCustomTools !== false) + ', mcp=' + (f.enableMcpTools !== false)
  ].join('\n');
}

/** 从会话日志派生模型可见消息（对齐 dsh 的 deriveMessages）：system → 运行时上下文快照 → 历史。 */
function deriveMessages(systemPrompt, history, windowSize, runtimeCtx) {
  const msgs = [{ role: 'system', content: systemPrompt }];
  if (runtimeCtx) msgs.push({ role: 'user', content: runtimeCtx });
  for (const m of history.slice(-windowSize)) {
    if (m.role === 'user') {
      msgs.push({ role: 'user', content: m.content });
    } else if (m.role === 'assistant') {
      const msg = { role: 'assistant', content: m.content || '' };
      const calls = (m.steps || []).flatMap((s) => s.toolCalls || []).filter((t) => t.id);
      if (calls.length) {
        msg.tool_calls = calls.map((tc) => ({
          id: tc.id, type: 'function',
          function: { name: tc.name, arguments: tc.arguments || '{}' }
        }));
      }
      msgs.push(msg);
      calls.forEach((tc) => {
        msgs.push({ role: 'tool', tool_call_id: tc.id, content: tc.result || '' });
      });
    }
  }
  return msgs;
}

/* ------------------------------------------------------- 子代理 / 工作流 */

/** 运行一个子代理：独立上下文 + 独立（受限）工具循环，返回最终结论。 */
async function runSubagent(profile, flags, baseToolDefs, toolCtx, args, signal) {
  const task = String(args.task || args.goal || '').trim();
  if (!task) return { ok: false, text: '子代理缺少 task' };
  const budget = Math.min(Math.max(Number(args.maxSteps) || 6, 1), 8);
  const sys = '你是 PocketAgent 的子代理，只负责完成下面这个子任务。尽量用工具取得真实结果，完成后用简洁中文给出结论，不要寒暄。\n子任务：\n'
    + task + (args.context ? '\n\n补充背景：\n' + String(args.context) : '');
  const subTools = profile.supportsToolCalling === false
    ? []
    : baseToolDefs.filter((d) => d.function && !['subagent', 'workflow'].includes(d.function.name));
  const msgs = [{ role: 'system', content: sys }, { role: 'user', content: task }];
  let final = '';
  for (let step = 1; step <= budget; step++) {
    if (signal && signal.aborted) return { ok: false, text: '子代理已取消' };
    let content = '';
    let toolCalls = [];
    let err = null;
    await llm.streamChat(profile, msgs, subTools, (evt) => {
      if (evt.type === 'content') content += evt.text;
      else if (evt.type === 'error') err = evt.message;
      else if (evt.type === 'done') { content = evt.content || content; toolCalls = evt.toolCalls || []; }
    }, signal);
    if (err) return { ok: false, text: '子代理出错：' + err };
    if (!toolCalls.length) { final += (final ? '\n' : '') + content; break; }
    const calls = toolCalls.map((tc) => ({ id: tc.id, type: 'function', function: { name: tc.name, arguments: tc.arguments || '{}' } }));
    msgs.push({ role: 'assistant', content: content || '', tool_calls: calls });
    for (const tc of toolCalls) {
      if (signal && signal.aborted) return { ok: false, text: '子代理已取消' };
      let a = {};
      try { a = tc.arguments ? JSON.parse(tc.arguments) : {}; } catch { a = {}; }
      let r;
      try { r = await executeTool(tc.name, a, toolCtx); } catch (e) { r = { ok: false, text: '工具出错：' + e.message }; }
      msgs.push({ role: 'tool', tool_call_id: tc.id, content: r && r.text ? String(r.text) : '' });
    }
  }
  return { ok: true, text: final || '（子代理未产出结论）' };
}

/** 顺序工作流：按 tasks 顺序逐个跑子代理，前序结论作为后序背景，最后汇总。 */
async function runWorkflow(profile, flags, baseToolDefs, toolCtx, args, signal) {
  let tasks = args.tasks;
  if (typeof tasks === 'string') tasks = tasks.split(/\n|\|/);
  if (!Array.isArray(tasks) || !tasks.length) return { ok: false, text: '工作流缺少 tasks 数组' };
  const outs = [];
  for (let i = 0; i < tasks.length; i++) {
    if (signal && signal.aborted) break;
    const t = String(tasks[i] || '').trim();
    if (!t) continue;
    const r = await runSubagent(profile, flags, baseToolDefs, toolCtx, {
      task: t,
      context: String(args.context || '') + (outs.length ? '\n\n前序结论：\n' + outs.map((o) => o.text).join('\n') : '')
    }, signal);
    outs.push({ task: t, text: r.text, ok: r.ok });
  }
  const text = outs.map((o, i) => `【第 ${i + 1} 步：${o.task}】\n${o.text}`).join('\n\n');
  return { ok: true, text };
}

/* ------------------------------------------------------------- 主循环 */

async function send(payload, sendEvent) {
  const { conversationId, userText, profile, flags = {}, regenerate } = payload;
  if (!profile) {
    sendEvent({ type: 'error', conversationId, message: '未配置 API' });
    return { ok: false };
  }
  if (running.has(conversationId)) {
    sendEvent({ type: 'error', conversationId, message: '该对话正在运行中' });
    return { ok: false };
  }

  const controller = new AbortController();
  running.set(conversationId, controller);
  const bus = makeBus(sendEvent, conversationId);

  bus.on('agent/pre-step', async (ctx, next, halt) => {
    if (controller.signal.aborted) return halt({ code: 'CANCELLED' });
    return next();
  });

  let turnId = 0;
  let assistantMsgId = 0;

  try {
    /* ==================== turn/start ==================== */
    turnId = Date.now();
    let userMsg;
    if (regenerate) {
      const h = store.messages(conversationId);
      let lastUserIdx = -1;
      for (let i = h.length - 1; i >= 0; i--) { if (h[i].role === 'user') { lastUserIdx = i; break; } }
      if (lastUserIdx < 0) {
        sendEvent({ type: 'error', conversationId, message: '没有可重新生成的提问' });
        return { ok: false, error: 'no user message' };
      }
      for (const m of h.slice(lastUserIdx + 1)) { if (m.role === 'assistant') store.deleteMessage(m.id); }
      userMsg = h[lastUserIdx];
    } else {
      userMsg = store.insertMessage({ conversationId, role: 'user', content: userText });
    }
    bus.emit('turn/start', {
      turnId, userMessageId: userMsg.id, at: Date.now(),
      input: { kind: 'user', text: userMsg.content || userText }
    });

    const expert = flags.speedMode === 'EXPERT' || flags.expertMode;
    const maxSteps = expert
      ? Math.min(Math.max(Number(flags.expertMaxSteps) || 24, 6), 60)
      : flags.speedMode === 'TURBO' ? MAX_STEPS_TURBO : MAX_STEPS_FAST;

    const toolFlags = {
      enableUtility: flags.enableUtilityTools !== false,
      enableDesktop: flags.enableDesktopTools !== false,
      enableCustom: flags.enableCustomTools !== false,
      enableMcp: flags.enableMcpTools !== false
    };
    const systemPrompt = buildSystemPrompt(flags);
    const runtimeCtx = runtimeContextText(flags);
    const toolDefs = profile.supportsToolCalling === false
      ? []
      : definitions(toolFlags).slice().sort((a, b) => (a.function.name < b.function.name ? -1 : a.function.name > b.function.name ? 1 : 0));

    // 本轮产生的卡片：既实时推给前端，也累积进 pendingCards 以便随消息持久化（否则结束后会消失）
    const pendingCards = [];
    const toolCtx = {
      conversationId, flags: toolFlags,
      bus: {
        card: (c) => { pendingCards.push(c); bus.emit('card', { turnId, card: c }); },
        plan: (p) => bus.emit('plan', { turnId, plan: p }),
        miniApp: (a) => bus.emit('miniApp', { turnId, app: a })
      }
    };

    const assistantMsg = store.insertMessage({
      conversationId, role: 'assistant', content: '', reasoning: '',
      cards: [], steps: [], toolCalls: []
    });
    assistantMsgId = assistantMsg.id;
    bus.emit('assistant/created', { turnId, messageId: assistantMsgId });

    const steps = [];
    let finalContent = '';
    let finalReasoning = '';
    let sessionTokens = 0;
    let turnError = null;

    /* ==================== step 循环 ==================== */
    for (let stepNo = 1; stepNo <= maxSteps; stepNo++) {
      if (controller.signal.aborted) break;

      const pre = await waterfall(bus, 'agent/pre-step', {
        turnId, stepNo, maxSteps, lastInput: userText
      });
      if (!pre.ok) {
        turnError = { code: pre.reason && pre.reason.code || 'REJECTED', message: pre.reason && pre.reason.message || '本步被拒绝' };
        break;
      }

      /* 快照：模型选择 + ToolStep */
      const snapshot = {
        provider: profile.baseUrl,
        model: profile.model,
        temperature: profile.temperature,
        toolNames: toolDefs.map((d) => d.function.name)
      };

      bus.emit('step/start', { turnId, stepNo, maxSteps, snapshot, at: Date.now() });

      const history = store.messages(conversationId);
      const apiMessages = deriveMessages(systemPrompt, history, MAX_HISTORY, runtimeCtx);

      const streamCtx = { turnId, stepNo, messages: apiMessages, tools: toolDefs };
      const allowed = await waterfall(bus, 'llm/stream', streamCtx);
      if (!allowed.ok) {
        turnError = { code: 'LLM_BLOCKED', message: allowed.reason && allowed.reason.message || '请求被拦截' };
        break;
      }

      let turnContent = '';
      let turnReasoning = '';
      let toolCalls = [];
      let usage = null;
      let streamError = null;

      bus.emit('agent/assistant-stream', { turnId, stepNo, phase: 'start' });

      await llm.streamChat(
        profile,
        (allowed.payload && allowed.payload.messages) || apiMessages,
        (allowed.payload && allowed.payload.tools) || toolDefs,
        (evt) => {
          if (evt.type === 'content') {
            turnContent += evt.text;
            bus.emit('agent/assistant-stream', { turnId, stepNo, phase: 'chunk', kind: 'content', text: evt.text });
          } else if (evt.type === 'reasoning') {
            turnReasoning += evt.text;
            bus.emit('agent/assistant-stream', { turnId, stepNo, phase: 'chunk', kind: 'reasoning', text: evt.text });
          } else if (evt.type === 'usage') {
            usage = evt;
          } else if (evt.type === 'error') {
            streamError = evt.message;
          } else if (evt.type === 'done') {
            turnContent = evt.content || turnContent;
            turnReasoning = evt.reasoning || turnReasoning;
            toolCalls = evt.toolCalls || [];
          }
        },
        controller.signal
      ).catch((e) => {
        if (!controller.signal.aborted) streamError = e.message || String(e);
      });

      bus.emit('agent/assistant-stream', {
        turnId, stepNo, phase: 'end',
        aborted: controller.signal.aborted,
        content: turnContent, reasoning: turnReasoning, toolCalls
      });

      if (usage) {
        sessionTokens += usage.totalTokens || 0;
        store.addUsage({
          conversationId, model: profile.model,
          promptTokens: usage.promptTokens,
          completionTokens: usage.completionTokens,
          totalTokens: usage.totalTokens
        });
        bus.emit('usage', { turnId, stepNo, usage, sessionTokens });
      }

      /* ---- 流出错：补全工具结果后收尾 ---- */
      if (streamError) {
        const step = {
          stepNo, snapshot,
          content: turnContent, reasoning: turnReasoning,
          toolCalls: toolCalls.map((tc) => ({
            id: tc.id, name: tc.name, arguments: tc.arguments,
            result: null, ok: false,
            code: controller.signal.aborted ? 'ABORTED_BEFORE_DISPATCH' : 'TOOL_NOT_STARTED'
          })),
          status: controller.signal.aborted ? 'aborted' : 'error',
          error: streamError
        };
        steps.push(step);
        bus.emit('step/end', { turnId, stepNo, status: step.status, error: streamError });
        turnError = { code: 'STREAM_ERROR', message: streamError };
        break;
      }

      finalContent += turnContent;
      finalReasoning += turnReasoning;

      const stepRecord = {
        stepNo, snapshot,
        content: turnContent, reasoning: turnReasoning,
        toolCalls: [], status: 'ok', at: Date.now()
      };

      /* ---- 无工具调用 → 本步结束，turn 结束 ---- */
      if (!toolCalls.length) {
        steps.push(stepRecord);
        bus.emit('assistant/message', {
          turnId, stepNo, messageId: assistantMsgId,
          content: turnContent, reasoning: turnReasoning, toolCalls: []
        });
        bus.emit('step/end', { turnId, stepNo, status: 'ok' });

        store.updateMessage(assistantMsgId, {
          content: finalContent, reasoning: finalReasoning,
          cards: pendingCards, steps,
          toolCalls: steps.flatMap((s) => s.toolCalls || [])
        });
        break;
      }

      /* ---- 工具执行 ---- */
      const callRecords = [];
      for (const tc of toolCalls) {
        let args = {};
        try { args = tc.arguments ? JSON.parse(tc.arguments) : {}; } catch { args = {}; }

        bus.emit('tool/call', { turnId, stepNo, id: tc.id, name: tc.name, arguments: args });

        /* 守卫插件（外部注册的策略）—— 先于 waterfall 生效 */
        const guarded = runGuards(tc.name, args);
        if (guarded) {
          const rec = {
            id: tc.id, name: tc.name, arguments: tc.arguments,
            result: '已被工具守卫拦截：' + (guarded.reason || '不允许的操作'),
            ok: false, code: 'BLOCKED_BY_GUARD'
          };
          callRecords.push(rec);
          bus.emit('tool/result', Object.assign({ turnId, stepNo }, rec));
          continue;
        }

        const preEx = await waterfall(bus, 'tools/pre-execute', { turnId, stepNo, tool: tc.name, args });
        if (!preEx.ok) {
          const rec = {
            id: tc.id, name: tc.name, arguments: tc.arguments,
            result: '已被策略拦截：' + JSON.stringify(preEx.reason || {}),
            ok: false, code: 'BLOCKED_BY_POLICY'
          };
          callRecords.push(rec);
          bus.emit('tool/result', Object.assign({ turnId, stepNo }, rec));
          continue;
        }

        const execArgs = (preEx.payload && preEx.payload.args) || args;
        const execResult = await waterfall(bus, 'tools/execute', { turnId, stepNo, tool: tc.name, args: execArgs });

        let r;
        if (execResult.ok && execResult.payload && execResult.payload.result) {
          r = execResult.payload.result;
        } else if (tc.name === 'subagent') {
          bus.emit('status', { turnId, stepNo, text: '子代理执行中…' });
          r = await runSubagent(profile, flags, toolDefs, toolCtx, execArgs, controller.signal);
        } else if (tc.name === 'workflow') {
          bus.emit('status', { turnId, stepNo, text: '工作流执行中…' });
          r = await runWorkflow(profile, flags, toolDefs, toolCtx, execArgs, controller.signal);
        } else {
          r = await executeTool(tc.name, execArgs, toolCtx);
        }

        const postEx = await waterfall(bus, 'tools/post-execute', {
          turnId, stepNo, tool: tc.name, args: execArgs, result: r
        });
        const finalR = (postEx.payload && postEx.payload.result) || r;

        const rec = {
          id: tc.id, name: tc.name, arguments: tc.arguments,
          result: finalR.text, ok: finalR.ok
        };
        callRecords.push(rec);
        bus.emit('tool/result', Object.assign({ turnId, stepNo }, rec));
      }

      stepRecord.toolCalls = callRecords;
      steps.push(stepRecord);

      bus.emit('assistant/message', {
        turnId, stepNo, messageId: assistantMsgId,
        content: turnContent, reasoning: turnReasoning, toolCalls: callRecords
      });
      bus.emit('step/end', { turnId, stepNo, status: 'ok', toolCount: callRecords.length });

      store.updateMessage(assistantMsgId, {
        content: finalContent, reasoning: finalReasoning,
        cards: pendingCards, steps,
        toolCalls: steps.flatMap((s) => s.toolCalls || [])
      });

      if (controller.signal.aborted) break;
    }

    /* ==================== turn/end ==================== */
    const aborted = controller.signal.aborted;
    if (aborted && !turnError) turnError = { code: 'CANCELLED', message: '用户中止' };

    if (turnError) {
      for (const s of steps) {
        for (const c of s.toolCalls || []) {
          if (c.result === null) {
            c.result = c.code === 'ABORTED_BEFORE_DISPATCH' ? '调用在分发前被取消' : '工具未启动';
          }
        }
      }
      bus.emit('turn/error', Object.assign({ turnId }, turnError));
    }

    store.updateMessage(assistantMsgId, {
      content: finalContent, reasoning: finalReasoning,
      cards: pendingCards, steps,
      toolCalls: steps.flatMap((s) => s.toolCalls || []),
      isError: !!turnError && turnError.code !== 'CANCELLED'
    });

    bus.emit('turn/end', {
      turnId, steps: steps.length, sessionTokens,
      cancelled: aborted, error: turnError
    });
    bus.emit('done', {
      turnId, messageId: assistantMsgId,
      content: finalContent, reasoning: finalReasoning,
      cards: pendingCards, steps, sessionTokens,
      cancelled: aborted, error: turnError
    });

    return { ok: true, turnId, steps: steps.length };
  } catch (e) {
    sendEvent({ type: 'error', conversationId, message: e.message || String(e) });
    return { ok: false, error: e.message };
  } finally {
    running.delete(conversationId);
  }
}

function cancel(conversationId) {
  const c = running.get(conversationId);
  if (c) { c.abort(); running.delete(conversationId); return true; }
  return false;
}

function cancelAll() {
  running.forEach((c) => c.abort());
  running.clear();
  return true;
}

function runningIds() { return [...running.keys()]; }

module.exports = {
  send, cancel, cancelAll, runningIds,
  waterfall, deriveMessages, buildSystemPrompt,
  addToolGuard, runGuards
};
