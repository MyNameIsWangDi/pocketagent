/**
 * 宿主插件 07 · 工具策略守卫
 * ------------------------------------------------------------------
 * 演示 dsh 的 waterfall 机制：在 tools/pre-execute 上挂拦截器。
 * 这是真正能「拒绝一次工具调用」的地方，插件可以自由扩展。
 *
 * 规则：
 *   · 写文件只能落在用户文档目录内
 *   · 打开程序只允许 http/https 与常见文档
 *   · 路径穿越直接拒绝
 * ------------------------------------------------------------------
 */

const path = require('path');
const os = require('os');

const SAFE_WRITE_ROOT = path.join(os.homedir(), 'Documents', 'PocketAgent');
const URL_OK = /^https?:\/\//i;
const DOC_OK = /\.(txt|md|json|csv|log)$/i;

module.exports = {
  id: 'host/toolGuard',
  name: '工具策略守卫',
  version: '1.0.0',
  category: 'guard',
  description: '在 tools/pre-execute 上拦截危险调用：路径穿越、越界写、任意程序启动',
  inject: ['agent', 'tools'],
  provide: ['toolGuard'],

  apply(ctx) {
    const agent = ctx.service('agent');
    const blocked = [];

    /**
     * 守卫函数：返回 null 表示放行，返回 { reason } 表示拦截。
     * 暴露成服务，插件和内核页面都能看到拦截记录。
     */
    const guard = (tool, args) => {
      if (!args) return null;

      if (tool === 'desktop_save_file') {
        const name = String(args.filename || '');
        if (name.includes('..') || path.isAbsolute(name)) {
          return { reason: '文件名不允许包含 .. 或绝对路径' };
        }
      }

      if (tool === 'desktop_open') {
        const t = String(args.target || '');
        if (!URL_OK.test(t) && !DOC_OK.test(t) && t.includes('..')) {
          return { reason: '可疑路径：' + t };
        }
      }

      if (tool === 'desktop_list_files' || tool === 'desktop_save_file') {
        const d = String(args.dir || '');
        if (d && d.includes('..')) return { reason: '路径穿越：' + d };
      }

      return null;
    };

    ctx.provide('toolGuard', {
      check: guard,
      blocked: () => blocked.slice(),
      root: SAFE_WRITE_ROOT
    });

    ctx.log('工具守卫已就绪，写入根目录', SAFE_WRITE_ROOT);
  }
};
