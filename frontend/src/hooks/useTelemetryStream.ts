import { useEffect, useRef, useState, useCallback } from 'react';
import { ReceiverStatusDto, TelemetrySamplePoint } from '../types/telemetry';
import { telemetryApi } from '../services/telemetryApi';
import { getWebSocketUrl } from '../config/network';

const MAX_TRACE_SAMPLES = 150;

export function useTelemetryStream() {
  const [status, setStatus] = useState<ReceiverStatusDto | null>(null);
  const [wsConnected, setWsConnected] = useState<boolean>(false);
  const [traceSamples, setTraceSamples] = useState<TelemetrySamplePoint[]>([]);
  const wsRef = useRef<WebSocket | null>(null);
  const reconnectTimerRef = useRef<number | null>(null);

  const appendSampleIfPresent = useCallback((incoming: ReceiverStatusDto) => {
    if (!incoming.playerTelemetry) return;
    const pt = incoming.playerTelemetry;
    const distance = incoming.playerLapData
      ? Math.max(0, Math.round(incoming.playerLapData.lapDistanceMeters))
      : 0;

    setTraceSamples((prev) => {
      const next: TelemetrySamplePoint = {
        timestamp: new Date().toLocaleTimeString('pt-BR', { hour12: false }),
        distance,
        speed: pt.speedKmh,
        rpm: pt.engineRpm,
        throttle: Math.round(pt.throttle * 100),
        brake: Math.round(pt.brake * 100),
        gear: pt.gear,
      };
      const updated = [...prev, next];
      return updated.length > MAX_TRACE_SAMPLES
        ? updated.slice(updated.length - MAX_TRACE_SAMPLES)
        : updated;
    });
  }, []);

  const fetchInitialStatus = useCallback(async () => {
    try {
      const initial = await telemetryApi.getStatus();
      setStatus(initial);
    } catch {
      // Backend might be offline initially
    }
  }, []);

  useEffect(() => {
    fetchInitialStatus();

    const connectWebSocket = () => {
      try {
        const ws = new WebSocket(getWebSocketUrl('/ws/telemetry'));
        wsRef.current = ws;

        ws.onopen = () => {
          setWsConnected(true);
        };

        ws.onmessage = (event) => {
          try {
            const parsed: ReceiverStatusDto = JSON.parse(event.data);
            setStatus(parsed);
            if (parsed.gameConnected && parsed.playerTelemetry) {
              appendSampleIfPresent(parsed);
            }
          } catch {
            // Ignore malformed message
          }
        };

        ws.onclose = () => {
          setWsConnected(false);
          reconnectTimerRef.current = window.setTimeout(connectWebSocket, 2000);
        };

        ws.onerror = () => {
          ws.close();
        };
      } catch {
        reconnectTimerRef.current = window.setTimeout(connectWebSocket, 2000);
      }
    };

    connectWebSocket();

    return () => {
      if (reconnectTimerRef.current) {
        clearTimeout(reconnectTimerRef.current);
      }
      if (wsRef.current) {
        wsRef.current.close();
      }
    };
  }, [appendSampleIfPresent, fetchInitialStatus]);

  return {
    status,
    wsConnected,
    traceSamples,
    refreshStatus: fetchInitialStatus,
    clearTrace: () => setTraceSamples([]),
  };
}
