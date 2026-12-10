import React from 'react';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { Activity, Trash2 } from 'lucide-react';
import { ReceiverStatusDto, TelemetrySamplePoint } from '../types/telemetry';

interface LiveTelemetryPageProps {
  status: ReceiverStatusDto | null;
  samples: TelemetrySamplePoint[];
  onClearTrace: () => void;
}

export const LiveTelemetryPage: React.FC<LiveTelemetryPageProps> = ({
  status,
  samples,
  onClearTrace,
}) => {
  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            REAL-TIME TELEMETRY TRACE
          </span>
          <h2 className="text-xl font-bold font-mono uppercase text-white">
            TELEMETRIA EM TEMPO REAL (VELOCIDADE, ACELERADOR, FREIO, RPM, MARCHA)
          </h2>
        </div>

        <button
          onClick={onClearTrace}
          className="px-3 py-2 text-xs font-mono uppercase bg-telemetry-panel border border-telemetry-border text-telemetry-muted hover:text-white flex items-center gap-2"
        >
          <Trash2 className="w-3.5 h-3.5" /> LIMPAR BUFFER
        </button>
      </div>

      {samples.length === 0 ? (
        <div className="bg-telemetry-panel border border-telemetry-border p-12 text-center font-mono space-y-2">
          <Activity className="w-8 h-8 text-telemetry-red mx-auto mb-2" />
          <div className="text-sm text-white font-bold uppercase">
            AGUARDANDO PACOTES CAR TELEMETRY (ID 6) DO F1 25
          </div>
          <p className="text-xs text-telemetry-muted max-w-lg mx-auto">
            Nenhum dado simulado é exibido. Assim que o receptor UDP (Porta {status?.port ?? 20777}) receber pacotes reais de telemetria do jogo, os gráficos de Velocidade, Acelerador/Freio e RPM serão traçados automaticamente.
          </p>
        </div>
      ) : (
        <div className="space-y-6">
          {/* Speed Trace */}
          <div className="bg-telemetry-panel border border-telemetry-border p-4">
            <div className="text-xs font-mono text-telemetry-muted uppercase mb-3">
              VELOCIDADE (KM/H) POR DISTÂNCIA (M)
            </div>
            <div className="h-52">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={samples}>
                  <CartesianGrid stroke="#262a34" strokeDasharray="3 3" />
                  <XAxis dataKey="distance" stroke="#8e95a5" tick={{ fontSize: 11 }} />
                  <YAxis domain={[0, 360]} stroke="#8e95a5" tick={{ fontSize: 11 }} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#13151a',
                      borderColor: '#262a34',
                      fontSize: '12px',
                    }}
                  />
                  <Line
                    type="monotone"
                    dataKey="speed"
                    stroke="#e10600"
                    strokeWidth={2}
                    dot={false}
                    isAnimationActive={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>

          {/* Throttle & Brake Trace */}
          <div className="bg-telemetry-panel border border-telemetry-border p-4">
            <div className="text-xs font-mono text-telemetry-muted uppercase mb-3">
              ACELERADOR (%) & FREIO (%) POR DISTÂNCIA (M)
            </div>
            <div className="h-52">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={samples}>
                  <CartesianGrid stroke="#262a34" strokeDasharray="3 3" />
                  <XAxis dataKey="distance" stroke="#8e95a5" tick={{ fontSize: 11 }} />
                  <YAxis domain={[0, 100]} stroke="#8e95a5" tick={{ fontSize: 11 }} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#13151a',
                      borderColor: '#262a34',
                      fontSize: '12px',
                    }}
                  />
                  <Line
                    type="monotone"
                    dataKey="throttle"
                    stroke="#10b981"
                    strokeWidth={2}
                    dot={false}
                    isAnimationActive={false}
                  />
                  <Line
                    type="monotone"
                    dataKey="brake"
                    stroke="#e10600"
                    strokeWidth={2}
                    dot={false}
                    isAnimationActive={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>

          {/* RPM & Gear Trace */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="bg-telemetry-panel border border-telemetry-border p-4">
              <div className="text-xs font-mono text-telemetry-muted uppercase mb-3">
                ENGINE RPM POR DISTÂNCIA
              </div>
              <div className="h-44">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={samples}>
                    <CartesianGrid stroke="#262a34" strokeDasharray="3 3" />
                    <XAxis dataKey="distance" stroke="#8e95a5" tick={{ fontSize: 11 }} />
                    <YAxis domain={[0, 13500]} stroke="#8e95a5" tick={{ fontSize: 11 }} />
                    <Line
                      type="monotone"
                      dataKey="rpm"
                      stroke="#f59e0b"
                      strokeWidth={2}
                      dot={false}
                      isAnimationActive={false}
                    />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="bg-telemetry-panel border border-telemetry-border p-4">
              <div className="text-xs font-mono text-telemetry-muted uppercase mb-3">
                MARCHA (GEAR) POR DISTÂNCIA
              </div>
              <div className="h-44">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={samples}>
                    <CartesianGrid stroke="#262a34" strokeDasharray="3 3" />
                    <XAxis dataKey="distance" stroke="#8e95a5" tick={{ fontSize: 11 }} />
                    <YAxis domain={[-1, 8]} stroke="#8e95a5" tick={{ fontSize: 11 }} />
                    <Line
                      type="stepAfter"
                      dataKey="gear"
                      stroke="#38bdf8"
                      strokeWidth={2}
                      dot={false}
                      isAnimationActive={false}
                    />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
