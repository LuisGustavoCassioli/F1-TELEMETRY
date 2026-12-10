import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Headphones,
  RefreshCw,
  Save,
  Sliders,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { useVoiceEngineer } from '../voice/VoiceProvider';
import {
  ALL_CATEGORIES,
  DEFAULT_RULE_CONFIG,
} from '../voice/VoiceSettings';
import {
  CATEGORY_LABELS_PT,
  PROFILE_LABELS_PT,
  VOICE_TEST_MESSAGES,
} from '../voice/voiceMessages';
import {
  EngineerCommunicationProfile,
  EngineerEventCategory,
  EngineerRuleConfigDto,
} from '../voice/voiceTypes';

export const VoiceSettingsSection: React.FC = () => {
  const {
    snapshot,
    settings,
    ruleConfig,
    updateSettings,
    updateRuleConfig,
    testVoiceLocal,
    testBackendRadio,
    refreshVoices,
    unlockAudio,
  } = useVoiceEngineer();

  const [thresholds, setThresholds] = useState<EngineerRuleConfigDto>(ruleConfig);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [savingRules, setSavingRules] = useState(false);

  useEffect(() => {
    setThresholds(ruleConfig);
  }, [ruleConfig]);

  const handleToggleCategory = (cat: EngineerEventCategory) => {
    const nextCategories = {
      ...settings.enabledCategories,
      [cat]: !settings.enabledCategories[cat],
    };
    updateSettings({ enabledCategories: nextCategories });
  };

  const handleSaveThresholds = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingRules(true);
    setSaveMessage(null);
    try {
      await updateRuleConfig({
        ...thresholds,
        enabled: settings.enabled,
        communicationProfile: settings.muted ? 'SILENT' : settings.profile,
        fastLapQuietMode: settings.fastLapQuietMode,
        defaultCooldownSeconds: settings.cooldownSeconds,
        enabledCategories: settings.enabledCategories,
      });
      setSaveMessage('Parâmetros técnicos do Voice Engineer salvos no backend.');
    } catch {
      setSaveMessage('Não foi possível sincronizar os limites técnicos com o backend.');
    } finally {
      setSavingRules(false);
    }
  };

  return (
    <div className="space-y-6 pt-4 border-t border-telemetry-border">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            WEB SPEECH API (LOCAL / SEM IA / CUSTO ZERO)
          </span>
          <h3 className="text-lg font-bold font-mono uppercase text-white flex items-center gap-2">
            <Headphones className="w-5 h-5 text-telemetry-red" />
            VOICE ENGINEER — ENGENHEIRO DE CORRIDA POR VOZ
          </h3>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          {!snapshot.audioUnlocked && snapshot.supported && (
            <button
              type="button"
              onClick={() => unlockAudio(true)}
              className="px-3 py-2 bg-telemetry-emerald text-black text-xs font-mono uppercase font-bold"
            >
              ATIVAR ÁUDIO NO NAVEGADOR
            </button>
          )}
          <button
            type="button"
            onClick={testVoiceLocal}
            disabled={!snapshot.supported}
            className="px-3 py-2 bg-telemetry-red hover:bg-telemetry-redDark text-white text-xs font-mono uppercase font-bold flex items-center gap-1.5 disabled:opacity-40"
          >
            <Volume2 className="w-4 h-4" />
            TESTAR VOZ
          </button>
          <button
            type="button"
            onClick={testBackendRadio}
            disabled={!snapshot.supported}
            className="px-3 py-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-red text-white text-xs font-mono uppercase flex items-center gap-1.5 disabled:opacity-40"
          >
            TESTAR RÁDIO (BACKEND WS)
          </button>
        </div>
      </div>

      {!snapshot.supported && (
        <div className="p-4 bg-telemetry-red/15 border border-telemetry-red text-xs font-mono text-white flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 text-telemetry-red shrink-0" />
          <span>{VOICE_TEST_MESSAGES.unsupportedBrowser}</span>
        </div>
      )}

      {snapshot.supported && !snapshot.hasPtBrVoice && (
        <div className="p-4 bg-telemetry-amber/15 border border-telemetry-amber text-xs font-mono text-telemetry-amber flex items-start gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <div>
            <div className="font-bold uppercase">VOZ PT-BR NÃO DETECTADA NO WINDOWS/NAVEGADOR</div>
            <p className="mt-1 text-telemetry-text">
              {VOICE_TEST_MESSAGES.noPtBrWarning} Você pode instalar a voz &ldquo;Português (Brasil)&rdquo; em{' '}
              <strong>Configurações do Windows → Hora e Idioma → Fala → Gerenciar vozes</strong>.
            </p>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Speech Synthesis & Profile Controls (6 cols) */}
        <div className="lg:col-span-6 bg-telemetry-panel border border-telemetry-border p-5 space-y-4 font-mono text-xs">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-3 text-telemetry-muted uppercase">
            <span>CONTROLES DE SÍNTESE DE VOZ & PERFIL</span>
            <button
              type="button"
              onClick={refreshVoices}
              className="text-telemetry-muted hover:text-white flex items-center gap-1"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              ATUALIZAR VOZES
            </button>
          </div>

          {/* Enable / Mute / Fast Lap Quiet Mode Toggles */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <button
              type="button"
              onClick={() => updateSettings({ enabled: !settings.enabled })}
              className={`p-3 border text-left transition-colors ${
                settings.enabled
                  ? 'bg-telemetry-emerald/15 border-telemetry-emerald text-white'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
              }`}
            >
              <div className="text-[10px] uppercase">ENGENHEIRO</div>
              <div className="font-bold mt-0.5">{settings.enabled ? 'ATIVADO' : 'DESATIVADO'}</div>
            </button>

            <button
              type="button"
              onClick={() => updateSettings({ muted: !settings.muted })}
              className={`p-3 border text-left transition-colors ${
                settings.muted
                  ? 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red'
                  : 'bg-telemetry-bg border-telemetry-border text-white'
              }`}
            >
              <div className="text-[10px] uppercase flex items-center gap-1">
                {settings.muted ? <VolumeX className="w-3 h-3" /> : <Volume2 className="w-3 h-3" />}
                MODO SILENCIOSO
              </div>
              <div className="font-bold mt-0.5">{settings.muted ? 'MUDO ATIVO' : 'ÁUDIO LIBERADO'}</div>
            </button>

            <button
              type="button"
              onClick={() => updateSettings({ fastLapQuietMode: !settings.fastLapQuietMode })}
              className={`p-3 border text-left transition-colors ${
                settings.fastLapQuietMode
                  ? 'bg-telemetry-panelAlt border-telemetry-red text-white'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
              }`}
            >
              <div className="text-[10px] uppercase">SILÊNCIO EM CURVA</div>
              <div className="font-bold mt-0.5">
                {settings.fastLapQuietMode ? 'ATIVADO' : 'DESATIVADO'}
              </div>
            </button>
          </div>

          {/* Voice selector & language */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                VOZ INSTALADA ({snapshot.availableVoices.length} DETECTADAS)
              </label>
              <select
                value={settings.voiceURI ?? ''}
                onChange={(e) =>
                  updateSettings({ voiceURI: e.target.value ? e.target.value : null })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                <option value="">Automática (Primeira voz pt-BR disponível)</option>
                {snapshot.availableVoices.map((v) => (
                  <option key={v.voiceURI} value={v.voiceURI}>
                    {v.isPtBr ? '[PT-BR] ' : `[${v.lang}] `}
                    {v.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">IDIOMA PADRÃO</label>
              <select
                value={settings.lang}
                onChange={(e) => updateSettings({ lang: e.target.value })}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                <option value="pt-BR">Português (Brasil) - pt-BR</option>
                <option value="pt-PT">Português (Portugal) - pt-PT</option>
                <option value="en-US">English (US) - en-US</option>
                <option value="en-GB">English (UK) - en-GB</option>
              </select>
            </div>
          </div>

          {/* Communication Profile & Cooldown */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                PERFIL DE COMUNICAÇÃO
              </label>
              <select
                value={settings.profile}
                onChange={(e) =>
                  updateSettings({ profile: e.target.value as EngineerCommunicationProfile })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                {(Object.keys(PROFILE_LABELS_PT) as EngineerCommunicationProfile[]).map((p) => (
                  <option key={p} value={p}>
                    {PROFILE_LABELS_PT[p]}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                COOLDOWN MÍNIMO ENTRE EVENTOS (SEGUNDOS)
              </label>
              <input
                type="number"
                min={2}
                max={120}
                value={settings.cooldownSeconds}
                onChange={(e) => updateSettings({ cooldownSeconds: Number(e.target.value) })}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              />
            </div>
          </div>

          {/* Sliders: Volume, Rate, Pitch */}
          <div className="space-y-3 pt-2">
            <div>
              <div className="flex justify-between mb-1">
                <span className="text-telemetry-muted">VOLUME</span>
                <span className="text-white font-bold">{Math.round(settings.volume * 100)}%</span>
              </div>
              <input
                type="range"
                min={0}
                max={1}
                step={0.05}
                value={settings.volume}
                onChange={(e) => updateSettings({ volume: Number(e.target.value) })}
                className="w-full accent-telemetry-red"
              />
            </div>

            <div>
              <div className="flex justify-between mb-1">
                <span className="text-telemetry-muted">VELOCIDADE DA FALA (RATE)</span>
                <span className="text-white font-bold">{settings.rate.toFixed(2)}x</span>
              </div>
              <input
                type="range"
                min={0.7}
                max={1.5}
                step={0.05}
                value={settings.rate}
                onChange={(e) => updateSettings({ rate: Number(e.target.value) })}
                className="w-full accent-telemetry-red"
              />
            </div>

            <div>
              <div className="flex justify-between mb-1">
                <span className="text-telemetry-muted">TONALIDADE (PITCH)</span>
                <span className="text-white font-bold">{settings.pitch.toFixed(2)}</span>
              </div>
              <input
                type="range"
                min={0.7}
                max={1.3}
                step={0.05}
                value={settings.pitch}
                onChange={(e) => updateSettings({ pitch: Number(e.target.value) })}
                className="w-full accent-telemetry-red"
              />
            </div>
          </div>

          {/* Event Category Toggles */}
          <div className="pt-3 border-t border-telemetry-border">
            <span className="block text-telemetry-muted uppercase mb-2">
              CATEGORIAS DE EVENTOS HABILITADAS
            </span>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
              {ALL_CATEGORIES.map((cat) => {
                const active = settings.enabledCategories[cat] !== false;
                return (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => handleToggleCategory(cat)}
                    className={`px-2.5 py-2 border text-left text-[11px] transition-colors ${
                      active
                        ? 'bg-telemetry-panelAlt border-telemetry-red text-white font-semibold'
                        : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
                    }`}
                  >
                    {CATEGORY_LABELS_PT[cat]}
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* Right: Deterministic Engineering Thresholds (6 cols) */}
        <form
          onSubmit={handleSaveThresholds}
          className="lg:col-span-6 bg-telemetry-panel border border-telemetry-border p-5 space-y-4 font-mono text-xs"
        >
          <div className="flex items-center justify-between border-b border-telemetry-border pb-3 text-telemetry-muted uppercase">
            <span className="flex items-center gap-2">
              <Sliders className="w-4 h-4 text-telemetry-red" />
              CRITÉRIOS E LIMITES DETERMINÍSTICOS (BACKEND)
            </span>
            <button
              type="button"
              onClick={() => setThresholds(DEFAULT_RULE_CONFIG)}
              className="text-telemetry-muted hover:text-white text-[11px]"
            >
              RESTAURAR PADRÕES
            </button>
          </div>

          <p className="text-[11px] text-telemetry-muted font-sans">
            Estes limites são configuráveis e não assumem valores universais fixos. Ajuste de acordo com o composto de pneu e circuito da sessão.
          </p>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-telemetry-muted mb-1">PNEU TEMP. ALTA (°C)</label>
              <input
                type="number"
                min={70}
                max={140}
                value={thresholds.tyreHighTempCelsius}
                onChange={(e) =>
                  setThresholds({ ...thresholds, tyreHighTempCelsius: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">PNEU TEMP. BAIXA (°C)</label>
              <input
                type="number"
                min={30}
                max={95}
                value={thresholds.tyreLowTempCelsius}
                onChange={(e) =>
                  setThresholds({ ...thresholds, tyreLowTempCelsius: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">DIFERENÇA ENTRE PNEUS (°C)</label>
              <input
                type="number"
                min={5}
                max={40}
                value={thresholds.tyreTempDeltaCelsius}
                onChange={(e) =>
                  setThresholds({ ...thresholds, tyreTempDeltaCelsius: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">DESGASTE PNEU ALTO (%)</label>
              <input
                type="number"
                min={20}
                max={95}
                value={thresholds.tyreHighWearPercent}
                onChange={(e) =>
                  setThresholds({ ...thresholds, tyreHighWearPercent: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">MOTOR TEMP. ALTA (°C)</label>
              <input
                type="number"
                min={90}
                max={160}
                value={thresholds.engineHighTempCelsius}
                onChange={(e) =>
                  setThresholds({ ...thresholds, engineHighTempCelsius: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">FREIO TEMP. ANORMAL (°C)</label>
              <input
                type="number"
                min={500}
                max={1300}
                value={thresholds.brakeHighTempCelsius}
                onChange={(e) =>
                  setThresholds({ ...thresholds, brakeHighTempCelsius: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">LIMITE VELOCIDADE (KM/H)</label>
              <input
                type="number"
                min={150}
                max={360}
                value={thresholds.speedThresholdKmh}
                onChange={(e) =>
                  setThresholds({ ...thresholds, speedThresholdKmh: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1">ALERTA DE DANO (%)</label>
              <input
                type="number"
                min={5}
                max={80}
                value={thresholds.damageThresholdPercent}
                onChange={(e) =>
                  setThresholds({ ...thresholds, damageThresholdPercent: Number(e.target.value) })
                }
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white"
              />
            </div>
          </div>

          {saveMessage && (
            <div className="p-2.5 bg-telemetry-emerald/15 border border-telemetry-emerald text-telemetry-emerald flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{saveMessage}</span>
            </div>
          )}

          <div className="pt-2 border-t border-telemetry-border flex justify-end">
            <button
              type="submit"
              disabled={savingRules}
              className="px-4 py-2 bg-telemetry-red hover:bg-telemetry-redDark text-white font-bold uppercase flex items-center gap-2"
            >
              <Save className="w-4 h-4" />
              {savingRules ? 'SALVANDO...' : 'SALVAR LIMITES DE ENGENHARIA'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
