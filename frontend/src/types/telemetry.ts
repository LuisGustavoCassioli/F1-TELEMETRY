export type NavigationTab =
  | 'dashboard'
  | 'live-telemetry'
  | 'lap-analysis'
  | 'engineering'
  | 'car-setup'
  | 'sessions'
  | 'voice-history'
  | 'settings';

export interface PacketHeader {
  packetFormat: number;
  gameYear: number;
  gameMajorVersion: number;
  gameMinorVersion: number;
  packetVersion: number;
  packetId: number;
  sessionUidUnsigned: string;
  sessionUidRaw: number;
  sessionTime: number;
  frameIdentifier: number;
  overallFrameIdentifier: number;
  playerCarIndex: number;
  secondaryPlayerCarIndex: number;
  gameVersionFormatted: string;
  packetTypeName: string;
}

export interface SessionTelemetryData {
  weatherId: number;
  weatherName: string;
  trackTemperatureCelsius: number;
  airTemperatureCelsius: number;
  totalLaps: number;
  trackLengthMeters: number;
  sessionTypeId: number;
  sessionTypeName: string;
  trackId: number;
  trackName: string;
  safetyCarStatus?: number;
  yellowFlagActive?: boolean;
}

export interface PlayerCarTelemetry {
  speedKmh: number;
  throttle: number;
  steer: number;
  brake: number;
  clutch: number;
  gear: number;
  engineRpm: number;
  drsActive: boolean;
  revLightsPercent: number;
  revLightsBitValue: number;
  brakesTemperatureCelsius: number[];
  tyresSurfaceTemperatureCelsius: number[];
  tyresInnerTemperatureCelsius: number[];
  engineTemperatureCelsius: number;
  tyresPressurePsi: number[];
  surfaceType: number[];
  suggestedGear: number;
}

export interface PlayerLapData {
  lastLapTimeInMs: number;
  currentLapTimeInMs: number;
  sector1TimeMs: number;
  sector2TimeMs: number;
  deltaToCarInFrontMs: number;
  deltaToRaceLeaderMs: number;
  lapDistanceMeters: number;
  totalDistanceMeters: number;
  carPosition: number;
  currentLapNum: number;
  pitStatus: number;
  sector: number;
  currentLapInvalid: boolean;
}

export interface PlayerCarStatus {
  tractionControl: number;
  antiLockBrakes: boolean;
  fuelMix: number;
  frontBrakeBias: number;
  pitLimiterActive: boolean;
  fuelInTankKg: number;
  fuelCapacityKg: number;
  fuelRemainingLaps: number;
  drsAllowed: boolean;
  actualTyreCompound: number;
  visualTyreCompound: number;
  visualTyreCompoundName: string;
  tyresAgeLaps: number;
  vehicleFiaFlags: number;
  ersStoreEnergyJoules: number;
  ersStorePercent: number;
  ersDeployMode: number;
  ersDeployModeName: string;
}

export interface PlayerCarDamage {
  tyresWearPercent: number[];
  tyresDamagePercent: number[];
  brakesDamagePercent: number[];
  frontLeftWingDamagePercent: number;
  frontRightWingDamagePercent: number;
  rearWingDamagePercent: number;
  floorDamagePercent: number;
  diffuserDamagePercent: number;
  sidepodDamagePercent: number;
  drsFault: boolean;
  ersFault: boolean;
  gearboxDamagePercent: number;
  engineDamagePercent: number;
  engineBlown: boolean;
  engineSeized: boolean;
}

export interface PlayerCarSetup {
  frontWing: number;
  rearWing: number;
  onThrottleDiff: number;
  offThrottleDiff: number;
  frontCamber: number;
  rearCamber: number;
  frontToe: number;
  rearToe: number;
  frontSuspension: number;
  rearSuspension: number;
  frontAntiRollBar: number;
  rearAntiRollBar: number;
  frontRideHeight: number;
  rearRideHeight: number;
  brakePressure: number;
  brakeBias: number;
  engineBraking: number;
  rearLeftTyrePsi: number;
  rearRightTyrePsi: number;
  frontLeftTyrePsi: number;
  frontRightTyrePsi: number;
  ballast: number;
  fuelLoadKg: number;
}

export interface PlayerParticipantInfo {
  driverName: string;
  teamId: number;
  teamName: string;
  raceNumber: number;
  isMyTeam: boolean;
}

export interface RaceStrategyAnalysisDto {
  fuelRemainingKg: number | null;
  fuelBurnPerLapKg: number | null;
  estimatedFuelLaps: number | null;
  remainingRaceLaps: number | null;
  canFinishOnFuel: boolean | null;
  fuelRecommendation: string;
  maxTyreWearPercent: number | null;
  wearPerLapPercent: number | null;
  estimatedLapsTo70PercentWear: number | null;
  pitWindowRecommendation: string;
  paceTrend: string;
  damageImpact: string;
  ersRecommendation: string;
  recentValidLapsMs: number[];
}

export interface VoiceCommandResultDto {
  transcript: string;
  intent: string;
  spokenResponse: string;
  telemetryAvailable: boolean;
  timestamp: string;
}

export interface F1SetupEntryDto {
  id: string;
  trackId: number;
  trackName: string;
  teamName: string;
  sessionKind: string;
  weatherKind: string;
  inputDevice: string;
  style: string;
  source: string;
  updatedDate: string;
  frontWing: number;
  rearWing: number;
  onThrottleDiff: number;
  offThrottleDiff: number;
  frontCamber: number;
  rearCamber: number;
  frontToe: number;
  rearToe: number;
  frontSuspension: number;
  rearSuspension: number;
  frontAntiRollBar: number;
  rearAntiRollBar: number;
  frontRideHeight: number;
  rearRideHeight: number;
  brakePressure: number;
  brakeBias: number;
  frontTyrePsi: number;
  rearTyrePsi: number;
  notes: string;
}

export interface SetupRecommendationDto {
  recommended: F1SetupEntryDto | null;
  confidence: 'ALTA' | 'MEDIA' | 'BAIXA' | string;
  rationale: string;
  missingFields: string[];
  alternatives: F1SetupEntryDto[];
}

export interface TrackOption {
  trackId: number;
  trackName: string;
}

export interface LapHistoryEntry {
  lapNumber: number;
  lapTimeMs: number;
  sector1Ms: number;
  sector2Ms: number;
  sector3Ms: number;
  lapValid: boolean;
  sector1Valid: boolean;
  sector2Valid: boolean;
  sector3Valid: boolean;
}

export interface TyreStintEntry {
  endLap: number;
  actualCompound: number;
  visualCompound: number;
  visualCompoundName: string;
}

export interface PlayerSessionHistory {
  carIdx: number;
  numLaps: number;
  bestLapTimeLapNum: number;
  bestSector1LapNum: number;
  bestSector2LapNum: number;
  bestSector3LapNum: number;
  bestLapTimeMs: number | null;
  bestSector1Ms: number | null;
  bestSector2Ms: number | null;
  bestSector3Ms: number | null;
  theoreticalBestLapMs: number | null;
  laps: LapHistoryEntry[];
  tyreStints: TyreStintEntry[];
}

export interface ReceiverStatusDto {
  receiverListening: boolean;
  gameConnected: boolean;
  bindAddress: string;
  port: number;
  expectedFormat: number;
  sendRateHz: number;
  totalPacketsReceived: number;
  validPacketsReceived: number;
  invalidPacketsReceived: number;
  packetsPerSecond: number;
  lastPacketReceivedAt: string | null;
  lastSenderAddress: string | null;
  lastHeader: PacketHeader | null;
  packetCountsByType: Record<string, number>;
  currentSession: SessionTelemetryData | null;
  playerTelemetry: PlayerCarTelemetry | null;
  playerLapData: PlayerLapData | null;
  bestLapTimeMs: number | null;
  deltaToBestLapMs: number | null;
  playerCarStatus?: PlayerCarStatus | null;
  playerCarDamage?: PlayerCarDamage | null;
  playerCarSetup?: PlayerCarSetup | null;
  playerParticipant?: PlayerParticipantInfo | null;
  strategy?: RaceStrategyAnalysisDto | null;
  formatSupported?: boolean;
  decodingStatus?: string;
  playerSessionHistory?: PlayerSessionHistory | null;
  activeSimulator?: string | null;
}

export interface UdpConfigDto {
  bindAddress: string;
  port: number;
  expectedFormat: number;
  sendRateHz: number;
  detectedLocalIps: string[];
}

export interface TelemetrySessionEntity {
  id: number;
  sessionUid: string;
  packetFormat: number;
  gameYear: number;
  gameVersion: string;
  trackName: string | null;
  sessionTypeName: string | null;
  weatherName: string | null;
  bestLapTimeMs: number | null;
  totalPacketsReceived: number;
  startedAt: string;
  lastPacketAt: string;
}

export interface TelemetrySamplePoint {
  timestamp: string;
  distance: number;
  speed: number;
  rpm: number;
  throttle: number;
  brake: number;
  gear: number;
}
