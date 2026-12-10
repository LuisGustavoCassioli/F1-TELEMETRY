import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Network,
  Play,
  RotateCcw,
  Save,
  ShieldAlert,
  Smartphone,
  Square,
  Terminal,
} from 'lucide-react';
import { ReceiverStatusDto, UdpConfigDto } from '../types/telemetry';
import { telemetryApi } from '../services/telemetryApi';
import { VoiceSettingsSection } from '../components/VoiceSettingsSection';

interface SettingsPageProps {
  status: ReceiverStatusDto | null;
  onRefresh: () => void;
}

export const SettingsPage: React.FC<SettingsPageProps> = ({ status, onRefresh }) => {
  const [config, setConfig] = useState<UdpConfigDto | null>(null);
  const [bindAddress, setBindAddress] = useState('0.0.0.0');
  const [port, setPort] = useState(20777);
  const [expectedFormat, setExpectedFormat] = useState(2025);
  const [sendRateHz, setSendRateHz] = useState(60);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    telemetryApi
      .getConfig()
      .then((data) => {
        setConfig(data);
        setBindAddress(data.bindAddress);
        setPort(data.port);
        setExpectedFormat(data.expectedFormat);
        setSendRateHz(data.sendRateHz);
      })
      .catch(() => {
        // Fallback if backend is unreachable
      });
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setFeedback(null);
    try {
      const updated = await telemetryApi.updateConfig({
        bindAddress,
        port: Number(port),
        expectedFormat: Number(expectedFormat),
        sendRateHz: Number(sendRateHz),
      });
      setConfig(updated);
      onRefresh();
      setFeedback({
        type: 'success',
        text: `Configuração UDP salva e receptor reiniciado em ${updated.bindAddress}:${updated.port}`,
      });
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Erro ao atualizar receptor UDP';
      setFeedback({ type: 'error', text: message });
    } finally {
      setSaving(false);
    }
  };

  const handleToggleReceiver = async () => {
    try {
      if (status?.receiverListening) {
        await telemetryApi.stopReceiver();
      } else {
        await telemetryApi.startReceiver();
      }
      onRefresh();
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : 'Erro ao alternar estado do receptor';
      setFeedback({ type: 'error', text: message });
    }
  };

  const handleResetStats = async () => {
    await telemetryApi.resetStats();
    onRefresh();
  };

  const primaryLocalIp = config?.detectedLocalIps?.[0] ?? '192.168.X.X';

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between border-b border-telemetry-border pb-4">
        <div>
          <span className="text-xs font-mono text-telemetry-red uppercase tracking-widest block">
            TELEMETRY NETWORK CONFIGURATION
          </span>
          <h2 className="text-xl font-bold font-mono uppercase text-white">
            CONFIGURAÇÃO DO RECEPTOR UDP // F1 25
          </h2>
        </div>

        <div className="flex items-center gap-3">
          <button
            onClick={handleToggleReceiver}
            className={`px-3 py-2 text-xs font-mono uppercase font-bold flex items-center gap-2 border ${
              status?.receiverListening
                ? 'bg-telemetry-bg border-telemetry-red text-telemetry-red hover:bg-telemetry-red hover:text-white'
                : 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald hover:bg-telemetry-emerald hover:text-black'
            } transition-colors`}
          >
            {status?.receiverListening ? (
              <>
                <Square className="w-3.5 h-3.5" /> PARAR RECEPTOR
              </>
            ) : (
              <>
                <Play className="w-3.5 h-3.5" /> INICIAR RECEPTOR
              </>
            )}
          </button>

          <button
            onClick={handleResetStats}
            className="px-3 py-2 text-xs font-mono uppercase bg-telemetry-panel border border-telemetry-border text-telemetry-muted hover:text-white flex items-center gap-2"
          >
            <RotateCcw className="w-3.5 h-3.5" /> ZERAR PACOTES
          </button>
        </div>
      </div>

      {feedback && (
        <div
          className={`p-3.5 border text-xs font-mono flex items-center gap-2 ${
            feedback.type === 'success'
              ? 'bg-telemetry-emerald/15 border-telemetry-emerald text-telemetry-emerald'
              : 'bg-telemetry-red/15 border-telemetry-red text-telemetry-red'
          }`}
        >
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{feedback.text}</span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* UDP Configuration Form (6 cols) */}
        <form
          onSubmit={handleSave}
          className="lg:col-span-6 bg-telemetry-panel border border-telemetry-border p-5 space-y-4"
        >
          <div className="flex items-center gap-2 border-b border-telemetry-border pb-3 text-xs font-mono uppercase text-telemetry-muted">
            <Network className="w-4 h-4 text-telemetry-red" />
            <span>PARÂMETROS DO SERVIDOR UDP LOCAL</span>
          </div>

          {/* Detected Local IPs on Windows */}
          <div className="bg-telemetry-bg border border-telemetry-border p-3.5">
            <span className="text-[11px] font-mono text-telemetry-muted block uppercase">
              ENDEREÇOS IPv4 LOCAIS DETECTADOS NESTE COMPUTADOR (WINDOWS 11)
            </span>
            <div className="flex flex-wrap gap-2 mt-2">
              {config?.detectedLocalIps?.map((ip) => (
                <span
                  key={ip}
                  className="px-2.5 py-1 bg-telemetry-panelAlt border border-telemetry-red/60 text-white font-mono text-xs font-bold"
                >
                  {ip}
                </span>
              ))}
            </div>
            <p className="text-[11px] text-telemetry-muted mt-2">
              Informe o IP acima no menu <strong>Configurações de Telemetria → Endereço IP UDP</strong> do F1 25 no seu Xbox Series S.
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 font-mono text-xs">
            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                IP DE ESCUTA (BIND ADDRESS)
              </label>
              <select
                value={bindAddress}
                onChange={(e) => setBindAddress(e.target.value)}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                <option value="0.0.0.0">0.0.0.0 (Todas as interfaces de rede)</option>
                <option value="127.0.0.1">127.0.0.1 (Apenas Localhost)</option>
                {config?.detectedLocalIps?.map((ip) => (
                  <option key={ip} value={ip}>
                    {ip} (Interface LAN)
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                PORTA UDP (PADRÃO 20777)
              </label>
              <input
                type="number"
                min={1024}
                max={65535}
                value={port}
                onChange={(e) => setPort(Number(e.target.value))}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              />
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                FORMATO DO PROTOCOLO
              </label>
              <select
                value={expectedFormat}
                onChange={(e) => setExpectedFormat(Number(e.target.value))}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                <option value={2025}>2025 (EA SPORTS F1 25 Padrão - 22 Carros)</option>
                <option value={2026}>2026 (F1 25 Season Pack 2026 - 24 Carros)</option>
              </select>
            </div>

            <div>
              <label className="block text-telemetry-muted mb-1 uppercase">
                TAXA DE ATUALIZAÇÃO (SEND RATE)
              </label>
              <select
                value={sendRateHz}
                onChange={(e) => setSendRateHz(Number(e.target.value))}
                className="w-full bg-telemetry-bg border border-telemetry-border px-3 py-2 text-white focus:outline-none focus:border-telemetry-red"
              >
                <option value={20}>20 Hz</option>
                <option value={30}>30 Hz</option>
                <option value={60}>60 Hz (Recomendado)</option>
                <option value={120}>120 Hz</option>
              </select>
            </div>
          </div>

          <div className="pt-2 border-t border-telemetry-border flex items-center justify-between">
            <div className="text-xs font-mono text-telemetry-muted">
              Estado:{' '}
              <span className={status?.receiverListening ? 'text-telemetry-emerald font-bold' : 'text-telemetry-red'}>
                {status?.receiverListening ? 'ESCUTANDO' : 'PARADO'}
              </span>{' '}
              | Pacotes Recebidos:{' '}
              <span className="text-white font-bold">
                {(status?.totalPacketsReceived ?? 0).toLocaleString('pt-BR')}
              </span>
            </div>

            <button
              type="submit"
              disabled={saving}
              className="px-4 py-2 bg-telemetry-red hover:bg-telemetry-redDark text-white text-xs font-mono uppercase font-bold flex items-center gap-2 transition-colors"
            >
              <Save className="w-4 h-4" />
              {saving ? 'APLICANDO...' : 'SALVAR E APLICAR'}
            </button>
          </div>
        </form>

        {/* Xbox F1 25 Setup & Windows Firewall Guide (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
            <div className="flex items-center gap-2 border-b border-telemetry-border pb-3 text-xs font-mono uppercase text-telemetry-muted">
              <Terminal className="w-4 h-4 text-telemetry-red" />
              <span>PASSO A PASSO: CONFIGURAR O F1 25 NO XBOX SERIES S</span>
            </div>
            <ol className="text-xs font-mono space-y-2 text-telemetry-text list-decimal list-inside">
              <li>
                No F1 25, acesse <strong>Settings (Configurações) → Telemetry Settings</strong>.
              </li>
              <li>
                Altere <strong>UDP Telemetry</strong> para <span className="text-telemetry-emerald">On</span>.
              </li>
              <li>
                Defina <strong>UDP Broadcast Mode</strong> como <span className="text-telemetry-amber">Off</span> (envio direto Unicast tem menor latência).
              </li>
              <li>
                Em <strong>UDP IP Address</strong>, digite o IP deste PC:{' '}
                <span className="px-1.5 py-0.5 bg-telemetry-bg border border-telemetry-red text-white font-bold">
                  {primaryLocalIp}
                </span>
              </li>
              <li>
                Em <strong>UDP Port</strong>, mantenha <span className="text-white font-bold">{port}</span>.
              </li>
              <li>
                Em <strong>UDP Send Rate</strong>, selecione <span className="text-white font-bold">{sendRateHz}Hz</span>.
              </li>
              <li>
                Em <strong>UDP Format</strong>, selecione <span className="text-white font-bold">{expectedFormat}</span>.
              </li>
            </ol>
          </div>

          <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
            <div className="flex items-center gap-2 border-b border-telemetry-border pb-3 text-xs font-mono uppercase text-telemetry-muted">
              <ShieldAlert className="w-4 h-4 text-telemetry-amber" />
              <span>PERMISSÃO NO FIREWALL DO WINDOWS 11 (POWERSHELL ADMIN)</span>
            </div>
            <p className="text-xs text-telemetry-muted">
              Caso o Xbox Series S esteja na mesma rede Wi-Fi/LAN mas os pacotes não cheguem ao backend, libere a porta UDP {port} no Firewall do Windows executando no PowerShell (como Administrador):
            </p>
            <pre className="p-3 bg-telemetry-bg border border-telemetry-border text-[11px] font-mono text-telemetry-emerald overflow-x-auto">
{`New-NetFirewallRule -DisplayName "Race Engineer F1 25 UDP" \`
  -Direction Inbound -Protocol UDP -LocalPort ${port} -Action Allow`}
            </pre>
          </div>

          <div className="bg-telemetry-panel border border-telemetry-border p-5 space-y-3">
            <div className="flex items-center gap-2 border-b border-telemetry-border pb-3 text-xs font-mono uppercase text-telemetry-muted">
              <Smartphone className="w-4 h-4 text-telemetry-red" />
              <span>ACESSO NO CELULAR (APP MOBILE PWA NA REDE LOCAL)</span>
            </div>
            <p className="text-xs text-telemetry-muted">
              Com o celular conectado ao mesmo Wi-Fi do PC, abra no Chrome (Android) ou Safari (iPhone):
            </p>
            <div className="p-2.5 bg-telemetry-bg border border-telemetry-red/60 text-xs font-mono text-white font-bold">
              http://{primaryLocalIp}:5173
            </div>
            <p className="text-[11px] text-telemetry-muted">
              No menu do navegador do celular, toque em <strong>Adicionar à tela inicial / Instalar aplicativo</strong> para rodar em tela cheia como app nativo. Caso o celular não carregue a página, libere a porta TCP 5173 no PowerShell (Admin):
            </p>
            <pre className="p-3 bg-telemetry-bg border border-telemetry-border text-[11px] font-mono text-telemetry-emerald overflow-x-auto">
{`New-NetFirewallRule -DisplayName "Race Engineer Mobile Web" \`
  -Direction Inbound -Protocol TCP -LocalPort 5173 -Action Allow`}
            </pre>
          </div>
        </div>
      </div>

      {/* Voice Engineer Configuration Section */}
      <VoiceSettingsSection />
    </div>
  );
};
