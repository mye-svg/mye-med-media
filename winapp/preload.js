const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('myeDesktop', { setIcon: (id) => ipcRenderer.invoke('mye-set-icon', String(id)), createShortcut: (id) => ipcRenderer.invoke('mye-make-shortcut', String(id)) });
