import React from 'react';
import {
  Activity,
  AlertTriangle,
  BatteryCharging,
  Flame,
  Fuel,
  Gauge,
  ShieldAlert,
  Timer,
  Wrench,
} from 'lucide-react';
import { ReceiverStatusDto } from '../types/telemetry';
import { formatLapTimeMs } from '../utils/formatters';

interface EngineeringPageProps {
  status: ReceiverStatusDto | null;
}

export const EngineeringPage: React.FC<EngineeringPageProps> = ({ status }) => {
  const connected = status?.gameConnected ?? false;
  const carStatus = status?.playerCarStatus ?? null;
  const carDamage = status?.playerCarDamage ?? null;
  const telemetry = status?.playerTelemetry ?? null;
  const strategy = status?.strategy ?? null;
  const participant = status?.playerParticipant ?? null;
  const session = status?.currentSession ?? null;

  // F1 25 Wheel order: [0]=RL, [1]=RR, [2]=FL, [3]=FR
  const wheels = [
    { code: 'FL', label: 'Diant. Esq.', idx: 2 },
    { code: 'FR', label: 'Diant. Dir.', idx: 3 },
    { code: 'RL', label: 'Tras. Esq.', idx: 0 },
    { code: 'RR', label: 'Tras. Dir.', idx: 1 },
  ];

  const wearColor = (wear: number) => {
    if (wear >= 70) return 'text-telemetry-red border-telemetry-red bg-telemetry-red/15';
    if (wear >= 45) return 'text-telemetry-amber border-telemetry-amber bg-telemetry-amber/10';
    return 'text-telemetry-emerald border-telemetry-emerald/50 bg-telemetry-emerald/10';
  };

  const damageColor = (dmg: number) => {
    if (dmg >= 35) return 'text-telemetry-red font-bold';
    if (dmg >= 15) return 'text-telemetry-amber font-bold';
    return 'text-telemetry-emerald';
  };

  return (
    <div className="space-y-6 font-mono">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs text-telemetry-red uppercase tracking-widest block">
            RACE ENGINEERING // ESTRATÉGIA, COMBUSTÍVEL, ERS & INTEGRIDADE
          </span>
          <h2 className="text-xl font-bold uppercase text-white">
            ENGENHARIA DE CORRIDA & ESTRATÉGIA AO VIVO
          </h2>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span
            className={`px-3 py-1.5 border uppercase font-bold ${
              connected
                ? 'bg-telemetry-emerald/15 border-telemetry-emerald text-telemetry-emerald'
                : 'bg-telemetry-panel border-telemetry-border text-telemetry-muted'
            }`}
          >
            {status?.decodingStatus ?? (connected ? 'TELEMETRIA ATIVA' : 'AGUARDANDO XBOX (UDP 20777)')}
          </span>
          {participant && (
            <span className="px-3 py-1.5 bg-telemetry-panel border border-telemetry-border text-white">
              #{participant.raceNumber} {participant.driverName} ({participant.teamName})
            </span>
          )}
        </div>
      </div>

      {!connected && (
        <div className="p-4 bg-telemetry-amber/10 border border-telemetry-amber/50 text-xs text-telemetry-amber flex items-center gap-3">
          <AlertTriangle className="w-5 h-5 shrink-0" />
          <div>
            <strong>Sem sinal ao vivo do EA SPORTS F1 25.</strong> Nenhum dado é simulado — inicie uma sessão no Xbox enviando UDP Format 2025 na porta 20777 para alimentar estratégia, desgaste, combustível e ERS em tempo real.
          </div>
        </div>
      )}

      {/* Top Row: Fuel Strategy & ERS */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Fuel Card */}
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
            <div className="flex items-center gap-2 text-white font-bold text-xs uppercase">
              <Fuel className="w-4 h-4 text-telemetry-red" />
              COMBUSTÍVEL & AUTONOMIA (PACKET ID 7)
            </div>
            {strategy?.canFinishOnFuel !== null && strategy?.canFinishOnFuel !== undefined && (
              <span
                className={`px-2 py-0.5 text-[10px] font-bold border ${
                  strategy.canFinishOnFuel
                    ? 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald'
                    : 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red'
                }`}
              >
                {strategy.canFinishOnFuel ? 'CHEGA ATÉ O FIM' : 'DÉFICIT DE COMBUSTÍVEL'}
              </span>
            )}
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">NO TANQUE</div>
              <div className="text-lg font-bold text-white">
                {carStatus ? `${carStatus.fuelInTankKg.toFixed(1)} kg` : '---'}
              </div>
            </div>
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">CONSUMO / VOLTA</div>
              <div className="text-lg font-bold text-white">
                {strategy?.fuelBurnPerLapKg != null ? `${strategy.fuelBurnPerLapKg.toFixed(2)} kg` : '---'}
              </div>
            </div>
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">DELTA JOGO</div>
              <div className="text-lg font-bold text-telemetry-emerald">
                {carStatus ? `${carStatus.fuelRemainingLaps >= 0 ? '+' : ''}${carStatus.fuelRemainingLaps.toFixed(2)}v` : '---'}
              </div>
            </div>
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">VOLTAS REST.</div>
              <div className="text-lg font-bold text-white">
                {strategy?.remainingRaceLaps != null ? strategy.remainingRaceLaps : session?.totalLaps ?? '---'}
              </div>
            </div>
          </div>

          <div className="p-3 bg-telemetry-bg border border-telemetry-border text-xs text-white">
            <span className="text-telemetry-muted block text-[10px] uppercase mb-1">RECOMENDAÇÃO DO ENGENHEIRO</span>
            {strategy?.fuelRecommendation ?? 'Aguardando pacotes Car Status (ID 7).'}
          </div>
        </div>

        {/* ERS & Assists Card */}
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
            <div className="flex items-center gap-2 text-white font-bold text-xs uppercase">
              <BatteryCharging className="w-4 h-4 text-telemetry-emerald" />
              BATERIA ERS & CONTROLES (PACKET ID 7)
            </div>
            <span className="text-xs text-telemetry-emerald font-bold">
              {carStatus ? `${carStatus.ersStorePercent.toFixed(0)}%` : '---'}
            </span>
          </div>

          {/* ERS Progress Bar */}
          <div className="space-y-1.5">
            <div className="w-full h-3 bg-telemetry-bg border border-telemetry-border overflow-hidden">
              <div
                className="h-full bg-telemetry-emerald transition-all duration-150"
                style={{ width: `${Math.min(100, Math.max(0, carStatus?.ersStorePercent ?? 0))}%` }}
              />
            </div>
            <div className="flex justify-between text-[10px] text-telemetry-muted">
              <span>MODO: {carStatus?.ersDeployModeName ?? '---'}</span>
              <span>
                {carStatus ? `${(carStatus.ersStoreEnergyJoules / 1_000_000).toFixed(2)} / 4.00 MJ` : '---'}
              </span>
            </div>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">BALANÇO FREIO</div>
              <div className="text-base font-bold text-white">
                {carStatus ? `${carStatus.frontBrakeBias}%` : '---'}
              </div>
            </div>
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">COMPOSTO</div>
              <div className="text-base font-bold text-white truncate">
                {carStatus ? carStatus.visualTyreCompoundName : '---'}
              </div>
            </div>
            <div className="bg-telemetry-bg border border-telemetry-border p-3">
              <div className="text-[10px] text-telemetry-muted">IDADE PNEUS</div>
              <div className="text-base font-bold text-white">
                {carStatus ? `${carStatus.tyresAgeLaps} v` : '---'}
              </div>
            </div>
          </div>

          <div className="p-3 bg-telemetry-bg border border-telemetry-border text-xs text-white">
            <span className="text-telemetry-muted block text-[10px] uppercase mb-1">ESTRATÉGIA ERS</span>
            {strategy?.ersRecommendation ?? 'Aguardando dados de ERS.'}
          </div>
        </div>
      </div>

      {/* Middle Row: 4-Wheel Tyre Wear & Pit Window + Mechanical Damage */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Tyres & Pit Window */}
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
            <div className="flex items-center gap-2 text-white font-bold text-xs uppercase">
              <Gauge className="w-4 h-4 text-telemetry-amber" />
              DESGASTE DOS PNEUS & JANELA DE BOX (ID 10 + ID 6)
            </div>
            <span className="text-[11px] text-telemetry-muted">
              {strategy?.wearPerLapPercent != null ? `${strategy.wearPerLapPercent.toFixed(1)}%/volta` : 'Taxa: ---'}
            </span>
          </div>

          <div className="grid grid-cols-2 gap-3">
            {wheels.map((w) => {
              const wear = carDamage?.tyresWearPercent?.[w.idx];
              const innerTemp = telemetry?.tyresInnerTemperatureCelsius?.[w.idx];
              const brakeTemp = telemetry?.brakesTemperatureCelsius?.[w.idx];
              const psi = telemetry?.tyresPressurePsi?.[w.idx];
              return (
                <div
                  key={w.code}
                  className={`p-3 border ${wear != null ? wearColor(wear) : 'border-telemetry-border bg-telemetry-bg text-telemetry-muted'}`}
                >
                  <div className="flex items-center justify-between text-[11px] font-bold">
                    <span>{w.code} — {w.label}</span>
                    <span>{wear != null ? `${wear.toFixed(0)}%` : '---'}</span>
                  </div>
                  <div className="mt-2 grid grid-cols-3 gap-1 text-[10px] text-white/90">
                    <div>Carcaça: {innerTemp != null ? `${innerTemp}°C` : '--'}</div>
                    <div>Freio: {brakeTemp != null ? `${brakeTemp}°C` : '--'}</div>
                    <div>PSI: {psi != null ? psi.toFixed(1) : '--'}</div>
                  </div>
                </div>
              );
            })}
          </div>

          <div className="p-3 bg-telemetry-bg border border-telemetry-border text-xs text-white">
            <span className="text-telemetry-muted block text-[10px] uppercase mb-1">JANELA DE PIT STOP</span>
            {strategy?.pitWindowRecommendation ?? 'Aguardando pacote Car Damage (ID 10).'}
          </div>
        </div>

        {/* Damage & Thermal Integrity */}
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
            <div className="flex items-center gap-2 text-white font-bold text-xs uppercase">
              <ShieldAlert className="w-4 h-4 text-telemetry-red" />
              INTEGRIDADE AERODINÂMICA & MECÂNICA (PACKET ID 10)
            </div>
            <div className="flex items-center gap-1.5 text-[11px]">
              <Flame className="w-3.5 h-3.5 text-telemetry-amber" />
              <span className="text-white">
                Motor: {telemetry ? `${telemetry.engineTemperatureCelsius}°C` : '---'}
              </span>
            </div>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 text-xs">
            {[
              { label: 'Asa Diant. E', val: carDamage?.frontLeftWingDamagePercent },
              { label: 'Asa Diant. D', val: carDamage?.frontRightWingDamagePercent },
              { label: 'Asa Traseira', val: carDamage?.rearWingDamagePercent },
              { label: 'Assoalho', val: carDamage?.floorDamagePercent },
              { label: 'Difusor', val: carDamage?.diffuserDamagePercent },
              { label: 'Sidepods', val: carDamage?.sidepodDamagePercent },
              { label: 'Câmbio', val: carDamage?.gearboxDamagePercent },
              { label: 'Motor (ICE)', val: carDamage?.engineDamagePercent },
            ].map((item) => (
              <div key={item.label} className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <div className="text-[10px] text-telemetry-muted">{item.label}</div>
                <div className={`text-sm mt-0.5 ${item.val != null ? damageColor(item.val) : 'text-telemetry-muted'}`}>
                  {item.val != null ? `${item.val}%` : '---'}
                </div>
              </div>
            ))}
          </div>

          <div className="flex flex-wrap gap-2 text-[11px]">
            <span
              className={`px-2.5 py-1 border ${
                carDamage?.drsFault
                  ? 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red font-bold'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-emerald'
              }`}
            >
              DRS: {carDamage ? (carDamage.drsFault ? 'FALHA' : 'OK') : '---'}
            </span>
            <span
              className={`px-2.5 py-1 border ${
                carDamage?.ersFault
                  ? 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red font-bold'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-emerald'
              }`}
            >
              ERS: {carDamage ? (carDamage.ersFault ? 'FALHA' : 'OK') : '---'}
            </span>
            <span
              className={`px-2.5 py-1 border ${
                carDamage?.engineBlown || carDamage?.engineSeized
                  ? 'bg-telemetry-red/20 border-telemetry-red text-telemetry-red font-bold'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-emerald'
              }`}
            >
              PU: {carDamage ? (carDamage.engineBlown || carDamage.engineSeized ? 'FALHA CRÍTICA' : 'OK') : '---'}
            </span>
          </div>

          <div className="p-3 bg-telemetry-bg border border-telemetry-border text-xs text-white">
            <span className="text-telemetry-muted block text-[10px] uppercase mb-1">IMPACTO DE DANOS</span>
            {strategy?.damageImpact ?? 'Aguardando dados de danos.'}
          </div>
        </div>
      </div>

      {/* Bottom Row: Valid Lap Pace Trend */}
      <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
        <div className="flex items-center justify-between border-b border-telemetry-border pb-2.5">
          <div className="flex items-center gap-2 text-white font-bold text-xs uppercase">
            <Timer className="w-4 h-4 text-telemetry-emerald" />
            TENDÊNCIA DE RITMO (APENAS VOLTAS VÁLIDAS SEM PIT)
          </div>
          <div className="flex items-center gap-2 text-xs text-telemetry-muted">
            <Activity className="w-3.5 h-3.5 text-telemetry-emerald" />
            <span>Melhor volta: {formatLapTimeMs(status?.bestLapTimeMs ?? null)}</span>
          </div>
        </div>

        <div className="text-xs text-white">{strategy?.paceTrend ?? 'Complete voltas válidas para análise de ritmo.'}</div>

        {strategy && strategy.recentValidLapsMs.length > 0 && (
          <div className="flex flex-wrap gap-2 pt-1">
            {strategy.recentValidLapsMs.map((lapMs, idx) => (
              <div
                key={`${lapMs}-${idx}`}
                className="px-3 py-1.5 bg-telemetry-bg border border-telemetry-border text-xs text-white"
              >
                <span className="text-telemetry-muted mr-2">V{idx + 1}</span>
                <strong>{formatLapTimeMs(lapMs)}</strong>
              </div>
            ))}
          </div>
        )}

        <div className="text-[11px] text-telemetry-muted flex items-center gap-1.5 pt-1">
          <Wrench className="w-3.5 h-3.5" />
          <span>Todos os cálculos são 100% determinísticos e baseados exclusivamente em pacotes oficiais F1 25 (Format 2025).</span>
        </div>
      </div>
    </div>
  );
};
