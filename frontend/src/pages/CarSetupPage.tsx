import React, { useEffect, useState } from 'react';
import { Check, Copy, Radio, RefreshCw, Sliders, Wrench } from 'lucide-react';
import {
  ReceiverStatusDto,
  SetupRecommendationDto,
  TrackOption,
} from '../types/telemetry';
import { setupApi, SetupQueryParams } from '../services/setupApi';

interface CarSetupPageProps {
  status: ReceiverStatusDto | null;
}

export const CarSetupPage: React.FC<CarSetupPageProps> = ({ status }) => {
  const [tracks, setTracks] = useState<TrackOption[]>([]);
  const [trackId, setTrackId] = useState<number>(20); // Baku default
  const [sessionKind, setSessionKind] = useState<'RACE' | 'QUALIFYING' | 'TIME_TRIAL'>('RACE');
  const [weatherKind, setWeatherKind] = useState<'DRY' | 'WET'>('DRY');
  const [inputDevice, setInputDevice] = useState<'CONTROLLER' | 'WHEEL' | 'BOTH'>('CONTROLLER');
  const [drivingPref, setDrivingPref] = useState<'STABLE' | 'BALANCED' | 'AGGRESSIVE'>('STABLE');
  const [recommendation, setRecommendation] = useState<SetupRecommendationDto | null>(null);
  const [loading, setLoading] = useState(false);
  const [copied, setCopied] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const liveSession = status?.currentSession ?? null;
  const liveSetup = status?.playerCarSetup ?? null;
  const participant = status?.playerParticipant ?? null;

  useEffect(() => {
    setupApi
      .getTracks()
      .then((list) => setTracks(list))
      .catch(() => {});
  }, []);

  const fetchRecommendation = async (override?: Partial<SetupQueryParams>) => {
    setLoading(true);
    setError(null);
    try {
      const res = await setupApi.recommend({
        trackId: override?.trackId ?? trackId,
        teamName: participant?.teamName ?? 'Geral',
        sessionKind: override?.sessionKind ?? sessionKind,
        weatherKind: override?.weatherKind ?? weatherKind,
        inputDevice: override?.inputDevice ?? inputDevice,
        drivingPref: override?.drivingPref ?? drivingPref,
      });
      setRecommendation(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao consultar recomendação de setup.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void fetchRecommendation();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [trackId, sessionKind, weatherKind, inputDevice, drivingPref]);

  const applyDetectedContext = () => {
    if (!liveSession) return;
    const detectedTrack = liveSession.trackId >= 0 ? liveSession.trackId : trackId;
    const detectedWeather: 'DRY' | 'WET' = liveSession.weatherId >= 3 ? 'WET' : 'DRY';
    let detectedSession: 'RACE' | 'QUALIFYING' | 'TIME_TRIAL' = 'RACE';
    if (liveSession.sessionTypeId === 18) detectedSession = 'TIME_TRIAL';
    else if (liveSession.sessionTypeId >= 5 && liveSession.sessionTypeId <= 14) detectedSession = 'QUALIFYING';

    setTrackId(detectedTrack);
    setWeatherKind(detectedWeather);
    setSessionKind(detectedSession);
  };

  const copySetupText = () => {
    const s = recommendation?.recommended;
    if (!s) return;
    const text = [
      `F1 25 Setup — ${s.trackName} (${s.sessionKind} / ${s.weatherKind} / ${s.inputDevice})`,
      `Aerodinâmica: Asa Diant ${s.frontWing} | Asa Tras ${s.rearWing}`,
      `Transmissão: Diff Acel ${s.onThrottleDiff}% | Diff Desacel ${s.offThrottleDiff}%`,
      `Geometria: Camber D ${s.frontCamber} / T ${s.rearCamber} | Toe D ${s.frontToe} / T ${s.rearToe}`,
      `Suspensão: D ${s.frontSuspension} / T ${s.rearSuspension} | ARB D ${s.frontAntiRollBar} / T ${s.rearAntiRollBar} | Altura D ${s.frontRideHeight} / T ${s.rearRideHeight}`,
      `Freios: Pressão ${s.brakePressure}% | Balanço ${s.brakeBias}%`,
      `Pneus (PSI): Diant ${s.frontTyrePsi} | Tras ${s.rearTyrePsi}`,
      `Notas: ${s.notes}`,
    ].join('\n');
    void navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const rec = recommendation?.recommended ?? null;

  return (
    <div className="space-y-6 font-mono">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs text-telemetry-red uppercase tracking-widest block">
            CAR SETUP ADVISOR // BASELINE OFFLINE F1 25 + PACKET ID 5
          </span>
          <h2 className="text-xl font-bold uppercase text-white">
            RECOMENDAÇÃO DE SETUP & INSPEÇÃO AO VIVO
          </h2>
        </div>

        {liveSession && (
          <button
            onClick={applyDetectedContext}
            className="px-4 py-2 bg-telemetry-emerald text-black text-xs font-bold uppercase flex items-center gap-2 hover:bg-emerald-400"
          >
            <Radio className="w-4 h-4" />
            USAR CONTEXTO DA TELEMETRIA ({liveSession.trackName})
          </button>
        )}
      </div>

      {/* Filters */}
      <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
        <div className="flex items-center gap-2 text-xs text-white font-bold uppercase">
          <Sliders className="w-4 h-4 text-telemetry-red" />
          PARÂMETROS DA SESSÃO (PRÉ-CORRIDA)
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3 text-xs">
          <div>
            <label className="block text-[10px] text-telemetry-muted uppercase mb-1">CIRCUITO</label>
            <select
              value={trackId}
              onChange={(e) => setTrackId(Number(e.target.value))}
              className="w-full bg-telemetry-bg border border-telemetry-border px-2.5 py-2 text-white"
            >
              {tracks.length === 0 ? (
                <option value={20}>Baku (Azerbaijan)</option>
              ) : (
                tracks.map((t) => (
                  <option key={t.trackId} value={t.trackId}>
                    {t.trackName}
                  </option>
                ))
              )}
            </select>
          </div>

          <div>
            <label className="block text-[10px] text-telemetry-muted uppercase mb-1">SESSÃO</label>
            <select
              value={sessionKind}
              onChange={(e) => setSessionKind(e.target.value as 'RACE' | 'QUALIFYING' | 'TIME_TRIAL')}
              className="w-full bg-telemetry-bg border border-telemetry-border px-2.5 py-2 text-white"
            >
              <option value="RACE">Corrida (Race)</option>
              <option value="QUALIFYING">Classificação (Quali)</option>
              <option value="TIME_TRIAL">Tomada de Tempo (TT)</option>
            </select>
          </div>

          <div>
            <label className="block text-[10px] text-telemetry-muted uppercase mb-1">CLIMA</label>
            <select
              value={weatherKind}
              onChange={(e) => setWeatherKind(e.target.value as 'DRY' | 'WET')}
              className="w-full bg-telemetry-bg border border-telemetry-border px-2.5 py-2 text-white"
            >
              <option value="DRY">Seco (Dry)</option>
              <option value="WET">Chuva (Wet)</option>
            </select>
          </div>

          <div>
            <label className="block text-[10px] text-telemetry-muted uppercase mb-1">CONTROLE</label>
            <select
              value={inputDevice}
              onChange={(e) => setInputDevice(e.target.value as 'CONTROLLER' | 'WHEEL' | 'BOTH')}
              className="w-full bg-telemetry-bg border border-telemetry-border px-2.5 py-2 text-white"
            >
              <option value="CONTROLLER">Controle Xbox</option>
              <option value="WHEEL">Volante</option>
              <option value="BOTH">Ambos</option>
            </select>
          </div>

          <div>
            <label className="block text-[10px] text-telemetry-muted uppercase mb-1">ESTILO</label>
            <select
              value={drivingPref}
              onChange={(e) => setDrivingPref(e.target.value as 'STABLE' | 'BALANCED' | 'AGGRESSIVE')}
              className="w-full bg-telemetry-bg border border-telemetry-border px-2.5 py-2 text-white"
            >
              <option value="STABLE">Estável (Seguro)</option>
              <option value="BALANCED">Equilibrado</option>
              <option value="AGGRESSIVE">Agressivo</option>
            </select>
          </div>
        </div>
      </div>

      {error && (
        <div className="p-3 bg-telemetry-red/15 border border-telemetry-red text-xs text-telemetry-red">
          {error}
        </div>
      )}

      {/* Recommended Setup Sheet */}
      {rec && (
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-telemetry-border pb-3">
            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <span className="text-sm font-bold text-white uppercase">{rec.trackName}</span>
                <span className="px-2 py-0.5 text-[10px] bg-telemetry-panelAlt border border-telemetry-border text-white">
                  {rec.sessionKind}
                </span>
                <span className="px-2 py-0.5 text-[10px] bg-telemetry-panelAlt border border-telemetry-border text-white">
                  {rec.weatherKind}
                </span>
                <span
                  className={`px-2 py-0.5 text-[10px] font-bold border ${
                    recommendation?.confidence === 'ALTA'
                      ? 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald'
                      : recommendation?.confidence === 'MEDIA'
                      ? 'bg-telemetry-amber/20 border-telemetry-amber text-telemetry-amber'
                      : 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red'
                  }`}
                >
                  CONFIANÇA: {recommendation?.confidence}
                </span>
              </div>
              <div className="text-[11px] text-telemetry-muted mt-1">
                {recommendation?.rationale} — Fonte: {rec.source} ({rec.updatedDate})
              </div>
            </div>

            <div className="flex items-center gap-2">
              <button
                onClick={copySetupText}
                className="px-3 py-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-emerald text-xs text-white flex items-center gap-1.5"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-telemetry-emerald" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'COPIADO!' : 'COPIAR SETUP'}
              </button>
              <button
                onClick={() => void fetchRecommendation()}
                disabled={loading}
                className="p-2 bg-telemetry-panelAlt border border-telemetry-border hover:border-white text-telemetry-muted hover:text-white"
                title="Recalcular"
              >
                <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 text-xs">
            {/* Aero */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">AERODINÂMICA</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Asa Dianteira</span>
                <strong className="text-white">{rec.frontWing}</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Asa Traseira</span>
                <strong className="text-white">{rec.rearWing}</strong>
              </div>
            </div>

            {/* Transmission */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">TRANSMISSÃO</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Diferencial Acelerando</span>
                <strong className="text-white">{rec.onThrottleDiff}%</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Diferencial Desacelerando</span>
                <strong className="text-white">{rec.offThrottleDiff}%</strong>
              </div>
            </div>

            {/* Geometry */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">GEOMETRIA DA SUSPENSÃO</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Camber Diant. / Tras.</span>
                <strong className="text-white">{rec.frontCamber}° / {rec.rearCamber}°</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Toe Diant. / Tras.</span>
                <strong className="text-white">{rec.frontToe}° / {rec.rearToe}°</strong>
              </div>
            </div>

            {/* Suspension */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">SUSPENSÃO & ALTURA</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Suspensão D / T</span>
                <strong className="text-white">{rec.frontSuspension} / {rec.rearSuspension}</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Barra Estab. (ARB) D / T</span>
                <strong className="text-white">{rec.frontAntiRollBar} / {rec.rearAntiRollBar}</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Altura (Ride Height) D / T</span>
                <strong className="text-white">{rec.frontRideHeight} / {rec.rearRideHeight}</strong>
              </div>
            </div>

            {/* Brakes */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">FREIOS</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Pressão de Freio</span>
                <strong className="text-white">{rec.brakePressure}%</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Balanço Dianteiro</span>
                <strong className="text-white">{rec.brakeBias}%</strong>
              </div>
            </div>

            {/* Tyres */}
            <div className="bg-telemetry-bg border border-telemetry-border p-4 space-y-2">
              <div className="text-[10px] text-telemetry-red font-bold uppercase">PRESSÃO DOS PNEUS</div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Dianteiros (FL / FR)</span>
                <strong className="text-white">{rec.frontTyrePsi.toFixed(1)} PSI</strong>
              </div>
              <div className="flex justify-between">
                <span className="text-telemetry-muted">Traseiros (RL / RR)</span>
                <strong className="text-white">{rec.rearTyrePsi.toFixed(1)} PSI</strong>
              </div>
            </div>
          </div>

          <div className="p-3 bg-telemetry-bg border border-telemetry-border text-xs text-white">
            <span className="text-telemetry-muted block text-[10px] uppercase mb-1">NOTAS DE ENGENHARIA</span>
            {rec.notes}
          </div>
        </div>
      )}

      {/* Live Packet ID 5 Inspector */}
      <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
        <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
          <div className="flex items-center gap-2 text-xs text-white font-bold uppercase">
            <Wrench className="w-4 h-4 text-telemetry-emerald" />
            SETUP ATUAL CARREGADO NO CARRO (PACKET ID 5 AO VIVO)
          </div>
          <span className="text-[11px] text-telemetry-muted">
            {liveSetup ? 'RECEBIDO DO XBOX' : 'AGUARDANDO PACKET ID 5'}
          </span>
        </div>

        {liveSetup ? (
          <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-6 gap-2.5 text-xs">
            {[
              { l: 'Asa D / T', v: `${liveSetup.frontWing} / ${liveSetup.rearWing}` },
              { l: 'Diff On / Off', v: `${liveSetup.onThrottleDiff}% / ${liveSetup.offThrottleDiff}%` },
              { l: 'Susp. D / T', v: `${liveSetup.frontSuspension} / ${liveSetup.rearSuspension}` },
              { l: 'ARB D / T', v: `${liveSetup.frontAntiRollBar} / ${liveSetup.rearAntiRollBar}` },
              { l: 'Altura D / T', v: `${liveSetup.frontRideHeight} / ${liveSetup.rearRideHeight}` },
              { l: 'Freio / Bias', v: `${liveSetup.brakePressure}% / ${liveSetup.brakeBias}%` },
              { l: 'Engine Braking', v: `${liveSetup.engineBraking}%` },
              { l: 'PSI FL / FR', v: `${liveSetup.frontLeftTyrePsi.toFixed(1)} / ${liveSetup.frontRightTyrePsi.toFixed(1)}` },
              { l: 'PSI RL / RR', v: `${liveSetup.rearLeftTyrePsi.toFixed(1)} / ${liveSetup.rearRightTyrePsi.toFixed(1)}` },
              { l: 'Combustível Inicial', v: `${liveSetup.fuelLoadKg.toFixed(1)} kg` },
            ].map((item) => (
              <div key={item.l} className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <div className="text-[10px] text-telemetry-muted">{item.l}</div>
                <div className="text-white font-bold mt-0.5">{item.v}</div>
              </div>
            ))}
          </div>
        ) : (
          <div className="text-xs text-telemetry-muted">
            Assim que o F1 25 enviar o pacote Car Setups (ID 5, 1133 bytes), o setup real do seu carro na pista será exibido aqui para comparação com a baseline recomendada.
          </div>
        )}
      </div>
    </div>
  );
};
