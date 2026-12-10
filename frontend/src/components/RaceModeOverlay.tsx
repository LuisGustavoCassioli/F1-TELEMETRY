import React from 'react';
import { Headphones, Play, Volume2, VolumeX, X } from 'lucide-react';
import { ReceiverStatusDto } from '../types/telemetry';
import { useVoiceEngineer } from '../voice/VoiceProvider';
import { PROFILE_LABELS_PT } from '../voice/voiceMessages';
import { formatDeltaMs, formatGear, formatLapTimeMs } from '../utils/formatters';

interface RaceModeOverlayProps {
  status: ReceiverStatusDto | null;
}

/**
 * High-contrast, simplified Race Mode HUD optimized for both desktop monitors
 * and mobile phones (portrait & landscape steering-wheel mount).
 */
export const RaceModeOverlay: React.FC<RaceModeOverlayProps> = ({ status }) => {
  const {
    raceModeOpen,
    setRaceModeOpen,
    snapshot,
    settings,
    history,
    unlockAudio,
    toggleMute,
    testBackendRadio,
  } = useVoiceEngineer();

  if (!raceModeOpen) {
    return null;
  }

  const pt = status?.playerTelemetry ?? null;
  const lap = status?.playerLapData ?? null;
  const lastMsg = history[0] ?? null;
  const throttlePct = pt ? Math.round(pt.throttle * 100) : 0;
  const brakePct = pt ? Math.round(pt.brake * 100) : 0;

  return (
    <div className="fixed inset-0 z-50 bg-black text-white flex flex-col justify-between p-4 sm:p-6 md:p-10 pt-safe pb-safe font-mono overflow-y-auto">
      {/* Top Bar */}
      <div className="flex items-center justify-between border-b-2 border-telemetry-border pb-3 gap-3 shrink-0">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-3 h-8 sm:h-10 bg-telemetry-red shrink-0" />
          <div className="min-w-0">
            <div className="text-[10px] sm:text-xs text-telemetry-red font-bold uppercase tracking-widest truncate">
              RACE MODE HUD // {PROFILE_LABELS_PT[settings.profile]}
            </div>
            <div className="text-base sm:text-2xl font-extrabold uppercase truncate">
              {status?.currentSession?.trackName ?? 'AGUARDANDO TELEMETRIA F1 25'}
            </div>
          </div>
        </div>

        <button
          onClick={() => setRaceModeOpen(false)}
          className="px-3 py-2 sm:px-5 sm:py-3 bg-telemetry-panel border-2 border-white text-white hover:bg-white hover:text-black text-xs sm:text-base font-bold uppercase flex items-center gap-1.5 shrink-0"
        >
          <X className="w-4 h-4 sm:w-5 sm:h-5" />
          <span>SAIR</span>
        </button>
      </div>

      {/* RPM Rev Bar */}
      <div className="my-3 shrink-0">
        <div className="w-full h-3 sm:h-4 bg-telemetry-panel border border-telemetry-border overflow-hidden">
          <div
            className="h-full bg-telemetry-red transition-all duration-75"
            style={{ width: `${pt ? Math.min(100, pt.revLightsPercent) : 0}%` }}
          />
        </div>
      </div>

      {/* Primary Giant Telemetry Readouts */}
      <div className="grid grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-6 my-2 sm:my-4 flex-1 items-center">
        <div className="bg-telemetry-panel border-2 border-telemetry-border p-4 sm:p-8 text-center">
          <div className="text-[10px] sm:text-sm text-telemetry-muted uppercase tracking-widest">
            VELOCIDADE
          </div>
          <div className="text-5xl sm:text-8xl font-black text-white mt-1 sm:mt-2">
            {pt ? pt.speedKmh : '---'}
          </div>
          <div className="text-xs sm:text-lg text-telemetry-muted mt-1">KM/H</div>
        </div>

        <div className="bg-telemetry-panel border-2 border-telemetry-red p-4 sm:p-8 text-center">
          <div className="text-[10px] sm:text-sm text-telemetry-muted uppercase tracking-widest">
            MARCHA
          </div>
          <div className="text-6xl sm:text-9xl font-black text-telemetry-red mt-0.5 sm:mt-1">
            {pt ? formatGear(pt.gear) : '-'}
          </div>
          <div className="text-xs sm:text-lg text-white mt-1">
            {pt ? `${pt.engineRpm.toLocaleString('pt-BR')} RPM` : '--- RPM'}
          </div>
        </div>

        <div className="col-span-2 lg:col-span-1 bg-telemetry-panel border-2 border-telemetry-border p-4 sm:p-8 grid grid-cols-2 lg:grid-cols-1 gap-4 sm:gap-6">
          <div>
            <div className="text-[10px] sm:text-sm text-telemetry-muted uppercase">VOLTA ATUAL</div>
            <div className="text-2xl sm:text-4xl font-black text-white mt-1">
              {formatLapTimeMs(lap?.currentLapTimeInMs)}
            </div>
          </div>
          <div className="lg:border-t lg:border-telemetry-border lg:pt-4">
            <div className="text-[10px] sm:text-sm text-telemetry-muted uppercase">DELTA REF.</div>
            <div
              className={`text-2xl sm:text-4xl font-black mt-1 ${
                status?.deltaToBestLapMs == null
                  ? 'text-telemetry-muted'
                  : status.deltaToBestLapMs <= 0
                  ? 'text-telemetry-emerald'
                  : 'text-telemetry-red'
              }`}
            >
              {formatDeltaMs(status?.deltaToBestLapMs)}
            </div>
          </div>

          {/* Compact Pedal Bars inside HUD */}
          <div className="col-span-2 lg:col-span-1 space-y-2 pt-2 border-t border-telemetry-border">
            <div className="h-2.5 bg-black border border-telemetry-border">
              <div
                className="h-full bg-telemetry-emerald transition-all duration-75"
                style={{ width: `${throttlePct}%` }}
              />
            </div>
            <div className="h-2.5 bg-black border border-telemetry-border">
              <div
                className="h-full bg-telemetry-red transition-all duration-75"
                style={{ width: `${brakePct}%` }}
              />
            </div>
          </div>
        </div>
      </div>

      {/* Radio Status + Huge Accessible Controls */}
      <div className="bg-telemetry-panel border-2 border-telemetry-border p-4 sm:p-6 flex flex-col lg:flex-row items-stretch lg:items-center justify-between gap-4 sm:gap-6 shrink-0">
        <div className="flex items-start gap-3 flex-1">
          <Headphones
            className={`w-7 h-7 sm:w-10 sm:h-10 shrink-0 ${
              snapshot.state === 'SPEAKING'
                ? 'text-telemetry-emerald animate-pulse'
                : 'text-telemetry-red'
            }`}
          />
          <div className="min-w-0">
            <div className="text-[10px] sm:text-xs text-telemetry-muted uppercase">
              RÁDIO DO ENGENHEIRO ({snapshot.state})
            </div>
            <div className="text-sm sm:text-xl md:text-2xl font-bold text-white mt-0.5 leading-snug">
              {snapshot.currentSpeaking
                ? snapshot.currentSpeaking.message
                : lastMsg
                ? lastMsg.message
                : 'Aguardando eventos da telemetria em pista.'}
            </div>
          </div>
        </div>

        <div className="grid grid-cols-2 lg:flex gap-3 shrink-0">
          {!snapshot.audioUnlocked && snapshot.supported ? (
            <button
              onClick={() => unlockAudio(true)}
              className="px-4 py-4 sm:px-8 sm:py-5 bg-telemetry-emerald text-black text-xs sm:text-lg font-black uppercase flex items-center justify-center gap-2"
            >
              <Play className="w-5 h-5" />
              ATIVAR VOZ
            </button>
          ) : (
            <button
              onClick={toggleMute}
              className={`px-4 py-4 sm:px-8 sm:py-5 text-xs sm:text-lg font-black uppercase flex items-center justify-center gap-2 border-2 ${
                settings.muted
                  ? 'bg-black border-telemetry-red text-telemetry-red'
                  : 'bg-telemetry-red border-telemetry-red text-white'
              }`}
            >
              {settings.muted ? (
                <>
                  <VolumeX className="w-5 h-5" /> REATIVAR
                </>
              ) : (
                <>
                  <Volume2 className="w-5 h-5" /> SILENCIAR
                </>
              )}
            </button>
          )}

          <button
            onClick={testBackendRadio}
            className="px-4 py-4 sm:px-8 sm:py-5 bg-telemetry-panelAlt border-2 border-white text-white hover:bg-white hover:text-black text-xs sm:text-lg font-black uppercase flex items-center justify-center gap-2"
          >
            TESTAR RÁDIO
          </button>
        </div>
      </div>
    </div>
  );
};
