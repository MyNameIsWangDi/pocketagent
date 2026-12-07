/* ==========================================================================
   SocialApi · 协议客户端
   与 Android 端一致：POST JSON { action, token, ...参数 }
   返回 { ok:true, ... } 或 { ok:false, reason, message }
   默认 mock；把 mode 切到 live 即直连 server/（Go 后端 /social）。
   ========================================================================== */
window.SocialApi = (function () {
  const KEY = {
    mode: 'pa.social.mode',
    endpoint: 'pa.social.endpoint',
    token: 'pa.social.token'
  };
  const DEFAULT_ENDPOINT = 'http://101.201.51.220/social';
  const RETRYABLE = new Set([
    'sync', 'auth.me', 'chat.list', 'chat.messages', 'friend.list', 'friend.requests',
    'friend.suggestions', 'feed.list', 'feed.detail', 'feed.comments', 'notify.list'
  ]);

  let mode = localStorage.getItem(KEY.mode) || 'mock';
  let endpoint = localStorage.getItem(KEY.endpoint) || DEFAULT_ENDPOINT;
  let token = localStorage.getItem(KEY.token) || '';

  function setMode(next) {
    mode = next === 'live' ? 'live' : 'mock';
    localStorage.setItem(KEY.mode, mode);
  }
  function setEndpoint(url) {
    endpoint = url.trim();
    localStorage.setItem(KEY.endpoint, endpoint);
  }
  function getState() { return { mode: mode, endpoint: endpoint, hasToken: !!token }; }

  async function call(action, payload) {
    if (mode === 'mock') return window.MockSocial.call(action, payload);

    const body = Object.assign({ action: action }, token ? { token: token } : {}, payload || {});
    const attempts = RETRYABLE.has(action) ? 2 : 1;
    let lastErr;

    for (let i = 0; i < attempts; i++) {
      try {
        const res = await fetch(endpoint, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify(body)
        });
        const root = await res.json().catch(() => null);
        if (!root) throw new Error('服务返回异常（HTTP ' + res.status + '）');
        if (root.ok !== true) {
          const err = new Error(root.message || root.reason || '请求失败');
          err.reason = root.reason || ('HTTP_' + res.status);
          throw err;
        }
        return root;
      } catch (e) {
        lastErr = e;
        if (e.reason && !/HTTP_5\d\d|NETWORK/.test(e.reason)) break;
        if (i < attempts - 1) await new Promise(r => setTimeout(r, 350));
      }
    }
    throw lastErr || new Error('网络不稳定，请稍后重试');
  }

  /* ---------- 语义方法：界面只依赖这一层 ---------- */
  return {
    getState: getState,
    setMode: setMode,
    setEndpoint: setEndpoint,

    me: () => call('auth.me').then(r => r.user || r.profile || {}),

    conversations: () => call('chat.list').then(r => r.conversations || r.list || []),
    messages: (convId) => call('chat.messages', { convId: convId }).then(r => r.messages || r.list || []),
    sendMessage: (convId, text) => call('chat.send', { convId: convId, kind: 'text', text: text }).then(r => r.message || null),

    friends: () => call('friend.list').then(r => (r.friends || []).map(f => f.profile ? f : { profile: f })),
    requests: () => call('friend.requests').then(r => r.requests || []),
    suggestions: () => call('friend.suggestions').then(r => r.suggestions || []),
    acceptFriend: (id) => call('friend.accept', { id: id }),

    feed: (opts) => call('feed.list', opts || {}).then(r => r.posts || r.list || []),
    post: (id) => call('feed.detail', { id: id }).then(r => r.post),
    like: (id, liked) => call('feed.like', { id: id, liked: liked }),
    favorite: (id, favorited) => call('feed.favorite', { id: id, favorited: favorited }),
    comments: (id) => call('feed.comments', { id: id }).then(r => r.comments || []),
    comment: (id, text) => call('feed.comment', { id: id, text: text }).then(r => r.comment || null),
    publish: (draft) => call('feed.publish', draft).then(r => r.post),

    notifications: () => call('notify.list').then(r => r.unread || 0)
  };
})();