import { F1SetupEntryDto, SetupRecommendationDto, TrackOption } from '../types/telemetry';
import { getApiUrl } from '../config/network';

const API_BASE = getApiUrl('/api/setup');

export interface SetupQueryParams {
  trackId?: number | null;
  teamName?: string;
  sessionKind?: 'RACE' | 'QUALIFYING' | 'TIME_TRIAL';
  weatherKind?: 'DRY' | 'WET';
  inputDevice?: 'CONTROLLER' | 'WHEEL' | 'BOTH';
  drivingPref?: 'STABLE' | 'BALANCED' | 'AGGRESSIVE';
}

export const setupApi = {
  async getTracks(): Promise<TrackOption[]> {
    const res = await fetch(`${API_BASE}/tracks`);
    if (!res.ok) throw new Error('Falha ao carregar lista de circuitos');
    return res.json();
  },

  async getCatalog(): Promise<F1SetupEntryDto[]> {
    const res = await fetch(`${API_BASE}/catalog`);
    if (!res.ok) throw new Error('Falha ao carregar catálogo de setups');
    return res.json();
  },

  async recommend(params: SetupQueryParams): Promise<SetupRecommendationDto> {
    const search = new URLSearchParams();
    if (params.trackId !== undefined && params.trackId !== null && params.trackId >= 0) {
      search.set('trackId', String(params.trackId));
    }
    if (params.teamName) search.set('teamName', params.teamName);
    if (params.sessionKind) search.set('sessionKind', params.sessionKind);
    if (params.weatherKind) search.set('weatherKind', params.weatherKind);
    if (params.inputDevice) search.set('inputDevice', params.inputDevice);
    if (params.drivingPref) search.set('drivingPref', params.drivingPref);

    const res = await fetch(`${API_BASE}/recommend?${search.toString()}`);
    if (!res.ok) throw new Error('Falha ao calcular recomendação de setup');
    return res.json();
  },
};
