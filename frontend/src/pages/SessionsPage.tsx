import React, { useEffect, useState } from 'react';
import { Database, RefreshCw } from 'lucide-react';
import { TelemetrySessionEntity } from '../types/telemetry';
import { telemetryApi } from '../services/telemetryApi';
import { formatIsoTime, formatLapTimeMs } from '../utils/formatters';

export const SessionsPage: React.FC = () => {
  const [sessions, setSessions] = useState<TelemetrySessionEntity[]>([]);
  const [loading, setLoading] = useState(true);

  const loadSessions = async () => {
    setLoading(true);
    try {
      const list = await telemetryApi.getSessions();
      setSessions(list);
    } catch {
      // Ignore error if backend is unreachable
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadSessions();
  }, []);

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            SQLITE PERSISTENCE // SESSION ARCHIVE
          </span>
          <h2 className="text-xl font-bold font-mono uppercase text-white">
            HISTÓRICO DE SESSÕES ARMAZENADAS LOCALMENTE
          </h2>
        </div>

        <button
          onClick={loadSessions}
          className="px-3 py-2 text-xs font-mono uppercase bg-telemetry-panel border border-telemetry-border text-telemetry-muted hover:text-white flex items-center gap-2"
        >
          <RefreshCw className="w-3.5 h-3.5" /> ATUALIZAR
        </button>
      </div>

      {loading ? (
        <div className="bg-telemetry-panel border border-telemetry-border p-8 text-center font-mono text-xs text-telemetry-muted">
          Consultando banco de dados SQLite local...
        </div>
      ) : sessions.length === 0 ? (
        <div className="bg-telemetry-panel border border-telemetry-border p-12 text-center font-mono space-y-2">
          <Database className="w-8 h-8 text-telemetry-muted mx-auto mb-2" />
          <div className="text-sm text-white font-bold uppercase">
            NENHUMA SESSÃO REGISTRADA NO BANCO SQLITE
          </div>
          <p className="text-xs text-telemetry-muted max-w-md mx-auto">
            Assim que o F1 25 iniciar a transmissão de pacotes UDP com um identificador de sessão válido (m_sessionUID), a sessão será automaticamente persistida no arquivo local race_engineer.db.
          </p>
        </div>
      ) : (
        <>
          {/* Mobile Session Cards */}
          <div className="md:hidden space-y-2.5 font-mono">
            {sessions.map((s) => (
              <div
                key={s.id}
                className="bg-telemetry-panel border border-telemetry-border p-3.5 space-y-2"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-bold text-white truncate">
                    {s.trackName ?? 'Aguardando PacketSession'}
                  </span>
                  <span className="text-xs text-telemetry-emerald font-bold shrink-0">
                    {formatLapTimeMs(s.bestLapTimeMs)}
                  </span>
                </div>
                <div className="grid grid-cols-2 gap-2 text-[11px] text-telemetry-muted">
                  <div>Sessão: <span className="text-white">{s.sessionTypeName ?? '---'}</span></div>
                  <div>Clima: <span className="text-white">{s.weatherName ?? '---'}</span></div>
                  <div>Pacotes: <span className="text-white">{s.totalPacketsReceived.toLocaleString('pt-BR')}</span></div>
                  <div>Último RX: <span className="text-white">{formatIsoTime(s.lastPacketAt)}</span></div>
                </div>
              </div>
            ))}
          </div>

          {/* Desktop Table */}
          <div className="hidden md:block bg-telemetry-panel border border-telemetry-border overflow-x-auto">
            <table className="w-full text-left font-mono text-xs">
              <thead className="bg-telemetry-panelAlt border-b border-telemetry-border text-telemetry-muted uppercase">
                <tr>
                  <th className="p-3">SESSION UID</th>
                  <th className="p-3">CIRCUITO</th>
                  <th className="p-3">TIPO DE SESSÃO</th>
                  <th className="p-3">CLIMA</th>
                  <th className="p-3">MELHOR VOLTA</th>
                  <th className="p-3">FORMATO / VERSÃO</th>
                  <th className="p-3">PACOTES</th>
                  <th className="p-3">ÚLTIMO RX</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-telemetry-border">
                {sessions.map((s) => (
                  <tr key={s.id} className="hover:bg-telemetry-panelAlt/40">
                    <td className="p-3 text-white font-bold">{s.sessionUid}</td>
                    <td className="p-3 text-white">{s.trackName ?? 'Aguardando PacketSession'}</td>
                    <td className="p-3 text-telemetry-muted">{s.sessionTypeName ?? '---'}</td>
                    <td className="p-3 text-telemetry-muted">{s.weatherName ?? '---'}</td>
                    <td className="p-3 text-telemetry-emerald font-bold">
                      {formatLapTimeMs(s.bestLapTimeMs)}
                    </td>
                    <td className="p-3 text-telemetry-muted">
                      UDP {s.packetFormat} (F1 {s.gameYear} v{s.gameVersion})
                    </td>
                    <td className="p-3 text-white">{s.totalPacketsReceived.toLocaleString('pt-BR')}</td>
                    <td className="p-3 text-telemetry-muted">{formatIsoTime(s.lastPacketAt)}</td>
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
