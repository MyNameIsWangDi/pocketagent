const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('pocket', {
  win: {
    minimize: () => ipcRenderer.invoke('win:minimize'),
    toggleMaximize: () => ipcRenderer.invoke('win:toggleMaximize'),
    close: () => ipcRenderer.invoke('win:close')
  },
  openExternal: (url) => ipcRenderer.invoke('shell:openExternal', url),

  db: {
    snapshot: () => ipcRenderer.invoke('db:snapshot'),
    setSetting: (k, v) => ipcRenderer.invoke('db:setting', k, v),
    createConversation: (p) => ipcRenderer.invoke('db:conversation:create', p),
    updateConversation: (id, patch) => ipcRenderer.invoke('db:conversation:update', id, patch),
    deleteConversation: (id) => ipcRenderer.invoke('db:conversation:delete', id),
    clearMessages: (id) => ipcRenderer.invoke('db:conversation:clear', id),
    deleteMessage: (id) => ipcRenderer.invoke('db:message:delete', id),
    updateMessage: (id, patch) => ipcRenderer.invoke('db:message:update', id, patch),
    insertMessage: (m) => ipcRenderer.invoke('db:message:insert', m),
    saveProfile: (p) => ipcRenderer.invoke('db:profile:save', p),
    deleteProfile: (id) => ipcRenderer.invoke('db:profile:delete', id),
    saveItem: (name, item) => ipcRenderer.invoke('db:collection:save', name, item),
    deleteItem: (name, id) => ipcRenderer.invoke('db:collection:delete', name, id),
    list: (name) => ipcRenderer.invoke('db:collection:list', name),
    addUsage: (r) => ipcRenderer.invoke('db:usage:add', r),
    reset: () => ipcRenderer.invoke('db:reset')
  },

  llm: {
    test: (profile) => ipcRenderer.invoke('llm:test', profile),
    models: (baseUrl, apiKey) => ipcRenderer.invoke('llm:models', baseUrl, apiKey)
  },

  agent: {
    send: (payload) => ipcRenderer.invoke('agent:send', payload),
    regenerate: (payload) => ipcRenderer.invoke('agent:regenerate', payload),
    cancel: (id) => ipcRenderer.invoke('agent:cancel', id),
    cancelAll: () => ipcRenderer.invoke('agent:cancelAll'),
    running: () => ipcRenderer.invoke('agent:running'),
    onEvent: (cb) => {
      const handler = (_e, data) => cb(data);
      ipcRenderer.on('agent:event', handler);
      return () => ipcRenderer.removeListener('agent:event', handler);
    }
  },

  tools: {
    catalog: () => ipcRenderer.invoke('tools:catalog'),
    run: (name, args) => ipcRenderer.invoke('tools:run', name, args)
  },

  mini: {
    run: (appId, action, payload) => ipcRenderer.invoke('mini:run', appId, action, payload)
  },

  mcp: {
    listTools: (server) => ipcRenderer.invoke('mcp:listTools', server),
    call: (server, tool, args) => ipcRenderer.invoke('mcp:call', server, tool, args)
  },

  plugins: {
    list: () => ipcRenderer.invoke('plugins:list'),
    read: (file) => ipcRenderer.invoke('plugins:read', file),
    remove: (id) => ipcRenderer.invoke('plugins:remove', id),
    installSample: () => ipcRenderer.invoke('plugins:installSample'),
    openFolder: () => ipcRenderer.invoke('plugins:openFolder'),
    dir: () => ipcRenderer.invoke('plugins:dir')
  },

  kernel: {
    status: () => ipcRenderer.invoke('kernel:status'),
    validate: () => ipcRenderer.invoke('kernel:validate'),
    reload: (id) => ipcRenderer.invoke('kernel:reload', id),
    stop: (id) => ipcRenderer.invoke('kernel:stop', id)
  },

  store: {
    stats: () => ipcRenderer.invoke('store:stats')
  },

  native: {
    clipboardRead: () => ipcRenderer.invoke('native:clipboardRead'),
    clipboardWrite: (t) => ipcRenderer.invoke('native:clipboardWrite', t),
    notify: (title, body) => ipcRenderer.invoke('native:notify', title, body),
    pickDirectory: () => ipcRenderer.invoke('native:pickDirectory'),
    setTheme: (m) => ipcRenderer.invoke('native:theme', m),
    saveText: (name, text) => ipcRenderer.invoke('native:saveText', name, text),
    listDir: (dir) => ipcRenderer.invoke('native:listDir', dir),
    readFile: (file) => ipcRenderer.invoke('native:readFile', file),
    defaultDir: () => ipcRenderer.invoke('native:defaultDir'),
    pickFiles: () => ipcRenderer.invoke('native:pickFiles'),
    openPath: (p) => ipcRenderer.invoke('native:openPath', p),
    revealPath: (p) => ipcRenderer.invoke('native:revealPath', p)
  }
});
