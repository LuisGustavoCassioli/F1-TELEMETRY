import React, { useState } from 'react';
import {
  Activity,
  BarChart3,
  Cpu,
  Database,
  Gauge,
  Headphones,
  Maximize2,
  Menu,
  Radio,
  Settings,
  Sliders,
  Volume2,
  VolumeX,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import { NavigationTab, ReceiverStatusDto } from '../types/telemetry';
import { formatIsoTime } from '../utils/formatters';
import { useVoiceEngineer } from '../voice/VoiceProvider';

interface MainLayoutProps {
  activeTab: NavigationTab;
  onSelectTab: (tab: NavigationTab) => void;
  status: ReceiverStatusDto | null;
  wsConnected: boolean;
  children: React.ReactNode;
}

const NAV_ITEMS: {
  id: NavigationTab;
  label: string;
  shortLabel: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'dashboard', label: 'Dashboard', shortLabel: 'Dash', icon: Gauge },
  { id: 'live-telemetry', label: 'Live Telemetry', shortLabel: 'Live', icon: Activity },
  { id: 'lap-analysis', label: 'Lap Analysis', shortLabel: 'Voltas', icon: BarChart3 },
  { id: 'engineering', label: 'Engineering', shortLabel: 'Eng.', icon: Cpu },
  { id: 'car-setup', label: 'Car Setup', shortLabel: 'Setup', icon: Sliders },
  { id: 'sessions', label: 'Sessions', shortLabel: 'Sessões', icon: Database },
  { id: 'voice-history', label: 'Voice Radio', shortLabel: 'Rádio', icon: Headphones },
  { id: 'settings', label: 'Settings', shortLabel: 'Config', icon: Settings },
];

const MOBILE_PRIMARY_TABS: NavigationTab[] = [
  'dashboard',
  'live-telemetry',
  'voice-history',
  'settings',
];

const MOBILE_DRAWER_TABS: NavigationTab[] = [
  'lap-analysis',
  'engineering',
  'car-setup',
  'sessions',
];

export const MainLayout: React.FC<MainLayoutProps> = ({
  activeTab,
  onSelectTab,
  status,
  wsConnected,
  children,
}) => {
  const [drawerOpen, setDrawerOpen] = useState(false);
  const { settings, snapshot, toggleMute, unlockAudio, setRaceModeOpen } = useVoiceEngineer();

  const receiverListening = status?.receiverListening ?? false;
  const gameConnected = status?.gameConnected ?? false;
  const isDrawerTabActive = MOBILE_DRAWER_TABS.includes(activeTab);

  const handleMobileVoiceAction = () => {
    if (!snapshot.audioUnlocked && snapshot.supported) {
      unlockAudio(true);
    } else {
      toggleMute();
    }
  };

  return (
    <div className="min-h-screen bg-telemetry-bg text-telemetry-text flex flex-col md:flex-row">
      {/* Desktop Sidebar */}
      <aside className="hidden md:flex md:w-64 bg-telemetry-panel border-r border-telemetry-border flex-col justify-between shrink-0">
        <div>
          {/* Brand Header */}
          <div className="p-4 border-b border-telemetry-border flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="w-3 h-8 bg-telemetry-red" />
              <div>
                <div className="text-xs font-mono tracking-widest text-telemetry-red uppercase font-bold">
                  F1 25 // TELEMETRY
                </div>
                <h1 className="text-lg font-bold tracking-tight text-white uppercase">
                  RACE ENGINEER
                </h1>
              </div>
            </div>
            <span className="text-[11px] font-mono px-2 py-0.5 bg-telemetry-panelAlt border border-telemetry-border text-telemetry-muted">
              v2.0
            </span>
          </div>

          {/* Navigation Menu */}
          <nav className="p-2 space-y-1">
            {NAV_ITEMS.map((item) => {
              const Icon = item.icon;
              const isActive = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  onClick={() => onSelectTab(item.id)}
                  className={`w-full flex items-center justify-between px-3 py-2.5 text-xs font-mono uppercase tracking-wider transition-colors border-l-2 ${
                    isActive
                      ? 'bg-telemetry-panelAlt border-telemetry-red text-white font-semibold'
                      : 'border-transparent text-telemetry-muted hover:text-white hover:bg-telemetry-panelAlt/50'
                  }`}
                >
                  <div className="flex items-center gap-3">
                    <Icon className={`w-4 h-4 ${isActive ? 'text-telemetry-red' : 'text-telemetry-muted'}`} />
                    <span>{item.label}</span>
                  </div>
                </button>
              );
            })}
          </nav>
        </div>

        {/* UDP / WebSocket Telemetry Link Box */}
        <div className="p-4 border-t border-telemetry-border bg-telemetry-bg/60 space-y-2.5 text-xs font-mono">
          <div className="flex items-center justify-between">
            <span className="text-telemetry-muted">BACKEND WS</span>
            <span className={`flex items-center gap-1.5 ${wsConnected ? 'text-telemetry-emerald' : 'text-telemetry-red'}`}>
              {wsConnected ? <Wifi className="w-3.5 h-3.5" /> : <WifiOff className="w-3.5 h-3.5" />}
              {wsConnected ? 'ONLINE' : 'OFFLINE'}
            </span>
          </div>

          <div className="flex items-center justify-between">
            <span className="text-telemetry-muted">RECEPTOR UDP</span>
            <span className={receiverListening ? 'text-telemetry-emerald' : 'text-telemetry-amber'}>
              {receiverListening ? `PORT ${status?.port ?? 20777}` : 'STOPPED'}
            </span>
          </div>

          <div className="flex items-center justify-between">
            <span className="text-telemetry-muted">F1 25 STREAM</span>
            <span className="flex items-center gap-1.5">
              <span
                className={`w-2 h-2 rounded-full ${
                  gameConnected ? 'bg-telemetry-emerald animate-pulse' : 'bg-telemetry-muted'
                }`}
              />
              <span className={gameConnected ? 'text-telemetry-emerald font-bold' : 'text-telemetry-muted'}>
                {gameConnected ? 'RECEIVING' : 'STANDBY'}
              </span>
            </span>
          </div>

          <div className="pt-2 border-t border-telemetry-border/60 flex items-center justify-between text-[11px]">
            <span className="text-telemetry-muted">PACOTES RX</span>
            <span className="text-white font-semibold">
              {(status?.validPacketsReceived ?? 0).toLocaleString('pt-BR')}
            </span>
          </div>
        </div>
      </aside>

      {/* Mobile Sticky App Header */}
      <header className="md:hidden sticky top-0 z-30 bg-telemetry-panel/95 backdrop-blur border-b border-telemetry-border pt-safe">
        <div className="h-14 px-3.5 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-2 h-7 bg-telemetry-red shrink-0" />
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span className="text-sm font-extrabold tracking-tight text-white uppercase truncate">
                  RACE ENGINEER
                </span>
                <span
                  className={`inline-flex items-center gap-1 px-1.5 py-0.5 text-[9px] font-mono font-bold uppercase border ${
                    gameConnected
                      ? 'bg-telemetry-emerald/15 border-telemetry-emerald/50 text-telemetry-emerald'
                      : wsConnected
                      ? 'bg-telemetry-amber/15 border-telemetry-amber/40 text-telemetry-amber'
                      : 'bg-telemetry-red/15 border-telemetry-red/50 text-telemetry-red'
                  }`}
                >
                  <span
                    className={`w-1.5 h-1.5 rounded-full ${
                      gameConnected
                        ? 'bg-telemetry-emerald animate-pulse'
                        : wsConnected
                        ? 'bg-telemetry-amber'
                        : 'bg-telemetry-red'
                    }`}
                  />
                  {gameConnected ? 'LIVE' : wsConnected ? 'STANDBY' : 'OFFLINE'}
                </span>
              </div>
              <div className="text-[10px] font-mono text-telemetry-muted truncate">
                {status?.currentSession?.trackName
                  ? `${status.currentSession.trackName} • ${status.packetsPerSecond.toFixed(0)} pkt/s`
                  : `UDP :${status?.port ?? 20777} • F1 25`}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1.5 shrink-0">
            <button
              onClick={handleMobileVoiceAction}
              aria-label="Alternar áudio do engenheiro"
              className={`h-9 px-2.5 border font-mono text-[10px] uppercase font-bold flex items-center gap-1 transition-colors ${
                !snapshot.audioUnlocked
                  ? 'bg-telemetry-emerald/20 border-telemetry-emerald text-telemetry-emerald'
                  : settings.muted
                  ? 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
                  : 'bg-telemetry-red/20 border-telemetry-red text-white'
              }`}
            >
              {settings.muted ? (
                <VolumeX className="w-4 h-4 text-telemetry-red" />
              ) : (
                <Volume2 className="w-4 h-4 text-telemetry-emerald" />
              )}
              <span>{!snapshot.audioUnlocked ? 'VOZ' : settings.muted ? 'MUDO' : 'ON'}</span>
            </button>

            <button
              onClick={() => setRaceModeOpen(true)}
              aria-label="Abrir Modo Corrida"
              className="h-9 px-2.5 bg-telemetry-red text-white font-mono text-[10px] uppercase font-bold flex items-center gap-1"
            >
              <Maximize2 className="w-3.5 h-3.5" />
              <span>HUD</span>
            </button>
          </div>
        </div>
      </header>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Desktop Top Engineering Telemetry Bar */}
        <header className="hidden md:flex h-14 bg-telemetry-panel border-b border-telemetry-border px-6 items-center justify-between shrink-0">
          <div className="flex items-center gap-6 text-xs font-mono">
            <div className="flex items-center gap-2">
              <Radio className={`w-4 h-4 ${gameConnected ? 'text-telemetry-emerald' : 'text-telemetry-muted'}`} />
              <span className="text-telemetry-muted">STATUS UDP:</span>
              <span
                className={`px-2 py-0.5 font-bold ${
                  gameConnected
                    ? 'bg-telemetry-emerald/15 text-telemetry-emerald border border-telemetry-emerald/40'
                    : receiverListening
                    ? 'bg-telemetry-amber/15 text-telemetry-amber border border-telemetry-amber/40'
                    : 'bg-telemetry-red/15 text-telemetry-red border border-telemetry-red/40'
                }`}
              >
                {gameConnected
                  ? 'TELEMETRIA ATIVA (XBOX / F1 25)'
                  : receiverListening
                  ? `AGUARDANDO PACOTES NA PORTA ${status?.port ?? 20777}`
                  : 'RECEPTOR PARADO'}
              </span>
            </div>

            <div className="hidden lg:flex items-center gap-2">
              <span className="text-telemetry-muted">TAXA RX:</span>
              <span className="text-white font-semibold">
                {status?.packetsPerSecond?.toFixed(0) ?? '0'} pkt/s
              </span>
            </div>

            <div className="hidden xl:flex items-center gap-2">
              <span className="text-telemetry-muted">FORMATO:</span>
              <span className="text-white">
                {status?.lastHeader
                  ? `UDP ${status.lastHeader.packetFormat} (F1 ${status.lastHeader.gameYear} v${status.lastHeader.gameVersionFormatted})`
                  : `ESPERADO ${status?.expectedFormat ?? 2025}`}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-4 text-xs font-mono">
            <div className="text-right">
              <span className="text-telemetry-muted block text-[10px]">ÚLTIMO PACOTE</span>
              <span className="text-white">
                {status?.lastHeader
                  ? `${status.lastHeader.packetTypeName} (${formatIsoTime(status.lastPacketReceivedAt)})`
                  : 'NENHUM PACOTE'}
              </span>
            </div>
          </div>
        </header>

        {/* Page Body */}
        <main className="flex-1 p-3.5 pb-24 md:p-6 md:pb-6 overflow-y-auto">{children}</main>
      </div>

      {/* Mobile Bottom Navigation Bar */}
      <nav className="md:hidden fixed bottom-0 inset-x-0 z-30 bg-telemetry-panel/95 backdrop-blur border-t border-telemetry-border pb-safe">
        <div className="grid grid-cols-5 h-16">
          {MOBILE_PRIMARY_TABS.map((tabId) => {
            const item = NAV_ITEMS.find((n) => n.id === tabId)!;
            const Icon = item.icon;
            const isActive = activeTab === tabId;
            return (
              <button
                key={tabId}
                onClick={() => {
                  setDrawerOpen(false);
                  onSelectTab(tabId);
                }}
                className={`relative flex flex-col items-center justify-center gap-1 font-mono text-[10px] uppercase transition-colors ${
                  isActive ? 'text-white font-bold' : 'text-telemetry-muted'
                }`}
              >
                {isActive && (
                  <span className="absolute top-0 inset-x-3 h-0.5 bg-telemetry-red" />
                )}
                <Icon className={`w-5 h-5 ${isActive ? 'text-telemetry-red' : 'text-telemetry-muted'}`} />
                <span>{item.shortLabel}</span>
              </button>
            );
          })}

          <button
            onClick={() => setDrawerOpen((v) => !v)}
            className={`relative flex flex-col items-center justify-center gap-1 font-mono text-[10px] uppercase transition-colors ${
              drawerOpen || isDrawerTabActive ? 'text-white font-bold' : 'text-telemetry-muted'
            }`}
          >
            {(drawerOpen || isDrawerTabActive) && (
              <span className="absolute top-0 inset-x-3 h-0.5 bg-telemetry-red" />
            )}
            <Menu
              className={`w-5 h-5 ${
                drawerOpen || isDrawerTabActive ? 'text-telemetry-red' : 'text-telemetry-muted'
              }`}
            />
            <span>Mais</span>
          </button>
        </div>
      </nav>

      {/* Mobile Bottom Sheet Drawer for Secondary Engineering Modules */}
      {drawerOpen && (
        <div className="md:hidden fixed inset-0 z-40 flex flex-col justify-end bg-black/70 backdrop-blur-sm">
          <div className="flex-1" onClick={() => setDrawerOpen(false)} />
          <div className="bg-telemetry-panel border-t-2 border-telemetry-red p-4 pb-safe space-y-4">
            <div className="flex items-center justify-between border-b border-telemetry-border pb-3">
              <span className="text-xs font-mono font-bold uppercase tracking-wider text-white">
                MÓDULOS DE ENGENHARIA &amp; CONEXÃO
              </span>
              <button
                onClick={() => setDrawerOpen(false)}
                className="p-1.5 text-telemetry-muted hover:text-white"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-2.5">
              {MOBILE_DRAWER_TABS.map((tabId) => {
                const item = NAV_ITEMS.find((n) => n.id === tabId)!;
                const Icon = item.icon;
                const isActive = activeTab === tabId;
                return (
                  <button
                    key={tabId}
                    onClick={() => {
                      onSelectTab(tabId);
                      setDrawerOpen(false);
                    }}
                    className={`p-3.5 border font-mono text-xs uppercase flex items-center gap-2.5 ${
                      isActive
                        ? 'bg-telemetry-panelAlt border-telemetry-red text-white font-bold'
                        : 'bg-telemetry-bg border-telemetry-border text-telemetry-muted'
                    }`}
                  >
                    <Icon className={`w-4 h-4 ${isActive ? 'text-telemetry-red' : 'text-telemetry-muted'}`} />
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </div>

            <div className="bg-telemetry-bg border border-telemetry-border p-3 grid grid-cols-3 gap-2 font-mono text-[11px]">
              <div>
                <span className="text-telemetry-muted block text-[9px]">BACKEND WS</span>
                <span className={wsConnected ? 'text-telemetry-emerald font-bold' : 'text-telemetry-red font-bold'}>
                  {wsConnected ? 'ONLINE' : 'OFFLINE'}
                </span>
              </div>
              <div>
                <span className="text-telemetry-muted block text-[9px]">PORTA UDP</span>
                <span className="text-white font-bold">{status?.port ?? 20777}</span>
              </div>
              <div>
                <span className="text-telemetry-muted block text-[9px]">PACOTES RX</span>
                <span className="text-white font-bold">
                  {(status?.validPacketsReceived ?? 0).toLocaleString('pt-BR')}
                </span>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
