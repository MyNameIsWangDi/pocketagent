const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    convId: '',
    conv: null,
    members: [],
    owner: '',
    isOwner: false,
    me: {},
    discoverable: false,
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ convId: query.id || '' })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    const me = api.cachedProfile() || {}
    return api.request('chat.list')
      .then(res => {
        const conv = (res.conversations || []).find(c => c.id === this.data.convId) || null
        this.setData({
          conv: conv,
          discoverable: !!(conv && conv.discoverable),
          isOwner: !!(conv && conv.owner && conv.owner === me.uid),
          me: me
        })
        if (conv && conv.name) wx.setNavigationBarTitle({ title: conv.name })
        return api.request('group.members', { convId: this.data.convId })
      })
      .then(res => {
        const owner = res.owner || ''
        const members = (res.members || []).map(p => {
          const name = p.nickName || '同学'
          const av = avatarOf(p.avatarSeed || p.uid, name)
          return Object.assign({}, p, {
            name: name,
            avatarText: av.text,
            from: av.from,
            to: av.to,
            avatarUrl: p.avatarUrl || '',
            isOwner: p.uid === owner
          })
        })
        this.setData({ members: members, owner: owner, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  copyCode() {
    wx.setClipboardData({
      data: this.data.convId,
      success: () => wx.showToast({ title: '群号已复制', icon: 'none' })
    })
  },

  openMember(e) {
    const d = e.currentTarget.dataset
    const me = this.data.me || {}
    if (!d.uid || d.uid === me.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.seed || '')
    })
  },

  openChat() {
    wx.navigateTo({
      url: '/pages/chat/chat?id=' + this.data.convId +
        '&name=' + encodeURIComponent((this.data.conv && this.data.conv.name) || '') +
        '&type=group'
    })
  },

  invite() {
    wx.showLoading({ title: '加载好友' })
    api.request('friend.list')
      .then(res => {
        wx.hideLoading()
        const friends = (res.friends || []).map(row => row.profile || {})
        const inGroup = {}
        this.data.members.forEach(m => { inGroup[m.uid] = true })
        const candidates = friends.filter(f => f.uid && !inGroup[f.uid] && f.uid !== (this.data.me || {}).uid)
        if (!candidates.length) {
          wx.showToast({ title: '没有可邀请的好友', icon: 'none' })
          return
        }
        wx.showActionSheet({
          itemList: candidates.slice(0, 20).map(f => f.nickName || f.uid),
          success: r => {
            const target = candidates[r.tapIndex]
            if (!target) return
            api.request('group.add', { convId: this.data.convId, memberUids: [target.uid] })
              .then(() => {
                wx.showToast({ title: '已邀请', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  editSlowMode() {
    if (!this.data.isOwner) return
    const options = ['关闭', '5 秒', '10 秒', '30 秒', '60 秒']
    const values = [0, 5, 10, 30, 60]
    wx.showActionSheet({
      itemList: options,
      success: r => {
        api.request('group.slowMode', { convId: this.data.convId, seconds: values[r.tapIndex] })
          .then(res => {
            wx.showToast({ title: res.seconds ? '已设为 ' + res.seconds + ' 秒' : '已关闭慢速模式', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  },

  clearPinned() {
    const pinned = this.data.conv && this.data.conv.pinnedMessage
    if (!pinned) return
    wx.showModal({
      title: '取消置顶',
      content: '把「' + (pinned.text || '这条消息') + '」从群置顶里去掉？',
      success: r => {
        if (!r.confirm) return
        api.request('group.pinMessage', { convId: this.data.convId, messageId: '' })
          .then(() => {
            wx.showToast({ title: '已取消置顶', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  },

  openEssence() {
    wx.navigateTo({
      url: '/pages/groupessence/groupessence?id=' + this.data.convId +
        '&owner=' + (this.data.isOwner ? '1' : '0')
    })
  },

  openMembers() {
    wx.navigateTo({
      url: '/pages/groupmembers/groupmembers?id=' + this.data.convId +
        '&name=' + encodeURIComponent((this.data.conv && this.data.conv.name) || '')
    })
  },

  rename() {
    wx.showModal({
      title: '修改群名称',
      editable: true,
      placeholderText: (this.data.conv && this.data.conv.name) || '新的群名称',
      success: r => {
        if (!r.confirm) return
        const name = (r.content || '').trim()
        if (!name) return
        api.request('group.rename', { convId: this.data.convId, name: name })
          .then(() => {
            wx.showToast({ title: '已改名', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  },

  editAnnouncement() {
    wx.showModal({
      title: '群公告',
      editable: true,
      placeholderText: (this.data.conv && this.data.conv.announcement) || '写点群规或通知，最多 500 字',
      success: r => {
        if (!r.confirm) return
        api.request('group.announcement', {
          convId: this.data.convId,
          announcement: (r.content || '').trim()
        })
          .then(() => {
            wx.showToast({ title: '公告已更新', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  },

  editVisibility() {
    wx.showModal({
      title: '群介绍',
      editable: true,
      placeholderText: (this.data.conv && this.data.conv.description) || '这大概是个什么群',
      success: r => {
        if (!r.confirm) return
        const description = (r.content || '').trim()
        wx.showModal({
          title: '允许被搜索到？',
          content: '公开后其他同学能在「发现群聊」里搜到这个群',
          confirmText: '公开',
          cancelText: '不公开',
          success: r2 => {
            api.request('group.visibility', {
              convId: this.data.convId,
              description: description,
              discoverable: !!r2.confirm,
              tags: (this.data.conv && this.data.conv.tags) || []
            })
              .then(() => {
                wx.showToast({ title: '已保存', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      }
    })
  },

  manageMember(e) {
    const d = e.currentTarget.dataset
    if (!this.data.isOwner || !d.uid || d.uid === this.data.owner) return
    wx.showActionSheet({
      itemList: ['设为群主', '移出群聊'],
      success: r => {
        if (r.tapIndex === 0) {
          wx.showModal({
            title: '转让群主',
            content: '转让后你将变成普通成员，且不能撤回',
            confirmColor: '#F25C54',
            success: m => {
              if (!m.confirm) return
              api.request('group.transfer', { convId: this.data.convId, uid: d.uid })
                .then(() => {
                  wx.showToast({ title: '已转让', icon: 'none' })
                  this.load()
                })
                .catch(api.toastError)
            }
          })
          return
        }
        wx.showModal({
          title: '移出群聊',
          content: '把 ' + (d.name || '该成员') + ' 移出群聊？',
          confirmColor: '#F25C54',
          success: m => {
            if (!m.confirm) return
            api.request('group.kick', { convId: this.data.convId, uid: d.uid })
              .then(() => {
                wx.showToast({ title: '已移出', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      }
    })
  },

  dismiss() {
    wx.showModal({
      title: '解散群聊',
      content: '解散后所有成员都会失去这个群，聊天记录保留在各自设备上，操作不可恢复。',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('group.dismiss', { convId: this.data.convId })
          .then(() => {
            wx.showToast({ title: '群已解散', icon: 'none' })
            setTimeout(() => wx.reLaunch({ url: '/pages/messages/messages' }), 600)
          })
          .catch(api.toastError)
      }
    })
  },

  leave() {
    const isOwner = this.data.isOwner
    wx.showModal({
      title: '退出群聊',
      content: isOwner ? '你是群主，退出后群主会转给最早加入的成员；如果只有你一个人，群会被解散。' : '退出后将不再接收该群消息',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('group.leave', { convId: this.data.convId })
          .then(() => {
            wx.showToast({ title: '已退出', icon: 'none' })
            setTimeout(() => wx.navigateBack(), 500)
          })
          .catch(api.toastError)
      }
    })
  }
})