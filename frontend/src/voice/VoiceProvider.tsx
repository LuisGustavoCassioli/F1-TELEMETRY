import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
} from 'react';
import { engineerApi } from '../services/engineerApi';
import { getWebSocketUrl } from '../config/network';
import { VoiceCommandResultDto } from '../types/telemetry';
import { VoiceEngineer, VoiceEngineerSnapshot } from './VoiceEngineer';
import { WebSpeechRecognizer } from './WebSpeechRecognizer';
import {
  clampVoiceSettings,
  DEFAULT_RULE_CONFIG,
  loadVoiceSettings,
  saveVoiceSettings,
} from './VoiceSettings';
import {
  EngineerEventDto,
  EngineerRuleConfigDto,
  VoiceHistoryEntry,
  VoiceSynthesisConfig,
} from './voiceTypes';

const MAX_HISTORY_ENTRIES = 200;

interface VoiceContextValue {
  snapshot: VoiceEngineerSnapshot;
  settings: VoiceSynthesisConfig;
  ruleConfig: EngineerRuleConfigDto;
  engineerWsConnected: boolean;
  history: VoiceHistoryEntry[];
  raceModeOpen: boolean;
  setRaceModeOpen: (open: boolean) => void;
  unlockAudio: (speakConfirmation?: boolean) => void;
  updateSettings: (partial: Partial<VoiceSynthesisConfig>) => Promise<void>;
  updateRuleConfig: (next: EngineerRuleConfigDto) => Promise<void>;
  toggleMute: () => void;
  testVoiceLocal: () => void;
  testBackendRadio: () => Promise<void>;
  cancelSpeech: () => void;
  clearHistory: () => Promise<void>;
  refreshVoices: () => void;
  speechSupported: boolean;
  speechListening: boolean;
  speechError: string | null;
  commandBusy: boolean;
  lastCommandResult: VoiceCommandResultDto | null;
  startPushToTalk: () => void;
  stopPushToTalk: () => void;
  sendVoiceCommand: (transcript: string) => Promise<VoiceCommandResultDto | null>;
}

const VoiceContext = createContext<VoiceContextValue | null>(null);

interface VoiceProviderProps {
  gameConnected?: boolean;
  children: React.ReactNode;
}

export const VoiceProvider: React.FC<VoiceProviderProps> = ({
  gameConnected = false,
  children,
}) => {
  const engineRef = useRef<VoiceEngineer | null>(null);
  if (!engineRef.current) {
    engineRef.current = new VoiceEngineer();
  }

  const recognizerRef = useRef<WebSpeechRecognizer | null>(null);
  if (!recognizerRef.current) {
    recognizerRef.current = new WebSpeechRecognizer();
  }

  const [settings, setSettings] = useState<VoiceSynthesisConfig>(() => loadVoiceSettings());
  const [ruleConfig, setRuleConfig] = useState<EngineerRuleConfigDto>(DEFAULT_RULE_CONFIG);
  const [snapshot, setSnapshot] = useState<VoiceEngineerSnapshot>(() =>
    engineRef.current!.getSnapshot()
  );
  const [engineerWsConnected, setEngineerWsConnected] = useState(false);
  const [history, setHistory] = useState<VoiceHistoryEntry[]>([]);
  const [raceModeOpen, setRaceModeOpen] = useState(false);

  const [speechSupported] = useState<boolean>(() => recognizerRef.current!.isSupported());
  const [speechListening, setSpeechListening] = useState(false);
  const [speechError, setSpeechError] = useState<string | null>(null);
  const [commandBusy, setCommandBusy] = useState(false);
  const [lastCommandResult, setLastCommandResult] = useState<VoiceCommandResultDto | null>(null);

  const wsRef = useRef<WebSocket | null>(null);
  const reconnectTimerRef = useRef<number | null>(null);
  const prevGameConnectedRef = useRef<boolean>(gameConnected);

  useEffect(() => {
    if (prevGameConnectedRef.current && !gameConnected) {
      engineRef.current?.onGameDisconnected();
    }
    prevGameConnectedRef.current = gameConnected;
  }, [gameConnected]);

  useEffect(() => {
    const engine = engineRef.current!;
    engine.updateConfig(settings);
    saveVoiceSettings(settings);
  }, [settings]);

  useEffect(() => {
    const engine = engineRef.current!;
    const unsubState = engine.subscribeState((nextSnap) => {
      setSnapshot(nextSnap);
    });

    const unsubOutcome = engine.subscribeOutcome((msg, outcome) => {
      setHistory((prev) =>
        prev.map((entry) => (entry.id === msg.id ? { ...entry, status: outcome } : entry))
      );
    });

    return () => {
      unsubState();
      unsubOutcome();
    };
  }, []);

  useEffect(() => {
    engineerApi
      .getConfig()
      .then((cfg) => setRuleConfig(cfg))
      .catch(() => {});

    engineerApi
      .getEvents()
      .then((events) => {
        const mapped: VoiceHistoryEntry[] = events.slice(0, MAX_HISTORY_ENTRIES).map((ev) => ({
          id: ev.id,
          eventKey: ev.eventKey,
          category: ev.category,
          priority: ev.priority,
          message: ev.message,
          timestamp: ev.timestamp,
          status: 'SPOKEN',
          triggerCondition: ev.triggerCondition,
        }));
        setHistory(mapped);
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    let unmounted = false;

    const connect = () => {
      if (unmounted) return;
      try {
        const ws = new WebSocket(getWebSocketUrl('/ws/engineer'));
        wsRef.current = ws;

        ws.onopen = () => {
          if (!unmounted) setEngineerWsConnected(true);
        };

        ws.onmessage = (event) => {
          try {
            const incoming: EngineerEventDto = JSON.parse(event.data);
            const result = engineRef.current!.enqueueEvent(incoming);
            const entry: VoiceHistoryEntry = {
              id: incoming.id,
              eventKey: incoming.eventKey,
              category: incoming.category,
              priority: incoming.priority,
              message: incoming.message,
              timestamp: incoming.timestamp,
              status: result === 'QUEUED' ? 'QUEUED' : 'SUPPRESSED',
              triggerCondition: incoming.triggerCondition,
            };
            setHistory((prev) => [entry, ...prev].slice(0, MAX_HISTORY_ENTRIES));
          } catch {
            // Ignore malformed JSON
          }
        };

        ws.onclose = () => {
          if (!unmounted) {
            setEngineerWsConnected(false);
            engineRef.current?.cancelPendingQueueOnly();
            reconnectTimerRef.current = window.setTimeout(connect, 2500);
          }
        };

        ws.onerror = () => {
          ws.close();
        };
      } catch {
        if (!unmounted) {
          setEngineerWsConnected(false);
          reconnectTimerRef.current = window.setTimeout(connect, 2500);
        }
      }
    };

    connect();

    return () => {
      unmounted = true;
      if (reconnectTimerRef.current) clearTimeout(reconnectTimerRef.current);
      if (wsRef.current) wsRef.current.close();
    };
  }, []);

  useEffect(() => {
    const engine = engineRef.current!;
    const recognizer = recognizerRef.current!;
    return () => {
      recognizer.stop();
      engine.destroy();
    };
  }, []);

  const unlockAudio = useCallback((speakConfirmation = true) => {
    engineRef.current!.unlockAudio(speakConfirmation);
  }, []);

  const updateSettings = useCallback(
    async (partial: Partial<VoiceSynthesisConfig>) => {
      const next = clampVoiceSettings({ ...settings, ...partial });
      setSettings(next);

      const syncedRule: EngineerRuleConfigDto = {
        ...ruleConfig,
        enabled: next.enabled,
        communicationProfile: next.muted ? 'SILENT' : next.profile,
        fastLapQuietMode: next.fastLapQuietMode,
        defaultCooldownSeconds: next.cooldownSeconds,
        enabledCategories: next.enabledCategories,
      };
      setRuleConfig(syncedRule);
      try {
        await engineerApi.updateConfig(syncedRule);
      } catch {
        // Local voice settings still apply even if backend is temporarily unreachable
      }
    },
    [ruleConfig, settings]
  );

  const updateRuleConfig = useCallback(async (next: EngineerRuleConfigDto) => {
    const saved = await engineerApi.updateConfig(next);
    setRuleConfig(saved);
    setSettings((prev) =>
      clampVoiceSettings({
        ...prev,
        enabled: saved.enabled,
        profile: saved.communicationProfile,
        fastLapQuietMode: saved.fastLapQuietMode,
        cooldownSeconds: saved.defaultCooldownSeconds,
        enabledCategories: saved.enabledCategories,
      })
    );
  }, []);

  const toggleMute = useCallback(() => {
    const nextMuted = !settings.muted;
    const next = clampVoiceSettings({ ...settings, muted: nextMuted });
    setSettings(next);
    if (!nextMuted && !engineRef.current!.getSnapshot().audioUnlocked) {
      engineRef.current!.unlockAudio(false);
    }
  }, [settings]);

  const testVoiceLocal = useCallback(() => {
    engineRef.current!.speakTestMessage();
  }, []);

  const testBackendRadio = useCallback(async () => {
    engineRef.current!.unlockAudio(false);
    try {
      await engineerApi.triggerTestEvent();
    } catch {
      engineRef.current!.speakTestMessage();
    }
  }, []);

  const cancelSpeech = useCallback(() => {
    engineRef.current!.cancelAll();
  }, []);

  const clearHistory = useCallback(async () => {
    setHistory([]);
    try {
      await engineerApi.clearEvents();
    } catch {
      // Ignore if backend is offline
    }
  }, []);

  const refreshVoices = useCallback(() => {
    engineRef.current!.refreshVoices();
  }, []);

  const sendVoiceCommand = useCallback(async (transcript: string): Promise<VoiceCommandResultDto | null> => {
    engineRef.current!.unlockAudio(false);
    setSpeechError(null);
    setCommandBusy(true);
    try {
      const result = await engineerApi.sendVoiceCommand(transcript);
      setLastCommandResult(result);
      return result;
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Erro ao enviar comando ao engenheiro.';
      setSpeechError(message);
      return null;
    } finally {
      setCommandBusy(false);
    }
  }, []);

  const startPushToTalk = useCallback(() => {
    engineRef.current!.unlockAudio(false);
    setSpeechError(null);
    recognizerRef.current!.start(
      (transcript) => {
        void sendVoiceCommand(transcript);
      },
      (listening) => setSpeechListening(listening),
      (errorMsg) => setSpeechError(errorMsg)
    );
  }, [sendVoiceCommand]);

  const stopPushToTalk = useCallback(() => {
    recognizerRef.current!.stop();
    setSpeechListening(false);
  }, []);

  return (
    <VoiceContext.Provider
      value={{
        snapshot,
        settings,
        ruleConfig,
        engineerWsConnected,
        history,
        raceModeOpen,
        setRaceModeOpen,
        unlockAudio,
        updateSettings,
        updateRuleConfig,
        toggleMute,
        testVoiceLocal,
        testBackendRadio,
        cancelSpeech,
        clearHistory,
        refreshVoices,
        speechSupported,
        speechListening,
        speechError,
        commandBusy,
        lastCommandResult,
        startPushToTalk,
        stopPushToTalk,
        sendVoiceCommand,
      }}
    >
      {children}
    </VoiceContext.Provider>
  );
};

export function useVoiceEngineer(): VoiceContextValue {
  const ctx = useContext(VoiceContext);
  if (!ctx) {
    throw new Error('useVoiceEngineer must be used inside a VoiceProvider');
  }
  return ctx;
}
