package com.pocketagent.app.data.script

/**
 * 内置小程序（代码只读，AI 不可修改）。
 *
 * AI 可以调用它们的功能：数据全部存在 `ctx.state` 里，AI 通过 `mini_app_data`
 * 工具下发与按钮完全相同的 action 指令，因此 App 里看到的数据和 AI 操作的是
 * 同一份，天然同步。
 *
 * 每个模板都要能通过 MiniAppRuntime 的自测与设计体检：
 *  - 字号层级用 variant（h1/h3/caption），不硬编码 size
 *  - gap 只用允许档位（4/8/10/12/16/20/24）
 *  - 明细用 list，指标用 stats
 */
object BuiltInMiniApps {

    const val KEY_LEDGER = "ledger"
    const val KEY_TRIP = "trip"

    data class Spec(
        val key: String,
        val name: String,
        val emoji: String,
        val description: String,
        val code: String
    )

    val all: List<Spec> by lazy {
        listOf(
            Spec(
                key = KEY_LEDGER,
                name = "记账本",
                emoji = "💰",
                description = "记收入支出、按月统计结余，支持分类汇总（内置只读，可让 AI 代记账）",
                code = LEDGER_CODE
            ),
            Spec(
                key = KEY_TRIP,
                name = "行程计划",
                emoji = "🧭",
                description = "规划多目的地行程、逐项打勾、看预算合计（内置只读，可让 AI 代为增删）",
                code = TRIP_CODE
            )
        )
    }

    fun byKey(key: String): Spec? = all.firstOrNull { it.key == key }

    // ---------------------------------------------------------------- 记账本

    /**
     * action 约定（用户点击与 AI 指令共用）：
     *   add|名称|金额|分类      金额正数=收入，负数=支出
     *   del:id                 删除（按稳定 id，筛选状态下也正确）
     *   clear                  清空
     *   filter:全部|收入|支出   切换筛选
     */
    private val LEDGER_CODE = """
        // 内置：记账本（代码只读，AI 通过 mini_app_data 下发 action）
        var s = ctx.state || {};
        var entries = s.entries || [];
        var filter = s.filter || '全部';
        var act = (ctx.action || '').trim();

        if (act.indexOf('add|') === 0) {
          var parts = act.split('|');
          var name = (parts[1] || '').trim();
          var amount = Number(parts[2] || 0);
          var cat = (parts[3] || '其他').trim() || '其他';
          if (name && !isNaN(amount) && amount !== 0) {
            var maxId = 0;
            entries.forEach(function (e) { if (e.id > maxId) maxId = e.id; });
            entries.push({ id: maxId + 1, name: name, amount: amount, cat: cat, at: Date.now() });
          }
        }
        if (act.indexOf('del:') === 0) {
          // 按稳定 id 删除：筛选状态下下标会错位，id 不会
          var targetId = Number(act.slice(4));
          entries = entries.filter(function (e) { return e.id !== targetId; });
        }
        if (act === 'clear') entries = [];
        if (act.indexOf('filter:') === 0) filter = act.slice(7) || '全部';

        var income = 0, expense = 0;
        var byCat = {};
        entries.forEach(function (e) {
          if (e.amount >= 0) {
            income += e.amount;
          } else {
            expense += -e.amount;
            var c = e.cat || '其他';
            byCat[c] = (byCat[c] || 0) + (-e.amount);
          }
        });

        var visible = entries.filter(function (e) {
          if (filter === '收入') return e.amount >= 0;
          if (filter === '支出') return e.amount < 0;
          return true;
        }).slice().reverse();

        var rows = visible.map(function (e, i) {
          var sign = e.amount >= 0 ? '+' : '';
          return {
            label: e.name,
            hint: (e.cat || '其他'),
            value: sign + e.amount,
            color: e.amount >= 0 ? '#2E9C7E' : '#E0533F',
            action: 'del:' + e.id
          };
        });

        var catRows = Object.keys(byCat).map(function (k) {
          return { label: k, value: String(byCat[k]) };
        });

        var empty = entries.length === 0;

        // Rhino 对「三元里直接写对象字面量」支持差，这里先建变量再拼装
        var detailNode;
        if (empty) {
          detailNode = { type: 'empty', emoji: '📭', title: '还没有账目', label: '在上方记第一笔' };
        } else {
          detailNode = { type: 'list', title: '明细（点击可删除）', items: rows };
        }

        var catNode;
        if (catRows.length === 0) {
          catNode = { type: 'divider' };
        } else {
          catNode = { type: 'list', title: '分类支出', items: catRows };
        }

        var clearNode;
        if (entries.length === 0) {
          clearNode = { type: 'divider' };
        } else {
          clearNode = { type: 'button', variant: 'danger', text: '清空全部', action: 'clear' };
        }

        var allBtnVariant = filter === '全部' ? 'primary' : 'ghost';
        var inBtnVariant = filter === '收入' ? 'primary' : 'ghost';
        var outBtnVariant = filter === '支出' ? 'primary' : 'ghost';

        return JSON.stringify({
          state: { entries: entries, filter: filter },
          view: {
            type: 'column',
            gap: 16,
            children: [
              { type: 'title', variant: 'h1', text: '记账本' },
              { type: 'stats', items: [
                { label: '收入', value: String(income) },
                { label: '支出', value: String(expense) },
                { label: '结余', value: String(income - expense) }
              ] },
              { type: 'card', gap: 10, children: [
                { type: 'input', key: 'nm', label: '项目', placeholder: '例如：午饭' },
                { type: 'input', key: 'amt', label: '金额', placeholder: '支出填负数，如 -32' },
                { type: 'input', key: 'cat', label: '分类', placeholder: '餐饮 / 交通 / 工资…' },
                { type: 'button', variant: 'primary', text: '记一笔',
                  action: 'add|{{nm}}|{{amt}}|{{cat}}' }
              ] },
              { type: 'row', gap: 8, children: [
                { type: 'button', flex: 1, variant: allBtnVariant, text: '全部', action: 'filter:全部' },
                { type: 'button', flex: 1, variant: inBtnVariant, text: '收入', action: 'filter:收入' },
                { type: 'button', flex: 1, variant: outBtnVariant, text: '支出', action: 'filter:支出' }
              ] },
              detailNode,
              catNode,
              clearNode
            ]
          }
        });
    """.trimIndent()

    // ---------------------------------------------------------------- 行程计划

    /**
     * action 约定（与用户点按钮完全一致，AI 通过 mini_app_data 下发）：
     *   add|标题|地点|天数|预算   追加一站
     *   del:id                   删除（按稳定 id）
     *   done:id                  勾选/取消
     *   title|行程名称            修改行程名
     *   clear                    清空所有站点
     */
    private val TRIP_CODE = """
        // 内置：行程计划（代码只读，AI 通过 mini_app_data 下发 action）
        var s = ctx.state || {};
        var stops = s.stops || [];
        var title = s.title || '我的行程';
        var act = (ctx.action || '').trim();

        if (act.indexOf('title|') === 0) {
          var t = act.slice(6).trim();
          if (t) title = t;
        }
        if (act.indexOf('add|') === 0) {
          var parts = act.split('|');
          var name = (parts[1] || '').trim();
          if (name) {
            var maxId = 0;
            stops.forEach(function (st) { if (st.id > maxId) maxId = st.id; });
            stops.push({
              id: maxId + 1,
              name: name,
              place: (parts[2] || '').trim(),
              day: Number(parts[3] || 1) || 1,
              cost: Number(parts[4] || 0) || 0,
              done: false
            });
          }
        }
        if (act.indexOf('done:') === 0) {
          var doneId = Number(act.slice(5));
          stops.forEach(function (st) {
            if (st.id === doneId) st.done = !st.done;
          });
        }
        if (act.indexOf('del:') === 0) {
          var delId = Number(act.slice(4));
          stops = stops.filter(function (st) { return st.id !== delId; });
        }
        if (act === 'clear') stops = [];

        var total = 0, finished = 0;
        stops.forEach(function (st) {
          total += Number(st.cost || 0);
          if (st.done) finished += 1;
        });

        var rows = stops.map(function (st, i) {
          return {
            label: (st.done ? '✅ ' : '⬜ ') + st.name,
            hint: '第 ' + st.day + ' 天' + (st.place ? ' · ' + st.place : '') +
              (st.cost ? ' · 预算 ' + st.cost : ''),
            value: st.done ? '已完成' : '',
            action: 'done:' + st.id
          };
        });

        var progressNode;
        if (stops.length === 0) {
          progressNode = { type: 'divider' };
        } else {
          progressNode = {
            type: 'progress',
            percent: Math.round(finished * 100 / stops.length),
            label: '已打卡 ' + finished + '/' + stops.length
          };
        }

        var listNode;
        if (stops.length === 0) {
          listNode = { type: 'empty', emoji: '🧭', title: '还没有安排', label: '先加一个想去的地方' };
        } else {
          listNode = { type: 'list', title: '行程（点击打勾）', items: rows };
        }

        var clearNode;
        if (stops.length === 0) {
          clearNode = { type: 'divider' };
        } else {
          clearNode = { type: 'button', variant: 'danger', text: '清空行程', action: 'clear' };
        }

        return JSON.stringify({
          state: { stops: stops, title: title },
          view: {
            type: 'column',
            gap: 16,
            children: [
              { type: 'title', variant: 'h1', text: title },
              { type: 'stats', items: [
                { label: '站点', value: String(stops.length) },
                { label: '已完成', value: String(finished) },
                { label: '预算合计', value: String(total) }
              ] },
              progressNode,
              { type: 'card', gap: 10, children: [
                { type: 'input', key: 'nm', label: '站点名称', placeholder: '例如：故宫博物院' },
                { type: 'input', key: 'pl', label: '地点', placeholder: '北京 / 东城区' },
                { type: 'input', key: 'dy', label: '第几天', placeholder: '1' },
                { type: 'input', key: 'cs', label: '预算', placeholder: '60' },
                { type: 'button', variant: 'primary', text: '加入行程',
                  action: 'add|{{nm}}|{{pl}}|{{dy}}|{{cs}}' }
              ] },
              listNode,
              clearNode
            ]
          }
        });
    """.trimIndent()
}
