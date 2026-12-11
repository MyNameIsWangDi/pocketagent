const api = require('../../utils/api')
const { chatTime } = require('../../utils/format')

Page({
  data: {
    id: '',
    bottle: null,
    messages: [],
    draft: '',
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ id: query.id || '' })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onShow() {
    if (this.data.id && this.data.bottle) this.refresh()
  },

  load() {
    const app = getApp()
    const cache = (app.globalData.bottles || {})[this.data.id]
    if (cache) {
      this.apply(cache)
      return Promise.resolve()
    }
    this.setData({ loading: true })
    return api.request('bottle.mine')
      .then(res => {
        const found = (res.bottles || []).find(b => b.id === this.data.id)
        if (!found) {
          this.setData({ loading: false, error: '这个瓶子已经不在了' })
          return
        }
        this.cache(found)
        this.apply(found)
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  refresh() {
    return api.request('bottle.mine')
      .then(res => {
        const found = (res.bottles || []).find(b => b.id === this.data.id)
        if (!found) return
        this.cache(found)
        this.apply(found)
      })
      .catch(() => {})
  },

  cache(bottle) {
    const app = getApp()
    app.globalData.bottles = app.globalData.bottles || {}
    app.globalData.bottles[bottle.id] = bottle
  },

  apply(bottle) {
    const messages = (bottle.messages || []).map(m => ({
      id: m.id,
      fromMe: !!m.fromMe,
      alias: m.senderAlias || '',
      text: m.text || '',
      timeText: chatTime(m.createdAt)
    }))
    this.setData({
      bottle: bottle,
      messages: messages,
      loading: false,
      error: ''
    })
  },

  onDraft(e) {
    this.setData({ draft: e.detail.value })
  },

  reply() {
    const text = (this.data.draft || '').trim()
    if (!text) return
    this.setData({ draft: '' })
    api.request('bottle.reply', { bottleId: this.data.id, text: text })
      .then(res => {
        if (res.bottle) {
          this.cache(res.bottle)
          this.apply(res.bottle)
        }
      })
      .catch(err => {
        api.toastError(err)
        this.setData({ draft: text })
      })
  },

  unlock() {
    wx.showModal({
      title: '解锁',
      content: '双方都解锁后会开一个匿名聊天，可以继续聊下去',
      success: r => {
        if (!r.confirm) return
        api.request('bottle.unlock', { bottleId: this.data.id })
          .then(res => {
            if (res.bottle) {
              this.cache(res.bottle)
              this.apply(res.bottle)
            }
            if (res.convId && res.bottle && res.bottle.myUnlocked && res.bottle.peerUnlocked) {
              wx.showToast({ title: '可以开始聊天了', icon: 'none' })
            } else {
              wx.showToast({ title: '已解锁，等对方也解锁', icon: 'none' })
            }
          })
          .catch(api.toastError)
      }
    })
  },

  openChat() {
    const convId = this.data.bottle && this.data.bottle.convId
    if (!convId) return
    wx.navigateTo({ url: '/pages/chat/chat?id=' + convId + '&name=' + encodeURIComponent('树洞里的 TA') })
  },

  discard() {
    wx.showModal({
      title: '丢弃瓶子',
      content: '丢弃后这个瓶子不再出现，对方的记录也会消失',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('bottle.discard', { bottleId: this.data.id })
          .then(() => {
            const app = getApp()
            if (app.globalData.bottles) delete app.globalData.bottles[this.data.id]
            wx.showToast({ title: '已丢弃', icon: 'none' })
            setTimeout(() => wx.navigateBack(), 500)
          })
          .catch(api.toastError)
      }
    })
  }
})