import React, { useState } from 'react';
import {
  AlertTriangle,
  Headphones,
  History,
  Maximize2,
  Mic,
  MicOff,
  Play,
  Volume2,
  VolumeX,
  Zap,
} from 'lucide-react';
import { useVoiceEngineer } from '../voice/VoiceProvider';
import { PRIORITY_LABELS_PT, VOICE_TEST_MESSAGES } from '../voice/voiceMessages';
import { QUICK_VOICE_COMMANDS } from '../voice/WebSpeechRecognizer';
import { NavigationTab } from '../types/telemetry';
import { formatIsoTime } from '../utils/formatters';

interface VoiceEngineerPanelProps {
  onNavigate: (tab: NavigationTab) => void;
}

export const VoiceEngineerPanel: React.FC<VoiceEngineerPanelProps> = ({ onNavigate }) => {
  const {
    snapshot,
    settings,
    engineerWsConnected,
    history,
    unlockAudio,
    toggleMute,
    testBackendRadio,
    setRaceModeOpen,
    speechSupported,
    speechListening,
    speechError,
    commandBusy,
    lastCommandResult,
    startPushToTalk,
    stopPushToTalk,
    sendVoiceCommand,
  } = useVoiceEngineer();

  const [showQuickCommands, setShowQuickCommands] = useState(false);

  const lastMessage = history[0] ?? null;

  const stateBadge = () => {
    if (!snapshot.supported) {
      return { text: 'SEM SUPORTE WEB SPEECH', cls: 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red' };
    }
    if (!snapshot.audioUnlocked) {
      return { text: 'CLIQUE PARA ATIVAR ÁUDIO', cls: 'bg-telemetry-amber/20 border-telemetry-amber text-telemetry-amber' };
    }
    if (!settings.enabled || settings.muted || settings.profile === 'SILENT') {
      return { text: 'SILENCIADO', cls: 'bg-telemetry-panelAlt border-telemetry-border text-telemetry-muted' };
    }
    if (speechListening) {
      return { text: 'OUVINDO PILOTO...', cls: 'bg-telemetry-red/25 border-telemetry-red text-white font-bold animate-pulse' };
    }
    if (snapshot.state === 'SPEAKING') {
      return { text: 'TRANSMITINDO RÁDIO', cls: 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald font-bold' };
    }
    if (snapshot.state === 'ERROR') {
      return { text: 'ERRO NA SÍNTESE', cls: 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red' };
    }
    return { text: 'ATIVO EM ESCUTA', cls: 'bg-telemetry-emerald/15 border-telemetry-emerald/50 text-telemetry-emerald' };
  };

  const badge = stateBadge();

  return (
    <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-telemetry-border pb-3">
        <div className="flex items-center gap-2.5">
          <Headphones className="w-5 h-5 text-telemetry-red" />
          <div>
            <span className="text-xs font-mono uppercase tracking-wider text-white font-bold block">
              VOICE ENGINEER // RÁDIO DE PISTA (PT-BR)
            </span>
            <span className="text-[11px] font-mono text-telemetry-muted">
              WS Rádio: {engineerWsConnected ? 'CONECTADO' : 'RECONECTANDO'} | Voz:{' '}
              {snapshot.activeVoiceName ?? 'Nenhuma voz detectada'}
            </span>
          </div>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          <span className={`px-2.5 py-1 border text-[11px] font-mono uppercase ${badge.cls}`}>
            {badge.text}
          </span>
          <button
            onClick={() => setShowQuickCommands((v) => !v)}
            className={`px-3 py-1.5 border text-xs font-mono uppercase flex items-center gap-1.5 transition-colors ${
              showQuickCommands
                ? 'bg-telemetry-red border-telemetry-red text-white font-bold'
                : 'bg-telemetry-panelAlt border-telemetry-border hover:border-telemetry-red text-white'
            }`}
          >
            <Zap className="w-3.5 h-3.5" />
            COMANDOS ({QUICK_VOICE_COMMANDS.length})
          </button>
          <button
            onClick={() => setRaceModeOpen(true)}
            className="px-3 py-1.5 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-red text-xs font-mono uppercase text-white flex items-center gap-1.5 transition-colors"
            title="Abrir Modo Corrida Simplificado de Alto Contraste"
          >
            <Maximize2 className="w-3.5 h-3.5 text-telemetry-red" />
            MODO CORRIDA
          </button>
        </div>
      </div>

      {/* Browser / Voice warnings */}
      {!snapshot.supported && (
        <div className="p-3 bg-telemetry-red/15 border border-telemetry-red text-xs font-mono text-white flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 text-telemetry-red shrink-0" />
          <span>{VOICE_TEST_MESSAGES.unsupportedBrowser}</span>
        </div>
      )}

      {speechError && (
        <div className="p-2.5 bg-telemetry-amber/15 border border-telemetry-amber text-xs font-mono text-telemetry-amber flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          <span>{speechError}</span>
        </div>
      )}

      {snapshot.supported && !snapshot.hasPtBrVoice && (
        <div className="p-3 bg-telemetry-amber/15 border border-telemetry-amber/60 text-xs font-mono text-telemetry-amber flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <AlertTriangle className="w-4 h-4 shrink-0" />
            <span>{VOICE_TEST_MESSAGES.noPtBrWarning}</span>
          </div>
          <button
            onClick={() => onNavigate('settings')}
            className="px-2.5 py-1 bg-telemetry-bg border border-telemetry-amber text-white shrink-0 hover:bg-telemetry-amber hover:text-black"
          >
            SELECIONAR VOZ
          </button>
        </div>
      )}

      {/* Telemetry Radio Readouts */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 font-mono">
        <div className="lg:col-span-5 bg-telemetry-bg border border-telemetry-border p-3.5">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>ÚLTIMA COMUNICAÇÃO</span>
            <span>{lastMessage ? formatIsoTime(lastMessage.timestamp) : '---'}</span>
          </div>
          {lastMessage ? (
            <div>
              <div className="text-xs text-white font-semibold leading-snug">
                &ldquo;{lastMessage.message}&rdquo;
              </div>
              <div className="text-[10px] text-telemetry-muted mt-1.5 flex items-center gap-2">
                <span className="text-telemetry-red font-bold">
                  {PRIORITY_LABELS_PT[lastMessage.priority]}
                </span>
                <span>•</span>
                <span>{lastMessage.category}</span>
              </div>
            </div>
          ) : (
            <div className="text-xs text-telemetry-muted">
              Nenhuma comunicação emitida nesta sessão.
            </div>
          )}
        </div>

        <div className="lg:col-span-4 bg-telemetry-bg border border-telemetry-border p-3.5">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>PRÓXIMA NA FILA ({snapshot.queueSize})</span>
            <span>SÍNTESE: {snapshot.state}</span>
          </div>
          {snapshot.currentSpeaking ? (
            <div className="text-xs text-telemetry-emerald font-semibold">
              Falando agora: &ldquo;{snapshot.currentSpeaking.message}&rdquo;
            </div>
          ) : snapshot.nextInQueue ? (
            <div className="text-xs text-white">
              &ldquo;{snapshot.nextInQueue.message}&rdquo;
            </div>
          ) : lastCommandResult ? (
            <div className="text-xs text-telemetry-muted">
              Último comando ({lastCommandResult.intent}): &ldquo;{lastCommandResult.transcript}&rdquo;
            </div>
          ) : (
            <div className="text-xs text-telemetry-muted">Fila de áudio vazia.</div>
          )}
        </div>

        {/* Large accessible pilot controls */}
        <div className="lg:col-span-3 flex flex-col gap-2 justify-center">
          {/* Push-to-Talk button */}
          <button
            onClick={speechListening ? stopPushToTalk : startPushToTalk}
            disabled={!speechSupported || commandBusy}
            className={`w-full py-2.5 px-3 text-xs font-mono uppercase font-extrabold flex items-center justify-center gap-2 border transition-colors disabled:opacity-40 ${
              speechListening
                ? 'bg-telemetry-red border-white text-white animate-pulse'
                : 'bg-telemetry-panelAlt border-telemetry-emerald text-telemetry-emerald hover:bg-telemetry-emerald hover:text-black'
            }`}
            title={
              speechSupported
                ? 'Falar comando em português com o engenheiro'
                : 'Microfone Web Speech indisponível neste navegador — use Comandos Rápidos'
            }
          >
            {speechListening ? (
              <>
                <MicOff className="w-4 h-4" /> PARAR MICROFONE
              </>
            ) : (
              <>
                <Mic className="w-4 h-4" /> FALAR COM ENGENHEIRO
              </>
            )}
          </button>

          {!snapshot.audioUnlocked && snapshot.supported ? (
            <button
              onClick={() => unlockAudio(true)}
              className="w-full py-2.5 px-4 bg-telemetry-emerald hover:bg-emerald-400 text-black text-xs font-mono uppercase font-extrabold flex items-center justify-center gap-2 transition-colors"
            >
              <Play className="w-4 h-4" />
              ATIVAR VOZ DO ENGENHEIRO
            </button>
          ) : (
            <button
              onClick={toggleMute}
              disabled={!snapshot.supported}
              className={`w-full py-2.5 px-4 text-xs font-mono uppercase font-extrabold flex items-center justify-center gap-2 border transition-colors ${
                settings.muted || settings.profile === 'SILENT'
                  ? 'bg-telemetry-bg border-telemetry-red text-telemetry-red hover:bg-telemetry-red hover:text-white'
                  : 'bg-telemetry-red hover:bg-telemetry-redDark border-telemetry-red text-white'
              }`}
            >
              {settings.muted ? (
                <>
                  <VolumeX className="w-4 h-4" /> REATIVAR RÁDIO
                </>
              ) : (
                <>
                  <Volume2 className="w-4 h-4" /> SILENCIAR RÁDIO
                </>
              )}
            </button>
          )}

          <div className="grid grid-cols-2 gap-2">
            <button
              onClick={testBackendRadio}
              disabled={!snapshot.supported}
              className="py-2 px-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-red text-[11px] font-mono uppercase text-white flex items-center justify-center gap-1.5 transition-colors disabled:opacity-40"
            >
              <Volume2 className="w-3.5 h-3.5 text-telemetry-red" />
              TESTAR VOZ
            </button>
            <button
              onClick={() => onNavigate('voice-history')}
              className="py-2 px-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-white text-[11px] font-mono uppercase text-telemetry-muted hover:text-white flex items-center justify-center gap-1.5 transition-colors"
            >
              <History className="w-3.5 h-3.5" />
              HISTÓRICO
            </button>
          </div>
        </div>
      </div>

      {/* Expandable 12 Quick Voice Commands */}
      {showQuickCommands && (
        <div className="pt-3 border-t border-telemetry-border space-y-2">
          <div className="text-[10px] font-mono uppercase text-telemetry-muted">
            COMANDOS RÁPIDOS DO PILOTO (1 CLIQUE — RESPOSTA FALADA + LOG)
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2">
            {QUICK_VOICE_COMMANDS.map((cmd) => (
              <button
                key={cmd.label}
                disabled={commandBusy}
                onClick={() => void sendVoiceCommand(cmd.transcript)}
                className="px-2.5 py-2 bg-telemetry-bg border border-telemetry-border hover:border-telemetry-emerald text-[11px] font-mono text-white text-left transition-colors disabled:opacity-40"
              >
                {cmd.label}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
