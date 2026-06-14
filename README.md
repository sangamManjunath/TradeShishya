# Sangam Trading AI (Desktop)

Private local desktop app for AI-assisted Trading 212 trading. Built from `Build.md` using **Java Spring Boot**, **React**, and **Electron**.

## Before first run — API credentials

Edit **`config/credentials.properties`** and replace the placeholders:

```properties
trading212.api.key=YOUR_API_KEY_HERE
trading212.api.secret=YOUR_API_SECRET_HERE
trading212.mode=demo
llm.nim.api_key=YOUR_LLM_NIM_API_KEY_HERE
```

- Use `demo` for paper trading, `live` for a real account.
- This file is git-ignored; never commit real keys.
- You can also enter credentials in the app **Credentials** screen after startup.

## Prerequisites

- **Java 17+** (`java -version`)
- **Maven 3.8+** (`mvn -version`)
- **Node.js 18+** (`node -version`)
- **LLM provider**: `llm.provider` can be set to `nim` or `ollama` in `backend/src/main/resources/application.properties`

## Quick start (development)

```powershell
# From project root
cd backend
mvn clean package
java -jar target/trading212-ai-1.0.0.jar

# New terminal
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173** → go to **Credentials** if you have not edited `config/credentials.properties`.

Or use the helper script:

```powershell
.\scripts\start-dev.ps1
```

## Desktop app (Electron)

```powershell
.\scripts\start-desktop.ps1
```

This builds the backend, embeds the React UI, and opens the Electron window.

Manual steps:

```powershell
cd backend && mvn clean package
cd ../frontend && npm install && npm run build
# Copy frontend/dist/* to backend/src/main/resources/static/
cd ../backend && mvn package
cd ../electron && npm install && npm start
```

## Project layout

```
Trade/
  config/credentials.properties   ← Edit API_KEY / API_SECRET here
  backend/                        ← Spring Boot API (port 8080)
  frontend/                         ← React UI (dev port 5173)
  electron/                       ← Desktop shell
  data/                           ← H2 database (created at runtime)
  logs/                           ← Application logs
```

## Features

- Trading 212 REST API (account, positions, orders, history)
- Token-bucket rate limiting with response header updates
- Nvidia NIM LLM analysis (external)
- Risk manager (position size, cooldown, kill switch)
- WebSocket events (`/ws` — STOMP)
- H2 embedded database for trades and AI decisions

## Security

- Backend binds to `127.0.0.1` only (local machine)
- Electron: `contextIsolation: true`, `nodeIntegration: false`
- Credentials stored in `config/credentials.properties` (local file)

## Disclaimer

This software uses AI for trading signals. Trading involves substantial risk. You are solely responsible for all decisions and losses. **Always test with demo mode first.**
