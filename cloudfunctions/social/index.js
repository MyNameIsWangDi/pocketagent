/* PocketAgent · 社交后端（好友 / 单聊 / 群聊 / 广场动态）
 *
 * 一个 Event 云函数挂两种入口：
 *   1) 小程序 / 安卓经 HTTP 网关 POST /social，body 形如 { action, token, ... }；
 *   2) 也可以 cloud.callFunction({ name: 'social', data: {...} }) 直接调。
 *
 * 身份不依赖微信 openid：首次 register 生成 uid + 长期 token，
 * 之后所有请求带 token，服务端查库校验，客户端伪造不了别人的 uid。
 *
 * 数据集合（首次调用前请在控制台建好，或让 ensure 逻辑自动建）：
 *   social_users          用户资料 + token
 *   social_friendships    好友关系（a、b 两个 uid 排序后唯一）
 *   social_friend_requests 好友申请
 *   social_conversations  会话（单聊 / 群聊）
 *   social_messages       消息
 *   social_posts          广场动态
 *   social_post_likes     点赞
 *   social_post_comments  评论
 */

const tcb = require('@cloudbase/node-sdk')

// 显式指定环境：CBF（云开发云函数）运行时里 DYNAMIC_CURRENT_ENV 可能拿不到命名空间，
// 会导致 SDK 回退到「自己找 secretId/secretKey」并报 missing secretId or secretKey。
const ENV_ID =
  process.env.TCB_ENV ||
  process.env.SCF_NAMESPACE ||
  process.env.CLOUDBASE_ENV ||
  'alternative-crawdad-d9bb1b35f17b'

const cloud = tcb.init({
  env: ENV_ID,
  // HTTP 网关触发的函数属于「Web 云函数」链路，运行时不会注入临时密钥，
  // 必须显式用服务端 API Key（函数环境变量 CLOUDBASE_APIKEY）作为鉴权。
  accessKey: process.env.CLOUDBASE_APIKEY,
})

const rawDb = cloud.database()

/* ------------------------------------------------------------------ DB 兼容层
 * @cloudbase/node-sdk 4.x 的数据库语义和 wx-server-sdk 有一处关键差异：
 *   add(doc) / doc.update(patch)   —— 参数是文档本身，不是 { data: ... }
 *   doc.get() 返回 { data: [doc] } —— 而不是 { data: doc }
 * 这份代码是按 wx-server-sdk 写的，这里用一层 Proxy 抹平差异，
 * 让业务代码保持原样。
 */
function unwrapDataParam(input) {
  if (
    input &&
    typeof input === 'object' &&
    !Array.isArray(input) &&
    Object.prototype.hasOwnProperty.call(input, 'data') &&
    Object.keys(input).length === 1
  ) {
    return input.data
  }
  return input
}

function wrapDoc(doc) {
  return new Proxy(doc, {
    get(target, prop) {
      if (prop === 'get') {
        return async function () {
          const res = await target.get()
          const arr = res && res.data
          return { data: Array.isArray(arr) ? arr[0] || null : arr || null }
        }
      }
      if (prop === 'update' || prop === 'set') {
        return function (input, ...rest) {
          return target[prop](unwrapDataParam(input), ...rest)
        }
      }
      const value = target[prop]
      return typeof value === 'function' ? value.bind(target) : value
    },
  })
}

function wrapQuery(query) {
  return new Proxy(query, {
    get(target, prop) {
      if (prop === 'doc') return (id) => wrapDoc(target.doc(id))
      if (prop === 'add' || prop === 'update') {
        return function (input, ...rest) {
          return target[prop](unwrapDataParam(input), ...rest)
        }
      }
      if (['where', 'orderBy', 'limit', 'skip', 'field', 'options'].includes(prop)) {
        return function (...args) {
          return wrapQuery(target[prop](...args))
        }
      }
      const value = target[prop]
      return typeof value === 'function' ? value.bind(target) : value
    },
  })
}

const db = {
  collection: (name) => wrapQuery(rawDb.collection(name)),
  createCollection: (name) => rawDb.createCollection(name),
  command: rawDb.command,
  RegExp: rawDb.RegExp,
  serverDate: rawDb.serverDate,
}

const _ = db.command

// node-sdk 4.x 的 add() 返回 { id }，老版本返回 { _id }，统一取一下
function idOf(res) {
  if (!res) return ''
  return res._id || res.id || (Array.isArray(res.ids) ? res.ids[0] : '') || ''
}

const USERS = 'social_users'
const FRIENDS = 'social_friendships'
const REQUESTS = 'social_friend_requests'
const CONVS = 'social_conversations'
const MSGS = 'social_messages'
const POSTS = 'social_posts'
const LIKES = 'social_post_likes'
const COMMENTS = 'social_post_comments'

const MAX_TEXT = 2000
const MAX_NAME = 20
const PAGE = 30

/* ------------------------------------------------------------------ 工具 */

function reply(payload, statusCode) {
  return {
    statusCode: statusCode || 200,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': 'Content-Type, X-Social-Token',
      'Access-Control-Allow-Methods': 'POST,OPTIONS',
      'Cache-Control': 'no-store'
    },
    isBase64Encoded: false,
    body: JSON.stringify(payload)
  }
}

function ok(data) {
  return reply(Object.assign({ ok: true }, data || {}))
}

function fail(reason, message) {
  return reply({ ok: false, reason: reason, message: message || '' })
}

function readBody(event) {
  if (!event) return {}
  if (event.httpMethod || event.requestContext) {
    let raw = event.body || ''
    if (event.isBase64Encoded && raw) raw = Buffer.from(raw, 'base64').toString('utf8')
    if (!raw) return {}
    try {
      return JSON.parse(raw)
    } catch (e) {
      return null
    }
  }
  return event
}

function txt(value, max) {
  return String(value === undefined || value === null ? '' : value).trim().slice(0, max || MAX_TEXT)
}

function num(value, fallback) {
  const n = Number(value)
  return isFinite(n) ? n : fallback
}

function rand(size) {
  let out = ''
  const chars = 'abcdefghijkmnpqrstuvwxyz23456789'
  for (let i = 0; i < size; i++) out += chars[Math.floor(Math.random() * chars.length)]
  return out
}

function newUid() {
  return 'u_' + rand(10)
}

function newToken() {
  return rand(24) + rand(24)
}

function pairKey(a, b) {
  return a < b ? a + '|' + b : b + '|' + a
}

function singleConvId(a, b) {
  return 's_' + pairKey(a, b).replace('|', '_')
}

function profileOf(user) {
  if (!user) return null
  return {
    uid: user._id,
    nickName: user.nickName || '未命名',
    avatarSeed: num(user.avatarSeed, 0),
    signature: user.signature || '',
    createdAt: num(user.createdAt, 0)
  }
}

async function getUser(uid) {
  if (!uid) return null
  try {
    const res = await db.collection(USERS).doc(uid).get()
    return res && res.data ? res.data : null
  } catch (e) {
    return null
  }
}

async function getUsers(uids) {
  const unique = Array.from(new Set((uids || []).filter(Boolean)))
  if (!unique.length) return {}
  const out = {}
  // 云数据库 in 查询一次最多 100 个，这里按 20 个一批查，够用且稳
  for (let i = 0; i < unique.length; i += 20) {
    const batch = unique.slice(i, i + 20)
    const res = await db.collection(USERS).where({ _id: _.in(batch) }).limit(100).get()
    ;(res.data || []).forEach(function (u) {
      out[u._id] = u
    })
  }
  return out
}

async function requireMe(body) {
  const token = txt(body.token, 80)
  if (!token) return null
  const res = await db.collection(USERS).where({ token: token }).limit(1).get()
  const user = (res.data || [])[0]
  if (!user) return null
  // 顺手更新活跃时间，失败不影响主流程
  db.collection(USERS).doc(user._id).update({ data: { lastSeenAt: Date.now() } }).catch(function () {})
  return user
}

async function areFriends(a, b) {
  try {
    const res = await db.collection(FRIENDS).doc(pairKey(a, b)).get()
    return !!(res && res.data)
  } catch (e) {
    return false
  }
}

async function isMember(convId, uid) {
  const conv = await getConv(convId)
  if (!conv) return null
  if ((conv.members || []).indexOf(uid) < 0) return null
  return conv
}

async function getConv(convId) {
  if (!convId) return null
  try {
    const res = await db.collection(CONVS).doc(convId).get()
    return res && res.data ? res.data : null
  } catch (e) {
    return null
  }
}

function previewOf(message) {
  if (!message) return ''
  if (message.recalled) return '[已撤回]'
  switch (message.kind) {
    case 'image':
      return '[图片]'
    case 'voice':
      return '[语音] ' + num(message.voiceSeconds, 0) + '″'
    case 'transfer':
      return '[转账] ' + txt(message.amount, 20)
    case 'system':
      return txt(message.text, 60)
    default:
      return txt(message.text, 60)
  }
}

async function latestMessage(convId) {
  const res = await db.collection(MSGS)
    .where({ convId: convId })
    .orderBy('createdAt', 'desc')
    .limit(1)
    .get()
  return (res.data || [])[0] || null
}

async function pushSystemMessage(convId, fromUid, text) {
  const now = Date.now()
  await db.collection(MSGS).add({
    data: {
      convId: convId,
      fromUid: fromUid || '',
      kind: 'system',
      text: text,
      createdAt: now,
      recalled: false
    }
  })
  await db.collection(CONVS).doc(convId).update({
    data: { lastText: text, lastAt: now }
  })
}

/* ------------------------------------------------------------------ 账号 */

async function actionRegister(body) {
  const nickName = txt(body.nickName, MAX_NAME) || '新朋友' + rand(3)
  const avatarSeed = num(body.avatarSeed, Math.floor(Math.random() * 8))
  const uid = newUid()
  const token = newToken()
  const now = Date.now()
  await db.collection(USERS).add({
    data: {
      _id: uid,
      token: token,
      nickName: nickName,
      avatarSeed: avatarSeed,
      signature: txt(body.signature, 60),
      createdAt: now,
      lastSeenAt: now
    }
  })
  return ok({
    token: token,
    profile: { uid: uid, nickName: nickName, avatarSeed: avatarSeed, signature: txt(body.signature, 60), createdAt: now }
  })
}

async function actionMe(body, me) {
  return ok({ profile: profileOf(me) })
}

async function actionUpdateProfile(body, me) {
  const patch = { updatedAt: Date.now() }
  const nickName = txt(body.nickName, MAX_NAME)
  if (nickName) patch.nickName = nickName
  if (body.avatarSeed !== undefined) patch.avatarSeed = num(body.avatarSeed, me.avatarSeed || 0)
  if (body.signature !== undefined) patch.signature = txt(body.signature, 60)
  await db.collection(USERS).doc(me._id).update({ data: patch })
  const fresh = await getUser(me._id)
  return ok({ profile: profileOf(fresh) })
}

/* ------------------------------------------------------------------ 找人 / 好友 */

async function actionSearchUsers(body, me) {
  const keyword = txt(body.keyword, 40)
  if (!keyword) return ok({ users: [] })
  const res = await db.collection(USERS)
    .where(_.or([
      { _id: keyword },
      { nickName: db.RegExp({ regexp: keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), options: 'i' }) }
    ]))
    .limit(20)
    .get()
  const users = (res.data || []).filter(function (u) { return u._id !== me._id })
  const out = []
  for (let i = 0; i < users.length; i++) {
    const u = users[i]
    out.push({
      profile: profileOf(u),
      friend: await areFriends(me._id, u._id)
    })
  }
  return ok({ users: out })
}

async function actionFriendList(body, me) {
  const [asA, asB] = await Promise.all([
    db.collection(FRIENDS).where({ a: me._id }).limit(200).get(),
    db.collection(FRIENDS).where({ b: me._id }).limit(200).get()
  ])
  const rows = (asA.data || []).concat(asB.data || [])
  const peerIds = rows.map(function (r) { return r.a === me._id ? r.b : r.a })
  const users = await getUsers(peerIds)
  const friends = rows.map(function (r) {
    const peer = users[r.a === me._id ? r.b : r.a]
    return {
      profile: profileOf(peer) || { uid: r.a === me._id ? r.b : r.a, nickName: '已注销用户', avatarSeed: 0, signature: '' },
      since: num(r.createdAt, 0)
    }
  })
  return ok({ friends: friends, total: friends.length })
}

async function actionFriendRequests(body, me) {
  const box = txt(body.box, 20) || 'in'
  const field = box === 'out' ? 'from' : 'to'
  const res = await db.collection(REQUESTS)
    .where({ [field]: me._id, status: 'pending' })
    .orderBy('createdAt', 'desc')
    .limit(50)
    .get()
  const rows = res.data || []
  const users = await getUsers(rows.map(function (r) { return box === 'out' ? r.to : r.from }))
  const list = rows.map(function (r) {
    const otherId = box === 'out' ? r.to : r.from
    return {
      id: r._id,
      note: r.note || '',
      createdAt: num(r.createdAt, 0),
      profile: profileOf(users[otherId]) || { uid: otherId, nickName: '用户', avatarSeed: 0, signature: '' }
    }
  })
  return ok({ requests: list })
}

async function actionFriendRequest(body, me) {
  const toUid = txt(body.toUid, 40)
  if (!toUid || toUid === me._id) return fail('BAD_TARGET', '不能加自己')
  const target = await getUser(toUid)
  if (!target) return fail('NO_USER', '对方不存在')
  if (await areFriends(me._id, toUid)) return ok({ already: true })

  const pending = await db.collection(REQUESTS)
    .where({ from: me._id, to: toUid, status: 'pending' })
    .limit(1)
    .get()
  if ((pending.data || []).length) return ok({ already: true })

  // 对方也在申请我 → 直接互加
  const mutual = await db.collection(REQUESTS)
    .where({ from: toUid, to: me._id, status: 'pending' })
    .limit(1)
    .get()
  if ((mutual.data || []).length) {
    const row = mutual.data[0]
    await db.collection(REQUESTS).doc(row._id).update({
      data: { status: 'accepted', handledAt: Date.now() }
    })
    return await actionAcceptFriend({ requestId: row._id }, me)
  }

  const res = await db.collection(REQUESTS).add({
    data: {
      from: me._id,
      to: toUid,
      note: txt(body.note, 60),
      status: 'pending',
      createdAt: Date.now(),
      handledAt: 0
    }
  })
  return ok({ requestId: idOf(res) })
}

async function actionAcceptFriend(body, me) {
  const requestId = txt(body.requestId, 60)
  let row = null
  try {
    const res = await db.collection(REQUESTS).doc(requestId).get()
    row = res.data
  } catch (e) {
    row = null
  }
  if (!row) return fail('NO_REQUEST', '申请不存在')
  if (row.to !== me._id) return fail('FORBIDDEN', '只有接收方可以同意')
  if (row.status !== 'pending') return ok({ already: true })

  const now = Date.now()
  await db.collection(REQUESTS).doc(requestId).update({
    data: { status: 'accepted', handledAt: now }
  })

  const key = pairKey(row.from, row.to)
  const existed = await db.collection(FRIENDS).doc(key).get().catch(function () { return null })
  if (!existed || !existed.data) {
    await db.collection(FRIENDS).add({
      data: { _id: key, a: row.from, b: row.to, createdAt: now }
    })
  }

  const convId = await ensureSingleConversation(row.from, row.to)
  await pushSystemMessage(convId, row.from, '你们已经成为好友，开始聊天吧')

  return ok({ convId: convId })
}

async function actionRejectFriend(body, me) {
  const requestId = txt(body.requestId, 60)
  const res = await db.collection(REQUESTS).doc(requestId).get().catch(function () { return null })
  const row = res && res.data
  if (!row) return fail('NO_REQUEST', '申请不存在')
  if (row.to !== me._id) return fail('FORBIDDEN', '没有权限')
  await db.collection(REQUESTS).doc(requestId).update({
    data: { status: 'rejected', handledAt: Date.now() }
  })
  return ok({})
}

async function actionRemoveFriend(body, me) {
  const peerUid = txt(body.uid, 40)
  const key = pairKey(me._id, peerUid)
  await db.collection(FRIENDS).doc(key).remove().catch(function () {})
  return ok({})
}

/* ------------------------------------------------------------------ 会话 */

async function ensureSingleConversation(a, b) {
  const id = singleConvId(a, b)
  const existed = await getConv(id)
  if (existed) return id
  const now = Date.now()
  try {
    await db.collection(CONVS).add({
      data: {
        _id: id,
        type: 'single',
        members: [a, b],
        name: '',
        avatarSeed: 0,
        owner: '',
        lastText: '',
        lastAt: now,
        createdAt: now,
        unread: {},
        reads: {},
        pinned: {},
        muted: {}
      }
    })
  } catch (e) {
    // 并发下可能已被另一端创建，忽略
  }
  return id
}

async function decorateConversation(conv, me, users) {
  const unreadMap = conv.unread || {}
  const pinnedMap = conv.pinned || {}
  const mutedMap = conv.muted || {}
  const reads = conv.reads || {}
  if (conv.type === 'single') {
    const peerId = (conv.members || []).filter(function (id) { return id !== me._id })[0]
    const peer = users[peerId]
    return {
      id: conv._id,
      type: 'single',
      name: peer ? peer.nickName : '已注销用户',
      avatarSeed: peer ? num(peer.avatarSeed, 0) : 0,
      avatarText: peer ? String(peer.nickName || '?').slice(0, 1) : '?',
      peerUid: peerId || '',
      peerOnline: peer ? Date.now() - num(peer.lastSeenAt, 0) < 5 * 60 * 1000 : false,
      signature: peer ? peer.signature || '' : '',
      unread: num(unreadMap[me._id], 0),
      pinned: !!pinnedMap[me._id],
      muted: !!mutedMap[me._id],
      lastText: conv.lastText || '',
      lastAt: num(conv.lastAt, num(conv.createdAt, 0)),
      memberCount: 2,
      peerReadAt: num(reads[peerId], 0)
    }
  }
  return {
    id: conv._id,
    type: 'group',
    name: conv.name || '群聊',
    avatarSeed: num(conv.avatarSeed, 0),
    avatarText: String(conv.name || '群').slice(0, 1),
    peerUid: '',
    peerOnline: false,
    signature: '',
    unread: num(unreadMap[me._id], 0),
    pinned: !!pinnedMap[me._id],
    muted: !!mutedMap[me._id],
    lastText: conv.lastText || '',
    lastAt: num(conv.lastAt, num(conv.createdAt, 0)),
    memberCount: (conv.members || []).length,
    peerReadAt: 0
  }
}

async function actionChatList(body, me) {
  const res = await db.collection(CONVS)
    .where({ members: me._id })
    .orderBy('lastAt', 'desc')
    .limit(100)
    .get()
  const convs = res.data || []
  const peerIds = []
  convs.forEach(function (c) {
    if (c.type === 'single') {
      ;(c.members || []).forEach(function (id) {
        if (id !== me._id) peerIds.push(id)
      })
    }
  })
  const users = await getUsers(peerIds)
  const list = []
  for (let i = 0; i < convs.length; i++) {
    list.push(await decorateConversation(convs[i], me, users))
  }
  const unreadTotal = list.reduce(function (sum, c) { return sum + num(c.unread, 0) }, 0)
  return ok({ conversations: list, unreadTotal: unreadTotal })
}

async function actionChatOpen(body, me) {
  const peerUid = txt(body.peerUid, 40)
  if (!peerUid) return fail('BAD_TARGET', '缺少对方 uid')
  const convId = await ensureSingleConversation(me._id, peerUid)
  const users = await getUsers([peerUid])
  return ok({ convId: convId, peer: profileOf(users[peerUid]) })
}

async function actionChatMessages(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const limit = Math.min(num(body.limit, PAGE), 100)
  const before = num(body.before, 0)
  const after = num(body.after, 0)
  // after > 0 表示增量拉取：只取比它更新的消息，按时间正序返回
  const query = after > 0
    ? db.collection(MSGS).where({ convId: convId, createdAt: _.gt(after) })
    : before > 0
      ? db.collection(MSGS).where({ convId: convId, createdAt: _.lt(before) })
      : db.collection(MSGS).where({ convId: convId })
  const res = await query.orderBy('createdAt', after > 0 ? 'asc' : 'desc').limit(limit).get()
  const rows = after > 0 ? (res.data || []) : (res.data || []).slice().reverse()
  const users = await getUsers(rows.map(function (m) { return m.fromUid }))
  const reads = conv.reads || {}
  const peerId = (conv.members || []).filter(function (id) { return id !== me._id })[0] || ''
  const peerReadAt = num(reads[peerId], 0)
  const messages = rows.map(function (m) {
    const sender = users[m.fromUid]
    return {
      id: m._id,
      convId: m.convId,
      fromUid: m.fromUid,
      fromMe: m.fromUid === me._id,
      kind: m.kind || 'text',
      text: m.recalled ? '' : (m.text || ''),
      imageLabel: m.imageLabel || '',
      imageUrl: m.imageUrl || '',
      voiceSeconds: num(m.voiceSeconds, 0),
      amount: m.amount || '',
      senderName: sender ? sender.nickName : '',
      senderSeed: sender ? num(sender.avatarSeed, 0) : 0,
      createdAt: num(m.createdAt, 0),
      recalled: !!m.recalled,
      read: conv.type === 'single' ? peerReadAt >= num(m.createdAt, 0) : true
    }
  })
  const hasMore = rows.length >= limit
  return ok({ messages: messages, hasMore: hasMore, peerReadAt: peerReadAt })
}

/**
 * 一次请求把「会话列表 + 好友申请 + 当前会话新消息」都带回来。
 * 客户端只轮询这一个接口，收发延迟和好友申请刷新都靠它。
 */
async function actionSync(body, me) {
  const convId = txt(body.convId, 80)
  const after = num(body.after, 0)

  const convRes = JSON.parse((await actionChatList({}, me)).body)
  const reqRes = JSON.parse((await actionFriendRequests({ box: 'in' }, me)).body)

  let messages = []
  let hasMore = false
  let peerReadAt = 0

  if (convId) {
    const mBody = after > 0
      ? { convId: convId, after: after, limit: 100 }
      : { convId: convId, limit: 40 }
    const mRes = JSON.parse((await actionChatMessages(mBody, me)).body)
    if (mRes.ok === false) return mRes
    messages = mRes.messages || []
    hasMore = !!mRes.hasMore
    peerReadAt = num(mRes.peerReadAt, 0)
  }

  // 正在这个会话里收到新消息，顺手把未读清零（只在真有新消息时写一次）
  let conversations = convRes.conversations || []
  if (convId && messages.length) {
    await db.collection(CONVS).doc(convId).update({
      data: { ['reads.' + me._id]: Date.now(), ['unread.' + me._id]: 0 },
    }).catch(function () {})
    conversations = conversations.map(function (c) {
      return c.id === convId ? Object.assign({}, c, { unread: 0 }) : c
    })
  }

  const unreadTotal = conversations.reduce(function (sum, c) { return sum + num(c.unread, 0) }, 0)
  return ok({
    conversations: conversations,
    unreadTotal: unreadTotal,
    requests: reqRes.requests || [],
    messages: messages,
    hasMore: hasMore,
    peerReadAt: peerReadAt,
    now: Date.now()
  })
}

async function actionChatSend(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const kind = txt(body.kind, 10) || 'text'
  const text = txt(body.text, MAX_TEXT)
  if (kind === 'text' && !text) return fail('EMPTY', '消息不能为空')

  const now = Date.now()
  const data = {
    convId: convId,
    fromUid: me._id,
    kind: kind,
    text: text,
    imageLabel: txt(body.imageLabel, 60),
    imageUrl: txt(body.imageUrl, 400),
    voiceSeconds: num(body.voiceSeconds, 0),
    amount: txt(body.amount, 20),
    createdAt: now,
    recalled: false
  }
  const res = await db.collection(MSGS).add({ data: data })

  const patch = { lastText: previewOf(data), lastAt: now }
  ;(conv.members || []).forEach(function (uid) {
    if (uid === me._id) {
      patch['unread.' + uid] = 0
      patch['reads.' + uid] = now
    } else {
      const current = num((conv.unread || {})[uid], 0)
      patch['unread.' + uid] = current + 1
    }
  })
  await db.collection(CONVS).doc(convId).update({ data: patch })

  return ok({ id: idOf(res), createdAt: now })
}

async function actionChatRead(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const now = Date.now()
  const patch = { readAt: now }
  patch['unread.' + me._id] = 0
  patch['reads.' + me._id] = now
  await db.collection(CONVS).doc(convId).update({ data: patch })
  return ok({})
}

async function actionChatRecall(body, me) {
  const convId = txt(body.convId, 80)
  const messageId = txt(body.messageId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const res = await db.collection(MSGS).doc(messageId).get().catch(function () { return null })
  const msg = res && res.data
  if (!msg) return fail('NO_MESSAGE', '消息不存在')
  if (msg.fromUid !== me._id) return fail('FORBIDDEN', '只能撤回自己的消息')
  if (Date.now() - num(msg.createdAt, 0) > 2 * 60 * 1000) return fail('EXPIRED', '超过 2 分钟不能撤回')
  await db.collection(MSGS).doc(messageId).update({ data: { recalled: true, text: '' } })
  await db.collection(CONVS).doc(convId).update({
    data: { lastText: '[已撤回]', lastAt: num(msg.createdAt, Date.now()) }
  })
  return ok({})
}

async function actionSetConversationFlag(body, me) {
  const convId = txt(body.convId, 80)
  const flag = txt(body.flag, 10)
  if (['pinned', 'muted'].indexOf(flag) < 0) return fail('BAD_FLAG', '不支持的标记')
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const current = !!(conv[flag] || {})[me._id]
  const patch = {}
  patch[flag + '.' + me._id] = !current
  await db.collection(CONVS).doc(convId).update({ data: patch })
  return ok({ value: !current })
}

/* ------------------------------------------------------------------ 群聊 */

async function actionGroupCreate(body, me) {
  const name = txt(body.name, MAX_NAME) || '新的群聊'
  const memberUids = Array.isArray(body.memberUids) ? body.memberUids.map(function (u) { return txt(u, 40) }) : []
  const members = Array.from(new Set([me._id].concat(memberUids.filter(Boolean)))).slice(0, 100)
  const now = Date.now()
  const convId = 'g_' + rand(12)
  await db.collection(CONVS).add({
    data: {
      _id: convId,
      type: 'group',
      members: members,
      name: name,
      avatarSeed: Math.floor(Math.random() * 8),
      owner: me._id,
      lastText: '群聊已创建',
      lastAt: now,
      createdAt: now,
      unread: {},
      reads: {},
      pinned: {},
      muted: {}
    }
  })
  await pushSystemMessage(convId, me._id, me.nickName + ' 创建了群聊')
  return ok({ convId: convId })
}

async function actionGroupAdd(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  if (conv.type !== 'group') return fail('BAD_TYPE', '不是群聊')
  const memberUids = Array.isArray(body.memberUids) ? body.memberUids.map(function (u) { return txt(u, 40) }) : []
  if (!memberUids.length) return fail('EMPTY', '没有要拉的人')
  await db.collection(CONVS).doc(convId).update({
    data: { members: _.addToSet(_.each(memberUids)) }
  })
  await pushSystemMessage(convId, me._id, '有新的成员加入群聊')
  return ok({})
}

async function actionGroupLeave(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  await db.collection(CONVS).doc(convId).update({ data: { members: _.pull(me._id) } })
  return ok({})
}

async function actionGroupMembers(body, me) {
  const convId = txt(body.convId, 80)
  const conv = await isMember(convId, me._id)
  if (!conv) return fail('FORBIDDEN', '不在这个会话里')
  const users = await getUsers(conv.members || [])
  const members = (conv.members || []).map(function (uid) {
    return profileOf(users[uid]) || { uid: uid, nickName: '已注销用户', avatarSeed: 0, signature: '' }
  })
  return ok({ members: members, owner: conv.owner || '' })
}

/* ------------------------------------------------------------------ 广场 */

async function decoratePost(post, me, authorMap, likedSet) {
  const likeCount = await db.collection(LIKES).where({ postId: post._id }).count().catch(function () { return { total: 0 } })
  const commentCount = await db.collection(COMMENTS).where({ postId: post._id }).count().catch(function () { return { total: 0 } })
  return {
    id: post._id,
    text: post.text || '',
    images: post.images || [],
    createdAt: num(post.createdAt, 0),
    author: profileOf(authorMap[post.uid]) || { uid: post.uid, nickName: '用户', avatarSeed: 0, signature: '' },
    likeCount: num(likeCount.total, 0),
    commentCount: num(commentCount.total, 0),
    liked: likedSet.indexOf(post._id) >= 0,
    mine: post.uid === me._id
  }
}

async function actionFeedList(body, me) {
  const before = num(body.before, 0)
  const query = before > 0
    ? db.collection(POSTS).where({ createdAt: _.lt(before) })
    : db.collection(POSTS).where({ createdAt: _.gt(0) })
  const res = await query.orderBy('createdAt', 'desc').limit(20).get()
  const rows = res.data || []
  const authorMap = await getUsers(rows.map(function (p) { return p.uid }))
  const ids = rows.map(function (p) { return p._id })
  let likedIds = []
  if (ids.length) {
    const likeRes = await db.collection(LIKES)
      .where({ uid: me._id, postId: _.in(ids) })
      .limit(100)
      .get()
    likedIds = (likeRes.data || []).map(function (l) { return l.postId })
  }
  const posts = await Promise.all(rows.map(function (p) {
    return decoratePost(p, me, authorMap, likedIds)
  }))
  return ok({ posts: posts, hasMore: rows.length >= 20 })
}

async function actionFeedPublish(body, me) {
  const text = txt(body.text, MAX_TEXT)
  const images = Array.isArray(body.images) ? body.images.slice(0, 9).map(function (u) { return txt(u, 400) }) : []
  if (!text && !images.length) return fail('EMPTY', '写点什么再发')
  const now = Date.now()
  const res = await db.collection(POSTS).add({
    data: { uid: me._id, text: text, images: images, createdAt: now, deleted: false }
  })
  return ok({ id: idOf(res) })
}

async function actionFeedLike(body, me) {
  const postId = txt(body.postId, 80)
  if (!postId) return fail('BAD_TARGET', '缺少动态 id')
  const key = postId + '_' + me._id
  const existed = await db.collection(LIKES).doc(key).get().catch(function () { return null })
  if (existed && existed.data) {
    await db.collection(LIKES).doc(key).remove().catch(function () {})
    return ok({ liked: false })
  }
  await db.collection(LIKES).add({
    data: { _id: key, postId: postId, uid: me._id, createdAt: Date.now() }
  }).catch(function () {})
  return ok({ liked: true })
}

async function actionFeedComment(body, me) {
  const postId = txt(body.postId, 80)
  const text = txt(body.text, 300)
  if (!postId || !text) return fail('EMPTY', '评论不能为空')
  const now = Date.now()
  await db.collection(COMMENTS).add({
    data: { postId: postId, uid: me._id, text: text, createdAt: now }
  })
  return ok({})
}

async function actionFeedComments(body, me) {
  const postId = txt(body.postId, 80)
  const res = await db.collection(COMMENTS)
    .where({ postId: postId })
    .orderBy('createdAt', 'asc')
    .limit(50)
    .get()
  const rows = res.data || []
  const users = await getUsers(rows.map(function (c) { return c.uid }))
  const comments = rows.map(function (c) {
    return {
      id: c._id,
      text: c.text || '',
      createdAt: num(c.createdAt, 0),
      author: profileOf(users[c.uid]) || { uid: c.uid, nickName: '用户', avatarSeed: 0, signature: '' }
    }
  })
  return ok({ comments: comments })
}

async function actionFeedDelete(body, me) {
  const postId = txt(body.postId, 80)
  const res = await db.collection(POSTS).doc(postId).get().catch(function () { return null })
  const post = res && res.data
  if (!post) return fail('NO_POST', '动态不存在')
  if (post.uid !== me._id) return fail('FORBIDDEN', '只能删自己的动态')
  await db.collection(POSTS).doc(postId).remove().catch(function () {})
  return ok({})
}

/* ------------------------------------------------------------------ 语音与位置 */

/* 语音不走对象存储直传（客户端没有长期密钥），走「base64 → 云函数 → 存储」：
 * 单条限制 1MB，按 AAC 64kbps 够 2 分钟，日常十几秒的语音只有几十 KB。 */
async function actionMediaUpload(body, me) {
  const data = txt(body.data, 3000000)
  if (!data) return fail('EMPTY', '语音内容为空')
  const buf = Buffer.from(data, 'base64')
  if (!buf.length) return fail('EMPTY', '语音内容为空')
  if (buf.length > 1024 * 1024) return fail('TOO_LARGE', '语音太大，请控制在 1MB 内')
  const ext = (txt(body.ext, 8) || 'm4a').replace(/[^a-zA-Z0-9]/g, '')
  const cloudPath = 'social/voice/' + me._id + '/' + Date.now() + '.' + ext
  const up = await cloud.uploadFile({ cloudPath: cloudPath, fileContent: buf })
  const fileId = (up && (up.fileID || up.fileId)) || ''
  if (!fileId) return fail('UPLOAD_FAILED', '语音上传失败')
  return ok({ fileId: fileId })
}

async function actionMediaUrl(body, me) {
  const fileId = txt(body.fileId, 400)
  if (!fileId) return fail('EMPTY', '缺少 fileId')
  if (fileId.indexOf('cloud://') !== 0) return ok({ url: fileId })
  const res = await cloud.getTempFileURL({ fileList: [fileId] })
  const first = (res && res.fileList && res.fileList[0]) || {}
  if (!first.tempFileURL) return fail('NO_URL', '取播放地址失败')
  return ok({ url: first.tempFileURL })
}

/* 附近的人：只返回「主动共享过位置」的用户，距离由客户端算，
 * 这样不用建地理索引，也不用把每个人的精确坐标当索引键。 */
async function actionShareLocation(body, me) {
  const lat = num(body.lat, 0)
  const lng = num(body.lng, 0)
  if (!lat || !lng) return fail('EMPTY', '缺少经纬度')
  await db.collection(USERS).doc(me._id).update({
    data: { lat: lat, lng: lng, locAt: Date.now() },
  })
  return ok({ lat: lat, lng: lng })
}

async function actionNearby(body, me) {
  const limit = Math.min(Math.max(num(body.limit, 30), 1), 60)
  const res = await db
    .collection(USERS)
    .where({ lat: _.gt(0), lng: _.gt(0) })
    .limit(limit)
    .get()
  const rows = (res && res.data) || []
  const users = rows
    .filter(function (u) { return u._id !== me._id })
    .map(function (u) {
      return {
        uid: u._id,
        nickName: u.nickName || '',
        avatarSeed: num(u.avatarSeed, 0),
        signature: u.signature || '',
        lat: num(u.lat, 0),
        lng: num(u.lng, 0),
        locAt: num(u.locAt, 0),
      }
    })
  return ok({ users: users })
}

/* ------------------------------------------------------------------ 入口 */

const HANDLERS = {
  'auth.register': actionRegister,
  'auth.me': actionMe,
  'auth.update': actionUpdateProfile,
  'user.search': actionSearchUsers,
  'user.location': actionShareLocation,
  'user.nearby': actionNearby,
  'media.upload': actionMediaUpload,
  'media.url': actionMediaUrl,
  'friend.list': actionFriendList,
  'friend.requests': actionFriendRequests,
  'friend.request': actionFriendRequest,
  'friend.accept': actionAcceptFriend,
  'friend.reject': actionRejectFriend,
  'friend.remove': actionRemoveFriend,
  'chat.list': actionChatList,
  'chat.open': actionChatOpen,
  'sync': actionSync,
  'chat.messages': actionChatMessages,
  'chat.send': actionChatSend,
  'chat.read': actionChatRead,
  'chat.recall': actionChatRecall,
  'chat.flag': actionSetConversationFlag,
  'group.create': actionGroupCreate,
  'group.add': actionGroupAdd,
  'group.leave': actionGroupLeave,
  'group.members': actionGroupMembers,
  'feed.list': actionFeedList,
  'feed.publish': actionFeedPublish,
  'feed.like': actionFeedLike,
  'feed.comment': actionFeedComment,
  'feed.comments': actionFeedComments,
  'feed.delete': actionFeedDelete
}

exports.main = async (event) => {
  if (event && String(event.httpMethod || '').toUpperCase() === 'OPTIONS') {
    return reply({ ok: true }, 204)
  }
  const body = readBody(event)
  if (!body) return fail('BAD_JSON', '请求体不是合法 JSON')
  const action = txt(body.action, 40)

  if (action === 'ping') return ok({ now: Date.now() })

  // 一次性初始化：把 8 个集合建出来（幂等，已存在会返回错误信息但不影响）
  if (action === 'admin.init') {
    const names = [USERS, FRIENDS, REQUESTS, CONVS, MSGS, POSTS, LIKES, COMMENTS]
    const result = {}
    for (const n of names) {
      try {
        await db.createCollection(n)
        result[n] = 'created'
      } catch (e) {
        result[n] = String((e && (e.code || e.message)) || e).slice(0, 90)
      }
    }
    return ok({ result: result })
  }

  // 一次性清库：联调用的测试数据清空（必须带 confirm=RESET 才会执行）
  if (action === 'admin.reset' && txt(body.confirm, 20) === 'RESET') {
    const names = [USERS, FRIENDS, REQUESTS, CONVS, MSGS, POSTS, LIKES, COMMENTS]
    const result = {}
    for (const n of names) {
      try {
        const res = await db.collection(n).where({ _id: _.exists(true) }).remove()
        result[n] = (res && (res.deleted || res.removed)) || 0
      } catch (e) {
        result[n] = String((e && (e.code || e.message)) || e).slice(0, 90)
      }
    }
    return ok({ result: result })
  }


  const handler = HANDLERS[action]
  if (!handler) return fail('UNKNOWN_ACTION', '未知操作：' + action)

  try {
    if (action === 'auth.register') return await handler(body, null)
    const me = await requireMe(body)
    if (!me) return fail('BAD_TOKEN', '登录已失效，请重新进入社交页')
    return await handler(body, me)
  } catch (e) {
    const message = String((e && (e.errMsg || e.message)) || e)
    console.error('[social]', action, message)
    return fail('SERVER_ERROR', message)
  }
}

