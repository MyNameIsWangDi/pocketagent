const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')

const MOODS = ['倾诉', '开心', 'emo', '求建议', '吐槽']

Page({
  data: {
    tab: 'ocean',
    mine: [],
    moods: MOODS,
    picked: null,
    loading: false,
    listLoading: false,
    picking: false,
    error: ''
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.loadMine()
  },

  onPullDownRefresh() {
    this.loadMine().then(() => wx.stopPullDownRefresh())
  },

  switchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
  },

  loadMine() {
    if (!this.data.mine.length) this.setData({ listLoading: true })
    return api.request('bottle.mine')
      .then(res => {
        const list = (res.bottles || []).map(b => this.decorate(b))
        this.setData({ mine: list, listLoading: false, error: '' })
      })
      .catch(err => this.setData({ listLoading: false, error: err.message }))
  },

  decorate(b) {
    const messages = b.messages || []
    const last = messages[messages.length - 1]
    return Object.assign({}, b, {
      timeText: relativeTime(b.updatedAt || b.createdAt),
      preview: (last && last.text) || b.text || '',
      who: b.mine ? (b.peerAlias || '还没人捡到') : (b.myAlias || '我'),
      statusText: b.status === 'floating' ? '漂浮中' : (b.status === 'unlocked' ? '已解锁' : '对话中'),
      unlocked: b.myUnlocked && b.peerUnlocked
    })
  },

  pick() {
    if (this.data.picking) return
    this.setData({ picking: true })
    api.request('bottle.pick')
      .then(res => {
        this.setData({ picking: false })
        const bottle = res.bottle
        if (!bottle) return
        this.cache(bottle)
        wx.navigateTo({ url: '/pages/bottledetail/bottledetail?id=' + bottle.id })
      })
      .catch(err => {
        this.setData({ picking: false })
        api.toastError(err)
      })
  },

  cache(bottle) {
    const app = getApp()
    app.globalData.bottles = app.globalData.bottles || {}
    app.globalData.bottles[bottle.id] = bottle
  },

  openBottle(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/bottledetail/bottledetail?id=' + id })
  },

  throwBottle() {
    wx.showActionSheet({
      itemList: MOODS,
      success: r => {
        const mood = MOODS[r.tapIndex]
        wx.showModal({
          title: '扔一个漂流瓶',
          editable: true,
          placeholderText: '写点说不出口的话，最多 400 字',
          success: m => {
            if (!m.confirm) return
            const text = (m.content || '').trim()
            if (!text) return
            api.request('bottle.throw', { text: text, mood: mood })
              .then(res => {
                if (res.bottle) this.cache(res.bottle)
                wx.showToast({ title: '扔进海里了', icon: 'none' })
                this.loadMine()
              })
              .catch(api.toastError)
          }
        })
      }
    })
  },

  goIndex() {
    wx.switchTab({ url: '/pages/index/index' })
  }
})