import { ReceiverStatusDto, TelemetrySessionEntity, UdpConfigDto } from '../types/telemetry';
import { getApiUrl } from '../config/network';

const API_BASE = getApiUrl('/api/telemetry');

export const telemetryApi = {
  async getStatus(): Promise<ReceiverStatusDto> {
    const res = await fetch(`${API_BASE}/status`);
    if (!res.ok) throw new Error('Falha ao obter status do receptor UDP');
    return res.json();
  },

  async getConfig(): Promise<UdpConfigDto> {
    const res = await fetch(`${API_BASE}/config`);
    if (!res.ok) throw new Error('Falha ao obter configuração UDP');
    return res.json();
  },

  async updateConfig(config: Omit<UdpConfigDto, 'detectedLocalIps'>): Promise<UdpConfigDto> {
    const res = await fetch(`${API_BASE}/config`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        ...config,
        detectedLocalIps: [],
      }),
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({ message: 'Erro ao atualizar configuração UDP' }));
      throw new Error(err.message || 'Erro ao atualizar configuração UDP');
    }
    return res.json();
  },

  async startReceiver(): Promise<ReceiverStatusDto> {
    const res = await fetch(`${API_BASE}/receiver/start`, { method: 'POST' });
    if (!res.ok) throw new Error('Falha ao iniciar receptor UDP');
    return res.json();
  },

  async stopReceiver(): Promise<ReceiverStatusDto> {
    const res = await fetch(`${API_BASE}/receiver/stop`, { method: 'POST' });
    if (!res.ok) throw new Error('Falha ao parar receptor UDP');
    return res.json();
  },

  async resetStats(): Promise<ReceiverStatusDto> {
    const res = await fetch(`${API_BASE}/receiver/reset-stats`, { method: 'POST' });
    if (!res.ok) throw new Error('Falha ao zerar contadores de pacotes');
    return res.json();
  },

  async getSessions(): Promise<TelemetrySessionEntity[]> {
    const res = await fetch(`${API_BASE}/sessions`);
    if (!res.ok) throw new Error('Falha ao carregar histórico de sessões');
    return res.json();
  },
};
