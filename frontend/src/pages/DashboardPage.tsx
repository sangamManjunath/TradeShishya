import { useCallback, useEffect, useState } from 'react';
import { dashboardApi, ordersApi, tradingApi } from '../api/client';
import { useAppStore } from '../store/appStore';

export default function DashboardPage() {
  const { autoTrading, setAutoTrading } = useAppStore();
  const [summary, setSummary] = useState<Record<string, unknown> | null>(null);
  const [positions, setPositions] = useState<any[]>([]);
  const [lastDecision, setLastDecision] = useState<Record<string, unknown> | null>(null);
  const [symbol, setSymbol] = useState('AAPL_US_EQ');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [manualOrderLoading, setManualOrderLoading] = useState(false);
  const [manualStatus, setManualStatus] = useState<string | null>(null);
  const [manualSymbol, setManualSymbol] = useState('AAPL_US_EQ');
  const [manualQuantity, setManualQuantity] = useState('1');
  const [manualOrderType, setManualOrderType] = useState<'market' | 'limit' | 'stop' | 'stopLimit'>('market');
  const [manualLimitPrice, setManualLimitPrice] = useState('');
  const [manualStopPrice, setManualStopPrice] = useState('');
  const [decisions, setDecisions] = useState<any[]>([]);
  const [selectedDecision, setSelectedDecision] = useState<any | null>(null);
  const [activeTab, setActiveTab] = useState<'prompt' | 'response'>('response');

  const refresh = useCallback(async () => {
    setError(null);
    try {
      const { data } = await dashboardApi.load();
      setSummary(data.summary ?? null);

      let pos = data.positions;
      if (!Array.isArray(pos) && pos && typeof pos === 'object') {
        pos = Array.isArray((pos as any).positions) ? (pos as any).positions : data.positions;
      }
      setPositions(Array.isArray(pos) ? pos : []);
      const decs = data.decisions ?? [];
      setDecisions(decs);
      if (decs.length > 0) {
        const d = decs[0];
        setLastDecision({
          action: d.parsedAction,
          symbol: d.symbol,
          confidence: d.confidence,
          reasoning: d.llmResponse?.slice?.(0, 200) ?? '',
        });
        setSelectedDecision((prev: any) => {
          if (prev) {
            const found = decs.find((x: any) => x.id === prev.id);
            if (found) return found;
          }
          return d;
        });
      }
    } catch (e: unknown) {
      const err = e as { response?: { data?: { error?: string; message?: string } } };
      setError(
        err.response?.data?.error
          || err.response?.data?.message
          || 'Failed to load dashboard. If rate limited, wait 10 seconds and click Refresh.'
      );
    }
  }, []);

  useEffect(() => {
    refresh();
    const id = setInterval(refresh, 60_000);
    return () => clearInterval(id);
  }, [refresh]);

  const handleAnalyze = async () => {
    setLoading(true);
    try {
      await tradingApi.analyze(symbol);
      await refresh();
    } catch {
      setError('AI analysis failed (check backend and Nvidia NIM availability)');
    } finally {
      setLoading(false);
    }
  };

  const handleExecuteAiDecision = async () => {
    if (!selectedDecision) return;
        const action = selectedDecision.parsedAction ?? selectedDecision.action;
        const quantity = Number(selectedDecision.parsedQuantity ?? selectedDecision.quantity ?? 0);
        if (!action || quantity === 0) {
          setError('Selected AI decision does not contain a valid buy/sell order.');
          return;
        }

        setManualOrderLoading(true);
        setManualStatus(null);
        try {
          const orderPayload: Record<string, unknown> = {
            action,
            symbol: selectedDecision.symbol,
            quantity,
          };
          if (selectedDecision.limitPrice != null) orderPayload.limitPrice = selectedDecision.limitPrice;
          if (selectedDecision.stopLoss != null) orderPayload.stopLoss = selectedDecision.stopLoss;
          if (selectedDecision.takeProfit != null) orderPayload.takeProfit = selectedDecision.takeProfit;
          await tradingApi.execute(orderPayload);
          setManualStatus('AI trade order executed successfully.');
          await refresh();
        } catch (e) {
          setError('Failed to execute AI order.');
        } finally {
          setManualOrderLoading(false);
        }
      };

      const handlePlaceManualOrder = async (action: 'BUY' | 'SELL') => {
        setError(null);
        setManualStatus(null);

        const quantityValue = Number(manualQuantity);
        if (!manualSymbol || quantityValue <= 0 || Number.isNaN(quantityValue)) {
          setManualStatus('Enter a valid symbol and quantity.');
          return;
        }

        const signedQuantity = action === 'SELL' ? -quantityValue : quantityValue;
        const payload: Record<string, unknown> = {
          symbol: manualSymbol,
          quantity: signedQuantity,
        };
        if (manualOrderType === 'limit' || manualOrderType === 'stopLimit') {
          const value = Number(manualLimitPrice);
          if (Number.isNaN(value) || value <= 0) {
            setManualStatus('Enter a valid limit price.');
            return;
          }
          payload.limitPrice = value;
        }
        if (manualOrderType === 'stop' || manualOrderType === 'stopLimit') {
          const value = Number(manualStopPrice);
          if (Number.isNaN(value) || value <= 0) {
            setManualStatus('Enter a valid stop price.');
            return;
          }
          payload.stopPrice = value;
        }

        setManualOrderLoading(true);
        try {
          if (manualOrderType === 'limit') {
            await ordersApi.limit(payload);
          } else if (manualOrderType === 'stop') {
            await ordersApi.stop(payload);
          } else if (manualOrderType === 'stopLimit') {
            await ordersApi.stopLimit(payload);
          } else {
            await ordersApi.market(payload);
          }
          setManualStatus(`${action} order placed for ${manualSymbol}.`);
          await refresh();
        } catch (e) {
          setError('Failed to place manual order.');
        } finally {
          setManualOrderLoading(false);
        }
      };

      const toggleAuto = async () => {
        setError(null);
        try {
          if (autoTrading) {
            const { data } = await tradingApi.stopAuto();
            setAutoTrading(data.autoTrading ?? false);
          } else {
            const { data } = await tradingApi.startAuto();
            setAutoTrading(data.autoTrading ?? true);
          }
          await refresh();
        } catch (e: unknown) {
          setError('Failed to toggle auto trading.');
        }
      };

      const killSwitch = async () => {
        if (!confirm('Activate kill switch? This pauses trading and attempts to cancel pending orders.')) return;
        setError(null);
        try {
          await tradingApi.killSwitch();
          setAutoTrading(false);
          setManualStatus('Kill switch activated. Refreshing dashboard.');
          await refresh();
        } catch (e: unknown) {
          setError('Failed to activate kill switch.');
        }
      };

  const formatVal = (val: any, decimals = 2) => {
    if (val === null || val === undefined || val === '—') return '—';
    const num = Number(val);
    return isNaN(num) ? String(val) : num.toLocaleString(undefined, { minimumFractionDigits: decimals, maximumFractionDigits: decimals });
  };

  const rawCash = typeof summary?.cash === 'object' && summary?.cash !== null
    ? (summary.cash as any).availableToTrade
    : (summary?.cash ?? summary?.free);
  const cashStr = rawCash !== undefined && rawCash !== null
    ? `${formatVal(rawCash)} ${(summary as any)?.currency ?? ''}`.trim()
    : '—';

  const rawEquity = (summary as any)?.totalValue ?? summary?.total ?? summary?.equity;
  const equityStr = rawEquity !== undefined && rawEquity !== null
    ? `${formatVal(rawEquity)} ${(summary as any)?.currency ?? ''}`.trim()
    : '—';

  const rawPnl = typeof summary?.investments === 'object' && summary?.investments !== null
    ? (summary.investments as any).unrealizedProfitLoss
    : summary?.ppl;
  const pnlStr = rawPnl !== undefined && rawPnl !== null
    ? `${formatVal(rawPnl)} ${(summary as any)?.currency ?? ''}`.trim()
    : '—';

  const pnlNum = Number(rawPnl);
  const pnlColor = isNaN(pnlNum) || pnlNum === 0
    ? 'inherit'
    : pnlNum > 0
      ? 'var(--success)'
      : 'var(--danger)';

  return (
    <div style={{ display: 'flex', gap: '1.5rem', minHeight: 'calc(100vh - 4rem)' }}>
      {/* Main Content Area */}
      <div style={{ flex: 1, minWidth: 0 }}>
        <h2>Dashboard</h2>
        {error && <div className="alert alert-error">{error}</div>}

        <div className="grid card">
          <div className="stat">
            <label>Cash / Total</label>
            <strong>{cashStr}</strong>
          </div>
          <div className="stat">
            <label>Equity</label>
            <strong>{equityStr}</strong>
          </div>
          <div className="stat">
            <label>P&amp;L</label>
            <strong style={{ color: pnlColor }}>{pnlStr}</strong>
          </div>
          <div className="stat">
            <label>Auto trading</label>
            <strong style={{ color: autoTrading ? 'var(--success)' : 'var(--muted)' }}>
              {autoTrading ? 'ON' : 'OFF'}
            </strong>
          </div>
        </div>

        <div className="toolbar">
          <button type="button" className="btn btn-primary" onClick={toggleAuto}>
            {autoTrading ? 'Stop Auto Trading' : 'Start Auto Trading'}
          </button>
          <button type="button" className="btn btn-danger" onClick={killSwitch}>
            Kill Switch
          </button>
          <button type="button" className="btn btn-secondary" onClick={refresh}>
            Refresh
          </button>
        </div>

        <div className="card">
          <h3>AI Analysis</h3>
          <div className="toolbar">
            <input
              value={symbol}
              onChange={(e) => setSymbol(e.target.value)}
              placeholder="Symbol e.g. AAPL_US_EQ"
              style={{ maxWidth: 200 }}
            />
            <button type="button" className="btn btn-primary" onClick={handleAnalyze} disabled={loading}>
              Run AI Analysis
            </button>
          </div>
          {lastDecision && (
            <p>
              <strong>{String(lastDecision.action)}</strong> {String(lastDecision.symbol)}{' '}
              (confidence: {String(lastDecision.confidence ?? '—')})<br />
              <span style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
                {String(lastDecision.reasoning)}
              </span>
            </p>
          )}
          {selectedDecision && selectedDecision.parsedAction && selectedDecision.parsedAction !== 'HOLD' && (
            <button
              type="button"
              className="btn btn-success"
              onClick={handleExecuteAiDecision}
              disabled={manualOrderLoading}
            >
              Execute AI Trade
            </button>
          )}
        </div>

        <div className="card">
          <h3>Manual Order</h3>
          <div className="toolbar" style={{ flexWrap: 'wrap', alignItems: 'center', gap: '0.75rem' }}>
            <input
              value={manualSymbol}
              onChange={(e) => setManualSymbol(e.target.value)}
              placeholder="Symbol"
              style={{ maxWidth: 180 }}
            />
            <input
              value={manualQuantity}
              onChange={(e) => setManualQuantity(e.target.value)}
              placeholder="Quantity"
              style={{ maxWidth: 110 }}
            />
            <select value={manualOrderType} onChange={(e) => setManualOrderType(e.target.value as any)}>
              <option value="market">Market</option>
              <option value="limit">Limit</option>
              <option value="stop">Stop</option>
              <option value="stopLimit">Stop-Limit</option>
            </select>
            {(manualOrderType === 'limit' || manualOrderType === 'stopLimit') && (
              <input
                value={manualLimitPrice}
                onChange={(e) => setManualLimitPrice(e.target.value)}
                placeholder="Limit Price"
                style={{ maxWidth: 130 }}
              />
            )}
            {(manualOrderType === 'stop' || manualOrderType === 'stopLimit') && (
              <input
                value={manualStopPrice}
                onChange={(e) => setManualStopPrice(e.target.value)}
                placeholder="Stop Price"
                style={{ maxWidth: 130 }}
              />
            )}
          </div>
          <div className="toolbar" style={{ gap: '0.75rem', marginTop: '0.75rem' }}>
            <button type="button" className="btn btn-primary" onClick={() => handlePlaceManualOrder('BUY')} disabled={manualOrderLoading}>
              Buy
            </button>
            <button type="button" className="btn btn-danger" onClick={() => handlePlaceManualOrder('SELL')} disabled={manualOrderLoading}>
              Sell
            </button>
          </div>
          {manualStatus && <p style={{ marginTop: '0.75rem', color: 'var(--accent)' }}>{manualStatus}</p>}
        </div>

        <div className="card">
          <h3>Open Positions</h3>
          {positions.length === 0 ? (
            <p style={{ color: 'var(--muted)' }}>No open positions or data unavailable.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Symbol</th>
                  <th>Qty</th>
                  <th>Avg price</th>
                  <th>P&amp;L</th>
                </tr>
              </thead>
              <tbody>
                {(positions as any[]).map((p, i) => {
                  const ticker = p.instrument?.ticker ?? p.ticker ?? '—';
                  const qty = p.quantity ?? '—';
                  
                  const avgPrice = p.averagePricePaid ?? p.averagePrice ?? p.avgPrice;
                  const avgPriceStr = avgPrice !== undefined && avgPrice !== null
                    ? `${formatVal(avgPrice)} ${p.instrument?.currency ?? ''}`.trim()
                    : '—';

                  const pnl = p.walletImpact?.unrealizedProfitLoss ?? p.ppl ?? p.pnl;
                  const pnlNum = Number(pnl);
                  const pnlStr = pnl !== undefined && pnl !== null
                    ? `${formatVal(pnl)} ${p.walletImpact?.currency ?? ''}`.trim()
                    : '—';
                  const pnlColor = isNaN(pnlNum) || pnlNum === 0
                    ? 'inherit'
                    : pnlNum > 0
                      ? 'var(--success)'
                      : 'var(--danger)';

                  return (
                    <tr key={i}>
                      <td>{ticker}</td>
                      <td>{qty}</td>
                      <td>{avgPriceStr}</td>
                      <td style={{ color: pnlColor, fontWeight: '600' }}>{pnlStr}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          )}
        </div>
      </div>

      {/* AI Diagnostic Console Sidebar */}
      <div style={{
        width: '380px',
        background: 'var(--surface)',
        border: '1px solid var(--border)',
        borderRadius: '10px',
        padding: '1.25rem',
        display: 'flex',
        flexDirection: 'column',
        alignSelf: 'flex-start',
        position: 'sticky',
        top: '1.5rem',
        maxHeight: 'calc(100vh - 3rem)',
        boxShadow: '0 4px 20px rgba(0,0,0,0.2)'
      }}>
        <h3 style={{ margin: '0 0 1rem 0', color: 'var(--accent)', fontSize: '1.1rem', letterSpacing: '0.02em' }}>AI Diagnostic Console</h3>

        {/* History select */}
        <div style={{ marginBottom: '1.25rem' }}>
          <label style={{ fontSize: '0.7rem', color: 'var(--muted)', textTransform: 'uppercase', display: 'block', marginBottom: '0.5rem', fontWeight: 'bold' }}>
            Decision History
          </label>
          {decisions.length === 0 ? (
            <div style={{ padding: '0.75rem', border: '1px dashed var(--border)', borderRadius: '6px', textAlign: 'center', fontSize: '0.85rem', color: 'var(--muted)' }}>
              No decisions recorded yet.
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', maxHeight: '140px', overflowY: 'auto', border: '1px solid var(--border)', borderRadius: '6px', padding: '0.35rem', background: 'rgba(0,0,0,0.1)' }}>
              {decisions.map((d: any) => {
                const isSelected = selectedDecision?.id === d.id;
                return (
                  <div
                    key={d.id}
                    onClick={() => setSelectedDecision(d)}
                    style={{
                      padding: '0.5rem',
                      borderRadius: '4px',
                      background: isSelected ? 'rgba(59, 130, 246, 0.2)' : 'transparent',
                      cursor: 'pointer',
                      border: isSelected ? '1px solid var(--accent)' : '1px solid transparent',
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      fontSize: '0.8rem',
                      transition: 'all 0.2s ease'
                    }}
                  >
                    <div>
                      <strong>{d.symbol}</strong>
                      <span style={{
                        marginLeft: '0.5rem',
                        fontWeight: 'bold',
                        color: d.parsedAction === 'BUY' ? 'var(--success)' : d.parsedAction === 'SELL' ? 'var(--danger)' : 'var(--muted)'
                      }}>
                        {d.parsedAction ?? 'HOLD'}
                      </span>
                    </div>
                    <span style={{ fontSize: '0.7rem', color: 'var(--muted)' }}>
                      {d.timestamp ? new Date(d.timestamp).toLocaleTimeString() : ''}
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Selected Decision details */}
        {selectedDecision ? (
          <div style={{ flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem', fontSize: '0.8rem', borderBottom: '1px solid var(--border)', paddingBottom: '0.5rem' }}>
              <span>Confidence: <strong style={{ color: 'var(--accent)' }}>{selectedDecision.confidence ?? '—'}%</strong></span>
              <span style={{
                padding: '2px 6px',
                borderRadius: '4px',
                background: selectedDecision.executed ? 'rgba(34, 197, 94, 0.15)' : 'rgba(139, 156, 179, 0.15)',
                color: selectedDecision.executed ? 'var(--success)' : 'var(--muted)',
                fontSize: '0.7rem',
                fontWeight: 'bold'
              }}>
                {selectedDecision.executed ? 'EXECUTED' : 'SIMULATED'}
              </span>
            </div>

            {/* Tab selection buttons */}
            <div style={{ display: 'flex', border: '1px solid var(--border)', borderRadius: '6px', background: 'rgba(0,0,0,0.15)', padding: '2px', marginBottom: '0.75rem' }}>
              <button
                onClick={() => setActiveTab('response')}
                style={{
                  flex: 1,
                  padding: '0.4rem',
                  background: activeTab === 'response' ? 'var(--surface)' : 'transparent',
                  border: 'none',
                  borderRadius: '4px',
                  color: activeTab === 'response' ? 'var(--text)' : 'var(--muted)',
                  cursor: 'pointer',
                  fontSize: '0.75rem',
                  fontWeight: '600',
                  boxShadow: activeTab === 'response' ? '0 1px 3px rgba(0,0,0,0.15)' : 'none',
                  transition: 'all 0.2s'
                }}
              >
                AI Response
              </button>
              <button
                onClick={() => setActiveTab('prompt')}
                style={{
                  flex: 1,
                  padding: '0.4rem',
                  background: activeTab === 'prompt' ? 'var(--surface)' : 'transparent',
                  border: 'none',
                  borderRadius: '4px',
                  color: activeTab === 'prompt' ? 'var(--text)' : 'var(--muted)',
                  cursor: 'pointer',
                  fontSize: '0.75rem',
                  fontWeight: '600',
                  boxShadow: activeTab === 'prompt' ? '0 1px 3px rgba(0,0,0,0.15)' : 'none',
                  transition: 'all 0.2s'
                }}
              >
                AI Request (Prompt)
              </button>
            </div>

            {/* Scrollable monospace preview content */}
            <div style={{
              flex: 1,
              background: 'var(--bg)',
              border: '1px solid var(--border)',
              borderRadius: '6px',
              padding: '0.75rem',
              overflow: 'auto',
              fontFamily: 'Consolas, Monaco, monospace',
              fontSize: '0.75rem',
              whiteSpace: 'pre-wrap',
              lineHeight: '1.4',
              color: '#9ca3af'
            }}>
              {activeTab === 'prompt' ? selectedDecision.promptUsed : selectedDecision.llmResponse}
            </div>
          </div>
        ) : (
          <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', textAlign: 'center', color: 'var(--muted)', fontSize: '0.85rem', padding: '2rem', border: '1px dashed var(--border)', borderRadius: '6px' }}>
            No recent analyses available.
          </div>
        )}
      </div>
    </div>
  );
}
