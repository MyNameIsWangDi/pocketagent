const api = require('../../utils/api')

const CATEGORIES = ['校园动态', '食堂美食', '闲置交易', '求助', '组队', '活动', '学习', '表白树洞', '失物招领']

Page({
  data: {
    text: '',
    category: '校园动态',
    anonymous: false,
    images: [],
    publishing: false
  },

  onText(e) {
    this.setData({ text: e.detail.value })
  },

  onAnonymous(e) {
    this.setData({ anonymous: e.detail.value })
  },

  pickCategory() {
    wx.showActionSheet({
      itemList: CATEGORIES,
      success: res => this.setData({ category: CATEGORIES[res.tapIndex] })
    })
  },

  pickImages() {
    const remain = 9 - this.data.images.length
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: res => {
        const picked = (res.tempFiles || []).map(f => ({
          local: f.tempFilePath,
          fileId: '',
          uploading: true
        }))
        const images = this.data.images.concat(picked)
        this.setData({ images: images })
        picked.forEach(item => this.uploadOne(item.local))
      }
    })
  },

  uploadOne(local) {
    api.uploadFile(local, 'image', 'image/jpeg')
      .then(fileId => {
        const images = this.data.images.map(item =>
          item.local === local ? Object.assign({}, item, { fileId: fileId, uploading: false }) : item
        )
        this.setData({ images: images })
      })
      .catch(err => {
        wx.showToast({ title: err.message, icon: 'none' })
        this.setData({ images: this.data.images.filter(item => item.local !== local) })
      })
  },

  removeImage(e) {
    const index = Number(e.currentTarget.dataset.index)
    const images = this.data.images.slice()
    images.splice(index, 1)
    this.setData({ images: images })
  },

  publish() {
    if (this.data.publishing) return
    const text = (this.data.text || '').trim()
    if (!text && !this.data.images.length) {
      wx.showToast({ title: '写点内容或加张图', icon: 'none' })
      return
    }
    if (this.data.images.some(item => item.uploading)) {
      wx.showToast({ title: '图片还在上传，稍等', icon: 'none' })
      return
    }
    this.setData({ publishing: true })
    api.request('feed.publish', {
      text: text,
      category: this.data.category,
      anonymous: this.data.anonymous,
      images: this.data.images.map(item => item.fileId).filter(Boolean),
      tags: []
    })
      .then(res => {
        wx.showToast({ title: res.message || '已发布', icon: 'success' })
        setTimeout(() => wx.navigateBack({ delta: 1 }), 600)
      })
      .catch(api.toastError)
      .then(() => this.setData({ publishing: false }))
  }
})
