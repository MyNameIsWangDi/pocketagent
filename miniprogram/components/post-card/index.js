const { relativeTime, count } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Component({
  properties: {
    post: { type: Object, value: {} }
  },

  data: {
    vm: {
      authorName: '', avatarText: '', avatarUrl: '', colorFrom: '#00B87C', colorTo: '#0E9F6E',
      timeText: '', category: '', text: '', images: [], gridClass: 'many', tags: [],
      likeCount: 0, commentCount: 0, liked: false, campus: '', schoolName: '',
      recommend: '', productTitle: '', productPrice: ''
    }
  },

  observers: {
    post(post) {
      if (!post || !post.id) return
      const author = post.author || {}
      const name = author.nickName || author.remark || '匿名同学'
      const avatar = avatarOf(author.avatarSeed || author.uid, name)
      const images = Array.isArray(post.images) ? post.images.filter(Boolean) : []
      const tags = Array.isArray(post.tags)
        ? post.tags.filter(Boolean).map(t => String(t).replace(/^#/, '')).slice(0, 4)
        : []
      const product = post.product || {}
      this.setData({
        vm: {
          authorName: name,
          avatarText: avatar.text,
          avatarUrl: author.avatarUrl || '',
          colorFrom: avatar.from,
          colorTo: avatar.to,
          timeText: relativeTime(post.createdAt),
          category: post.category || '校园动态',
          text: post.text || '',
          images: images,
          tags: tags,
          gridClass: images.length === 1 ? 'one' : (images.length === 2 || images.length === 4 ? 'two' : 'many'),
          likeCount: count(post.likeCount),
          commentCount: count(post.commentCount),
          liked: !!post.liked,
          campus: post.campus || '',
          schoolName: post.anonymous ? '' : (post.schoolName || ''),
          recommend: post.recommendReason || '',
          productTitle: product.title || '',
          productPrice: product.price || ''
        }
      })
    }
  },

  methods: {
    onTap() {
      this.triggerEvent('open', { id: this.data.post.id })
    },
    onUser() {
      const author = this.data.post.author || {}
      if (!author.uid) return
      this.triggerEvent('user', {
        uid: author.uid,
        name: author.nickName || author.remark || '匿名同学',
        seed: author.avatarSeed || '',
        avatarUrl: author.avatarUrl || ''
      })
    },
    onLike() {
      this.triggerEvent('like', { id: this.data.post.id, liked: !!this.data.post.liked })
    },
    onComment() {
      this.triggerEvent('comment', { id: this.data.post.id })
    },
    onPreview(e) {
      const index = Number(e.currentTarget.dataset.index) || 0
      wx.previewImage({ current: this.data.vm.images[index], urls: this.data.vm.images })
    },
    onTopic(e) {
      this.triggerEvent('topic', { tag: e.currentTarget.dataset.tag || '' })
    }
  }
})
