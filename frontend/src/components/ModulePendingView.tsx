import React from 'react';
import { AlertTriangle, Cpu, Radio } from 'lucide-react';
import { NavigationTab, ReceiverStatusDto } from '../types/telemetry';

interface ModulePendingViewProps {
  title: string;
  subtitle: string;
  requiredPacketName: string;
  requiredPacketId: number;
  requiredPacketSize2025: number;
  plannedMetrics: string[];
  status: ReceiverStatusDto | null;
  onNavigateSettings: (tab: NavigationTab) => void;
}

export const ModulePendingView: React.FC<ModulePendingViewProps> = ({
  title,
  subtitle,
  requiredPacketName,
  requiredPacketId,
  requiredPacketSize2025,
  plannedMetrics,
  status,
  onNavigateSettings,
}) => {
  const packetCount = status?.packetCountsByType?.[requiredPacketName] ?? 0;

  return (
    <div className="space-y-6">
      <div className="border-b border-telemetry-border pb-4 flex items-center justify-between">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            {subtitle}
          </span>
          <h2 className="text-xl font-bold font-mono uppercase text-white">{title}</h2>
        </div>

        <span className="px-2.5 py-1 bg-telemetry-panelAlt border border-telemetry-amber/50 text-telemetry-amber text-xs font-mono uppercase">
          ETAPA 2 // AGUARDANDO STREAM COMPLETO
        </span>
      </div>

      <div className="bg-telemetry-panel border border-telemetry-border p-6 space-y-4">
        <div className="flex items-start gap-3">
          <AlertTriangle className="w-5 h-5 text-telemetry-amber shrink-0 mt-0.5" />
          <div className="space-y-1 font-mono">
            <h3 className="text-sm font-bold text-white uppercase">
              ESTADO DE INDISPONIBILIDADE — NENHUM DADO FICTÍCIO EXIBIDO
            </h3>
            <p className="text-xs text-telemetry-muted leading-relaxed">
              Conforme as diretrizes de engenharia determinística do Race Engineer, este módulo não apresenta conclusões ou gráficos sem telemetria real suficiente. Nesta Primeira Entrega, o receptor UDP já identifica e contabiliza o pacote oficial{' '}
              <strong className="text-white">
                {requiredPacketName} (Packet ID {requiredPacketId}, {requiredPacketSize2025} bytes)
              </strong>
              .
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 pt-2 font-mono text-xs">
          <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
            <span className="text-telemetry-muted block text-[10px]">PACOTE OFICIAL REQUERIDO</span>
            <span className="text-white font-bold">
              {requiredPacketName} (ID {requiredPacketId})
            </span>
          </div>

          <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
            <span className="text-telemetry-muted block text-[10px]">TAMANHO BINÁRIO (FORMATO 2025)</span>
            <span className="text-white font-bold">{requiredPacketSize2025} bytes (Little-Endian)</span>
          </div>

          <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
            <span className="text-telemetry-muted block text-[10px]">PACOTES RECEBIDOS NA SESSÃO</span>
            <span className="text-telemetry-emerald font-bold">
              {packetCount.toLocaleString('pt-BR')} pacotes
            </span>
          </div>
        </div>

        <div className="pt-3 border-t border-telemetry-border">
          <span className="text-xs font-mono text-telemetry-muted uppercase block mb-2 flex items-center gap-1.5">
            <Cpu className="w-3.5 h-3.5 text-telemetry-red" />
            PARÂMETROS TÉCNICOS MAPEADOS PARA DECODIFICAÇÃO DE PAYLOAD:
          </span>
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2 text-xs font-mono">
            {plannedMetrics.map((metric) => (
              <div
                key={metric}
                className="p-2 bg-telemetry-bg border border-telemetry-border text-telemetry-muted"
              >
                {metric}
              </div>
            ))}
          </div>
        </div>

        <div className="pt-2 flex justify-end">
          <button
            onClick={() => onNavigateSettings('settings')}
            className="px-3 py-1.5 bg-telemetry-panelAlt border border-telemetry-border hover:border-telemetry-red text-xs font-mono uppercase text-white flex items-center gap-2"
          >
            <Radio className="w-3.5 h-3.5 text-telemetry-red" />
            VERIFICAR CONFIGURAÇÃO DO RECEPTOR UDP
          </button>
        </div>
      </div>
    </div>
  );
};
