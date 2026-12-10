import { EngineerEventDto, EngineerRuleConfigDto } from '../voice/voiceTypes';
import { VoiceCommandResultDto } from '../types/telemetry';
import { getApiUrl } from '../config/network';

const API_BASE = getApiUrl('/api/engineer');

export const engineerApi = {
  async getConfig(): Promise<EngineerRuleConfigDto> {
    const res = await fetch(`${API_BASE}/config`);
    if (!res.ok) throw new Error('Falha ao obter configuração do Voice Engineer');
    return res.json();
  },

  async updateConfig(config: EngineerRuleConfigDto): Promise<EngineerRuleConfigDto> {
    const res = await fetch(`${API_BASE}/config`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(config),
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({ message: 'Erro ao salvar configuração do Voice Engineer' }));
      throw new Error(err.message || 'Erro ao salvar configuração do Voice Engineer');
    }
    return res.json();
  },

  async getEvents(): Promise<EngineerEventDto[]> {
    const res = await fetch(`${API_BASE}/events`);
    if (!res.ok) throw new Error('Falha ao obter histórico de comunicações');
    return res.json();
  },

  async clearEvents(): Promise<void> {
    const res = await fetch(`${API_BASE}/events`, { method: 'DELETE' });
    if (!res.ok) throw new Error('Falha ao limpar histórico de comunicações');
  },

  async triggerTestEvent(): Promise<EngineerEventDto> {
    const res = await fetch(`${API_BASE}/test-event`, { method: 'POST' });
    if (!res.ok) throw new Error('Falha ao disparar teste de rádio no backend');
    return res.json();
  },

  async sendVoiceCommand(transcript: string): Promise<VoiceCommandResultDto> {
    const res = await fetch(`${API_BASE}/command`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ transcript }),
    });
    if (!res.ok) throw new Error('Falha ao processar comando de voz no backend');
    return res.json();
  },
};
