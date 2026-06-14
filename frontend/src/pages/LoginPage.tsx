import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi } from '../api/client';
import { useAppStore } from '../store/appStore';

export default function LoginPage() {
  const navigate = useNavigate();
  const setConfigured = useAppStore((s) => s.setConfigured);
  const [apiKey, setApiKey] = useState('YOUR_API_KEY_HERE');
  const [apiSecret, setApiSecret] = useState('YOUR_API_SECRET_HERE');
  const [llmApiKey, setLlmApiKey] = useState('');
  const [mode, setMode] = useState('live');

  useEffect(() => {
    authApi.status().then((res) => {
      if (res.data.mode) {
        setMode(res.data.mode);
      }
    }).catch(() => {});
  }, []);
  const [showSecret, setShowSecret] = useState(false);
  const [message, setMessage] = useState<{ type: 'error' | 'success'; text: string } | null>(null);
  const [loading, setLoading] = useState(false);

  const validateLlmApiKey = () => {
    if (llmApiKey.trim() === '') {
      setMessage({ type: 'error', text: 'LLM API key is required' });
      return false;
    }
    return true;
  };

  const handleTest = async () => {
    if (!validateLlmApiKey()) {
      return;
    }
    setLoading(true);
    setMessage(null);
    try {
      const { data } = await authApi.test({ apiKey, apiSecret, mode, llmApiKey });
      if (data.success) {
        if (data.mode) {
          setMode(data.mode);
        }
        setMessage({ type: 'success', text: data.message || 'Connection successful' });
      } else {
        setMessage({ type: 'error', text: data.message || 'Connection failed' });
      }
    } catch (e: unknown) {
      const err = e as { response?: { data?: { message?: string } } };
      setMessage({ type: 'error', text: err.response?.data?.message || 'Connection failed' });
    } finally {
      setLoading(false);
    }
  };

  const handleSave = async () => {
    if (!validateLlmApiKey()) {
      return;
    }
    setLoading(true);
    setMessage(null);
    try {
      const { data } = await authApi.setup({ apiKey, apiSecret, mode, llmApiKey });
      if (data.success) {
        const savedMode = data.mode || mode;
        setMode(savedMode);
        setConfigured(true, savedMode);
        setMessage({ type: 'success', text: data.message || 'Credentials saved. Redirecting…' });
        setTimeout(() => navigate('/'), 800);
      } else {
        setMessage({ type: 'error', text: data.message || 'Setup failed' });
      }
    } catch (e: unknown) {
      const err = e as { response?: { data?: { message?: string } } };
      setMessage({ type: 'error', text: err.response?.data?.message || 'Setup failed' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ maxWidth: 480, margin: '2rem auto' }}>
      <h2>Trading 212 API Setup</h2>
      <div className="alert alert-warning">
        Before first run, you can also edit <code>config/credentials.properties</code> in the project folder
        and set <code>trading212.api.key</code> and <code>trading212.api.secret</code>.
      </div>

      {message && (
        <div className={`alert alert-${message.type === 'success' ? 'success' : 'error'}`}>
          {message.text}
        </div>
      )}

      <div className="card">
        <div className="form-group">
          <label htmlFor="apiKey">API Key</label>
          <input
            id="apiKey"
            type="text"
            value={apiKey}
            onChange={(e) => setApiKey(e.target.value)}
            placeholder="YOUR_API_KEY_HERE"
            autoComplete="off"
          />
        </div>
        <div className="form-group">
          <label htmlFor="apiSecret">API Secret</label>
          <input
            id="apiSecret"
            type={showSecret ? 'text' : 'password'}
            value={apiSecret}
            onChange={(e) => setApiSecret(e.target.value)}
            placeholder="YOUR_API_SECRET_HERE"
            autoComplete="off"
          />
          <label style={{ marginTop: '0.5rem', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <input type="checkbox" checked={showSecret} onChange={(e) => setShowSecret(e.target.checked)} />
            Show secret
          </label>
        </div>
        <div className="form-group">
          <label htmlFor="llmApiKey">LLM (NIM) API Key <span style={{ color: 'var(--danger)' }}>*</span></label>
          <input
            id="llmApiKey"
            type="text"
            value={llmApiKey}
            onChange={(e) => setLlmApiKey(e.target.value)}
            placeholder="LLM API key"
            autoComplete="off"
            required
          />
          <p style={{ fontSize: '0.8rem', color: 'var(--muted)', marginTop: '0.5rem' }}>
            Required: provide the `llm.nim.api_key` when using the NIM LLM provider.
          </p>
        </div>
        <div className="form-group">
          <label htmlFor="mode">Account mode</label>
          <select id="mode" value={mode} onChange={(e) => setMode(e.target.value)}>
            <option value="demo">Demo (paper trading)</option>
            <option value="live">Live (real account)</option>
          </select>
          <p style={{ fontSize: '0.8rem', color: 'var(--muted)', marginTop: '0.5rem' }}>
            Must match where you created the API key in Trading 212. Live keys → Live. Demo keys → Demo.
            A 401 error usually means this setting does not match your keys.
          </p>
        </div>
        <div className="toolbar">
          <button type="button" className="btn btn-secondary" onClick={handleTest} disabled={loading}>
            Test Connection
          </button>
          <button type="button" className="btn btn-primary" onClick={handleSave} disabled={loading}>
            Save &amp; Continue
          </button>
        </div>
      </div>

      <p className="disclaimer" style={{ marginTop: '2rem' }}>
        <strong>Disclaimer:</strong> This software uses AI for trading signals. Trading involves substantial risk.
        You are solely responsible for all trading decisions. Test with demo mode first.
      </p>
    </div>
  );
}
