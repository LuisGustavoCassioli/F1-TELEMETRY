import React from 'react';
import {
  Activity,
  AlertCircle,
  Clock,
  Cpu,
  Flame,
  Gauge,
  MapPin,
  Radio,
  RotateCcw,
  ShieldCheck,
} from 'lucide-react';
import { NavigationTab, ReceiverStatusDto } from '../types/telemetry';
import {
  formatDeltaMs,
  formatGear,
  formatIsoTime,
  formatLapTimeMs,
} from '../utils/formatters';
import { telemetryApi } from '../services/telemetryApi';
import { VoiceEngineerPanel } from '../components/VoiceEngineerPanel';

interface DashboardPageProps {
  status: ReceiverStatusDto | null;
  onNavigate: (tab: NavigationTab) => void;
  onRefresh: () => void;
}

export const DashboardPage: React.FC<DashboardPageProps> = ({
  status,
  onNavigate,
  onRefresh,
}) => {
  const pt = status?.playerTelemetry ?? null;
  const lap = status?.playerLapData ?? null;
  const session = status?.currentSession ?? null;
  const header = status?.lastHeader ?? null;
  const connected = status?.gameConnected ?? false;

  const throttlePct = pt ? Math.round(pt.throttle * 100) : 0;
  const brakePct = pt ? Math.round(pt.brake * 100) : 0;

  // F1 UDP spec tyre index order: [0]=RL, [1]=RR, [2]=FL, [3]=FR
  const tyresSurf = pt?.tyresSurfaceTemperatureCelsius ?? null;
  const tyresInner = pt?.tyresInnerTemperatureCelsius ?? null;

  const handleResetCounters = async () => {
    await telemetryApi.resetStats();
    onRefresh();
  };

  return (
    <div className="space-y-4 md:space-y-6">
      {/* Top Status & Session Header Strip */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3 md:gap-4">
        <div className="bg-telemetry-panel border border-telemetry-border p-3 md:p-4">
          <div className="flex items-center justify-between text-[10px] md:text-xs font-mono text-telemetry-muted mb-1">
            <span>CONEXÃO UDP</span>
            <Radio className={`w-3.5 h-3.5 md:w-4 md:h-4 ${connected ? 'text-telemetry-emerald' : 'text-telemetry-amber'}`} />
          </div>
          <div className="text-sm md:text-lg font-mono font-bold tracking-tight flex items-center gap-1.5">
            <span
              className={`w-2 h-2 md:w-2.5 md:h-2.5 rounded-full shrink-0 ${
                connected ? 'bg-telemetry-emerald' : 'bg-telemetry-amber'
              }`}
            />
            <span className="truncate">{connected ? 'ATIVA' : 'AGUARDANDO'}</span>
          </div>
          <div className="text-[10px] md:text-[11px] font-mono text-telemetry-muted mt-1 truncate">
            {status?.bindAddress ?? '0.0.0.0'}:{status?.port ?? 20777}
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-3 md:p-4">
          <div className="flex items-center justify-between text-[10px] md:text-xs font-mono text-telemetry-muted mb-1">
            <span>SESSÃO</span>
            <Activity className="w-3.5 h-3.5 md:w-4 md:h-4 text-telemetry-red" />
          </div>
          <div className="text-sm md:text-lg font-mono font-bold text-white truncate">
            {session ? session.sessionTypeName.toUpperCase() : 'STANDBY'}
          </div>
          <div className="text-[10px] md:text-[11px] font-mono text-telemetry-muted mt-1 truncate">
            Clima: {session ? session.weatherName : '---'}
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-3 md:p-4">
          <div className="flex items-center justify-between text-[10px] md:text-xs font-mono text-telemetry-muted mb-1">
            <span>CIRCUITO</span>
            <MapPin className="w-3.5 h-3.5 md:w-4 md:h-4 text-telemetry-red" />
          </div>
          <div className="text-sm md:text-lg font-mono font-bold text-white truncate">
            {session ? session.trackName.toUpperCase() : 'SEM PISTA'}
          </div>
          <div className="text-[10px] md:text-[11px] font-mono text-telemetry-muted mt-1 truncate">
            Pista: {session ? `${session.trackTemperatureCelsius}°C` : '---'} | Ar:{' '}
            {session ? `${session.airTemperatureCelsius}°C` : '---'}
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-3 md:p-4">
          <div className="flex items-center justify-between text-[10px] md:text-xs font-mono text-telemetry-muted mb-1">
            <span>PACOTES RX</span>
            <button
              onClick={handleResetCounters}
              title="Zerar contadores"
              className="text-telemetry-muted hover:text-white flex items-center gap-1"
            >
              <RotateCcw className="w-3 h-3 md:w-3.5 md:h-3.5" />
              <span>RESET</span>
            </button>
          </div>
          <div className="text-sm md:text-lg font-mono font-bold text-white truncate">
            {(status?.validPacketsReceived ?? 0).toLocaleString('pt-BR')}
          </div>
          <div className="text-[10px] md:text-[11px] font-mono text-telemetry-muted mt-1 truncate">
            {status?.packetsPerSecond?.toFixed(0) ?? 0} pkt/s | Inv: {status?.invalidPacketsReceived ?? 0}
          </div>
        </div>
      </div>

      {/* Standby / No Telemetry Banner when Xbox hasn't sent packets yet */}
      {!connected && (
        <div className="bg-telemetry-panelAlt border-l-4 border-telemetry-red p-4 flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
          <div className="flex items-start gap-3">
            <AlertCircle className="w-5 h-5 text-telemetry-red shrink-0 mt-0.5" />
            <div>
              <h3 className="text-xs font-mono font-bold uppercase tracking-wider text-white">
                RECEPTOR UDP ATIVO NA PORTA {status?.port ?? 20777} — AGUARDANDO CONEXÃO REAL DO F1 25
              </h3>
              <p className="text-xs text-telemetry-muted mt-1">
                Nenhum dado fictício ou simulação está ativo. Configure o IP deste computador nas opções de Telemetria UDP do EA SPORTS F1 25 no seu Xbox Series S para iniciar a leitura em tempo real.
              </p>
            </div>
          </div>
          <button
            onClick={() => onNavigate('settings')}
            className="px-3 py-1.5 bg-telemetry-red hover:bg-telemetry-redDark text-white text-xs font-mono uppercase tracking-wider font-semibold shrink-0 transition-colors"
          >
            CONFIGURAR REDE UDP
          </button>
        </div>
      )}

      {/* Voice Engineer Live Radio Control Panel */}
      <VoiceEngineerPanel onNavigate={onNavigate} />

      {/* Primary Engineering Telemetry Grid: Speed, Gear, RPM, Pedals, Lap Times & Tyres */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Center-Left: Speed, Gear, RPM, Throttle & Brake (5 cols) */}
        <div className="lg:col-span-5 bg-telemetry-panel border border-telemetry-border p-5 flex flex-col justify-between space-y-5">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-3">
            <span className="text-xs font-mono uppercase tracking-wider text-telemetry-muted flex items-center gap-2">
              <Gauge className="w-4 h-4 text-telemetry-red" />
              POWERTRAIN & PEDALS (CAR #{header?.playerCarIndex ?? '--'})
            </span>
            <span
              className={`text-[11px] font-mono px-2 py-0.5 border ${
                pt?.drsActive
                  ? 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald font-bold'
                  : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
              }`}
            >
              DRS: {pt ? (pt.drsActive ? 'OPEN' : 'CLOSED') : '---'}
            </span>
          </div>

          {/* Rev Lights Bar */}
          <div>
            <div className="flex justify-between text-[11px] font-mono text-telemetry-muted mb-1">
              <span>ENGINE RPM</span>
              <span className="text-white font-bold">
                {pt ? `${pt.engineRpm.toLocaleString('pt-BR')} RPM` : '--- RPM'}
              </span>
            </div>
            <div className="w-full h-3 bg-telemetry-bg border border-telemetry-border overflow-hidden flex">
              <div
                className="h-full bg-telemetry-red transition-all duration-75"
                style={{ width: `${pt ? Math.min(100, pt.revLightsPercent) : 0}%` }}
              />
            </div>
          </div>

          {/* Digital Speed & Gear Readout */}
          <div className="grid grid-cols-2 gap-4 py-2">
            <div className="bg-telemetry-bg border border-telemetry-border p-4 text-center">
              <span className="text-[11px] font-mono text-telemetry-muted block uppercase">
                VELOCIDADE (KM/H)
              </span>
              <span className="text-5xl font-mono font-extrabold text-white tracking-tight mt-1 block">
                {pt ? pt.speedKmh : '---'}
              </span>
            </div>

            <div className="bg-telemetry-bg border border-telemetry-border p-4 text-center">
              <span className="text-[11px] font-mono text-telemetry-muted block uppercase">
                MARCHA
              </span>
              <span className="text-5xl font-mono font-extrabold text-telemetry-red tracking-tight mt-1 block">
                {pt ? formatGear(pt.gear) : '-'}
              </span>
            </div>
          </div>

          {/* Throttle & Brake Telemetry Bars */}
          <div className="space-y-3 pt-1">
            <div>
              <div className="flex justify-between text-xs font-mono mb-1">
                <span className="text-telemetry-muted">ACELERADOR (THROTTLE)</span>
                <span className="text-telemetry-emerald font-bold">
                  {pt ? `${throttlePct}%` : '---'}
                </span>
              </div>
              <div className="w-full h-3.5 bg-telemetry-bg border border-telemetry-border">
                <div
                  className="h-full bg-telemetry-emerald transition-all duration-75"
                  style={{ width: `${throttlePct}%` }}
                />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs font-mono mb-1">
                <span className="text-telemetry-muted">FREIO (BRAKE)</span>
                <span className="text-telemetry-red font-bold">
                  {pt ? `${brakePct}%` : '---'}
                </span>
              </div>
              <div className="w-full h-3.5 bg-telemetry-bg border border-telemetry-border">
                <div
                  className="h-full bg-telemetry-red transition-all duration-75"
                  style={{ width: `${brakePct}%` }}
                />
              </div>
            </div>
          </div>
        </div>

        {/* Center-Right: Lap Timing & Delta + Tyre Temperatures (7 cols) */}
        <div className="lg:col-span-7 grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Lap Timing Panel */}
          <div className="bg-telemetry-panel border border-telemetry-border p-5 flex flex-col justify-between">
            <div className="flex items-center justify-between border-b border-telemetry-border pb-3">
              <span className="text-xs font-mono uppercase tracking-wider text-telemetry-muted flex items-center gap-2">
                <Clock className="w-4 h-4 text-telemetry-red" />
                CRONOMETRAGEM & VOLTAS
              </span>
              <span className="text-xs font-mono text-white font-bold">
                {lap ? `VOLTA ${lap.currentLapNum} // P${lap.carPosition}` : 'VOLTA --'}
              </span>
            </div>

            <div className="space-y-4 my-4">
              <div className="bg-telemetry-bg border border-telemetry-border p-3.5 flex items-center justify-between">
                <span className="text-xs font-mono text-telemetry-muted">TEMPO DA VOLTA ATUAL</span>
                <span className="text-2xl font-mono font-bold text-white">
                  {formatLapTimeMs(lap?.currentLapTimeInMs)}
                </span>
              </div>

              <div className="bg-telemetry-bg border border-telemetry-border p-3.5 flex items-center justify-between">
                <span className="text-xs font-mono text-telemetry-muted">ÚLTIMA VOLTA</span>
                <span className="text-xl font-mono font-semibold text-white">
                  {formatLapTimeMs(lap?.lastLapTimeInMs)}
                </span>
              </div>

              <div className="bg-telemetry-bg border border-telemetry-border p-3.5 flex items-center justify-between">
                <span className="text-xs font-mono text-telemetry-muted">MELHOR VOLTA (SESSÃO)</span>
                <span className="text-xl font-mono font-bold text-telemetry-emerald">
                  {formatLapTimeMs(status?.bestLapTimeMs)}
                </span>
              </div>

              <div className="bg-telemetry-bg border border-telemetry-border p-3.5 flex items-center justify-between">
                <span className="text-xs font-mono text-telemetry-muted">DELTA DE TEMPO</span>
                <span
                  className={`text-xl font-mono font-bold ${
                    status?.deltaToBestLapMs == null
                      ? 'text-telemetry-muted'
                      : status.deltaToBestLapMs <= 0
                      ? 'text-telemetry-emerald'
                      : 'text-telemetry-red'
                  }`}
                >
                  {formatDeltaMs(status?.deltaToBestLapMs)}
                </span>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-2 text-xs font-mono border-t border-telemetry-border pt-3">
              <div>
                <span className="text-telemetry-muted block text-[10px]">SETOR 1</span>
                <span className="text-white">{formatLapTimeMs(lap?.sector1TimeMs)}</span>
              </div>
              <div>
                <span className="text-telemetry-muted block text-[10px]">SETOR 2</span>
                <span className="text-white">{formatLapTimeMs(lap?.sector2TimeMs)}</span>
              </div>
            </div>
          </div>

          {/* Tyre Temperatures Panel */}
          <div className="bg-telemetry-panel border border-telemetry-border p-5 flex flex-col justify-between">
            <div className="flex items-center justify-between border-b border-telemetry-border pb-3">
              <span className="text-xs font-mono uppercase tracking-wider text-telemetry-muted flex items-center gap-2">
                <Flame className="w-4 h-4 text-telemetry-red" />
                TEMPERATURA DOS PNEUS (°C)
              </span>
              <span className="text-[11px] font-mono text-telemetry-muted">
                SUP. / CARCAÇA
              </span>
            </div>

            {/* 4-Wheel Layout: FL (index 2), FR (index 3), RL (index 0), RR (index 1) */}
            <div className="grid grid-cols-2 gap-4 my-4">
              {/* Front Left (Index 2) */}
              <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
                <div className="flex justify-between text-[11px] font-mono text-telemetry-muted mb-1">
                  <span>FL (DIANT. ESQ)</span>
                  <span>{pt ? `${pt.tyresPressurePsi[2]?.toFixed(1)} PSI` : '-- PSI'}</span>
                </div>
                <div className="text-2xl font-mono font-bold text-white">
                  {tyresSurf ? `${tyresSurf[2]}°C` : '---'}
                </div>
                <div className="text-[11px] font-mono text-telemetry-muted mt-1">
                  Interna: {tyresInner ? `${tyresInner[2]}°C` : '---'}
                </div>
              </div>

              {/* Front Right (Index 3) */}
              <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
                <div className="flex justify-between text-[11px] font-mono text-telemetry-muted mb-1">
                  <span>FR (DIANT. DIR)</span>
                  <span>{pt ? `${pt.tyresPressurePsi[3]?.toFixed(1)} PSI` : '-- PSI'}</span>
                </div>
                <div className="text-2xl font-mono font-bold text-white">
                  {tyresSurf ? `${tyresSurf[3]}°C` : '---'}
                </div>
                <div className="text-[11px] font-mono text-telemetry-muted mt-1">
                  Interna: {tyresInner ? `${tyresInner[3]}°C` : '---'}
                </div>
              </div>

              {/* Rear Left (Index 0) */}
              <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
                <div className="flex justify-between text-[11px] font-mono text-telemetry-muted mb-1">
                  <span>RL (TRAS. ESQ)</span>
                  <span>{pt ? `${pt.tyresPressurePsi[0]?.toFixed(1)} PSI` : '-- PSI'}</span>
                </div>
                <div className="text-2xl font-mono font-bold text-white">
                  {tyresSurf ? `${tyresSurf[0]}°C` : '---'}
                </div>
                <div className="text-[11px] font-mono text-telemetry-muted mt-1">
                  Interna: {tyresInner ? `${tyresInner[0]}°C` : '---'}
                </div>
              </div>

              {/* Rear Right (Index 1) */}
              <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
                <div className="flex justify-between text-[11px] font-mono text-telemetry-muted mb-1">
                  <span>RR (TRAS. DIR)</span>
                  <span>{pt ? `${pt.tyresPressurePsi[1]?.toFixed(1)} PSI` : '-- PSI'}</span>
                </div>
                <div className="text-2xl font-mono font-bold text-white">
                  {tyresSurf ? `${tyresSurf[1]}°C` : '---'}
                </div>
                <div className="text-[11px] font-mono text-telemetry-muted mt-1">
                  Interna: {tyresInner ? `${tyresInner[1]}°C` : '---'}
                </div>
              </div>
            </div>

            <div className="flex items-center justify-between text-xs font-mono border-t border-telemetry-border pt-3">
              <span className="text-telemetry-muted">TEMP. MOTOR (PU):</span>
              <span className="text-white font-bold">
                {pt ? `${pt.engineTemperatureCelsius}°C` : '---'}
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Official F1 25 Packet Header Decoder & Packet Type Identification Monitor */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Decoded 29-Byte F1 25 PacketHeader Inspector (5 cols) */}
        <div className="lg:col-span-5 bg-telemetry-panel border border-telemetry-border p-5">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-3 mb-4">
            <span className="text-xs font-mono uppercase tracking-wider text-telemetry-muted flex items-center gap-2">
              <Cpu className="w-4 h-4 text-telemetry-red" />
              DECODIFICAÇÃO DO CABEÇALHO F1 25 (29 BYTES / LITTLE-ENDIAN)
            </span>
          </div>

          {header ? (
            <div className="grid grid-cols-2 gap-3 text-xs font-mono">
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_packetFormat (uint16)</span>
                <span className="text-white font-bold">{header.packetFormat}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_gameYear (uint8)</span>
                <span className="text-white font-bold">F1 {header.gameYear}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_gameVersion (uint8.uint8)</span>
                <span className="text-white font-bold">v{header.gameVersionFormatted}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_packetId / Version</span>
                <span className="text-telemetry-red font-bold">
                  ID {header.packetId} ({header.packetTypeName}) v{header.packetVersion}
                </span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5 col-span-2">
                <span className="text-telemetry-muted block text-[10px]">m_sessionUID (uint64)</span>
                <span className="text-white font-bold">{header.sessionUidUnsigned}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_sessionTime (float)</span>
                <span className="text-white font-bold">{header.sessionTime.toFixed(3)}s</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_frameIdentifier (uint32)</span>
                <span className="text-white font-bold">#{header.frameIdentifier}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_playerCarIndex (uint8)</span>
                <span className="text-white font-bold">Car #{header.playerCarIndex}</span>
              </div>
              <div className="bg-telemetry-bg border border-telemetry-border p-2.5">
                <span className="text-telemetry-muted block text-[10px]">m_secondaryPlayerCarIndex</span>
                <span className="text-white font-bold">{header.secondaryPlayerCarIndex}</span>
              </div>
            </div>
          ) : (
            <div className="h-56 bg-telemetry-bg border border-telemetry-border flex flex-col items-center justify-center text-center p-6 font-mono">
              <ShieldCheck className="w-8 h-8 text-telemetry-muted mb-2" />
              <span className="text-xs text-white font-bold uppercase">
                NENHUM CABEÇALHO DECODIFICADO AINDA
              </span>
              <span className="text-[11px] text-telemetry-muted mt-1 max-w-sm">
                Assim que o primeiro pacote UDP válido de 29+ bytes chegar na porta{' '}
                {status?.port ?? 20777}, todos os campos oficiais do PacketHeader serão exibidos aqui.
              </span>
            </div>
          )}
        </div>

        {/* Identified Packets Breakdown Table (7 cols) */}
        <div className="lg:col-span-7 bg-telemetry-panel border border-telemetry-border p-5">
          <div className="flex items-center justify-between border-b border-telemetry-border pb-3 mb-4">
            <span className="text-xs font-mono uppercase tracking-wider text-telemetry-muted">
              IDENTIFICAÇÃO E CONTAGEM DE PACOTES UDP POR TIPO (ESPECIFICAÇÃO F1 25)
            </span>
            <span className="text-[11px] font-mono text-telemetry-muted">
              Último RX: {formatIsoTime(status?.lastPacketReceivedAt)}
            </span>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2.5 font-mono text-xs">
            {status?.packetCountsByType ? (
              Object.entries(status.packetCountsByType).map(([packetName, count]) => {
                const isActive = count > 0;
                return (
                  <div
                    key={packetName}
                    className={`p-2.5 border ${
                      isActive
                        ? 'bg-telemetry-panelAlt border-telemetry-red/60 text-white'
                        : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
                    }`}
                  >
                    <div className="text-[10px] truncate uppercase">{packetName}</div>
                    <div
                      className={`text-base font-bold mt-0.5 ${
                        isActive ? 'text-white' : 'text-telemetry-muted'
                      }`}
                    >
                      {count.toLocaleString('pt-BR')}
                    </div>
                  </div>
                );
              })
            ) : (
              <div className="col-span-4 text-center py-8 text-telemetry-muted">
                Carregando contadores do receptor UDP...
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
