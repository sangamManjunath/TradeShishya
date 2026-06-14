import { useEffect, useState } from 'react';
import { historyApi } from '../api/client';

interface Trade {
  [key: string]: any;
}

export default function TradeHistoryPage() {
  const [trades, setTrades] = useState<Trade[]>([]);

  useEffect(() => {
    historyApi.orders()
      .then((res) => {
        const payload = res.data;
        if (Array.isArray(payload)) {
          setTrades(payload as any[]);
        } else if (payload && Array.isArray((payload as any).orders)) {
          setTrades((payload as any).orders);
        } else {
          setTrades([]);
        }
      })
      .catch(() => setTrades([]));
  }, []);

  return (
    <div>
      <h2>Trade History</h2>
      <div className="card">
        {trades.length === 0 ? (
          <p style={{ color: 'var(--muted)' }}>No trade history data available yet.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Time</th>
                <th>Symbol</th>
                <th>Action</th>
                <th>Qty</th>
                <th>Price</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {trades.map((t, index) => {
                const time = t.timestamp || t.createdAt || t.createdAtTimestamp || t.orderDate;
                const symbol = t.symbol || t.instrument?.ticker || t.instrument?.symbol || t.item?.symbol || '—';
                const action = t.action || t.side || t.orderType || '—';
                const quantity = t.quantity ?? t.amount ?? '—';
                const price = t.price ?? t.executionPrice ?? t.averagePrice ?? '—';
                const status = t.status || t.state || '—';

                return (
                  <tr key={t.id ?? index}>
                    <td>{time ? new Date(time).toLocaleString() : '—'}</td>
                    <td>{symbol}</td>
                    <td>{String(action)}</td>
                    <td>{String(quantity)}</td>
                    <td>{String(price)}</td>
                    <td>{String(status)}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
