import { useEffect } from 'react';
import { useAppStore } from '../store/appStore';

export function useWebSocket() {
  const setWsConnected = useAppStore((s) => s.setWsConnected);

  useEffect(() => {
    let client: { deactivate: () => void } | null = null;
    let cancelled = false;

    (async () => {
      try {
        const [{ Client }, { default: SockJS }] = await Promise.all([
          import('@stomp/stompjs'),
          import('sockjs-client'),
        ]);
        if (cancelled) return;

        const wsUrl = import.meta.env.DEV
          ? `${window.location.protocol}//${window.location.host}/ws`
          : `${window.location.protocol === 'https:' ? 'https' : 'http'}://${window.location.hostname}:8081/ws`;

        client = new Client({
          webSocketFactory: () => new SockJS(wsUrl) as WebSocket,
          reconnectDelay: 5000,
          onConnect: () => setWsConnected(true),
          onDisconnect: () => setWsConnected(false),
          onStompError: () => setWsConnected(false),
        });
        client.activate();
      } catch (err) {
        console.warn('WebSocket unavailable:', err);
        setWsConnected(false);
      }
    })();

    return () => {
      cancelled = true;
      client?.deactivate();
      setWsConnected(false);
    };
  }, [setWsConnected]);
}
