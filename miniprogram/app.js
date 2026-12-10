const api = require('./utils/api')

App({
  globalData: {
    profile: null,
    unread: 0
  },

  onLaunch() {
    this.globalData.profile = api.cachedProfile()
    if (api.token()) {
      this.refresh()
    }
  },

  refresh() {
    if (!api.token()) return Promise.resolve(null)
    return api.request('auth.me')
      .then(res => {
        this.globalData.profile = res.profile
        return res.profile
      })
      .catch(() => null)
  },

  setUnread(n) {
    this.globalData.unread = n || 0
    if (n > 0) {
      wx.setTabBarBadge({ index: 1, text: n > 99 ? '99+' : '' + n }).catch(() => {})
    } else {
      wx.removeTabBarBadge({ index: 1 }).catch(() => {})
    }
  }
})
