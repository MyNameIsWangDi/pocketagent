const api = require('../../utils/api')
const { API_BASE } = require('../../config')

Page({
  data: {
    mode: 'login',
    account: '',
    password: '',
    nickName: '',
    submitting: false,
    server: API_BASE
  },

  switchMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode })
  },

  onAccount(e) { this.setData({ account: e.detail.value.trim() }) },
  onPassword(e) { this.setData({ password: e.detail.value }) },
  onNick(e) { this.setData({ nickName: e.detail.value.trim() }) },

  submit() {
    if (this.data.submitting) return
    const { mode, account, password, nickName } = this.data
    if (!account || !password) {
      wx.showToast({ title: '账号和密码都要填', icon: 'none' })
      return
    }
    if (mode === 'signup' && password.length < 6) {
      wx.showToast({ title: '密码至少 6 位', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    const action = mode === 'login' ? 'auth.login' : 'auth.signup'
    const payload = { account, password }
    if (mode === 'signup') payload.nickName = nickName || account
    api.request(action, payload)
      .then(res => {
        api.saveSession(res.token, res.profile)
        getApp().globalData.profile = res.profile
        wx.switchTab({ url: '/pages/index/index' })
      })
      .catch(err => wx.showToast({ title: err.message, icon: 'none', duration: 2600 }))
      .then(() => this.setData({ submitting: false }))
  }
})
