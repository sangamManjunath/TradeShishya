import { useEffect, useState } from 'react';
import { authApi } from '../api/client';

export default function SettingsPage() {
  const [status, setStatus] = useState<{ configured: boolean; mode?: string; llmConfigured?: boolean } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [llmClearing, setLlmClearing] = useState(false);

  useEffect(() => {
    authApi.status()
      .then((res) => setStatus(res.data))
      .catch(() => setError('Unable to load settings.'));
  }, []);

  const handleClearLlm = async () => {
    setError(null);
    setLlmClearing(true);
    try {
      await authApi.clearLlm();
      const { data } = await authApi.status();
      setStatus(data);
    } catch (e) {
      setError('Failed to clear LLM key.');
    } finally {
      setLlmClearing(false);
    }
  };

  return (
    <div>
      <h2>Settings</h2>
      <div className="card">
        <h3>API Credentials</h3>
        {error ? (
          <p style={{ color: 'var(--danger)' }}>{error}</p>
        ) : status ? (
          <div>
            <p>
              Credentials status: <strong>{status.configured ? 'Configured' : 'Not configured'}</strong>
            </p>
            <p>
              Trading mode: <strong>{status.mode ?? 'unknown'}</strong>
            </p>
            <p style={{ color: 'var(--muted)' }}>
              Use the Credentials tab to update your Trading 212 API keys and switch between demo/live.
            </p>
            <p>
              LLM (NIM) status: <strong>{status.llmConfigured ? 'Configured' : 'Not configured'}</strong>
            </p>
            {status.llmConfigured && (
              <div style={{ marginTop: '0.5rem' }}>
                <button type="button" className="btn btn-danger" onClick={handleClearLlm} disabled={llmClearing}>
                  {llmClearing ? 'Clearing…' : 'Clear stored LLM key'}
                </button>
              </div>
            )}
          </div>
        ) : (
          <p>Loading settings…</p>
        )}
      </div>
      <div className="card">
        <h3>Risk rules</h3>
        <ul style={{ color: 'var(--muted)', lineHeight: 1.8 }}>
          <li>Max position size: 20% of portfolio</li>
          <li>Max daily loss: 5%</li>
          <li>Max orders per day: 50</li>
          <li>Symbol cooldown: 5 minutes</li>
          <li>Stop loss mandatory on new trades</li>
        </ul>
      </div>
      <div className="card">
        <h3>About</h3>
        <p>Shishya Trading AI v1.0.0</p>
        <p>Data: <code>./data/</code> · Logs: <code>./logs/trading.log</code></p>
        <p className="disclaimer" style={{ marginTop: '1rem' }}>
          <strong>IMPORTANT DISCLAIMER</strong><br />
          This software uses artificial intelligence to generate trading signals. AI models can make incorrect
          predictions. Trading financial instruments involves substantial risk of loss. Past performance does not
          indicate future results. You are solely responsible for all trading decisions and potential losses.
          Always test with paper trading (demo mode) first.
        </p>
      </div>
    </div>
  );
}
