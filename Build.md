# Build Prompt: AI-Powered Automated Trading Desktop App (Java + React)

## Project Overview
Build a desktop application (Windows) that connects to **Sangam Trading Agent** live API, integrates an AI LLM for market analysis and trading decisions, and executes trades automatically. The app uses **Java (Spring Boot)** backend with **React + Electron** frontend.

---

## Authentication (Trading 212 API)
- **Method**: HTTP Basic Authentication
- **Credentials format**: `API_KEY:API_SECRET` (provided by user)
- **Encoding**: Base64 (without newline characters - critical)
- **Header**: `Authorization: Basic <base64-encoded-credentials>`
- **Base URL (demo)**: `https://demo.trading212.com/api/v0` (if available)

### Java Implementation
```java
public class Trading212Auth {
    public static String getAuthHeader(String apiKey, String apiSecret) {
        String credentials = apiKey + ":" + apiSecret;
        String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
        return "Basic " + encoded;
    }
}
```

---

## Rate Limiting (CRITICAL)
Trading 212 uses **burst-based rate limiting**. You MUST implement a rate limiter that respects these headers:

### Rate Limit Headers (in API response)
| Header | Description |
|--------|-------------|
| `x-ratelimit-limit` | Max requests allowed in the time window |
| `x-ratelimit-remaining` | Remaining requests in current window |
| `x-ratelimit-reset` | Unix timestamp (seconds) when the limit resets |

### Rate Limiting Algorithm (Token Bucket)
Implement a **token bucket** or **leaky bucket** rate limiter in Java:

```java
public class RateLimiter {
    private final int maxRequests;
    private final long windowSeconds;
    private int remaining;
    private long resetTimestamp;
    
    public RateLimiter(int maxRequests, long windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
        this.remaining = maxRequests;
        this.resetTimestamp = System.currentTimeMillis() / 1000 + windowSeconds;
    }
    
    public synchronized void acquire() throws InterruptedException {
        long now = System.currentTimeMillis() / 1000;
        if (now >= resetTimestamp) {
            remaining = maxRequests;
            resetTimestamp = now + windowSeconds;
        }
        if (remaining <= 0) {
            long waitTime = (resetTimestamp - now) * 1000;
            Thread.sleep(waitTime);
            remaining = maxRequests;
            resetTimestamp = System.currentTimeMillis() / 1000 + windowSeconds;
        }
        remaining--;
    }
    
    public void updateFromHeaders(Map<String, String> headers) {
        if (headers.containsKey("x-ratelimit-remaining")) {
            this.remaining = Integer.parseInt(headers.get("x-ratelimit-remaining"));
        }
        if (headers.containsKey("x-ratelimit-reset")) {
            this.resetTimestamp = Long.parseLong(headers.get("x-ratelimit-reset"));
        }
    }
}
```

### Rate Limit Handling Strategy
1. **Burst handling**: Allow up to `x-ratelimit-limit` requests immediately
2. **After burst**: Wait until `x-ratelimit-reset` before next request
3. **Even pacing alternative**: Pause 1.2 seconds between requests for 50 req/min limit
4. **Queue requests**: Use `Queue<Request>` with delayed execution
5. **Retry with backoff**: On 429 Too Many Requests, wait `x-ratelimit-reset` + 1s

### Per-Endpoint Rate Limits (to be documented - adjust based on actual limits)
Assume conservative defaults:
- Account summary: 50 req/min
- Portfolio: 50 req/min
- Orders (GET): 30 req/min
- Orders (POST): 20 req/min
- Tick data: 100 req/min

---

## Trading 212 API Endpoints (Implement All)
# Accounts

Access fundamental information about your trading account. Retrieve details such as your account ID, currency, and current cash balance.

## Get account summary

 - [GET /api/v0/equity/account/summary](https://docs.trading212.com/api/accounts/getaccountsummary.md): Provides a breakdown of your account's cash and investment metrics,
including available funds, invested capital, and total account value.

Rate limit: 1 req / 5s

# Instruments

Discover what you can trade. These endpoints provide comprehensive lists
of all tradable instruments and the exchanges they belong to, including
details like tickers and trading hours.

## Get exchanges metadata

 - [GET /api/v0/equity/metadata/exchanges](https://docs.trading212.com/api/instruments/exchanges.md): Retrieves all accessible exchanges and their corresponding working schedules.
Data is refreshed every 10 minutes.

Rate limit: 1 req / 30s

## Get all available instruments

 - [GET /api/v0/equity/metadata/instruments](https://docs.trading212.com/api/instruments/instruments.md): Retrieves all accessible instruments.
Data is refreshed every 10 minutes.

Rate limit: 1 req / 50s


# Orders

**⚠️ Order Limitations**

* Orders can be executed only in the **main account currency**


Place, monitor, and cancel equity trade orders. This section provides the
core functionality for programmatically executing your trading strategies
for stocks and ETFs.

## Get all pending orders

 - [GET /api/v0/equity/orders](https://docs.trading212.com/api/orders/orders.md): Retrieves a list of all orders that are currently active (i.e., not yet
filled, cancelled, or expired). This is useful for monitoring the status
of your open positions and managing your trading strategy.

Rate limit: 1 req / 5s

## Place a Limit order

 - [POST /api/v0/equity/orders/limit](https://docs.trading212.com/api/orders/placelimitorder.md): Creates a new Limit order, which executes at a specified price or
better.

- To place a buy order, use a positive quantity. The order will
fill at the limitPrice or lower.

- To place a sell order, use a negative quantity. The order will
fill at the limitPrice or higher.



Order Limitations

* Orders can be executed only in the main account currency


Important: In this beta version, this endpoint is not
idempotent. Sending the same request multiple times may result in
duplicate orders.

Rate limit: 1 req / 2s

## Place a Market order

 - [POST /api/v0/equity/orders/market](https://docs.trading212.com/api/orders/placemarketorder.md): Creates a new Market order, which is an instruction to trade a security
immediately at the next available price. 

- To place a buy order, use a positive quantity. 

- To place a sell order, use a negative quantity.


- extendedHours: Set to true to allow the order to be filled
outside of the standard trading session.

- If placed when the market is closed, the order will be queued to
execute when the market next opens.

x
Order Limitations

* Orders can be executed only in the main account currency


Warning: Market orders can be subject to price slippage, where the
final execution price may differ from the price at the time of order
placement.


Important: In this beta version, this endpoint is not
idempotent. Sending the same request multiple times may result in
duplicate orders.

Rate limit: 50 req / 1m0s

## Place a Stop order

 - [POST /api/v0/equity/orders/stop](https://docs.trading212.com/api/orders/placestoporder_1.md): Creates a new Stop order, which places a Market order once the
stopPrice is reached.

- To place a buy stop order, use a positive quantity.

- To place a sell stop order (commonly a 'stop-loss'), use a
negative quantity.


- The stopPrice is triggered by the instrument's Last Traded Price
(LTP).




Order Limitations

* Orders can be executed only in the main account currency

Important: In this beta version, this endpoint is not
idempotent. Sending the same request multiple times may result in
duplicate orders.

Rate limit: 1 req / 2s

## Place a StopLimit order

 - [POST /api/v0/equity/orders/stop_limit](https://docs.trading212.com/api/orders/placestoporder.md): Creates a new Stop-Limit order, combining features of a Stop and a Limit
order. The direction of the trade (buy/sell) is determined by the sign
of the quantity field.


Execution Logic:

1.  When the instrument's Last Traded Price (LTP) reaches the
specified stopPrice, the order is triggered.

2.  A Limit order is then automatically placed at the specified
limitPrice.


This two-step process helps protect against price slippage that can
occur with a standard Stop order.


Order Limitations

* Orders can be executed only in the main account currency


Important: In this beta version, this endpoint is not
idempotent. Sending the same request multiple times may result in
duplicate orders.

Rate limit: 1 req / 2s

## Cancel a pending order

 - [DELETE /api/v0/equity/orders/{id}](https://docs.trading212.com/api/orders/cancelorder.md): Attempts to cancel an active, unfilled order by its unique ID.
Cancellation is not guaranteed if the order is already in the process of
being filled. A successful response indicates the cancellation request
was accepted.

Rate limit: 50 req / 1m0s

## Get a pending order by ID

 - [GET /api/v0/equity/orders/{id}](https://docs.trading212.com/api/orders/orderbyid.md): Retrieves a single pending order using its unique numerical ID. This is
useful for checking the status of a specific order you have previously
placed.

Rate limit: 1 req / 1s

# Positions

Get a real-time overview of all your open positions, including quantity, average price, and current profit or loss.

## Fetch all open positions

 - [GET /api/v0/equity/positions](https://docs.trading212.com/api/positions/getpositions.md): Fetch all open positions for your account

Rate limit: 1 req / 1s


# Historical events

Review your account's trading history. Access detailed records of past
orders, dividend payments, and cash transactions, or generate downloadable
CSV reports for analysis and record-keeping.

## Get paid out dividends

 - [GET /api/v0/equity/history/dividends](https://docs.trading212.com/api/historical-events/dividends.md): Rate limit: 6 req / 1m0s

## List generated reports

 - [GET /api/v0/equity/history/exports](https://docs.trading212.com/api/historical-events/getreports.md): Retrieves a list of all requested CSV reports and their current status. 


Asynchronous Workflow:

1. Call POST /history/exports to request a report. You will receive a
reportId.

2. Periodically call this endpoint (GET /history/exports) to check the
status of the report corresponding to your reportId.

3. Once the status is Finished, the downloadLink field will contain
a URL to download the CSV file.

Rate limit: 1 req / 1m0s

## Request a CSV report

 - [POST /api/v0/equity/history/exports](https://docs.trading212.com/api/historical-events/requestreport.md): Initiates the generation of a CSV report containing historical account
data. This is an asynchronous operation. The response will include a
reportId which you can use to track the status of the generation
process using the GET /history/exports endpoint.

Rate limit: 1 req / 30s

## Get historical orders data

 - [GET /api/v0/equity/history/orders](https://docs.trading212.com/api/historical-events/orders_1.md): Rate limit: 6 req / 1m0s

## Get transactions

 - [GET /api/v0/equity/history/transactions](https://docs.trading212.com/api/historical-events/transactions.md): Fetch superficial information about movements to and from your account

Rate limit: 6 req / 1m0s


# Pies (Deprecated)

Manage your investment Pies. Use these endpoints to create, view, update, and delete your custom portfolios, making automated and diversified investing simple.

**Deprecation notice:** The current state of the Pies API, while still operational, won't be further supported and updated.

## Fetch all pies (deprecated)

 - [GET /api/v0/equity/pies](https://docs.trading212.com/api/pies-(deprecated)/getall.md): Fetches all pies for the account

Rate limit: 1 req / 30s

## Create pie (deprecated)

 - [POST /api/v0/equity/pies](https://docs.trading212.com/api/pies-(deprecated)/create.md): Creates a pie for the account by given params

Rate limit: 1 req / 5s

## Delete pie (deprecated)

 - [DELETE /api/v0/equity/pies/{id}](https://docs.trading212.com/api/pies-(deprecated)/delete.md): Deletes a pie by given id

Rate limit: 1 req / 5s

## Fetch a pie (deprecated)

 - [GET /api/v0/equity/pies/{id}](https://docs.trading212.com/api/pies-(deprecated)/getdetailed.md): Fetches a pies for the account with detailed information

Rate limit: 1 req / 5s

## Update pie (deprecated)

 - [POST /api/v0/equity/pies/{id}](https://docs.trading212.com/api/pies-(deprecated)/update.md): Updates a pie for the account by given params

Rate limit: 1 req / 5s

## Duplicate pie (deprecated)

 - [POST /api/v0/equity/pies/{id}/duplicate](https://docs.trading212.com/api/pies-(deprecated)/duplicatepie.md): Duplicates a pie for the account 

Rate limit: 1 req / 5s


## Tech Stack (Complete)

### Backend (Java)
- **Framework**: Spring Boot 3.2+
- **HTTP Client**: Spring RestClient with custom rate limiter interceptor
- **Database**: H2 (embedded) or SQLite with JDBC
- **Scheduler**: Quartz or Spring `@Scheduled`
- **WebSocket**: Spring WebSocket + STOMP
- **Security**: Jasypt for credential encryption, Java KeyStore
- **Technical Analysis**: ta4j library
- **JSON**: Jackson
- **Logging**: Logback with rolling file appender

### Frontend (React + Electron)
- **React**: 18+ with Vite
- **State Management**: Zustand or Redux Toolkit
- **UI Components**: Material-UI or shadcn/ui
- **Charts**: Lightweight Charts (TradingView) or Recharts
- **WebSocket Client**: `@stomp/stompjs`
- **HTTP Client**: Axios
- **Desktop**: Electron 28+ (main.js, preload.js)
- **IPC**: Electron IPC for secure communication between React and Node.js

### AI LLM Integration
- **Supported Providers** (configurable):
  - OpenAI (GPT-4, GPT-3.5)
  - Anthropic Claude
  - Local: Ollama (Llama 3, Mistral)
- **Java Client**: OkHttp + custom retry logic

---

## Core Architecture

### Process Flow
```
[Electron Main] 
    ↓ starts
[Spring Boot Jar] (embedded, runs on localhost:8080)
    ↓ serves
[React UI] (http://localhost:8080 or file://)
    ↓ connects via WebSocket/REST
[Backend APIs] 
    ↓ calls with rate limiting
[Trading 212 API] + [LLM Provider API]
```


## AI LLM Integration
Native LLM end point - http://localhost:11434/

### Prompt Template (Send to LLM)
```
You are an expert trading assistant. Analyze the following data and return ONLY a JSON object.

PORTFOLIO STATUS:
- Cash Balance: {{cash}}
- Total Equity: {{equity}}
- Today's P&L: {{todayPnl}}
- Buying Power: {{buyingPower}}

OPEN POSITIONS:
{{#each positions}}
- {{ticker}}: {{quantity}} shares @ avg {{avgPrice}}, current P&L: {{pnl}}
{{/each}}

MARKET DATA ({{symbol}}):
- Current Price: {{price}}
- 24h Change: {{changePercent}}%
- 24h Volume: {{volume}}
- RSI (14): {{rsi}}
- SMA (20): {{sma20}}
- SMA (50): {{sma50}}
- Volatility: {{volatility}}

RECENT AI DECISIONS (last 5):
{{#each recentDecisions}}
- {{timestamp}}: {{action}} {{symbol}} - result: {{result}}
{{/each}}

RISK RULES:
- Max position size: {{maxPositionSize}}% of portfolio
- Max daily loss: {{maxDailyLoss}}%
- Stop loss: {{stopLoss}}%

Return JSON with these fields:
{
  "action": "BUY" | "SELL" | "HOLD",
  "symbol": "{{symbol}}",
  "quantity": number,
  "limitPrice": number (null if market),
  "stopLoss": number (optional),
  "takeProfit": number (optional),
  "confidence": 0-100,
  "reasoning": "brief explanation"
}
```

### LLM Response Parser
```java
public class LLMResponseParser {
    public Optional<OrderRequest> parse(String llmJsonResponse) {
        // Extract JSON from markdown code blocks if present
        // Validate required fields
        // Apply risk limits (cap quantity)
        // Return OrderRequest or empty if invalid
    }
}
```

### Fallback Strategy (When LLM fails)
- **Timeout**: Retry once, then use last valid decision
- **Invalid JSON**: Log error, HOLD action
- **Rate limited**: Queue request, retry with exponential backoff
- **API down**: Switch to fallback provider or pause trading

---

## Rate Limiter Implementation Detail

### HTTP Client Interceptor
```java
@Component
public class RateLimitingInterceptor implements ClientHttpRequestInterceptor {
    private final Map<String, RateLimiter> endpointLimiters = new ConcurrentHashMap<>();
    
    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) {
        String endpoint = request.getURI().getPath();
        RateLimiter limiter = endpointLimiters.computeIfAbsent(endpoint, 
            k -> new RateLimiter(getLimitForEndpoint(k), getWindowForEndpoint(k)));
        
        limiter.acquire(); // Blocks if needed
        ClientHttpResponse response = execution.execute(request, body);
        
        // Update limiter from response headers
        limiter.updateFromHeaders(response.getHeaders());
        return response;
    }
}
```

### Queue for Burst Requests
```java
public class RequestQueue {
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(5);
    private final Queue<QueuedRequest> queue = new ConcurrentLinkedQueue<>();
    
    public void submit(Runnable request, long delaySeconds) {
        scheduler.schedule(request, delaySeconds, TimeUnit.SECONDS);
    }
}
```

---

## Risk Management Rules (Hard-coded, cannot be overridden by LLM)

| Rule | Enforcement | Action |
|------|-------------|--------|
| Max position size | 20% of portfolio value | Reject order, log warning |
| Max daily loss | -5% of starting equity | Stop all trading, notify user |
| Max orders per day | 50 total | Block new orders |
| Same symbol cooldown | 5 minutes between trades | Queue order |
| Min balance required | $500 (or equivalent) | Pause trading |
| Max leverage | 1x (no margin) | Reject leveraged orders |
| Stop loss mandatory | Must be within 5% of entry | Reject order |
| Consecutive losses limit | 3 losing trades in a row | Pause 15 min |

### RiskManager.java implementation
```java
@Component
public class RiskManager {
    public boolean canExecuteTrade(OrderRequest order, AccountSummary account, List<Trade> todayTrades) {
        // Check each rule
        if (wouldExceedMaxPositionSize(order, account)) return false;
        if (wouldExceedDailyLossLimit(order, account, todayTrades)) return false;
        if (isInCooldown(order.getSymbol())) return false;
        if (hasReachedMaxOrdersPerDay(todayTrades)) return false;
        if (order.getStopLoss() == null) return false;
        // ... all rules
        return true;
    }
}
```

---

## Database Schema (SQLite/H2)

### Table: credentials
| Column | Type | Description |
|--------|------|-------------|
| id | INT PRIMARY KEY | Single row (1) |
| api_key_encrypted | TEXT | AES-256 encrypted |
| api_secret_encrypted | TEXT | AES-256 encrypted |
| salt | TEXT | For key derivation |
| updated_at | TIMESTAMP | Last modification |

### Table: trades
| Column | Type |
|--------|------|
| id | VARCHAR(36) PRIMARY KEY |
| timestamp | TIMESTAMP |
| symbol | VARCHAR(20) |
| action | VARCHAR(4) (BUY/SELL) |
| quantity | DECIMAL(10,4) |
| price | DECIMAL(10,2) |
| limit_price | DECIMAL(10,2) |
| stop_loss | DECIMAL(10,2) |
| take_profit | DECIMAL(10,2) |
| status | VARCHAR(20) |
| ai_reasoning | TEXT |
| llm_confidence | INT |
| pnl_realized | DECIMAL(10,2) |

### Table: ai_decisions
| Column | Type |
|--------|------|
| id | INT PRIMARY KEY |
| timestamp | TIMESTAMP |
| symbol | VARCHAR(20) |
| prompt_used | TEXT |
| llm_response | TEXT |
| parsed_action | VARCHAR(4) |
| parsed_quantity | DECIMAL |
| confidence | INT |
| executed | BOOLEAN |
| execution_trade_id | VARCHAR(36) (FK) |

### Table: config
| Column | Type |
|--------|------|
| key | VARCHAR(50) PRIMARY KEY |
| value | TEXT |
| updated_at | TIMESTAMP |

### Table: rate_limit_log
| Column | Type |
|--------|------|
| id | INT PRIMARY KEY |
| timestamp | TIMESTAMP |
| endpoint | VARCHAR(100) |
| limit | INT |
| remaining | INT |
| reset_time | TIMESTAMP |
| wait_time_ms | INT |

---

## WebSocket Events (Real-time)

### Backend sends to client:

**Event: `market-data`**
```json
{
  "symbol": "AAPL_US_EQ",
  "price": 152.30,
  "timestamp": "2024-01-15T10:30:00Z"
}
```

**Event: `trade-executed`**
```json
{
  "tradeId": "abc-123",
  "symbol": "AAPL_US_EQ",
  "action": "BUY",
  "quantity": 10,
  "price": 152.30,
  "status": "FILLED",
  "timestamp": "2024-01-15T10:30:05Z"
}
```

**Event: `ai-decision`**
```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "symbol": "AAPL_US_EQ",
  "action": "BUY",
  "confidence": 78,
  "reasoning": "RSI indicates oversold, above SMA support"
}
```

**Event: `risk-alert`**
```json
{
  "severity": "WARNING" | "CRITICAL",
  "rule": "Daily loss limit breached",
  "message": "Daily loss of 5.2% exceeded, trading paused",
  "timestamp": "2024-01-15T15:45:00Z"
}
```

**Event: `rate-limit-warning`**
```json
{
  "endpoint": "/equity/tick/AAPL_US_EQ",
  "remaining": 2,
  "resetInSeconds": 45
}
```

---

## Electron Desktop Integration

### main.js (Electron Main Process)
```javascript
const { app, BrowserWindow, ipcMain } = require('electron');
const { spawn } = require('child_process');
const path = require('path');

let springBootProcess;

function startSpringBoot() {
  const jarPath = path.join(__dirname, '../backend/target/trading212-ai-1.0.0.jar');
  springBootProcess = spawn('java', ['-jar', jarPath]);
  
  springBootProcess.stdout.on('data', (data) => {
    console.log(`Backend: ${data}`);
    if (data.includes('Started Trading212Application')) {
      mainWindow.webContents.send('backend-ready');
    }
  });
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1400,
    height: 900,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });
  mainWindow.loadURL('http://localhost:8080'); // Or serve React build
  mainWindow.on('closed', () => {
    springBootProcess.kill();
  });
}

app.whenReady().then(() => {
  startSpringBoot();
  createWindow();
});
```

### preload.js (Expose safe APIs)
```javascript
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('electronAPI', {
  onBackendReady: (callback) => ipcRenderer.on('backend-ready', callback),
  minimizeWindow: () => ipcRenderer.send('minimize'),
  closeWindow: () => ipcRenderer.send('close')
});
```

### Electron package.json scripts
```json
{
  "main": "main.js",
  "scripts": {
    "start": "electron .",
    "build:mac": "electron-builder --mac",
    "build:win": "electron-builder --win",
    "build:linux": "electron-builder --linux"
  },
  "build": {
    "appId": "com.trading212.ai",
    "productName": "Trading212 AI Assistant",
    "directories": {
      "output": "dist"
    },
    "files": [
      "**/*",
      "!backend/**/*.java",
      "backend/target/*.jar"
    ]
  }
}
```

---

## Frontend React Pages (Detailed)

### 1. LoginPage
- Two password fields: API_KEY, API_SECRET
- "Test Connection" button → calls `/api/auth/test`
- "Save & Continue" button → calls `/api/auth/setup`
- Show/hide credentials toggle
- Error display for invalid credentials

### 2. DashboardPage
- **Top bar**: Balance, Equity, Today's P&L, Buying Power
- **Real-time chart**: Price chart with buy/sell markers
- **Positions table**: Symbol, quantity, avg price, current price, P&L
- **AI Panel**: Last decision, confidence, reasoning, manual override buttons
- **Control buttons**: Start/Stop auto-trading, Kill Switch (red button)
- **WebSocket connection status indicator** (green/yellow/red)

### 3. TradeHistoryPage
- Table with filters (date range, symbol, action)
- Columns: Timestamp, Symbol, Action, Quantity, Price, P&L, AI Reasoning
- Expandable row showing full LLM prompt and response
- Export to CSV button

### 4. SettingsPage (Tabs)
- **Symbols**: Add/remove trading symbols, search instruments
- **Risk**: Sliders for max position %, daily loss %, stop loss %, cooldown minutes
- **AI**: Select LLM provider (OpenAI/Claude/Ollama), API key, model, temperature
- **Schedule**: Interval selector (1,5,15,30,60 minutes), max orders per day
- **About**: Version, log directory, data directory, disclaimer

### 5. LogsPage
- Three tabs: Trade Logs, AI Logs, Rate Limit Logs
- Search/filter by level (INFO/WARN/ERROR)
- Real-time log streaming via WebSocket
- Copy log button, Clear logs button

---

## Technical Indicators (ta4j)
Implement in Java for each symbol before sending to LLM:

| Indicator | Period | Usage |
|-----------|--------|-------|
| RSI | 14 | Overbought/oversold (>70 buy, <30 sell) |
| SMA | 20, 50 | Trend direction |
| EMA | 12, 26 | Faster trend |
| MACD | 12,26,9 | Momentum |
| Bollinger Bands | 20,2 | Volatility |
| ATR | 14 | Stop loss sizing |
| Volume SMA | 20 | Volume confirmation |

```java
public class TechnicalIndicators {
    public static TechnicalData calculate(List<Bar> bars) {
        // Use ta4j library
        ClosePriceIndicator close = new ClosePriceIndicator(bars);
        RsiIndicator rsi = new RsiIndicator(close, 14);
        // ... calculate all
        return new TechnicalData(rsiValue, sma20, sma50, macdValue, ...);
    }
}
```

---

## Error Handling Matrix

| Error Type | Handling Strategy |
|------------|-------------------|
| 401 Unauthorized | Clear credentials, notify user, stop trading |
| 429 Too Many Requests | Wait for `x-ratelimit-reset` + 1s, retry |
| 5xx Server Error | Retry with backoff (1s, 2s, 4s, max 3) |
| Network timeout (30s) | Mark as failed, log, continue |
| LLM API timeout | Use last valid decision, HOLD |
| LLM malformed JSON | Log raw response, HOLD, notify user |
| Order rejected by risk | Log reason, notify via WebSocket |
| Insufficient funds | Pause trading, notify user |
| Invalid ticker symbol | Remove from watchlist, notify user |
| Database locked | Retry with 100ms delay, max 5 attempts |

### Global Exception Handler
```java
@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<?> handleRateLimit(RateLimitException e) {
        return ResponseEntity.status(429)
            .header("Retry-After", String.valueOf(e.getResetSeconds()))
            .body(Map.of("error", "Rate limit exceeded", "resetIn", e.getResetSeconds()));
    }
}
```

---

## Build & Deployment Instructions

### Development Build
```bash
# Backend
cd backend
mvn clean package
java -jar target/trading212-ai-1.0.0.jar

# Frontend (separate terminal)
cd frontend
npm install
npm run dev

# Electron (separate terminal)
cd electron
npm install
npm start
```

### Production Build (Single Executable)
```bash
# Build React
cd frontend
npm run build
cp -r dist/* ../backend/src/main/resources/static/

# Build Spring Boot fat JAR
cd backend
mvn clean package

# Package Electron app
cd electron
npm run build:win   # or build:mac / build:linux
```

### Environment Variables (application.properties)
```properties
server.port=8080
server.address=127.0.0.1

# Database
spring.datasource.url=jdbc:sqlite:./data/trading.db
spring.datasource.driver-class-name=org.sqlite.JDBC

# Logging
logging.file.name=./logs/trading.log
logging.level.com.trading212=DEBUG

# LLM API Keys (encrypted at rest, not in properties)
llm.openai.url=https://api.openai.com/v1/chat/completions
llm.ollama.url=http://localhost:11434/api/generate

# Trading212
trading212.live.url=https://live.trading212.com/api/v0
trading212.demo.url=https://demo.trading212.com/api/v0
trading212.default-mode=live

# Rate limits (defaults)
rate-limit.account-summary=50,60
rate-limit.portfolio=50,60
rate-limit.orders=30,60
rate-limit.order-create=20,60
rate-limit.tick=100,60
```

---

## Security Hardening

1. **Encryption**: AES-256-GCM for stored credentials
2. **Key derivation**: PBKDF2 with 600,000 iterations
3. **Memory**: Clear sensitive strings from memory after use (`char[]` not `String`)
4. **Logging**: Never log API keys, secrets, or full auth headers
5. **Electron**: `nodeIntegration: false`, `contextIsolation: true`
6. **CORS**: Restrict to `http://localhost:*` (Electron frontend)
7. **Input validation**: Validate ticker symbols against known instruments
8. **Rate limit on manual orders**: 10 per minute per user

### Encryption Service Implementation
```java
@Component
public class EncryptionService {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int ITERATIONS = 600000;
    private static final int KEY_SIZE = 256;
    
    public String encrypt(String plainText, String password, String salt) {
        // PBKDF2 derivation, AES-GCM encryption
        // Return Base64 encoded ciphertext + IV
    }
    
    public String decrypt(String cipherText, String password, String salt) {
        // Reverse process
    }
}
```

---

## Testing Checklist

- [ ] API authentication with real credentials (test mode first)
- [ ] Rate limiter burst test: 50 requests in 5 seconds, observe wait
- [ ] LLM response parsing with malformed JSON
- [ ] Risk manager rejects oversized orders
- [ ] WebSocket reconnection on disconnect
- [ ] Database recovery after crash
- [ ] Electron app starts/stops Java process cleanly
- [ ] Kill switch cancels all open orders via DELETE `/equity/orders/{orderId}`
- [ ] Daily loss limit resets at midnight (user's timezone)
- [ ] Concurrent trading loop doesn't exceed rate limits

---

## Final Deliverables

The agent must produce:
1. Complete Spring Boot Java backend with all controllers, services, rate limiter
2. React frontend with all pages and WebSocket integration
3. Electron packaging configuration
4. SQL schema and repository layer
5. LLM integration (OpenAI + Ollama support)
6. Rate limiter with token bucket + header parsing
7. Risk management module
8. Technical indicators calculator (ta4j)
9. Installer for Windows (.exe) and macOS (.dmg)
10. User manual with setup instructions and disclaimer

---

## Disclaimer for App UI
Include prominently in Settings page and on first launch:
> **IMPORTANT DISCLAIMER**  
> This software uses artificial intelligence to generate trading signals. AI models can make incorrect predictions. Trading financial instruments involves substantial risk of loss. Past performance does not indicate future results. You are solely responsible for all trading decisions and potential losses. The developers assume no liability for any financial losses incurred. Always test with paper trading first.

---

## Version
**Build.md v2.0** - Complete specification for Sangam Trading AI Desktop App
```