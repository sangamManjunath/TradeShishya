const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('electronAPI', {
  onBackendReady: (callback) => ipcRenderer.on('backend-ready', callback),
  minimizeWindow: () => ipcRenderer.send('minimize'),
  closeWindow: () => ipcRenderer.send('close'),
});
