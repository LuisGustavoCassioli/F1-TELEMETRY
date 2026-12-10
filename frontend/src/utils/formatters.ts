/**
 * Formats a time in milliseconds to standard F1 telemetry format: M:SS.mmm
 */
export function formatLapTimeMs(ms: number | null | undefined): string {
  if (ms === null || ms === undefined || ms <= 0) {
    return '--:--.---';
  }
  const totalSeconds = Math.floor(ms / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  const milliseconds = Math.floor(ms % 1000);

  const secStr = seconds.toString().padStart(2, '0');
  const msStr = milliseconds.toString().padStart(3, '0');
  return `${minutes}:${secStr}.${msStr}`;
}

/**
 * Formats a sector time in milliseconds: SS.mmm (or M:SS.mmm if >= 60s)
 */
export function formatSectorMs(ms: number | null | undefined): string {
  if (ms === null || ms === undefined || ms <= 0) {
    return '--.---';
  }
  if (ms >= 60_000) {
    return formatLapTimeMs(ms);
  }
  return (ms / 1000).toFixed(3);
}

/**
 * Formats a delta in milliseconds with explicit +/- sign: +0.342s or -0.128s
 */
export function formatDeltaMs(deltaMs: number | null | undefined): string {
  if (deltaMs === null || deltaMs === undefined) {
    return '---';
  }
  const sign = deltaMs > 0 ? '+' : deltaMs < 0 ? '-' : '';
  const absSeconds = (Math.abs(deltaMs) / 1000).toFixed(3);
  return `${sign}${absSeconds}s`;
}

/**
 * Formats F1 gear integer (-1=R, 0=N, 1..8)
 */
export function formatGear(gear: number | null | undefined): string {
  if (gear === null || gear === undefined) {
    return '-';
  }
  if (gear === -1) return 'R';
  if (gear === 0) return 'N';
  return gear.toString();
}

/**
 * Formats ISO timestamp for telemetry display
 */
export function formatIsoTime(iso: string | null | undefined): string {
  if (!iso) return 'NENHUM PACOTE RECEBIDO';
  try {
    const date = new Date(iso);
    return date.toLocaleTimeString('pt-BR', {
      hour12: false,
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  } catch {
    return iso;
  }
}
