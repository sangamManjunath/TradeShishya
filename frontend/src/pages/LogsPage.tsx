import { useEffect, useState } from 'react';
import { logsApi } from '../api/client';

export default function LogsPage() {
  const [tab, setTab] = useState<'trade' | 'ai' | 'rate'>('trade');
  const [logLines, setLogLines] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    logsApi.recent()
      .then((res) => {
        if (Array.isArray(res.data)) {
          setLogLines(res.data);
        } else {
          setLogLines([JSON.stringify(res.data)]);
        }
      })
      .catch(() => setError('Unable to load log file from backend.'));
  }, []);

  return (
    <div>
      <h2>Logs</h2>
      <div className="toolbar">
        {(['trade', 'ai', 'rate'] as const).map((t) => (
          <button
            key={t}
            type="button"
            className={`btn ${tab === t ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setTab(t)}
          >
            {t === 'trade' ? 'Trade Logs' : t === 'ai' ? 'AI Logs' : 'Rate Limit'}
          </button>
        ))}
      </div>
      <div className="card">
        <p style={{ color: 'var(--muted)' }}>
          Viewing the most recent lines from <code>logs/trading.log</code> on the backend.
        </p>
        {error && <div className="alert alert-error">{error}</div>}
        <p style={{ marginBottom: '1rem' }}>Active tab: <strong>{tab}</strong></p>
        <div style={{ maxHeight: '60vh', overflowY: 'auto', background: 'var(--surface)', padding: '1rem', borderRadius: '8px', border: '1px solid var(--border)' }}>
          {logLines.length === 0 ? (
            <p style={{ color: 'var(--muted)' }}>No logs available yet.</p>
          ) : (
            <pre style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word', margin: 0 }}>
              {logLines.map((line, index) => (
                <div key={index}>{line}</div>
              ))}
            </pre>
          )}
        </div>
      </div>
    </div>
  );
}
