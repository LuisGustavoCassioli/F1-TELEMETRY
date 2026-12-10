import React, { useState } from 'react';
import { Headphones, Mic, MicOff, Send, Trash2, Volume2 } from 'lucide-react';
import { useVoiceEngineer } from '../voice/VoiceProvider';
import { ALL_CATEGORIES } from '../voice/VoiceSettings';
import { CATEGORY_LABELS_PT, PRIORITY_LABELS_PT } from '../voice/voiceMessages';
import { QUICK_VOICE_COMMANDS } from '../voice/WebSpeechRecognizer';
import { EngineerEventCategory, EngineerEventPriority } from '../voice/voiceTypes';
import { formatIsoTime } from '../utils/formatters';

export const VoiceHistoryPage: React.FC = () => {
  const {
    history,
    clearHistory,
    testBackendRadio,
    snapshot,
    speechSupported,
    speechListening,
    speechError,
    commandBusy,
    lastCommandResult,
    startPushToTalk,
    stopPushToTalk,
    sendVoiceCommand,
  } = useVoiceEngineer();

  const [selectedCategory, setSelectedCategory] = useState<EngineerEventCategory | 'ALL'>('ALL');
  const [manualText, setManualText] = useState('');

  const filtered =
    selectedCategory === 'ALL'
      ? history
      : history.filter((item) => item.category === selectedCategory);

  const handleManualSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = manualText.trim();
    if (!trimmed) return;
    await sendVoiceCommand(trimmed);
    setManualText('');
  };

  const priorityClass = (priority: EngineerEventPriority) => {
    switch (priority) {
      case 'CRITICAL':
        return 'bg-telemetry-red text-white font-bold';
      case 'HIGH':
        return 'bg-telemetry-amber/20 border border-telemetry-amber text-telemetry-amber font-bold';
      case 'MEDIUM':
        return 'bg-telemetry-panelAlt border border-telemetry-border text-white';
      case 'LOW':
        return 'bg-telemetry-bg border border-telemetry-border text-telemetry-muted';
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            VOICE ENGINEER // RÁDIO INTERATIVO & LOG
          </span>
          <h2 className="text-xl font-bold font-mono uppercase text-white">
            RÁDIO DO ENGENHEIRO & COMANDOS DE VOZ
          </h2>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={testBackendRadio}
            disabled={!snapshot.supported}
            className="px-3 py-2 bg-telemetry-red hover:bg-telemetry-redDark text-white text-xs font-mono uppercase font-bold flex items-center gap-1.5 disabled:opacity-40"
          >
            <Volume2 className="w-3.5 h-3.5" />
            TESTAR RÁDIO
          </button>
          <button
            onClick={clearHistory}
            className="px-3 py-2 bg-telemetry-panel border border-telemetry-border text-telemetry-muted hover:text-white text-xs font-mono uppercase flex items-center gap-1.5"
          >
            <Trash2 className="w-3.5 h-3.5" />
            LIMPAR LOG
          </button>
        </div>
      </div>

      {/* Interactive Push-to-Talk & 12 Quick Commands Console (Parity with Android APK) */}
      <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4 font-mono">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
          <div>
            <div className="text-xs text-white font-bold uppercase">
              COMUNICAÇÃO BIDIRECIONAL COM O ENGENHEIRO (100% DETERMINÍSTICO)
            </div>
            <div className="text-[11px] text-telemetry-muted">
              Fale via microfone (Push-to-Talk), digite uma pergunta ou clique em um dos 12 comandos rápidos.
            </div>
          </div>

          <button
            onClick={speechListening ? stopPushToTalk : startPushToTalk}
            disabled={!speechSupported || commandBusy}
            className={`px-5 py-3 text-xs uppercase font-extrabold flex items-center justify-center gap-2 border transition-colors disabled:opacity-40 ${
              speechListening
                ? 'bg-telemetry-red border-white text-white animate-pulse'
                : 'bg-telemetry-emerald text-black border-telemetry-emerald hover:bg-emerald-400'
            }`}
          >
            {speechListening ? (
              <>
                <MicOff className="w-4 h-4" /> OUVINDO... CLIQUE PARA PARAR
              </>
            ) : (
              <>
                <Mic className="w-4 h-4" /> PUSH-TO-TALK (PT-BR)
              </>
            )}
          </button>
        </div>

        <form onSubmit={handleManualSubmit} className="flex gap-2">
          <input
            type="text"
            value={manualText}
            onChange={(e) => setManualText(e.target.value)}
            placeholder="Ex: Como estão os pneus? / Chego até o fim com combustível? / Estratégia de box?"
            className="flex-1 bg-telemetry-bg border border-telemetry-border px-3 py-2 text-xs text-white placeholder:text-telemetry-muted focus:outline-none focus:border-telemetry-red"
          />
          <button
            type="submit"
            disabled={commandBusy || !manualText.trim()}
            className="px-4 py-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-red text-xs text-white uppercase font-bold flex items-center gap-1.5 disabled:opacity-40"
          >
            <Send className="w-3.5 h-3.5 text-telemetry-red" />
            ENVIAR
          </button>
        </form>

        {speechError && (
          <div className="p-2.5 bg-telemetry-amber/15 border border-telemetry-amber text-xs text-telemetry-amber">
            {speechError}
          </div>
        )}

        {lastCommandResult && (
          <div className="p-3.5 bg-telemetry-bg border border-telemetry-emerald/50 space-y-1">
            <div className="flex items-center justify-between text-[10px] text-telemetry-muted">
              <span>
                PERGUNTA: &ldquo;{lastCommandResult.transcript}&rdquo; | INTENT:{' '}
                <strong className="text-telemetry-emerald">{lastCommandResult.intent}</strong>
              </span>
              <span>{formatIsoTime(lastCommandResult.timestamp)}</span>
            </div>
            <div className="text-xs text-white font-semibold">
              ENGENHEIRO: &ldquo;{lastCommandResult.spokenResponse}&rdquo;
            </div>
          </div>
        )}

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2">
          {QUICK_VOICE_COMMANDS.map((cmd) => (
            <button
              key={cmd.label}
              disabled={commandBusy}
              onClick={() => void sendVoiceCommand(cmd.transcript)}
              className="px-3 py-2 bg-telemetry-bg border border-telemetry-border hover:border-telemetry-red text-xs text-white text-left transition-colors disabled:opacity-40"
            >
              {cmd.label}
            </button>
          ))}
        </div>
      </div>

      {/* Category filter bar */}
      <div className="flex flex-wrap gap-2 font-mono text-xs">
        <button
          onClick={() => setSelectedCategory('ALL')}
          className={`px-3 py-1.5 border uppercase ${
            selectedCategory === 'ALL'
              ? 'bg-telemetry-red border-telemetry-red text-white font-bold'
              : 'bg-telemetry-panel border-telemetry-border text-telemetry-muted hover:text-white'
          }`}
        >
          TODAS ({history.length})
        </button>
        {ALL_CATEGORIES.map((cat) => (
          <button
            key={cat}
            onClick={() => setSelectedCategory(cat)}
            className={`px-3 py-1.5 border uppercase ${
              selectedCategory === cat
                ? 'bg-telemetry-red border-telemetry-red text-white font-bold'
                : 'bg-telemetry-panel border-telemetry-border text-telemetry-muted hover:text-white'
            }`}
          >
            {CATEGORY_LABELS_PT[cat]}
          </button>
        ))}
      </div>

      {filtered.length === 0 ? (
        <div className="bg-telemetry-panel border border-telemetry-border p-12 text-center font-mono space-y-2">
          <Headphones className="w-8 h-8 text-telemetry-muted mx-auto mb-2" />
          <div className="text-sm text-white font-bold uppercase">
            NENHUMA COMUNICAÇÃO REGISTRADA
          </div>
          <p className="text-xs text-telemetry-muted max-w-md mx-auto">
            As mensagens geradas pelo motor de regras determinísticas do backend ou respostas a comandos de voz aparecerão aqui.
          </p>
        </div>
      ) : (
        <>
          {/* Mobile Card List */}
          <div className="md:hidden space-y-2.5 font-mono">
            {filtered.map((entry) => (
              <div
                key={entry.id}
                className="bg-telemetry-panel border border-telemetry-border p-3.5 space-y-2"
              >
                <div className="flex items-center justify-between gap-2 text-[10px]">
                  <div className="flex items-center gap-2">
                    <span className={`px-2 py-0.5 ${priorityClass(entry.priority)}`}>
                      {PRIORITY_LABELS_PT[entry.priority]}
                    </span>
                    <span className="text-telemetry-muted">
                      {CATEGORY_LABELS_PT[entry.category]}
                    </span>
                  </div>
                  <span className="text-telemetry-muted">{formatIsoTime(entry.timestamp)}</span>
                </div>
                <div className="text-xs text-white font-semibold leading-snug">
                  &ldquo;{entry.message}&rdquo;
                </div>
                <div className="flex items-center justify-between text-[10px] pt-1.5 border-t border-telemetry-border/60">
                  <span className="text-telemetry-muted truncate pr-2">
                    {entry.triggerCondition ?? '---'}
                  </span>
                  <span
                    className={`uppercase shrink-0 font-bold ${
                      entry.status === 'SPOKEN'
                        ? 'text-telemetry-emerald'
                        : entry.status === 'SUPPRESSED' ||
                          entry.status === 'EXPIRED' ||
                          entry.status === 'CANCELLED'
                        ? 'text-telemetry-muted'
                        : entry.status === 'ERROR'
                        ? 'text-telemetry-red'
                        : 'text-telemetry-amber'
                    }`}
                  >
                    {entry.status}
                  </span>
                </div>
              </div>
            ))}
          </div>

          {/* Desktop Engineering Table */}
          <div className="hidden md:block bg-telemetry-panel border border-telemetry-border overflow-x-auto">
            <table className="w-full text-left font-mono text-xs">
              <thead className="bg-telemetry-panelAlt border-b border-telemetry-border text-telemetry-muted uppercase">
                <tr>
                  <th className="p-3">HORÁRIO</th>
                  <th className="p-3">PRIORIDADE</th>
                  <th className="p-3">CATEGORIA</th>
                  <th className="p-3">MENSAGEM DE RÁDIO</th>
                  <th className="p-3">CONDIÇÃO DE DISPARO</th>
                  <th className="p-3">STATUS</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-telemetry-border">
                {filtered.map((entry) => (
                  <tr key={entry.id} className="hover:bg-telemetry-panelAlt/40">
                    <td className="p-3 text-telemetry-muted whitespace-nowrap">
                      {formatIsoTime(entry.timestamp)}
                    </td>
                    <td className="p-3 whitespace-nowrap">
                      <span className={`px-2 py-0.5 text-[10px] ${priorityClass(entry.priority)}`}>
                        {PRIORITY_LABELS_PT[entry.priority]}
                      </span>
                    </td>
                    <td className="p-3 text-white whitespace-nowrap">
                      {CATEGORY_LABELS_PT[entry.category]}
                    </td>
                    <td className="p-3 text-white font-semibold">{entry.message}</td>
                    <td className="p-3 text-telemetry-muted">{entry.triggerCondition ?? '---'}</td>
                    <td className="p-3 whitespace-nowrap">
                      <span
                        className={`text-[10px] uppercase ${
                          entry.status === 'SPOKEN'
                            ? 'text-telemetry-emerald'
                            : entry.status === 'SUPPRESSED' ||
                              entry.status === 'EXPIRED' ||
                              entry.status === 'CANCELLED'
                            ? 'text-telemetry-muted'
                            : entry.status === 'ERROR'
                            ? 'text-telemetry-red'
                            : 'text-telemetry-amber'
                        }`}
                      >
                        {entry.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  );
};
