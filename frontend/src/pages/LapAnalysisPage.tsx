import React from 'react';
import {
  AlertTriangle,
  Award,
  CheckCircle2,
  Clock,
  Disc,
  TrendingDown,
  XCircle,
} from 'lucide-react';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { ReceiverStatusDto } from '../types/telemetry';
import { formatDeltaMs, formatLapTimeMs, formatSectorMs } from '../utils/formatters';

interface LapAnalysisPageProps {
  status: ReceiverStatusDto | null;
}

export const LapAnalysisPage: React.FC<LapAnalysisPageProps> = ({ status }) => {
  const history = status?.playerSessionHistory ?? null;
  const laps = history?.laps ?? [];
  const validLaps = laps.filter((l) => l.lapValid && l.lapTimeMs > 0);
  const potentialGainMs =
    history?.bestLapTimeMs != null && history?.theoreticalBestLapMs != null
      ? Math.max(0, history.bestLapTimeMs - history.theoreticalBestLapMs)
      : null;

  const chartData = validLaps.map((lap) => ({
    lap: `V${lap.lapNumber}`,
    seconds: Number((lap.lapTimeMs / 1000).toFixed(3)),
    formatted: formatLapTimeMs(lap.lapTimeMs),
  }));

  return (
    <div className="space-y-6 font-mono">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs text-telemetry-red uppercase tracking-widest block">
            LAP ANALYSIS // PACKET SESSION HISTORY (ID 11)
          </span>
          <h2 className="text-xl font-bold uppercase text-white">
            ANÁLISE DE VOLTAS, SETORES & VOLTA TEÓRICA
          </h2>
        </div>

        <div className="flex items-center gap-2 text-xs">
          {status?.activeSimulator && (
            <span className="px-3 py-1.5 bg-telemetry-panelAlt border border-telemetry-emerald text-telemetry-emerald font-bold uppercase">
              {status.activeSimulator}
            </span>
          )}
          <span className="px-3 py-1.5 bg-telemetry-panel border border-telemetry-border text-telemetry-muted">
            VOLTAS REGISTRADAS: <strong className="text-white">{laps.length}</strong>
          </span>
        </div>
      </div>

      {/* Summary KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-telemetry-panel border border-telemetry-border p-4">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>MELHOR VOLTA VÁLIDA</span>
            <Award className="w-4 h-4 text-telemetry-emerald" />
          </div>
          <div className="text-2xl font-bold text-telemetry-emerald">
            {formatLapTimeMs(history?.bestLapTimeMs ?? status?.bestLapTimeMs ?? null)}
          </div>
          <div className="text-[10px] text-telemetry-muted mt-1">
            {history?.bestLapTimeLapNum ? `Registrada na Volta ${history.bestLapTimeLapNum}` : 'Aguardando volta válida'}
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-4">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>MELHOR VOLTA TEÓRICA</span>
            <Clock className="w-4 h-4 text-purple-400" />
          </div>
          <div className="text-2xl font-bold text-purple-400">
            {formatLapTimeMs(history?.theoreticalBestLapMs ?? null)}
          </div>
          <div className="text-[10px] text-telemetry-muted mt-1">
            Soma dos melhores S1 + S2 + S3 válidos
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-4">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>POTENCIAL DE GANHO</span>
            <TrendingDown className="w-4 h-4 text-telemetry-amber" />
          </div>
          <div className="text-2xl font-bold text-telemetry-amber">
            {potentialGainMs != null ? `-${(potentialGainMs / 1000).toFixed(3)}s` : '---'}
          </div>
          <div className="text-[10px] text-telemetry-muted mt-1">
            Diferença entre melhor volta e teórica
          </div>
        </div>

        <div className="bg-telemetry-panel border border-telemetry-border p-4">
          <div className="flex items-center justify-between text-[10px] text-telemetry-muted uppercase mb-1">
            <span>MELHORES SETORES</span>
            <Disc className="w-4 h-4 text-telemetry-red" />
          </div>
          <div className="grid grid-cols-3 gap-2 mt-1 text-xs">
            <div>
              <span className="text-[10px] text-telemetry-muted block">S1</span>
              <strong className="text-white">{formatSectorMs(history?.bestSector1Ms ?? null)}</strong>
            </div>
            <div>
              <span className="text-[10px] text-telemetry-muted block">S2</span>
              <strong className="text-white">{formatSectorMs(history?.bestSector2Ms ?? null)}</strong>
            </div>
            <div>
              <span className="text-[10px] text-telemetry-muted block">S3</span>
              <strong className="text-white">{formatSectorMs(history?.bestSector3Ms ?? null)}</strong>
            </div>
          </div>
        </div>
      </div>

      {/* Tyre Stints */}
      {history && history.tyreStints.length > 0 && (
        <div className="bg-telemetry-panel border border-telemetry-border p-4 flex flex-wrap items-center gap-3">
          <span className="text-xs text-telemetry-muted uppercase font-bold">STINTS DE PNEUS:</span>
          {history.tyreStints.map((stint, idx) => (
            <span
              key={`${stint.visualCompound}-${idx}`}
              className="px-3 py-1 bg-telemetry-bg border border-telemetry-border text-xs text-white"
            >
              Stint {idx + 1}: <strong>{stint.visualCompoundName}</strong>{' '}
              <span className="text-telemetry-muted">
                ({stint.endLap === 255 ? 'Atual' : `até V${stint.endLap}`})
              </span>
            </span>
          ))}
        </div>
      )}

      {/* Lap Time Evolution Chart */}
      {chartData.length >= 2 && (
        <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
          <div className="text-xs font-bold uppercase text-white">
            EVOLUÇÃO DE RITMO POR VOLTA VÁLIDA (SEGUNDOS)
          </div>
          <div className="h-56 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid stroke="#222631" strokeDasharray="3 3" />
                <XAxis dataKey="lap" stroke="#9ca3af" fontSize={11} />
                <YAxis
                  stroke="#9ca3af"
                  fontSize={11}
                  domain={['dataMin - 0.5', 'dataMax + 0.5']}
                  tickFormatter={(v: number) => `${v.toFixed(1)}s`}
                />
                <Tooltip
                  contentStyle={{
                    backgroundColor: '#111318',
                    border: '1px solid #2b303d',
                    fontSize: '12px',
                  }}
                  formatter={(value: number) => [`${value.toFixed(3)}s`, 'Tempo']}
                />
                <Line
                  type="monotone"
                  dataKey="seconds"
                  stroke="#10b981"
                  strokeWidth={2}
                  dot={{ r: 3, fill: '#10b981' }}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      {/* Lap Table */}
      {laps.length === 0 ? (
        <div className="bg-telemetry-panel border border-telemetry-border p-10 text-center space-y-2">
          <AlertTriangle className="w-8 h-8 text-telemetry-amber mx-auto" />
          <div className="text-sm font-bold text-white uppercase">
            AGUARDANDO PACOTE SESSION HISTORY (PACKET ID 11 — 1460 BYTES)
          </div>
          <p className="text-xs text-telemetry-muted max-w-lg mx-auto">
            Assim que você completar voltas no EA SPORTS F1 25, o histórico oficial de voltas, setores (S1/S2/S3), validade de track limits, volta teórica e stints de pneus aparecerão automaticamente aqui.
          </p>
        </div>
      ) : (
        <div className="bg-telemetry-panel border border-telemetry-border overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-telemetry-panelAlt border-b border-telemetry-border text-telemetry-muted uppercase">
              <tr>
                <th className="p-3">VOLTA</th>
                <th className="p-3">SETOR 1</th>
                <th className="p-3">SETOR 2</th>
                <th className="p-3">SETOR 3</th>
                <th className="p-3">TEMPO TOTAL</th>
                <th className="p-3">DELTA P/ MELHOR</th>
                <th className="p-3">VALIDADE</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-telemetry-border">
              {laps.map((lap) => {
                const isBestLap = history?.bestLapTimeMs != null && lap.lapTimeMs === history.bestLapTimeMs && lap.lapValid;
                const isBestS1 = history?.bestSector1Ms != null && lap.sector1Ms === history.bestSector1Ms && lap.sector1Valid;
                const isBestS2 = history?.bestSector2Ms != null && lap.sector2Ms === history.bestSector2Ms && lap.sector2Valid;
                const isBestS3 = history?.bestSector3Ms != null && lap.sector3Ms === history.bestSector3Ms && lap.sector3Valid;
                const delta =
                  history?.bestLapTimeMs != null && lap.lapTimeMs > 0
                    ? lap.lapTimeMs - history.bestLapTimeMs
                    : null;

                return (
                  <tr key={lap.lapNumber} className="hover:bg-telemetry-panelAlt/40">
                    <td className="p-3 font-bold text-white">V{lap.lapNumber}</td>
                    <td className={`p-3 ${isBestS1 ? 'text-purple-400 font-bold' : 'text-white'}`}>
                      {formatSectorMs(lap.sector1Ms > 0 ? lap.sector1Ms : null)}
                    </td>
                    <td className={`p-3 ${isBestS2 ? 'text-purple-400 font-bold' : 'text-white'}`}>
                      {formatSectorMs(lap.sector2Ms > 0 ? lap.sector2Ms : null)}
                    </td>
                    <td className={`p-3 ${isBestS3 ? 'text-purple-400 font-bold' : 'text-white'}`}>
                      {formatSectorMs(lap.sector3Ms > 0 ? lap.sector3Ms : null)}
                    </td>
                    <td className={`p-3 font-bold ${isBestLap ? 'text-telemetry-emerald' : 'text-white'}`}>
                      {formatLapTimeMs(lap.lapTimeMs > 0 ? lap.lapTimeMs : null)}
                    </td>
                    <td className={`p-3 ${delta === 0 ? 'text-telemetry-emerald font-bold' : 'text-telemetry-muted'}`}>
                      {delta != null ? (delta === 0 ? 'MELHOR' : formatDeltaMs(delta)) : '---'}
                    </td>
                    <td className="p-3">
                      {lap.lapValid ? (
                        <span className="inline-flex items-center gap-1 text-telemetry-emerald text-[11px]">
                          <CheckCircle2 className="w-3.5 h-3.5" /> VÁLIDA
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 text-telemetry-red text-[11px]">
                          <XCircle className="w-3.5 h-3.5" /> INVÁLIDA
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
