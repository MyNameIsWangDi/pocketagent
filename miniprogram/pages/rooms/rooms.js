const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    tab: 'discover',
    keyword: '',
    rooms: [],
    code: '',
    loading: false,
    searched: true,
    error: ''
  },

  onLoad() {
    if (!api.ensureLogin()) return
    this.search()
  },

  onPullDownRefresh() {
    this.search().then(() => wx.stopPullDownRefresh())
  },

  switchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
  },

  onCode(e) {
    this.setData({ code: e.detail.value })
  },

  search() {
    this.setData({ loading: true })
    return api.request('group.discover', { keyword: (this.data.keyword || '').trim() })
      .then(res => {
        const rooms = (res.rooms || []).map(c => {
          const av = avatarOf(c.avatarSeed || c.id, c.name || '群聊')
          return Object.assign({}, c, { from: av.from, to: av.to, avatarText: av.text })
        })
        this.setData({ rooms: rooms, loading: false, searched: true, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  joinRoom(e) {
    const { id, name } = e.currentTarget.dataset
    wx.showLoading({ title: '加入中' })
    api.request('group.join', { code: id })
      .then(() => {
        wx.hideLoading()
        wx.showToast({ title: '已加入', icon: 'none' })
        this.search()
        wx.navigateTo({ url: '/pages/chat/chat?id=' + id + '&name=' + encodeURIComponent(name || '') + '&type=group' })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  openRoom(e) {
    const { id, name } = e.currentTarget.dataset
    wx.navigateTo({ url: '/pages/chat/chat?id=' + id + '&name=' + encodeURIComponent(name || '') + '&type=group' })
  },

  joinByCode() {
    const code = (this.data.code || '').trim()
    if (!code) {
      wx.showToast({ title: '请输入群号', icon: 'none' })
      return
    }
    wx.showLoading({ title: '查找群' })
    api.request('group.join', { code: code })
      .then(res => {
        wx.hideLoading()
        this.setData({ code: '' })
        this.search()
        if (res.convId) {
          wx.navigateTo({ url: '/pages/chat/chat?id=' + res.convId + '&type=group' })
        }
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  }
})