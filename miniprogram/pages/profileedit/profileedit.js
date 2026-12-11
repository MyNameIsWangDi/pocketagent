const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

const MBTI = ['', 'INTJ', 'INTP', 'ENTJ', 'ENTP', 'INFJ', 'INFP', 'ENFJ', 'ENFP',
  'ISTJ', 'ISFJ', 'ESTJ', 'ESFJ', 'ISTP', 'ISFP', 'ESTP', 'ESFP']

Page({
  data: {
    nickName: '',
    avatarUrl: '',
    preview: '',
    avatarText: '?',
    from: '#00B87C',
    to: '#0E9F6E',
    signature: '',
    campus: '',
    department: '',
    grade: '',
    mbti: '',
    mbtiOptions: MBTI,
    interests: [],
    interestDraft: '',
    socialManual: '',
    uploading: false,
    saving: false
  },

  onLoad() {
    if (!api.ensureLogin()) return
    const cached = getApp().globalData.profile || api.cachedProfile() || {}
    this.fill(cached)
    api.request('auth.me')
      .then(res => {
        getApp().globalData.profile = res.profile
        this.fill(res.profile || {})
      })
      .catch(api.toastError)
  },

  fill(p) {
    const av = avatarOf(p.avatarSeed || p.uid, p.nickName || '我')
    this.setData({
      nickName: p.nickName || '',
      avatarUrl: p.avatarUrl || '',
      preview: p.avatarUrl || '',
      avatarText: av.text,
      from: av.from,
      to: av.to,
      signature: p.signature || '',
      campus: p.campus || '',
      department: p.department || '',
      grade: p.grade || '',
      mbti: p.mbti || '',
      interests: (p.interests || []).slice(0, 12),
      socialManual: p.socialManual || ''
    })
  },

  pickAvatar() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: res => {
        const path = res.tempFiles[0].tempFilePath
        this.setData({ uploading: true, preview: path })
        api.uploadFile(path, 'image', 'image/jpeg')
          .then(fileId => {
            this.setData({ avatarUrl: fileId, uploading: false })
            wx.showToast({ title: '头像已就绪，记得保存', icon: 'none' })
          })
          .catch(err => {
            this.setData({ uploading: false, preview: this.data.avatarUrl })
            api.toastError(err)
          })
      }
    })
  },

  onField(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [field]: e.detail.value })
  },

  pickMbti(e) {
    const index = Number(e.detail.value)
    this.setData({ mbti: MBTI[index] })
  },

  onInterestDraft(e) {
    this.setData({ interestDraft: e.detail.value })
  },

  addInterest() {
    const value = (this.data.interestDraft || '').trim()
    if (!value) return
    if (this.data.interests.length >= 12) {
      wx.showToast({ title: '最多 12 个标签', icon: 'none' })
      return
    }
    if (this.data.interests.indexOf(value) >= 0) {
      this.setData({ interestDraft: '' })
      return
    }
    this.setData({
      interests: this.data.interests.concat([value.slice(0, 8)]),
      interestDraft: ''
    })
  },

  removeInterest(e) {
    const index = Number(e.currentTarget.dataset.index)
    const list = this.data.interests.slice()
    list.splice(index, 1)
    this.setData({ interests: list })
  },

  save() {
    if (this.data.saving || this.data.uploading) return
    const nickName = (this.data.nickName || '').trim()
    if (!nickName) {
      wx.showToast({ title: '昵称不能为空', icon: 'none' })
      return
    }
    this.setData({ saving: true })
    api.request('auth.update', {
      nickName: nickName,
      avatarUrl: this.data.avatarUrl,
      signature: (this.data.signature || '').trim(),
      campus: (this.data.campus || '').trim(),
      department: (this.data.department || '').trim(),
      grade: (this.data.grade || '').trim(),
      mbti: this.data.mbti,
      interests: this.data.interests,
      socialManual: (this.data.socialManual || '').trim()
    })
      .then(res => {
        this.setData({ saving: false })
        if (res && res.profile) {
          getApp().globalData.profile = res.profile
          api.saveSession('', res.profile)
        }
        wx.showToast({ title: '已保存', icon: 'success' })
        setTimeout(() => wx.navigateBack(), 600)
      })
      .catch(err => {
        this.setData({ saving: false })
        api.toastError(err)
      })
  }
})