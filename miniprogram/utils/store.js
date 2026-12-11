const PIN_KEY = 'chat.pinned.v1'
const MUTE_KEY = 'chat.muted.v1'

function read(key) {
  try {
    return wx.getStorageSync(key) || {}
  } catch (e) {
    return {}
  }
}

function write(key, obj) {
  try {
    wx.setStorageSync(key, obj)
  } catch (e) {}
}

function toggle(map, id) {
  if (!id) return false
  if (map[id]) {
    delete map[id]
    return false
  }
  map[id] = Date.now()
  return true
}

module.exports = {
  pinned() {
    return read(PIN_KEY)
  },

  muted() {
    return read(MUTE_KEY)
  },

  isPinned(id) {
    return !!read(PIN_KEY)[id]
  },

  isMuted(id) {
    return !!read(MUTE_KEY)[id]
  },

  togglePin(id) {
    const map = read(PIN_KEY)
    const on = toggle(map, id)
    write(PIN_KEY, map)
    return on
  },

  toggleMute(id) {
    const map = read(MUTE_KEY)
    const on = toggle(map, id)
    write(MUTE_KEY, map)
    return on
  },

  clear(id) {
    const p = read(PIN_KEY)
    const m = read(MUTE_KEY)
    delete p[id]
    delete m[id]
    write(PIN_KEY, p)
    write(MUTE_KEY, m)
  },

  clearAll() {
    write(PIN_KEY, {})
    write(MUTE_KEY, {})
  }
}