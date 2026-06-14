import { useEffect, useState } from 'react';
import { Navigate, Route, Routes, useLocation, NavLink } from 'react-router-dom';
import { authApi, tradingApi } from './api/client';
import { useAppStore } from './store/appStore';
import { useWebSocket } from './hooks/useWebSocket';
import LoginPage from './pages/LoginPage';
import DashboardPage from './pages/DashboardPage';
import TradeHistoryPage from './pages/TradeHistoryPage';
import SettingsPage from './pages/SettingsPage';
import LogsPage from './pages/LogsPage';

function Layout({ children }: { children: React.ReactNode }) {
  const wsConnected = useAppStore((s) => s.wsConnected);
  const location = useLocation();
  const hideNav = location.pathname === '/login';

  if (hideNav) {
    return <>{children}</>;
  }

  return (
    <div className="layout">
      <aside className="sidebar">
        <h1>Shishya Trading AI</h1>
        <nav>
          <NavLink to="/" end>Dashboard</NavLink>
          <NavLink to="/history">Trade History</NavLink>
          <NavLink to="/settings">Settings</NavLink>
          <NavLink to="/logs">Logs</NavLink>
          <NavLink to="/login">Credentials</NavLink>
        </nav>
        <p style={{ marginTop: '2rem', fontSize: '0.8rem', color: 'var(--muted)' }}>
          <span className={`status-dot ${wsConnected ? 'connected' : 'disconnected'}`} />
          {wsConnected ? 'WebSocket connected' : 'WebSocket offline'}
        </p>
      </aside>
      <main className="main">{children}</main>
    </div>
  );
}

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const configured = useAppStore((s) => s.configured);
  if (!configured) {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
}

export default function App() {
  const { configured, setConfigured, setAutoTrading } = useAppStore();
  const [authReady, setAuthReady] = useState(false);
  useWebSocket();

  useEffect(() => {
    authApi.status()
      .then((res) => {
        setConfigured(res.data.configured, res.data.mode);
      })
      .catch(() => setConfigured(false))
      .finally(() => setAuthReady(true));
    tradingApi.status().then((res) => {
      setAutoTrading(res.data.autoTrading);
    }).catch(() => {});
  }, [setConfigured, setAutoTrading]);

  if (!authReady) {
    return (
      <div className="main" style={{ padding: '2rem' }}>
        <p>Loading Shishya Trading AI…</p>
      </div>
    );
  }

  return (
    <Layout>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route
          path="/"
          element={
            <ProtectedRoute>
              <DashboardPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/history"
          element={
            <ProtectedRoute>
              <TradeHistoryPage />
            </ProtectedRoute>
          }
        />
        <Route path="/settings" element={<SettingsPage />} />
        <Route path="/logs" element={<LogsPage />} />
        <Route path="*" element={<Navigate to={configured ? '/' : '/login'} replace />} />
      </Routes>
    </Layout>
  );
}
