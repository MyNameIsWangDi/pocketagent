/**
 * PocketAgent Plugin Kernel
 * ------------------------------------------------------------------
 * 参考 DeepSeek Harness 的 Cordis 容器设计，但只保留真正需要的部分：
 *
 *   1. 插件带 manifest：id / name / version / inject / provide
 *   2. 容器做**拓扑排序**装配，环形依赖直接报错而不是死锁
 *   3. 服务注册表：插件 provide 服务，其他插件 inject 拿到
 *   4. 生命周期：apply(ctx) → dispose，支持单插件热重载
 *   5. 状态可观测：给「插件内核」页面提供完整依赖图
 *
 * 与 Cordis 的差异：
 *   - 不做 Scope 继承（用不上）
 *   - 不做响应式（非响应式应用）
 *   - 单进程（不分 host/client runner），但服务层是统一的
 * ------------------------------------------------------------------
 */

const VERSION = 1;

/** 环形依赖 / 缺依赖 的错误类型，便于界面区分 */
class KernelError extends Error {
  constructor(kind, message, detail) {
    super(message);
    this.kind = kind;           // 'cycle' | 'missing' | 'duplicate' | 'failed'
    this.detail = detail || {};
  }
}

class Kernel {
  constructor(options = {}) {
    /** id -> 定义 */
    this.defs = new Map();
    /** id -> 实例状态 */
    this.instances = new Map();
    /** 服务名 -> 提供者 id */
    this.services = new Map();
    /** 服务名 -> 值 */
    this.serviceValues = new Map();
    /** 事件监听 */
    this.listeners = new Map();
    this.started = false;
    this.log = [];
    this.options = options;
  }

  /* ------------------------------------------------------------ 注册 */

  /**
   * 注册一个插件定义。
   * @param {object} def
   * @param {string} def.id
   * @param {string} [def.name]
   * @param {string} [def.version]
   * @param {string[]} [def.inject]    依赖的服务名
   * @param {string[]} [def.provide]   提供的服务名
   * @param {boolean} [def.critical]   失败时是否阻止启动
   * @param {(ctx: PluginContext) => any} def.apply
   */
  register(def) {
    if (!def || !def.id) throw new KernelError('duplicate', '插件缺少 id');
    if (this.defs.has(def.id)) {
      throw new KernelError('duplicate', `插件 ${def.id} 重复注册`, { id: def.id });
    }
    const normalized = {
      id: def.id,
      name: def.name || def.id,
      version: def.version || '1.0.0',
      description: def.description || '',
      category: def.category || 'other',
      inject: def.inject || [],
      provide: def.provide || [],
      optionalInject: def.optionalInject || [],
      critical: !!def.critical,
      apply: def.apply || (() => {}),
      /** 供界面展示：声明了多少能力 */
      meta: def.meta || {}
    };
    this.defs.set(def.id, normalized);
    this.instances.set(def.id, { state: 'registered', error: null, startedAt: 0 });
    return normalized;
  }

  /* ------------------------------------------------------------ 解析 */

  /**
   * 拓扑排序。返回启动顺序。
   * inject 的服务名 → 反查由哪个插件提供 → 建边
   */
  resolve() {
    // 服务 → 提供者
    const providerOf = new Map();
    for (const def of this.defs.values()) {
      for (const svc of def.provide) {
        if (providerOf.has(svc)) {
          throw new KernelError('duplicate', `服务 "${svc}" 被多个插件提供`,
            { service: svc, a: providerOf.get(svc), b: def.id });
        }
        providerOf.set(svc, def.id);
      }
    }

    // 建依赖边
    const edges = new Map();     // id -> Set(dep ids)
    const missing = [];
    for (const def of this.defs.values()) {
      const deps = new Set();
      for (const svc of def.inject) {
        const owner = providerOf.get(svc);
        if (!owner) {
          // 可能是内核自带服务
          if (!this.serviceValues.has(svc)) {
            missing.push({ plugin: def.id, service: svc });
          }
          continue;
        }
        if (owner !== def.id) deps.add(owner);
      }
      edges.set(def.id, deps);
    }

    if (missing.length) {
      const msg = missing.map((m) => `${m.plugin} 需要 "${m.service}"`).join('；');
      throw new KernelError('missing', `缺少依赖服务：${msg}`, { missing });
    }

    // Kahn 拓扑排序
    const indegree = new Map();
    for (const id of this.defs.keys()) indegree.set(id, 0);
    for (const [id, deps] of edges) {
      indegree.set(id, deps.size);
    }
    const queue = [...indegree.entries()].filter(([, n]) => n === 0).map(([id]) => id);
    const order = [];
    while (queue.length) {
      const id = queue.shift();
      order.push(id);
      for (const [other, deps] of edges) {
        if (deps.has(id)) {
          deps.delete(id);
          indegree.set(other, indegree.get(other) - 1);
          if (indegree.get(other) === 0) queue.push(other);
        }
      }
    }

    if (order.length !== this.defs.size) {
      const stuck = [...this.defs.keys()].filter((id) => !order.includes(id));
      const cycle = this.findCycle(stuck, edges);
      throw new KernelError('cycle', `检测到环形依赖：${cycle.join(' → ')}`,
        { cycle, stuck });
    }

    return order;
  }

  /** 在陷入环的节点里找一条具体环路，方便报错 */
  findCycle(nodes, edges) {
    const set = new Set(nodes);
    const seen = new Set();
    const stack = [];
    let found = null;

    const dfs = (id) => {
      if (found) return;
      if (stack.includes(id)) {
        found = [...stack.slice(stack.indexOf(id)), id];
        return;
      }
      if (seen.has(id)) return;
      seen.add(id);
      stack.push(id);
      for (const dep of edges.get(id) || []) {
        if (set.has(dep)) dfs(dep);
      }
      stack.pop();
    };
    for (const n of nodes) {
      if (!found) dfs(n);
    }
    return found || nodes;
  }

  /* ------------------------------------------------------------ 生命周期 */

  /** 全量启动：解析 → 按顺序 apply（支持异步插件） */
  async start() {
    if (this.started) return this.status();
    this.log = [];
    const order = this.resolve();
    this.emit('kernel:beforeStart', { order });

    for (const id of order) {
      await this.startOne(id);
    }
    this.started = true;
    this.emit('kernel:started', { order, services: [...this.services.keys()] });
    return this.status();
  }

  async startOne(id) {
    const def = this.defs.get(id);
    const inst = this.instances.get(id);
    if (!def || !inst) return;
    if (inst.state === 'active') return;

    const ctx = this.createContext(def);
    try {
      const result = def.apply(ctx);
      // 异步插件：等它完成，失败也能被捕获
      if (result && typeof result.then === 'function') {
        await result;
      }
      inst.state = 'active';
      inst.error = null;
      inst.startedAt = Date.now();
      this.track(`✓ ${id} 启动`, 'ok');
    } catch (e) {
      inst.state = 'failed';
      inst.error = e.message || String(e);
      inst.startedAt = Date.now();
      this.track(`✗ ${id} 失败：${inst.error}`, 'error');
      this.emit('kernel:pluginFailed', { id, error: inst.error });
      if (def.critical) {
        throw new KernelError('failed', `关键插件 ${id} 启动失败：${inst.error}`, { id, error: inst.error });
      }
    }
  }

  /** 停掉单个插件（热重载用） */
  stopOne(id) {
    const inst = this.instances.get(id);
    const def = this.defs.get(id);
    if (!inst || !def) return false;
    if (inst.state !== 'active') return false;

    // 清理它提供的服务
    for (const svc of def.provide) {
      if (this.services.get(svc) === id) {
        this.services.delete(svc);
        this.serviceValues.delete(svc);
      }
    }
    // 触发 dispose
    const handlers = this.disposers?.get(id) || [];
    for (const h of handlers) {
      try { h(); } catch { /* ignore */ }
    }
    if (this.disposers) this.disposers.delete(id);

    inst.state = 'stopped';
    this.track(`○ ${id} 已停止`, 'info');
    return true;
  }

  stopAll() {
    for (const def of this.defs.values()) {
      this.stopOne(def.id);
    }
    this.started = false;
  }

  /** 热重载：停 → 重新 apply */
  async reload(id) {
    const def = this.defs.get(id);
    if (!def) return { ok: false, error: '插件不存在' };
    this.stopOne(id);
    this.instances.set(id, { state: 'registered', error: null, startedAt: 0 });
    await this.startOne(id);
    const inst = this.instances.get(id);
    return { ok: inst.state === 'active', error: inst.error };
  }

  /* ------------------------------------------------------------ Context */

  createContext(def) {
    const kernel = this;
    if (!this.disposers) this.disposers = new Map();

    const ctx = {
      id: def.id,
      version: def.version,

      /** 取服务，缺失时抛错（帮助插件早失败） */
      service(name) {
        if (!kernel.serviceValues.has(name)) {
          throw new Error(`插件 ${def.id} 需要服务 "${name}"，但它尚未提供`);
        }
        return kernel.serviceValues.get(name);
      },

      /** 可选取值，缺失返回 undefined */
      tryService(name) {
        return kernel.serviceValues.get(name);
      },

      /** 注册服务。只有 provide 里声明过才允许 */
      provide(name, value) {
        if (!def.provide.includes(name)) {
          throw new Error(`插件 ${def.id} 未在 provide 中声明服务 "${name}"`);
        }
        kernel.services.set(name, def.id);
        kernel.serviceValues.set(name, value);
        kernel.emit('kernel:service', { name, provider: def.id });
        return value;
      },

      /** 订阅内核事件 */
      on(event, handler) {
        if (!kernel.listeners.has(event)) kernel.listeners.set(event, new Set());
        kernel.listeners.get(event).add(handler);
        // 返回取消订阅
        return () => kernel.listeners.get(event)?.delete(handler);
      },

      /** 注册清理函数 */
      onDispose(fn) {
        if (!kernel.disposers.has(def.id)) kernel.disposers.set(def.id, []);
        kernel.disposers.get(def.id).push(fn);
      },

      /** 注册一个子插件（插件自己扩展自己） */
      use(childDef) {
        const child = { ...childDef, id: `${def.id}/${childDef.id}` };
        kernel.register(child);
        if (kernel.started) kernel.startOne(child.id);
        return child.id;
      },

      log: (...args) => kernel.track(`[${def.id}] ${args.join(' ')}`, 'info'),
      emit: (event, payload) => kernel.emit(event, payload, def.id)
    };

    return ctx;
  }

  /* ------------------------------------------------------------ 事件 */

  /** 内核级订阅（插件外也能监听，如界面、日志） */
  on(event, handler) {
    if (!this.listeners.has(event)) this.listeners.set(event, new Set());
    this.listeners.get(event).add(handler);
    return () => this.listeners.get(event)?.delete(handler);
  }

  emit(event, payload, from) {
    const set = this.listeners.get(event);
    if (set) {
      for (const h of set) {
        try { h(payload, from); } catch { /* 单个监听器出错不影响其他 */ }
      }
    }
    const wild = this.listeners.get('*');
    if (wild) {
      for (const h of wild) {
        try { h({ event, payload, from }); } catch { /* ignore */ }
      }
    }
  }

  track(message, level = 'info') {
    this.log.push({ at: Date.now(), level, message });
    if (this.log.length > 400) this.log.shift();
    if (this.options.onLog) this.options.onLog(message, level);
  }

  /* ------------------------------------------------------------ 查询 */

  getService(name) { return this.serviceValues.get(name); }
  hasService(name) { return this.serviceValues.has(name); }

  /** 给界面用的完整状态快照 */
  status() {
    const nodes = [];
    for (const def of this.defs.values()) {
      const inst = this.instances.get(def.id) || {};
      const providerOf = new Map();
      for (const d of this.defs.values()) {
        for (const s of d.provide) providerOf.set(s, d.id);
      }
      nodes.push({
        id: def.id,
        name: def.name,
        version: def.version,
        description: def.description,
        category: def.category,
        state: inst.state || 'registered',
        error: inst.error || null,
        startedAt: inst.startedAt || 0,
        provide: def.provide,
        inject: def.inject,
        deps: def.inject
          .map((s) => providerOf.get(s))
          .filter(Boolean)
          .filter((x, i, a) => a.indexOf(x) === i),
        critical: def.critical,
        meta: def.meta
      });
    }
    return {
      version: VERSION,
      started: this.started,
      total: nodes.length,
      active: nodes.filter((n) => n.state === 'active').length,
      failed: nodes.filter((n) => n.state === 'failed').length,
      services: [...this.services.entries()].map(([name, provider]) => ({ name, provider })),
      nodes,
      log: this.log.slice(-120)
    };
  }

  /** 环形依赖检测（界面主动校验用） */
  validate() {
    try {
      const order = this.resolve();
      return { ok: true, order };
    } catch (e) {
      return { ok: false, kind: e.kind, message: e.message, detail: e.detail };
    }
  }
}

module.exports = { Kernel, KernelError, VERSION };
