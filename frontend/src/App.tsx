import React, { useState } from 'react';
import { MainLayout } from './layouts/MainLayout';
import { NavigationTab } from './types/telemetry';
import { useTelemetryStream } from './hooks/useTelemetryStream';
import { DashboardPage } from './pages/DashboardPage';
import { LiveTelemetryPage } from './pages/LiveTelemetryPage';
import { SettingsPage } from './pages/SettingsPage';
import { SessionsPage } from './pages/SessionsPage';
import { VoiceHistoryPage } from './pages/VoiceHistoryPage';
import { EngineeringPage } from './pages/EngineeringPage';
import { CarSetupPage } from './pages/CarSetupPage';
import { ModulePendingView } from './components/ModulePendingView';
import { RaceModeOverlay } from './components/RaceModeOverlay';
import { VoiceProvider } from './voice/VoiceProvider';

export const App: React.FC = () => {
  const [activeTab, setActiveTab] = useState<NavigationTab>('dashboard');
  const { status, wsConnected, traceSamples, refreshStatus, clearTrace } =
    useTelemetryStream();

  const renderContent = () => {
    switch (activeTab) {
      case 'dashboard':
        return (
          <DashboardPage
            status={status}
            onNavigate={setActiveTab}
            onRefresh={refreshStatus}
          />
        );
      case 'live-telemetry':
        return (
          <LiveTelemetryPage
            status={status}
            samples={traceSamples}
            onClearTrace={clearTrace}
          />
        );
      case 'lap-analysis':
        return (
          <ModulePendingView
            title="ANÁLISE DE VOLTAS & COMPARAÇÃO DE SETORES"
            subtitle="LAP ANALYSIS // DETERMINISTIC DELTA ENGINE"
            requiredPacketName="Session History"
            requiredPacketId={11}
            requiredPacketSize2025={1460}
            plannedMetrics={[
              'Registro de Voltas',
              'Melhor Volta Teórica',
              'Volta Anterior',
              'Comparação Setor 1 / 2 / 3',
              'Delta de Tempo Contínuo',
              'Identificação de Perda de Tempo',
              'Ganhos por Setor',
              'Validade de Volta (Track Limits)',
            ]}
            status={status}
            onNavigateSettings={setActiveTab}
          />
        );
      case 'engineering':
        return <EngineeringPage status={status} />;
      case 'car-setup':
        return <CarSetupPage status={status} />;
      case 'sessions':
        return <SessionsPage />;
      case 'voice-history':
        return <VoiceHistoryPage />;
      case 'settings':
        return <SettingsPage status={status} onRefresh={refreshStatus} />;
      default:
        return null;
    }
  };

  return (
    <VoiceProvider gameConnected={status?.gameConnected ?? false}>
      <MainLayout
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        status={status}
        wsConnected={wsConnected}
      >
        {renderContent()}
      </MainLayout>
      <RaceModeOverlay status={status} />
    </VoiceProvider>
  );
};

export default App;
