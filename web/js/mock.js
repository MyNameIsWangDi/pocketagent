/* ==========================================================================
   Mock 数据层
   字段名与 app/src/main/java/com/pocketagent/app/data/social/SocialModels.kt 对齐，
   后端就绪后只需把 api.js 切到 live，界面层不用改。
   ========================================================================== */
window.MockSocial = (function () {
  const MIN = 60 * 1000;
  const HOUR = 60 * MIN;
  const DAY = 24 * HOUR;
  const now = Date.now();

  const P = {
    me: { uid: 'wd2317', nickName: '王迪', avatarSeed: 0, avatarUrl: '', signature: '工程造价 · 大四 · 备考中', campus: '中原工学院', department: '工程造价', grade: '2023级', mbti: 'INTJ' },
    suwan: { uid: 'u1001', nickName: '苏晚', avatarSeed: 1, signature: '图书馆五楼常驻', campus: '中原工学院', department: '土木工程', grade: '2023级' },
    chenzihao: { uid: 'u1002', nickName: '陈子豪', avatarSeed: 3, signature: '打球、吃饭、睡觉', campus: '中原工学院', department: '工程管理', grade: '2022级' },
    lizhiyao: { uid: 'u1003', nickName: '李知遥', avatarSeed: 2, signature: '二手书搬运工', campus: '中原工学院', department: '建筑学', grade: '2023级' },
    zhoumu: { uid: 'u1004', nickName: '周牧', avatarSeed: 5, signature: '夜跑 · 摄影', campus: '中原工学院', department: '电子信息', grade: '2023级' },
    heyinuo: { uid: 'u1005', nickName: '何一诺', avatarSeed: 4, signature: '帮带快递，有偿', campus: '中原工学院', department: '会计学', grade: '2024级' },
    zhengyu: { uid: 'u1006', nickName: '郑宇', avatarSeed: 0, signature: '组队找我', campus: '中原工学院', department: '软件工程', grade: '2023级' },
    xuqinghe: { uid: 'u1007', nickName: '许清和', avatarSeed: 1, signature: '论文写完了吗', campus: '中原工学院', department: '汉语言', grade: '2022级' },
    chenjia: { uid: 'u1008', nickName: '陈嘉', avatarSeed: 3, signature: '同班', campus: '中原工学院', department: '工程造价', grade: '2023级' },
    liyifan: { uid: 'u1009', nickName: '李一帆', avatarSeed: 0, signature: '', campus: '中原工学院', department: '土木工程', grade: '2022级' },
    suhe: { uid: 'u1010', nickName: '苏禾', avatarSeed: 4, signature: '摄影社', campus: '中原工学院', department: '视觉传达', grade: '2023级' },
    zhoutong: { uid: 'u1011', nickName: '周桐', avatarSeed: 2, signature: '', campus: '中原工学院', department: '建筑学', grade: '2024级' },
    zhangchi: { uid: 'u1012', nickName: '张弛', avatarSeed: 5, signature: '考研自习搭子', campus: '中原工学院', department: '工程造价', grade: '2023级' }
  };

  const profiles = {
    u1001: P.suwan, u1002: P.chenzihao, u1003: P.lizhiyao, u1004: P.zhoumu,
    u1005: P.heyinuo, u1006: P.zhengyu, u1007: P.xuqinghe,
    u1008: P.chenjia, u1009: P.liyifan, u1010: P.suhe, u1011: P.zhoutong, u1012: P.zhangchi
  };

  /* ---------- 会话 ---------- */
  const conversations = [
    { id: 'c_suwan', type: 'single', name: '苏晚', avatarSeed: 1, peerUid: 'u1001', peerOnline: true, unread: 2, pinned: true, lastText: '明天还是老位置？我七点半到', lastAt: now - 4 * MIN, streakDays: 12 },
    { id: 'c_ai', type: 'single', name: 'AI 助手 · PocketAgent', avatarSeed: 2, peerUid: 'ai', unread: 0, pinned: true, lastText: '已把明天的复习排进日历，8:30 提醒你', lastAt: now - 26 * MIN, isAi: true },
    { id: 'g_review', type: 'group', name: '期末复习小组', avatarSeed: 0, memberCount: 12, unread: 3, lastText: '陈子豪：结构力学重点整理好了，在群文件', lastAt: now - 52 * MIN, hasMention: false },
    { id: 'c_chenzihao', type: 'single', name: '陈子豪', avatarSeed: 3, peerUid: 'u1002', unread: 0, muted: true, lastText: '[图片]', lastAt: now - 2 * HOUR },
    { id: 'c_lizhiyao', type: 'single', name: '李知遥', avatarSeed: 2, peerUid: 'u1003', unread: 1, lastText: '那本 408 你还要吗，不要我给别人了', lastAt: now - 5 * HOUR },
    { id: 'g_errand', type: 'group', name: '南苑跑腿互助', avatarSeed: 5, memberCount: 46, unread: 0, muted: true, lastText: '何一诺：谁顺路带个快递，奶茶谢', lastAt: now - DAY },
    { id: 'c_xuqinghe', type: 'single', name: '许清和', avatarSeed: 4, peerUid: 'u1007', unread: 0, lastText: '参考文献格式我发你一份', lastAt: now - DAY - 3 * HOUR },
    { id: 'c_zhoumu', type: 'single', name: '周牧', avatarSeed: 5, peerUid: 'u1004', unread: 0, lastText: '晚上操场见，跑五公里', lastAt: now - 2 * DAY }
  ];

  const messages = {
    c_suwan: [
      { id: 'm1', fromUid: 'u1001', fromMe: false, kind: 'text', text: '你今天还去图书馆吗', createdAt: now - 3 * HOUR },
      { id: 'm2', fromMe: true, kind: 'text', text: '去，五楼靠窗那排', createdAt: now - 3 * HOUR + 2 * MIN },
      { id: 'm3', fromUid: 'u1001', fromMe: false, kind: 'text', text: '帮我占个位呗，我下课就过去', createdAt: now - 3 * HOUR + 4 * MIN },
      { id: 'm4', fromMe: true, kind: 'text', text: '行，书包放旁边了', createdAt: now - 3 * HOUR + 6 * MIN },
      { id: 'm5', fromUid: 'u1001', fromMe: false, kind: 'text', text: '救命，又被老师拖堂了', createdAt: now - 40 * MIN },
      { id: 'm6', fromMe: true, kind: 'text', text: '哈哈哈哈稳住，位子还在', createdAt: now - 38 * MIN },
      { id: 'm7', fromUid: 'u1001', fromMe: false, kind: 'text', text: '明天还是老位置？我七点半到', createdAt: now - 4 * MIN }
    ],
    c_ai: [
      { id: 'a1', fromUid: 'ai', fromMe: false, kind: 'text', text: '晚上好。今天的复习计划还剩两项：结构力学第三章习题、英语阅读两篇。', createdAt: now - 40 * MIN, isAi: true },
      { id: 'a2', fromMe: true, kind: 'text', text: '帮我排到明天早上', createdAt: now - 32 * MIN },
      { id: 'a3', fromUid: 'ai', fromMe: false, kind: 'text', text: '已把明天的复习排进日历，8:30 提醒你', createdAt: now - 26 * MIN, isAi: true }
    ],
    g_review: [
      { id: 'r1', fromUid: 'u1002', fromMe: false, kind: 'text', text: '结构力学重点整理好了，在群文件', createdAt: now - 52 * MIN },
      { id: 'r2', fromUid: 'u1006', fromMe: false, kind: 'text', text: '豪哥永远的神', createdAt: now - 48 * MIN }
    ],
    c_chenzihao: [
      { id: 'h1', fromMe: true, kind: 'text', text: '晚上打球吗', createdAt: now - 3 * HOUR },
      { id: 'h2', fromUid: 'u1002', fromMe: false, kind: 'text', text: '打，老时间七点', createdAt: now - 2.5 * HOUR },
      { id: 'h3', fromUid: 'u1002', fromMe: false, kind: 'text', text: '场地我订了，别迟到', createdAt: now - 2 * HOUR }
    ],
    c_lizhiyao: [
      { id: 'l1', fromUid: 'u1003', fromMe: false, kind: 'text', text: '那本 408 你还要吗，不要我给别人了', createdAt: now - 5 * HOUR }
    ],
    g_errand: [
      { id: 'e1', fromUid: 'u1005', fromMe: false, kind: 'text', text: '谁顺路带个快递，奶茶谢', createdAt: now - DAY }
    ],
    c_xuqinghe: [
      { id: 'x1', fromUid: 'u1007', fromMe: false, kind: 'text', text: '参考文献格式我发你一份', createdAt: now - DAY - 3 * HOUR }
    ],
    c_zhoumu: [
      { id: 'z1', fromUid: 'u1004', fromMe: false, kind: 'text', text: '晚上操场见，跑五公里', createdAt: now - 2 * DAY }
    ]
  };

  /* ---------- 通讯录 ---------- */
  const friendUids = ['u1001', 'u1002', 'u1003', 'u1004', 'u1005', 'u1006', 'u1007', 'u1008', 'u1009', 'u1010', 'u1011', 'u1012'];
  const requests = [
    { id: 'fr1', note: '同专业，一起复习结构力学', source: 'search', createdAt: now - 2 * HOUR, profile: { uid: 'u2001', nickName: '邓栖', avatarSeed: 2, signature: '结构力学恐惧症患者', campus: '中原工学院', department: '工程造价', grade: '2023级' } },
    { id: 'fr2', note: '你好，我也是鹤壁的', source: 'search', createdAt: now - DAY, profile: { uid: 'u2002', nickName: '顾南', avatarSeed: 4, signature: '在郑州的鹤壁人', campus: '中原工学院', department: '市场营销', grade: '2024级' } }
  ];
  const suggestions = [
    { profile: { uid: 'u3001', nickName: '温叙', avatarSeed: 3, campus: '中原工学院', department: '建筑学', grade: '2023级' }, reason: '共同好友 5 人', mutualCount: 5 },
    { profile: { uid: 'u3002', nickName: '宋亦', avatarSeed: 1, campus: '中原工学院', department: '工程造价', grade: '2023级' }, reason: '同专业同届', mutualCount: 3 },
    { profile: { uid: 'u3003', nickName: '陆雪', avatarSeed: 5, campus: '中原工学院', department: '软件工程', grade: '2022级' }, reason: '同在「期末复习小组」', mutualCount: 2 },
    { profile: { uid: 'u3004', nickName: '沈迟', avatarSeed: 0, campus: '中原工学院', department: '土木工程', grade: '2023级' }, reason: '常看同一个话题', mutualCount: 1 }
  ];

  /* ---------- 广场 ---------- */
  const posts = [
    {
      id: 'p1', category: '组队', tags: ['自习搭子', '图书馆'],
      text: '周末图书馆五楼组队自习，冲一波结构力学期末。\n现在两个人，还差两个，自控力强一点的优先（我容易摸鱼）。',
      images: [], createdAt: now - 12 * MIN, author: P.suwan,
      likeCount: 34, commentCount: 6, liked: false, favorited: false, recommendReason: '同专业同学',
      activity: { title: '周末自习搭子', timeText: '周六 09:00 · 图书馆五楼', place: '图书馆五楼', maxMembers: 4, members: ['u1001', 'u1006'], memberNames: ['苏晚', '郑宇'], joined: false }
    },
    {
      id: 'p2', category: '闲置交易', tags: ['考研', '教材'],
      text: '出 408 计算机统考复习全书，八成新，只有前两章有笔记，不影响看。\n自提在 12 号楼。',
      images: ['assets/feed/books.jpg'], createdAt: now - 48 * MIN, author: P.lizhiyao,
      likeCount: 12, commentCount: 3, liked: false, favorited: true,
      product: { title: '408 计算机统考复习全书', priceCents: 2500, condition: '八成新', category: '教材', status: 'active' }
    },
    {
      id: 'p3', category: '校园动态', tags: ['树洞'], anonymous: true, anonAlias: '匿名 · 樟树下',
      text: '大四了，考研复习到一半突然不知道自己为什么要考。\n每天六点半起，图书馆坐到闭馆，回来躺床上又觉得什么都没学到。\n有没有人跟我一样，明知道该坚持，但就是提不起劲。',
      images: [], createdAt: now - 2 * HOUR, author: { uid: 'anon', nickName: '匿名 · 樟树下', avatarSeed: 4 },
      likeCount: 87, commentCount: 24, liked: true, favorited: false, recommendReason: '你可能想聊'
    },
    {
      id: 'p4', category: '校园动态', tags: ['食堂测评', '干饭'],
      text: '三食堂二楼新开的麻辣香锅，人均 18，量给得很实在。\n微辣已经挺辣了，不能吃辣的慎重。排队大概十分钟，建议错峰。',
      images: ['assets/feed/canteen.jpg'], createdAt: now - 4 * HOUR, author: P.zhoumu,
      likeCount: 156, commentCount: 31, liked: false, favorited: false
    },
    {
      id: 'p5', category: '求助', tags: ['失物招领'],
      text: '有没有人在 3 号教学楼捡到一张校园卡，姓名王**，卡号尾号 3721。\n补办要等三天，着急刷门禁，重谢。',
      images: [], createdAt: now - 7 * HOUR, author: P.heyinuo,
      likeCount: 5, commentCount: 4, liked: false, favorited: false
    },
    {
      id: 'p6', category: '组队', tags: ['夜跑', '操场'],
      text: '每天九点操场夜跑，五公里，配速 6 分半，跑完一起拉伸。\n一个人跑容易放弃，组个队互相盯着。',
      images: ['assets/feed/track.jpg'], createdAt: now - 9 * HOUR, author: P.zhoumu,
      likeCount: 41, commentCount: 12, liked: false, favorited: false,
      activity: { title: '操场夜跑打卡', timeText: '每天 21:00 · 东操场', place: '东操场', maxMembers: 8, members: ['u1004'], memberNames: ['周牧'], joined: true }
    },
    {
      id: 'p7', category: '活动', tags: ['音乐节', '周末'],
      text: '周六晚七点，大学生活动中心，「秋日回声」校园音乐节。\n免票入场，有乐队、民谣和随机抽奖，来的话记得带学生证。',
      images: [], createdAt: now - DAY, author: P.chenzihao,
      likeCount: 203, commentCount: 45, liked: false, favorited: false, featured: true
    },
    {
      id: 'p8', category: '学习', tags: ['打卡', '考研'],
      text: '第 47 天，今天把结构力学的位移法刷完了。\n从最开始一章看三天，到现在一天两章，进度总算像样了。',
      images: ['assets/feed/library.jpg'], createdAt: now - DAY - 5 * HOUR, author: P.suwan,
      likeCount: 64, commentCount: 9, liked: false, favorited: false
    },
    {
      id: 'p9', category: '学习', tags: ['工程造价', '备考'],
      text: '计价与计量的第三章终于过完一遍，真题错了 11 个，基本都卡在清单计价规则上。\n整理了一份错题清单，需要的同学评论区扣 1。',
      images: [], createdAt: now - 3 * DAY, author: P.me,
      likeCount: 28, commentCount: 2, liked: false, favorited: false, mine: true
    },
    {
      id: 'p10', category: '校园动态', tags: ['随手拍'],
      text: '傍晚从图书馆出来，绕操场走了两圈，天从粉的变成蓝紫的。\n在郑州待了三年，还是会被这种天色骗到，觉得日子很值得。',
      images: ['assets/feed/track.jpg'], createdAt: now - 6 * DAY, author: P.me,
      likeCount: 46, commentCount: 1, liked: false, favorited: false, mine: true
    }
  ];

  const comments = {
    p1: [
      { id: 'c1', text: '我可以，正好也在五楼', createdAt: now - 9 * MIN, author: P.chenzihao, likeCount: 3, liked: false },
      { id: 'c2', text: '自控力这块我也不敢保证哈哈哈', createdAt: now - 7 * MIN, author: P.zhengyu, likeCount: 5, liked: false },
      { id: 'c3', text: '带我，我七点就到', createdAt: now - 3 * MIN, author: P.heyinuo, likeCount: 1, liked: false }
    ],
    p2: [
      { id: 'c4', text: '还在吗，我要', createdAt: now - 30 * MIN, author: P.zhoumu, likeCount: 0, liked: false },
      { id: 'c5', text: '20 出吗', createdAt: now - 20 * MIN, author: P.zhengyu, likeCount: 0, liked: false }
    ],
    p3: [
      { id: 'c6', text: '我也是，撑住', createdAt: now - 90 * MIN, author: P.suwan, likeCount: 22, liked: true },
      { id: 'c7', text: '休息一天不丢人，真的', createdAt: now - 70 * MIN, author: P.xuqinghe, likeCount: 18, liked: false }
    ],
    p4: [
      { id: 'c8', text: '明天就去，谢谢测评', createdAt: now - 3 * HOUR, author: P.lizhiyao, likeCount: 4, liked: false }
    ],
    p5: [], p6: [], p7: [], p8: [],
    p9: [
      { id: 'c9', text: '扣 1，清单发我一份', createdAt: now - 3 * DAY + 40 * MIN, author: P.zhangchi, likeCount: 2, liked: false },
      { id: 'c10', text: '我也卡在清单计价，第二章就开始晕', createdAt: now - 3 * DAY + 90 * MIN, author: P.chenjia, likeCount: 1, liked: false }
    ],
    p10: [
      { id: 'c11', text: '这个天色绝了', createdAt: now - 6 * DAY + 60 * MIN, author: P.suhe, likeCount: 3, liked: false }
    ]
  };

  /* ---------- 持久化（点赞 / 收藏 / 新帖 / 新消息） ---------- */
  const KEY = 'pa.social.mock.v1';
  let store = { likes: {}, favs: {}, cmtLikes: {}, sentPosts: [], sentComments: {}, sentMsgs: {} };
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) store = Object.assign(store, JSON.parse(raw));
  } catch (e) { /* 忽略损坏缓存 */ }
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(store)); } catch (e) {} };

  function withViewerState(post) {
    const liked = store.likes[post.id];
    const fav = store.favs[post.id];
    return Object.assign({}, post, {
      liked: liked === undefined ? !!post.liked : liked,
      favorited: fav === undefined ? !!post.favorited : fav,
      likeCount: post.likeCount + (liked === undefined ? 0 : (liked ? 1 : 0) - (post.liked ? 1 : 0)),
      commentCount: post.commentCount + ((store.sentComments[post.id] || []).length)
    });
  }

  function allPosts() {
    const mine = (store.sentPosts || []).slice();
    return mine.concat(posts);
  }

  const latency = () => new Promise(r => setTimeout(r, 90 + Math.random() * 110));

  async function call(action, payload) {
    payload = payload || {};
    await latency();
    switch (action) {
      case 'auth.me':
        return { ok: true, user: P.me };

      case 'chat.list':
        return {
          ok: true,
          conversations: conversations.map(c => Object.assign({}, c, {
            lastText: (store.sentMsgs[c.id] || []).length
              ? store.sentMsgs[c.id][store.sentMsgs[c.id].length - 1].text
              : c.lastText,
            lastAt: (store.sentMsgs[c.id] || []).length
              ? store.sentMsgs[c.id][store.sentMsgs[c.id].length - 1].createdAt
              : c.lastAt
          }))
        };

      case 'chat.messages': {
        const base = messages[payload.convId] || [];
        return { ok: true, messages: base.concat(store.sentMsgs[payload.convId] || []) };
      }

      case 'chat.send': {
        const list = store.sentMsgs[payload.convId] || (store.sentMsgs[payload.convId] = []);
        const msg = {
          id: 'local_' + Date.now(), convId: payload.convId, fromUid: P.me.uid,
          fromMe: true, kind: 'text', text: payload.text, createdAt: Date.now()
        };
        list.push(msg);
        save();
        return { ok: true, message: msg };
      }

      case 'friend.list':
        return { ok: true, friends: friendUids.map(uid => ({ profile: profiles[uid], since: now - 30 * DAY })) };

      case 'friend.requests':
        return { ok: true, requests: requests };

      case 'friend.suggestions':
        return { ok: true, suggestions: suggestions };

      case 'friend.accept': {
        const item = requests.find(r => r.id === payload.id);
        if (item) { profiles[item.profile.uid] = item.profile; friendUids.push(item.profile.uid); }
        return { ok: true };
      }

      case 'feed.list': {
        let list = allPosts().map(withViewerState);
        const cat = payload.category;
        if (cat && cat !== '全部') list = list.filter(p => p.category === cat);
        if (payload.sort === 'hot' || payload.sort === 'recommended') {
          list = list.slice().sort((a, b) => (b.likeCount * 2 + b.commentCount * 3) - (a.likeCount * 2 + a.commentCount * 3));
        } else {
          list = list.slice().sort((a, b) => b.createdAt - a.createdAt);
        }
        return { ok: true, posts: list };
      }

      case 'feed.detail': {
        const p = allPosts().find(p => p.id === payload.id);
        return p ? { ok: true, post: withViewerState(p) } : { ok: false, reason: 'NOT_FOUND', message: '帖子不存在' };
      }

      case 'feed.like': {
        store.likes[payload.id] = !!payload.liked;
        save();
        return { ok: true };
      }

      case 'feed.favorite': {
        store.favs[payload.id] = !!payload.favorited;
        save();
        return { ok: true };
      }

      case 'feed.comments': {
        const base = (comments[payload.id] || []);
        const extra = store.sentComments[payload.id] || [];
        return { ok: true, comments: base.concat(extra) };
      }

      case 'feed.comment': {
        const list = store.sentComments[payload.id] || (store.sentComments[payload.id] = []);
        const c = { id: 'lc_' + Date.now(), text: payload.text, createdAt: Date.now(), author: P.me, likeCount: 0, liked: false, mine: true };
        list.push(c);
        save();
        return { ok: true, comment: c };
      }

      case 'feed.publish': {
        const post = {
          id: 'lp_' + Date.now(), category: payload.category || '校园动态',
          tags: payload.tags || [], text: payload.text || '', images: [],
          createdAt: Date.now(), author: P.me,
          likeCount: 0, commentCount: 0, liked: false, favorited: false, mine: true
        };
        (store.sentPosts || (store.sentPosts = [])).unshift(post);
        save();
        return { ok: true, post: post };
      }

      case 'notify.list':
        return { ok: true, unread: 3 };

      default:
        return { ok: false, reason: 'UNKNOWN_ACTION', message: '未知操作：' + action };
    }
  }

  return { call: call, reset: function () { localStorage.removeItem(KEY); } };
})();