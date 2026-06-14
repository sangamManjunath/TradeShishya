const { app, BrowserWindow, ipcMain } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const fs = require('fs');
const http = require('http');

let mainWindow;
let springBootProcess;
const BACKEND_PORT = 8080;
const DEV_UI_URL = 'http://localhost:5173';
const PROD_UI_URL = `http://127.0.0.1:${BACKEND_PORT}`;

function getJarPath() {
  const candidates = [
    path.join(__dirname, '../backend/target/trading212-ai-1.0.0.jar'),
    path.join(process.resourcesPath, 'trading212-ai-1.0.0.jar'),
  ];
  for (const p of candidates) {
    if (fs.existsSync(p)) return p;
  }
  return candidates[0];
}

function waitForBackend(maxAttempts = 60) {
  return new Promise((resolve, reject) => {
    let attempts = 0;
    const check = () => {
      const req = http.get(`http://127.0.0.1:${BACKEND_PORT}/api/health`, (res) => {
        if (res.statusCode === 200) resolve();
        else retry();
      });
      req.on('error', retry);
      req.setTimeout(2000, () => {
        req.destroy();
        retry();
      });
    };
    const retry = () => {
      attempts += 1;
      if (attempts >= maxAttempts) reject(new Error('Backend did not start'));
      else setTimeout(check, 1000);
    };
    check();
  });
}

function startSpringBoot() {
  const jarPath = getJarPath();
  const projectRoot = path.join(__dirname, '..');
  const credentialsPath = path.join(projectRoot, 'config', 'credentials.properties');

  if (!fs.existsSync(jarPath)) {
    console.error('JAR not found. Run: cd backend && mvn clean package');
    return Promise.reject(new Error('Backend JAR missing'));
  }

  const args = [
    '-jar',
    jarPath,
    `--app.credentials.file=${credentialsPath}`,
  ];

  springBootProcess = spawn('java', args, {
    cwd: projectRoot,
    stdio: ['ignore', 'pipe', 'pipe'],
  });

  springBootProcess.stdout.on('data', (data) => console.log(`[backend] ${data}`));
  springBootProcess.stderr.on('data', (data) => console.error(`[backend] ${data}`));

  return waitForBackend();
}

function resolveUiUrl() {
  return process.env.SANGAM_DEV === '1' ? DEV_UI_URL : PROD_UI_URL;
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1400,
    height: 900,
    title: 'Shishya Trading AI',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  mainWindow.loadURL(resolveUiUrl());

  mainWindow.on('closed', () => {
    mainWindow = null;
    if (springBootProcess) {
      springBootProcess.kill();
      springBootProcess = null;
    }
  });
}

app.whenReady().then(async () => {
  try {
    await startSpringBoot();
    if (mainWindow) {
      mainWindow.webContents.send('backend-ready');
    }
    createWindow();
  } catch (err) {
    console.error(err);
    createWindow();
    if (mainWindow) {
      mainWindow.loadURL(`data:text/html,<h1>Backend failed to start</h1><p>${err.message}</p><p>Build backend: cd backend && mvn clean package</p><p>Edit config/credentials.properties with your API keys.</p>`);
    }
  }
});

app.on('window-all-closed', () => {
  if (springBootProcess) springBootProcess.kill();
  if (process.platform !== 'darwin') app.quit();
});

ipcMain.on('minimize', () => mainWindow?.minimize());
ipcMain.on('close', () => mainWindow?.close());
