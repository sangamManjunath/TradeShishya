import axios from 'axios';

const API_BASE = import.meta.env.VITE_API_URL || '';

export const api = axios.create({
  baseURL: API_BASE,
  headers: { 'Content-Type': 'application/json' },
});

export const authApi = {
  status: () => api.get('/api/auth/status'),
  test: (body?: { apiKey: string; apiSecret: string; mode?: string; llmApiKey?: string }) =>
    api.post('/api/auth/test', body),
  setup: (body: { apiKey: string; apiSecret: string; mode?: string; llmApiKey?: string }) =>
    api.post('/api/auth/setup', body),
  clearLlm: () => api.post('/api/auth/llm/clear'),
};

export const accountApi = {
  summary: () => api.get('/api/account/summary'),
};

export const portfolioApi = {
  positions: () => api.get('/api/portfolio/positions'),
};

export const dashboardApi = {
  load: () => api.get('/api/dashboard'),
};

export const tradingApi = {
  status: () => api.get('/api/trading/status'),
  startAuto: () => api.post('/api/trading/auto/start'),
  stopAuto: () => api.post('/api/trading/auto/stop'),
  killSwitch: () => api.post('/api/trading/kill-switch'),
  analyze: (symbol: string) => api.post(`/api/trading/analyze?symbol=${encodeURIComponent(symbol)}`),
  execute: (body: Record<string, unknown>) => api.post('/api/orders/execute', body),
  decisions: () => api.get('/api/trading/decisions'),
};

export const historyApi = {
  orders: () => api.get('/api/history/orders'),
};

export const logsApi = {
  recent: () => api.get('/api/logs/recent'),
};

export const ordersApi = {
  market: (body: Record<string, unknown>) => api.post('/api/orders/market', body),
  limit: (body: Record<string, unknown>) => api.post('/api/orders/limit', body),
  stop: (body: Record<string, unknown>) => api.post('/api/orders/stop', body),
  stopLimit: (body: Record<string, unknown>) => api.post('/api/orders/stop-limit', body),
};
