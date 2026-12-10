export type EngineerEventPriority = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';

export type EngineerEventCategory =
  | 'LAPS'
  | 'TELEMETRY'
  | 'TYRES'
  | 'ENGINE'
  | 'SESSION'
  | 'SAFETY';

export type EngineerCommunicationProfile =
  | 'FULL'
  | 'RACE_MODE'
  | 'REDUCED'
  | 'ALERTS_ONLY'
  | 'SILENT';

export interface EngineerEventDto {
  id: string;
  eventKey: string;
  category: EngineerEventCategory;
  priority: EngineerEventPriority;
  message: string;
  timestamp: string;
  cooldownSeconds: number;
  triggerCondition: string;
}

export interface EngineerRuleConfigDto {
  enabled: boolean;
  communicationProfile: EngineerCommunicationProfile;
  fastLapQuietMode: boolean;
  defaultCooldownSeconds: number;
  tyreHighTempCelsius: number;
  tyreLowTempCelsius: number;
  tyreTempDeltaCelsius: number;
  tyreHighWearPercent: number;
  engineHighTempCelsius: number;
  brakeHighTempCelsius: number;
  damageThresholdPercent: number;
  speedThresholdKmh: number;
  speedDropVariationKmh: number;
  lapDeltaSignificantMs: number;
  enabledCategories: Record<EngineerEventCategory, boolean>;
}

export interface VoiceSynthesisConfig {
  enabled: boolean;
  muted: boolean;
  lang: string;
  voiceURI: string | null;
  rate: number;
  pitch: number;
  volume: number;
  profile: EngineerCommunicationProfile;
  fastLapQuietMode: boolean;
  cooldownSeconds: number;
  enabledCategories: Record<EngineerEventCategory, boolean>;
}

export interface AvailableVoiceInfo {
  voiceURI: string;
  name: string;
  lang: string;
  localService: boolean;
  isPtBr: boolean;
}

export type SpeechEngineState =
  | 'UNSUPPORTED'
  | 'LOCKED'
  | 'IDLE'
  | 'SPEAKING'
  | 'MUTED'
  | 'ERROR';

export interface QueuedVoiceMessage {
  id: string;
  eventKey: string;
  category: EngineerEventCategory;
  priority: EngineerEventPriority;
  message: string;
  enqueuedAt: number;
  expiresAt: number;
}

export interface VoiceHistoryEntry {
  id: string;
  eventKey: string;
  category: EngineerEventCategory;
  priority: EngineerEventPriority;
  message: string;
  timestamp: string;
  status:
    | 'SPOKEN'
    | 'QUEUED'
    | 'SUPPRESSED'
    | 'INTERRUPTED'
    | 'EXPIRED'
    | 'CANCELLED'
    | 'ERROR';
  triggerCondition?: string;
}
