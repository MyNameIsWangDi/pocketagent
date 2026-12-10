function pad(n) {
  return n < 10 ? '0' + n : '' + n
}

function relativeTime(ms) {
  if (!ms) return ''
  const now = Date.now()
  const diff = now - ms
  if (diff < 60 * 1000) return '刚刚'
  if (diff < 60 * 60 * 1000) return Math.floor(diff / 60000) + '分钟前'
  const d = new Date(ms)
  const today = new Date()
  const sameDay = d.getFullYear() === today.getFullYear() &&
    d.getMonth() === today.getMonth() && d.getDate() === today.getDate()
  if (sameDay) return pad(d.getHours()) + ':' + pad(d.getMinutes())
  const yesterday = new Date(today.getTime() - 86400000)
  if (d.getFullYear() === yesterday.getFullYear() && d.getMonth() === yesterday.getMonth() &&
      d.getDate() === yesterday.getDate()) {
    return '昨天 ' + pad(d.getHours()) + ':' + pad(d.getMinutes())
  }
  if (d.getFullYear() === today.getFullYear()) {
    return (d.getMonth() + 1) + '月' + d.getDate() + '日'
  }
  return d.getFullYear() + '/' + (d.getMonth() + 1) + '/' + d.getDate()
}

function chatTime(ms) {
  if (!ms) return ''
  const d = new Date(ms)
  const now = new Date()
  if (d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate()) {
    return pad(d.getHours()) + ':' + pad(d.getMinutes())
  }
  return (d.getMonth() + 1) + '/' + d.getDate() + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes())
}

function count(n) {
  const v = Number(n) || 0
  if (v >= 10000) return (v / 10000).toFixed(1) + 'w'
  if (v >= 1000) return (v / 1000).toFixed(1) + 'k'
  return '' + v
}

module.exports = { relativeTime, chatTime, count, pad }
