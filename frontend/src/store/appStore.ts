import { create } from 'zustand';

interface AppState {
  configured: boolean;
  mode: string;
  wsConnected: boolean;
  autoTrading: boolean;
  setConfigured: (v: boolean, mode?: string) => void;
  setWsConnected: (v: boolean) => void;
  setAutoTrading: (v: boolean) => void;
}

export const useAppStore = create<AppState>((set) => ({
  configured: false,
  mode: 'demo',
  wsConnected: false,
  autoTrading: false,
  setConfigured: (configured, mode) => set({ configured, mode: mode ?? 'demo' }),
  setWsConnected: (wsConnected) => set({ wsConnected }),
  setAutoTrading: (autoTrading) => set({ autoTrading }),
}));
