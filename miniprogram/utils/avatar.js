const PALETTE = [
  ['#00B87C', '#0E9F6E'],
  ['#6D5DFB', '#8B7BFF'],
  ['#F25C54', '#FF8A7A'],
  ['#F5A623', '#FFC15E'],
  ['#2F80ED', '#56A3F5'],
  ['#0891B2', '#22B8CF'],
  ['#B45309', '#D97706'],
  ['#7C3AED', '#A78BFA']
]

function hash(str) {
  let h = 0
  const s = String(str || '')
  for (let i = 0; i < s.length; i++) {
    h = (h * 31 + s.charCodeAt(i)) % 100000
  }
  return h
}

/** 用 avatarSeed/昵称生成稳定配色和首字，替代图片头像。 */
function avatarOf(seed, name) {
  const key = seed || name || 'u'
  const pair = PALETTE[hash(key) % PALETTE.length]
  const text = String(name || '?').trim().slice(0, 1) || '?'
  return { from: pair[0], to: pair[1], text: text }
}

module.exports = { avatarOf }
