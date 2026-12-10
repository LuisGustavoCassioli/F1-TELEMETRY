import {
  EngineerEventCategory,
  EngineerRuleConfigDto,
  VoiceSynthesisConfig,
} from './voiceTypes';

const STORAGE_KEY = 'race_engineer_voice_settings_v1';

export const ALL_CATEGORIES: EngineerEventCategory[] = [
  'LAPS',
  'TELEMETRY',
  'TYRES',
  'ENGINE',
  'SESSION',
  'SAFETY',
];

export function createDefaultCategories(): Record<EngineerEventCategory, boolean> {
  return {
    LAPS: true,
    TELEMETRY: true,
    TYRES: true,
    ENGINE: true,
    SESSION: true,
    SAFETY: true,
  };
}

export const DEFAULT_VOICE_SETTINGS: VoiceSynthesisConfig = {
  enabled: true,
  muted: false,
  lang: 'pt-BR',
  voiceURI: null,
  rate: 1.0,
  pitch: 0.95,
  volume: 0.85,
  profile: 'RACE_MODE',
  fastLapQuietMode: true,
  cooldownSeconds: 20,
  enabledCategories: createDefaultCategories(),
};

export const DEFAULT_RULE_CONFIG: EngineerRuleConfigDto = {
  enabled: true,
  communicationProfile: 'RACE_MODE',
  fastLapQuietMode: true,
  defaultCooldownSeconds: 20,
  tyreHighTempCelsius: 108,
  tyreLowTempCelsius: 65,
  tyreTempDeltaCelsius: 15,
  tyreHighWearPercent: 70,
  engineHighTempCelsius: 135,
  brakeHighTempCelsius: 1050,
  damageThresholdPercent: 15,
  speedThresholdKmh: 320,
  speedDropVariationKmh: 80,
  lapDeltaSignificantMs: 500,
  enabledCategories: createDefaultCategories(),
};

export function clampVoiceSettings(
  partial: Partial<VoiceSynthesisConfig>
): VoiceSynthesisConfig {
  const merged: VoiceSynthesisConfig = {
    ...DEFAULT_VOICE_SETTINGS,
    ...partial,
    enabledCategories: {
      ...createDefaultCategories(),
      ...(partial.enabledCategories ?? {}),
    },
  };

  merged.rate = Math.min(2.0, Math.max(0.5, Number(merged.rate) || 1.0));
  merged.pitch = Math.min(2.0, Math.max(0.5, Number(merged.pitch) || 0.95));
  merged.volume = Math.min(1.0, Math.max(0.0, Number(merged.volume) || 0.85));
  merged.cooldownSeconds = Math.min(
    120,
    Math.max(2, Math.round(Number(merged.cooldownSeconds) || 15))
  );

  return merged;
}

export function loadVoiceSettings(): VoiceSynthesisConfig {
  try {
    if (typeof window === 'undefined' || !window.localStorage) {
      return { ...DEFAULT_VOICE_SETTINGS };
    }
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return { ...DEFAULT_VOICE_SETTINGS };
    }
    const parsed = JSON.parse(raw) as Partial<VoiceSynthesisConfig>;
    return clampVoiceSettings(parsed);
  } catch {
    return { ...DEFAULT_VOICE_SETTINGS };
  }
}

export function saveVoiceSettings(settings: VoiceSynthesisConfig): void {
  try {
    if (typeof window === 'undefined' || !window.localStorage) {
      return;
    }
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
  } catch {
    // Ignore storage quota errors
  }
}
