import {
  EngineerCommunicationProfile,
  EngineerEventCategory,
  EngineerEventPriority,
} from './voiceTypes';

export const PRIORITY_WEIGHTS: Record<EngineerEventPriority, number> = {
  CRITICAL: 4,
  HIGH: 3,
  MEDIUM: 2,
  LOW: 1,
};

export const PRIORITY_LABELS_PT: Record<EngineerEventPriority, string> = {
  CRITICAL: 'CRÍTICA',
  HIGH: 'ALTA',
  MEDIUM: 'MÉDIA',
  LOW: 'BAIXA',
};

export const CATEGORY_LABELS_PT: Record<EngineerEventCategory, string> = {
  LAPS: 'Voltas e Setores',
  TELEMETRY: 'Telemetria e Condução',
  TYRES: 'Pneus',
  ENGINE: 'Motor e Componentes',
  SESSION: 'Sessão',
  SAFETY: 'Segurança e Bandeiras',
};

export const PROFILE_LABELS_PT: Record<EngineerCommunicationProfile, string> = {
  RACE_MODE: 'Race Mode (Corrida Profissional)',
  FULL: 'Comunicação Completa',
  REDUCED: 'Comunicação Reduzida',
  ALERTS_ONLY: 'Apenas Alertas Importantes',
  SILENT: 'Silencioso',
};

export const VOICE_TEST_MESSAGES = {
  radioCheck: 'Teste de rádio confirmado. Engenheiro de pista conectado e pronto para a sessão.',
  voiceActivated: 'Rádio do engenheiro ativado. Aguardando telemetria.',
  noPtBrWarning:
    'Nenhuma voz em português brasileiro foi detectada neste navegador. Selecione manualmente outra voz instalada ou instale o pacote de voz pt-BR no Windows.',
  unsupportedBrowser:
    'Este navegador não oferece suporte à Web Speech API (window.speechSynthesis). Utilize Microsoft Edge ou Google Chrome no Windows 11.',
};
