/**
 * Dynamic network URL resolver so the app works seamlessly on both
 * desktop (http://localhost:5173) and mobile devices on the local Wi-Fi
 * (e.g., http://192.168.15.79:5173) via Vite proxy without hardcoding localhost:8080.
 */
export function getApiUrl(path: string): string {
  const normalized = path.startsWith('/') ? path : `/${path}`;
  if (typeof window === 'undefined' || !window.location?.host) {
    return `http://localhost:8080${normalized}`;
  }
  return normalized;
}

export function getWebSocketUrl(path: string): string {
  const normalized = path.startsWith('/') ? path : `/${path}`;
  if (typeof window === 'undefined' || !window.location?.host) {
    return `ws://localhost:8080${normalized}`;
  }
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}${normalized}`;
}
