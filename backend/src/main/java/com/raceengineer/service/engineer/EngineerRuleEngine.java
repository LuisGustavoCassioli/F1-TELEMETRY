package com.raceengineer.service.engineer;

import com.raceengineer.dto.engineer.*;
import com.raceengineer.telemetry.packet.*;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Voice Engineer 2.0 — Deterministic, state-based rule engine for EA SPORTS F1 25.
 *
 * Key design principles:
 * - State-machine control with hysteresis & escalation (no repetitive spam while in the same condition).
 * - Carcass (inner) tyre temperature used as primary thermal metric; technically justified F1 25 limits.
 * - Strict lap/sector validity tracking (excludes pit laps, out-laps, invalid laps, Safety Car laps, and cross-session data).
 * - Zero narration of normal driving inputs (braking, throttle, speed thresholds).
 * - Professional, concise Formula 1 radio messages in Brazilian Portuguese.
 */
@Component
public class EngineerRuleEngine {

    private static final String[] WHEEL_NAMES_PT = {
            "traseiro esquerdo",
            "traseiro direito",
            "dianteiro esquerdo",
            "dianteiro direito"
    };

    private static final int MIN_VALID_SECTOR_MS = 10_000;
    private static final int MAX_COMPARABLE_SECTOR_DELTA_MS = 10_000;
    private static final long MIN_VALID_LAP_MS = 40_000L;
    private static final long MAX_COMPARABLE_LAP_DELTA_MS = 15_000L;

    enum StateTransition {
        NONE,
        INITIAL_ALERT,
        ESCALATION_ALERT,
        NORMALIZED
    }

    static class ThermalAlertState {
        private boolean active = false;
        private double lastAlertedValue = 0.0;

        void reset() {
            active = false;
            lastAlertedValue = 0.0;
        }

        boolean isActive() {
            return active;
        }

        StateTransition evaluateHigh(double value, double threshold, double escalationStep, double hysteresisMargin) {
            if (!active) {
                if (value >= threshold) {
                    active = true;
                    lastAlertedValue = value;
                    return StateTransition.INITIAL_ALERT;
                }
                return StateTransition.NONE;
            }
            if (value >= lastAlertedValue + escalationStep) {
                lastAlertedValue = value;
                return StateTransition.ESCALATION_ALERT;
            }
            if (value <= threshold - hysteresisMargin) {
                active = false;
                lastAlertedValue = 0.0;
                return StateTransition.NORMALIZED;
            }
            return StateTransition.NONE;
        }

        StateTransition evaluateLow(double value, double threshold, double hysteresisMargin) {
            if (!active) {
                if (value <= threshold) {
                    active = true;
                    lastAlertedValue = value;
                    return StateTransition.INITIAL_ALERT;
                }
                return StateTransition.NONE;
            }
            if (value >= threshold + hysteresisMargin) {
                active = false;
                lastAlertedValue = 0.0;
                return StateTransition.NORMALIZED;
            }
            return StateTransition.NONE;
        }
    }

    private final Clock clock;
    private final Map<String, Instant> cooldownMap = new ConcurrentHashMap<>();

    // Session & Safety state
    private String activeSessionUid;
    private Integer lastWeatherId;
    private Integer lastSafetyCarStatus;
    private Boolean lastYellowFlagActive;
    private Integer lastSessionTypeId;

    // Lap & Sector state with strict validity tracking
    private Integer lastLapNumber;
    private float lastLapDistanceMeters = 0f;
    private Long lastCompletedLapTimeMs;
    private Long sessionBestLapTimeMs;
    private Integer bestSector1Ms;
    private Integer bestSector2Ms;
    private Integer lastSector1ReportedLap;
    private Integer lastSector2ReportedLap;
    private Integer lastPitStatus;

    private boolean currentLapWasInvalid = false;
    private boolean currentLapHadPit = false;
    private boolean currentLapHadSafetyCar = false;
    private boolean currentLapIsOpeningLap = true;

    // Driving intensity state (for RACE_MODE / quiet mode suppression)
    private float lastSteerAngle = 0.0f;
    private float lastBrakeInput = 0.0f;
    private Integer lastSpeedKmh = null;

    // Stateful thermal & wear monitors (prevent repetition while staying in the same condition)
    private final ThermalAlertState engineTempState = new ThermalAlertState();
    private final ThermalAlertState[] brakeTempStates = {
            new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState()
    };
    private final ThermalAlertState[] tyreHighTempStates = {
            new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState()
    };
    private final ThermalAlertState[] tyreLowTempStates = {
            new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState()
    };
    private final ThermalAlertState tyreImbalanceState = new ThermalAlertState();
    private final ThermalAlertState[] tyreWearStates = {
            new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState(), new ThermalAlertState()
    };

    // Damage state tracking
    private int lastMaxWingDamage = 0;
    private int lastFloorDamage = 0;
    private int lastEngineDamage = 0;
    private int lastGearboxDamage = 0;
    private boolean lastDrsFault = false;
    private boolean lastErsFault = false;
    private boolean lastEngineBlown = false;
    private boolean lastEngineSeized = false;

    public EngineerRuleEngine() {
        this(Clock.systemUTC());
    }

    public EngineerRuleEngine(Clock clock) {
        this.clock = clock;
    }

    public synchronized void reset() {
        cooldownMap.clear();
        activeSessionUid = null;
        lastWeatherId = null;
        lastSafetyCarStatus = null;
        lastYellowFlagActive = null;
        lastSessionTypeId = null;
        lastLapNumber = null;
        lastLapDistanceMeters = 0f;
        lastCompletedLapTimeMs = null;
        sessionBestLapTimeMs = null;
        bestSector1Ms = null;
        bestSector2Ms = null;
        lastSector1ReportedLap = null;
        lastSector2ReportedLap = null;
        lastPitStatus = null;
        currentLapWasInvalid = false;
        currentLapHadPit = false;
        currentLapHadSafetyCar = false;
        currentLapIsOpeningLap = true;
        lastSteerAngle = 0.0f;
        lastBrakeInput = 0.0f;
        lastSpeedKmh = null;

        engineTempState.reset();
        tyreImbalanceState.reset();
        for (int i = 0; i < 4; i++) {
            brakeTempStates[i].reset();
            tyreHighTempStates[i].reset();
            tyreLowTempStates[i].reset();
            tyreWearStates[i].reset();
        }

        lastMaxWingDamage = 0;
        lastFloorDamage = 0;
        lastEngineDamage = 0;
        lastGearboxDamage = 0;
        lastDrsFault = false;
        lastErsFault = false;
        lastEngineBlown = false;
        lastEngineSeized = false;
    }

    public synchronized List<EngineerEventDto> evaluateSessionChange(
            String sessionUid,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (sessionUid == null || sessionUid.isBlank() || "0".equals(sessionUid)) {
            return events;
        }
        if (!sessionUid.equals(activeSessionUid)) {
            reset();
            activeSessionUid = sessionUid;
            tryEmit(
                    events,
                    "session.started",
                    EngineerEventCategory.SESSION,
                    EngineerEventPriority.HIGH,
                    "Sessão iniciada. Telemetria ativa.",
                    "Novo identificador de sessão detectado",
                    Math.max(15, config.defaultCooldownSeconds()),
                    config
            );
        }
        return events;
    }

    public synchronized List<EngineerEventDto> evaluateEventPacket(
            EventTelemetryData eventData,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (eventData == null || eventData.eventCode() == null) {
            return events;
        }

        switch (eventData.eventCode()) {
            case "SSTA" -> tryEmit(
                    events,
                    "session.started",
                    EngineerEventCategory.SESSION,
                    EngineerEventPriority.HIGH,
                    "Sessão iniciada. Telemetria ativa.",
                    "Pacote Event SSTA recebido",
                    Math.max(15, config.defaultCooldownSeconds()),
                    config
            );
            case "SEND", "CHQF" -> tryEmit(
                    events,
                    "session.ended",
                    EngineerEventCategory.SESSION,
                    EngineerEventPriority.HIGH,
                    "Sessão encerrada. Recolha o carro aos boxes.",
                    "Pacote Event " + eventData.eventCode() + " recebido",
                    Math.max(15, config.defaultCooldownSeconds()),
                    config
            );
            case "RDFL" -> tryEmit(
                    events,
                    "safety.red_flag",
                    EngineerEventCategory.SAFETY,
                    EngineerEventPriority.CRITICAL,
                    "Bandeira vermelha. Reduza a velocidade e retorne aos boxes.",
                    "Pacote Event RDFL recebido",
                    10,
                    config
            );
            case "SCAR" -> {
                if (eventData.safetyCarEventType() == 0) {
                    currentLapHadSafetyCar = true;
                    if (eventData.safetyCarType() == 1) {
                        tryEmit(
                                events,
                                "safety.sc_deployed",
                                EngineerEventCategory.SAFETY,
                                EngineerEventPriority.CRITICAL,
                                "Safety Car na pista. Controle o delta.",
                                "Pacote Event SCAR (Full SC Deployed)",
                                15,
                                config
                        );
                    } else if (eventData.safetyCarType() == 2) {
                        tryEmit(
                                events,
                                "safety.vsc_deployed",
                                EngineerEventCategory.SAFETY,
                                EngineerEventPriority.HIGH,
                                "Virtual Safety Car ativo. Mantenha o delta positivo.",
                                "Pacote Event SCAR (Virtual SC Deployed)",
                                15,
                                config
                        );
                    }
                } else if (eventData.safetyCarEventType() == 2 || eventData.safetyCarEventType() == 3) {
                    tryEmit(
                            events,
                            "safety.sc_ending",
                            EngineerEventCategory.SAFETY,
                            EngineerEventPriority.HIGH,
                            "Safety Car recolhendo. Prepare-se para a relargada.",
                            "Pacote Event SCAR (Returning/Resume)",
                            15,
                            config
                    );
                }
            }
            default -> {
                // Other event codes are not voiced
            }
        }
        return events;
    }

    public synchronized List<EngineerEventDto> evaluateSessionData(
            SessionTelemetryData session,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (session == null) {
            return events;
        }

        lastSessionTypeId = session.sessionTypeId();

        if (session.safetyCarStatus() == 1 || session.safetyCarStatus() == 2) {
            currentLapHadSafetyCar = true;
        }

        // Weather change (state transition only)
        if (lastWeatherId != null && lastWeatherId != session.weatherId()) {
            String weatherPt = translateWeatherPt(session.weatherId());
            tryEmit(
                    events,
                    "session.weather_change",
                    EngineerEventCategory.SESSION,
                    EngineerEventPriority.HIGH,
                    "Clima alterado para " + weatherPt + ".",
                    "m_weather alterado de " + lastWeatherId + " para " + session.weatherId(),
                    Math.max(30, config.defaultCooldownSeconds()),
                    config
            );
        }
        lastWeatherId = session.weatherId();

        // Safety Car status transitions
        if (lastSafetyCarStatus != null && lastSafetyCarStatus != session.safetyCarStatus()) {
            if (session.safetyCarStatus() == 1) {
                tryEmit(
                        events,
                        "safety.sc_deployed",
                        EngineerEventCategory.SAFETY,
                        EngineerEventPriority.CRITICAL,
                        "Safety Car na pista. Controle o delta.",
                        "m_safetyCarStatus = 1 (Full Safety Car)",
                        15,
                        config
                );
            } else if (session.safetyCarStatus() == 2) {
                tryEmit(
                        events,
                        "safety.vsc_deployed",
                        EngineerEventCategory.SAFETY,
                        EngineerEventPriority.HIGH,
                        "Virtual Safety Car ativo. Mantenha o delta positivo.",
                        "m_safetyCarStatus = 2 (Virtual Safety Car)",
                        15,
                        config
                );
            } else if (session.safetyCarStatus() == 0 && (lastSafetyCarStatus == 1 || lastSafetyCarStatus == 2)) {
                tryEmit(
                        events,
                        "safety.track_clear",
                        EngineerEventCategory.SAFETY,
                        EngineerEventPriority.HIGH,
                        "Pista liberada. Bandeira verde.",
                        "m_safetyCarStatus retornou para 0",
                        15,
                        config
                );
            }
        }
        lastSafetyCarStatus = session.safetyCarStatus();

        // Yellow flag state transition
        if (lastYellowFlagActive != null && !lastYellowFlagActive && session.yellowFlagActive()) {
            tryEmit(
                    events,
                    "safety.yellow_flag",
                    EngineerEventCategory.SAFETY,
                    EngineerEventPriority.HIGH,
                    "Amarelas na pista. Atenção.",
                    "MarshalZone com flag amarela (3)",
                    Math.max(15, config.defaultCooldownSeconds()),
                    config
            );
        }
        lastYellowFlagActive = session.yellowFlagActive();

        return events;
    }

    public synchronized List<EngineerEventDto> evaluateLapData(
            PlayerLapData lapData,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (lapData == null) {
            return events;
        }

        lastLapDistanceMeters = lapData.lapDistanceMeters();

        // Pit lane entry detection
        if (lapData.pitStatus() > 0) {
            currentLapHadPit = true;
        }
        if (lastPitStatus != null && lastPitStatus == 0 && lapData.pitStatus() > 0) {
            tryEmit(
                    events,
                    "session.pit_entry",
                    EngineerEventCategory.SESSION,
                    EngineerEventPriority.HIGH,
                    "Entrada nos boxes confirmada. Atenção ao limitador.",
                    "m_pitStatus alterado de 0 para " + lapData.pitStatus(),
                    Math.max(20, config.defaultCooldownSeconds()),
                    config
            );
        }
        lastPitStatus = lapData.pitStatus();

        // Detect lap transition BEFORE updating currentLapWasInvalid for the new lap
        if (lastLapNumber != null && lapData.currentLapNum() > lastLapNumber) {
            boolean completedLapClean = !currentLapWasInvalid
                    && !currentLapHadPit
                    && !currentLapHadSafetyCar
                    && !currentLapIsOpeningLap;

            long completedLapMs = lapData.lastLapTimeInMs();
            if (completedLapClean
                    && completedLapMs >= MIN_VALID_LAP_MS
                    && !Objects.equals(completedLapMs, lastCompletedLapTimeMs)) {
                lastCompletedLapTimeMs = completedLapMs;
                if (sessionBestLapTimeMs == null) {
                    sessionBestLapTimeMs = completedLapMs;
                    tryEmit(
                            events,
                            "laps.lap_completed",
                            EngineerEventCategory.LAPS,
                            EngineerEventPriority.MEDIUM,
                            "Volta de referência registrada em " + formatLapTimePt(completedLapMs) + ".",
                            "Primeira volta limpa registrada (" + completedLapMs + "ms)",
                            5,
                            config
                    );
                } else if (completedLapMs < sessionBestLapTimeMs) {
                    long improvementMs = sessionBestLapTimeMs - completedLapMs;
                    sessionBestLapTimeMs = completedLapMs;
                    if (improvementMs <= MAX_COMPARABLE_LAP_DELTA_MS) {
                        tryEmit(
                                events,
                                "laps.personal_best",
                                EngineerEventCategory.LAPS,
                                EngineerEventPriority.MEDIUM,
                                "Boa volta. Novo recorde pessoal, melhora de " + formatTenthsPt(improvementMs) + ".",
                                "Nova melhor volta limpa: " + completedLapMs + "ms (ganho " + improvementMs + "ms)",
                                5,
                                config
                        );
                    } else {
                        tryEmit(
                                events,
                                "laps.personal_best",
                                EngineerEventCategory.LAPS,
                                EngineerEventPriority.MEDIUM,
                                "Boa volta. Novo recorde pessoal.",
                                "Nova melhor volta limpa: " + completedLapMs + "ms",
                                5,
                                config
                        );
                    }
                } else {
                    long deltaMs = completedLapMs - sessionBestLapTimeMs;
                    // Never announce absurd pace deltas (e.g., +19.7s from pit/spin/traffic incident)
                    if (deltaMs >= config.lapDeltaSignificantMs() && deltaMs <= MAX_COMPARABLE_LAP_DELTA_MS) {
                        tryEmit(
                                events,
                                "laps.time_loss",
                                EngineerEventCategory.LAPS,
                                EngineerEventPriority.LOW,
                                "Volta concluída. Delta positivo de " + formatTenthsPt(deltaMs) + ".",
                                "Delta positivo limpo de " + deltaMs + "ms",
                                5,
                                config
                        );
                    }
                }
            }

            // Reset per-lap validity trackers for the newly started lap
            currentLapWasInvalid = lapData.currentLapInvalid();
            currentLapHadPit = lapData.pitStatus() > 0;
            currentLapHadSafetyCar = lastSafetyCarStatus != null && (lastSafetyCarStatus == 1 || lastSafetyCarStatus == 2);
            currentLapIsOpeningLap = lapData.currentLapNum() <= 1;
        } else {
            // Track if current lap became invalid at any point
            if (lapData.currentLapInvalid()) {
                currentLapWasInvalid = true;
            }
            if (lastLapNumber == null) {
                currentLapIsOpeningLap = lapData.currentLapNum() <= 1;
            }
        }
        lastLapNumber = lapData.currentLapNum();

        // Sector comparisons ONLY on clean, non-pit, non-SC, non-opening laps with complete sector times
        boolean currentLapComparable = !currentLapWasInvalid
                && !lapData.currentLapInvalid()
                && !currentLapHadPit
                && lapData.pitStatus() == 0
                && !currentLapHadSafetyCar
                && !currentLapIsOpeningLap;

        if (currentLapComparable) {
            // Sector 1 completed (car is now in Sector 2)
            if (lapData.sector() == 2
                    && lapData.sector1TimeMs() >= MIN_VALID_SECTOR_MS
                    && !Objects.equals(lastSector1ReportedLap, lapData.currentLapNum())) {
                lastSector1ReportedLap = lapData.currentLapNum();
                evaluateSectorComparison(events, 1, lapData.sector1TimeMs(), config);
            }

            // Sector 2 completed (car is now in Sector 3)
            if (lapData.sector() == 3
                    && lapData.sector2TimeMs() >= MIN_VALID_SECTOR_MS
                    && !Objects.equals(lastSector2ReportedLap, lapData.currentLapNum())) {
                lastSector2ReportedLap = lapData.currentLapNum();
                evaluateSectorComparison(events, 2, lapData.sector2TimeMs(), config);
            }
        }

        return events;
    }

    private void evaluateSectorComparison(
            List<EngineerEventDto> events,
            int sectorNumber,
            int sectorTimeMs,
            EngineerRuleConfigDto config
    ) {
        Integer bestRef = (sectorNumber == 1) ? bestSector1Ms : bestSector2Ms;
        String sectorLabel = (sectorNumber == 1) ? "primeiro setor" : "segundo setor";

        if (bestRef == null) {
            if (sectorNumber == 1) bestSector1Ms = sectorTimeMs;
            else bestSector2Ms = sectorTimeMs;
            return;
        }

        int diffMs = sectorTimeMs - bestRef;
        // Guard against uncomparable anomalies (e.g., spin, pit lane, flashback > 10s difference)
        if (Math.abs(diffMs) > MAX_COMPARABLE_SECTOR_DELTA_MS) {
            return;
        }

        if (diffMs < 0) {
            if (sectorNumber == 1) bestSector1Ms = sectorTimeMs;
            else bestSector2Ms = sectorTimeMs;

            int gainMs = Math.abs(diffMs);
            if (gainMs >= 150) {
                tryEmit(
                        events,
                        "laps.sector" + sectorNumber + "_best",
                        EngineerEventCategory.LAPS,
                        EngineerEventPriority.MEDIUM,
                        "Você melhorou " + formatTenthsPt(gainMs) + " no " + sectorLabel + ".",
                        "Setor " + sectorNumber + " melhorou " + gainMs + "ms em volta válida",
                        8,
                        config
                );
            }
        } else if (diffMs >= config.lapDeltaSignificantMs()) {
            tryEmit(
                    events,
                    "laps.sector" + sectorNumber + "_loss",
                    EngineerEventCategory.LAPS,
                    EngineerEventPriority.LOW,
                    "Perda de " + formatTenthsPt(diffMs) + " no " + sectorLabel + ".",
                    "Setor " + sectorNumber + " acima da referência em " + diffMs + "ms",
                    10,
                    config
            );
        }
    }

    public synchronized List<EngineerEventDto> evaluateCarTelemetry(
            PlayerCarTelemetry telemetry,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (telemetry == null) {
            return events;
        }

        float previousBrakeInput = lastBrakeInput;
        lastSteerAngle = telemetry.steer();
        lastBrakeInput = telemetry.brake();
        int speed = telemetry.speedKmh();

        // 1. Tyre Temperatures (Primary: Carcass/Inner temp; Surface only as fallback)
        int[] innerTemps = telemetry.tyresInnerTemperatureCelsius();
        int[] surfaceTemps = telemetry.tyresSurfaceTemperatureCelsius();
        int[] effectiveTemps = selectAuthoritativeTyreTemps(innerTemps, surfaceTemps);

        if (effectiveTemps != null) {
            int maxTemp = Integer.MIN_VALUE;
            int minTemp = Integer.MAX_VALUE;
            int hottestIdx = -1;

            boolean canEvaluateColdTyres = speed >= 100
                    && !currentLapIsOpeningLap
                    && !currentLapHadPit
                    && !currentLapHadSafetyCar
                    && lastLapDistanceMeters >= 600f;

            for (int i = 0; i < 4; i++) {
                int temp = effectiveTemps[i];
                if (temp <= 0) continue;

                if (temp > maxTemp) {
                    maxTemp = temp;
                    hottestIdx = i;
                }
                if (temp < minTemp) {
                    minTemp = temp;
                }

                // Stateful High Tyre Temp (escalation +6°C, normalization hysteresis -5°C)
                StateTransition highTr = tyreHighTempStates[i].evaluateHigh(
                        temp, config.tyreHighTempCelsius(), 6.0, 5.0
                );
                if (highTr == StateTransition.INITIAL_ALERT) {
                    tryEmit(
                            events,
                            "tyres.high_temp." + i,
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.HIGH,
                            "Temperatura do pneu " + WHEEL_NAMES_PT[i] + " acima do limite, " + temp + " graus.",
                            "Carcaça pneu " + WHEEL_NAMES_PT[i] + " >= " + config.tyreHighTempCelsius() + "°C",
                            config.defaultCooldownSeconds(),
                            config
                    );
                } else if (highTr == StateTransition.ESCALATION_ALERT) {
                    tryEmit(
                            events,
                            "tyres.high_temp_escalation." + i,
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.CRITICAL,
                            "Agravamento térmico no pneu " + WHEEL_NAMES_PT[i] + ", " + temp + " graus. Gerencie o ritmo.",
                            "Carcaça pneu " + WHEEL_NAMES_PT[i] + " escalou para " + temp + "°C",
                            15,
                            config
                    );
                } else if (highTr == StateTransition.NORMALIZED) {
                    tryEmit(
                            events,
                            "tyres.temp_normalized." + i,
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.LOW,
                            "Temperatura do pneu " + WHEEL_NAMES_PT[i] + " normalizada.",
                            "Carcaça pneu " + WHEEL_NAMES_PT[i] + " retornou à faixa segura (" + temp + "°C)",
                            config.defaultCooldownSeconds(),
                            config
                    );
                }

                // Stateful Low Tyre Temp (only after warmup on flying laps)
                if (canEvaluateColdTyres) {
                    StateTransition lowTr = tyreLowTempStates[i].evaluateLow(
                            temp, config.tyreLowTempCelsius(), 6.0
                    );
                    if (lowTr == StateTransition.INITIAL_ALERT) {
                        tryEmit(
                                events,
                                "tyres.low_temp." + i,
                                EngineerEventCategory.TYRES,
                                EngineerEventPriority.MEDIUM,
                                "Pneu " + WHEEL_NAMES_PT[i] + " abaixo da janela térmica, " + temp + " graus.",
                                "Carcaça pneu " + WHEEL_NAMES_PT[i] + " <= " + config.tyreLowTempCelsius() + "°C após aquecimento",
                                config.defaultCooldownSeconds(),
                                config
                        );
                    }
                }
            }

            // Stateful Tyre Thermal Imbalance (spread across carcass temps, only after warmup, hysteresis -4°C)
            if (canEvaluateColdTyres && hottestIdx >= 0 && minTemp > 30 && maxTemp > minTemp) {
                int spread = maxTemp - minTemp;
                StateTransition imbTr = tyreImbalanceState.evaluateHigh(
                        spread, config.tyreTempDeltaCelsius(), 8.0, 4.0
                );
                if (imbTr == StateTransition.INITIAL_ALERT) {
                    tryEmit(
                            events,
                            "tyres.temp_imbalance",
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.LOW,
                            "Desequilíbrio térmico entre os pneus. " + capitalize(WHEEL_NAMES_PT[hottestIdx])
                                    + " está " + spread + " graus acima.",
                            "Diferença térmica de carcaça >= " + config.tyreTempDeltaCelsius() + "°C",
                            Math.max(30, config.defaultCooldownSeconds()),
                            config
                    );
                }
            }
        }

        // 2. Stateful Engine Temperature (escalation +6°C, normalization hysteresis -7°C)
        int engineTemp = telemetry.engineTemperatureCelsius();
        if (engineTemp > 0) {
            StateTransition engTr = engineTempState.evaluateHigh(
                    engineTemp, config.engineHighTempCelsius(), 6.0, 7.0
            );
            if (engTr == StateTransition.INITIAL_ALERT) {
                tryEmit(
                        events,
                        "engine.high_temp",
                        EngineerEventCategory.ENGINE,
                        EngineerEventPriority.HIGH,
                        "Temperatura do motor acima do limite configurado, " + engineTemp + " graus.",
                        "m_engineTemperature >= " + config.engineHighTempCelsius() + "°C (" + engineTemp + "°C)",
                        config.defaultCooldownSeconds(),
                        config
                );
            } else if (engTr == StateTransition.ESCALATION_ALERT) {
                tryEmit(
                        events,
                        "engine.high_temp_escalation",
                        EngineerEventCategory.ENGINE,
                        EngineerEventPriority.CRITICAL,
                        "Atenção. Temperatura do motor subiu para " + engineTemp + " graus.",
                        "m_engineTemperature agravou para " + engineTemp + "°C",
                        15,
                        config
                );
            } else if (engTr == StateTransition.NORMALIZED) {
                tryEmit(
                        events,
                        "engine.temp_normalized",
                        EngineerEventCategory.ENGINE,
                        EngineerEventPriority.MEDIUM,
                        "Temperatura do motor normalizada.",
                        "m_engineTemperature retornou para " + engineTemp + "°C",
                        config.defaultCooldownSeconds(),
                        config
                );
            }
        }

        // 3. Stateful Brake Temperatures (escalation +80°C, normalization hysteresis -150°C)
        int[] brakeTemps = telemetry.brakesTemperatureCelsius();
        if (brakeTemps != null && brakeTemps.length == 4) {
            for (int i = 0; i < 4; i++) {
                int bTemp = brakeTemps[i];
                StateTransition brkTr = brakeTempStates[i].evaluateHigh(
                        bTemp, config.brakeHighTempCelsius(), 80.0, 150.0
                );
                if (brkTr == StateTransition.INITIAL_ALERT) {
                    tryEmit(
                            events,
                            "engine.brake_high_temp." + i,
                            EngineerEventCategory.ENGINE,
                            EngineerEventPriority.HIGH,
                            "Temperatura do freio " + WHEEL_NAMES_PT[i] + " acima do limite, " + bTemp + " graus.",
                            "m_brakesTemperature >= " + config.brakeHighTempCelsius() + "°C",
                            config.defaultCooldownSeconds(),
                            config
                    );
                } else if (brkTr == StateTransition.ESCALATION_ALERT) {
                    tryEmit(
                            events,
                            "engine.brake_high_temp_escalation." + i,
                            EngineerEventCategory.ENGINE,
                            EngineerEventPriority.CRITICAL,
                            "Freio " + WHEEL_NAMES_PT[i] + " em superaquecimento crítico, " + bTemp + " graus.",
                            "m_brakesTemperature escalou para " + bTemp + "°C",
                            15,
                            config
                    );
                } else if (brkTr == StateTransition.NORMALIZED) {
                    tryEmit(
                            events,
                            "engine.brake_normalized." + i,
                            EngineerEventCategory.ENGINE,
                            EngineerEventPriority.LOW,
                            "Temperatura do freio " + WHEEL_NAMES_PT[i] + " normalizada.",
                            "m_brakesTemperature retornou à faixa segura (" + bTemp + "°C)",
                            config.defaultCooldownSeconds(),
                            config
                    );
                }
            }
        }

        // 4. Severe technical anomaly only (sudden unbraked speed loss, e.g., collision/spin)
        // Normal driving narration (braking, throttle, speed limit) has been removed in Voice Engineer 2.0.
        if (lastSpeedKmh != null && lastSpeedKmh > 140) {
            int speedDrop = lastSpeedKmh - speed;
            if (speedDrop >= config.speedDropVariationKmh()
                    && telemetry.brake() < 0.15f
                    && previousBrakeInput < 0.15f) {
                tryEmit(
                        events,
                        "telemetry.speed_variation",
                        EngineerEventCategory.TELEMETRY,
                        EngineerEventPriority.HIGH,
                        "Queda brusca de velocidade sem frenagem detectada. Verifique o carro.",
                        "Queda súbita de " + speedDrop + " km/h sem acionamento de freio",
                        Math.max(20, config.defaultCooldownSeconds()),
                        config
                );
            }
        }
        lastSpeedKmh = speed;

        return events;
    }

    public synchronized List<EngineerEventDto> evaluateCarDamage(
            PlayerCarDamage damage,
            EngineerRuleConfigDto config
    ) {
        List<EngineerEventDto> events = new ArrayList<>();
        if (damage == null) {
            return events;
        }

        if (damage.engineBlown() && !lastEngineBlown) {
            tryEmit(
                    events,
                    "engine.blown",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Falha crítica no motor. Recolha o carro imediatamente.",
                    "m_engineBlown = 1",
                    10,
                    config
            );
        }
        lastEngineBlown = damage.engineBlown();

        if (damage.engineSeized() && !lastEngineSeized) {
            tryEmit(
                    events,
                    "engine.seized",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Motor travado detectado pela telemetria.",
                    "m_engineSeized = 1",
                    10,
                    config
            );
        }
        lastEngineSeized = damage.engineSeized();

        if (damage.drsFault() && !lastDrsFault) {
            tryEmit(
                    events,
                    "engine.drs_fault",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.HIGH,
                    "Falha no sistema de DRS detectada.",
                    "m_drsFault = 1",
                    20,
                    config
            );
        }
        lastDrsFault = damage.drsFault();

        if (damage.ersFault() && !lastErsFault) {
            tryEmit(
                    events,
                    "engine.ers_fault",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Falha crítica no sistema ERS detectada.",
                    "m_ersFault = 1",
                    20,
                    config
            );
        }
        lastErsFault = damage.ersFault();

        int maxWing = Math.max(
                damage.frontLeftWingDamagePercent(),
                Math.max(damage.frontRightWingDamagePercent(), damage.rearWingDamagePercent())
        );
        if (maxWing >= config.damageThresholdPercent() && maxWing >= lastMaxWingDamage + 10) {
            String part = damage.rearWingDamagePercent() == maxWing ? "asa traseira"
                    : (damage.frontLeftWingDamagePercent() >= damage.frontRightWingDamagePercent()
                    ? "asa dianteira esquerda" : "asa dianteira direita");
            tryEmit(
                    events,
                    "engine.wing_damage",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Dano na " + part + ", " + maxWing + " por cento.",
                    "Dano de asa >= " + config.damageThresholdPercent() + "% (" + maxWing + "%)",
                    15,
                    config
            );
            lastMaxWingDamage = maxWing;
        } else if (maxWing == 0) {
            lastMaxWingDamage = 0; // Repaired in pit stop
        }

        if (damage.floorDamagePercent() >= config.damageThresholdPercent()
                && damage.floorDamagePercent() >= lastFloorDamage + 10) {
            tryEmit(
                    events,
                    "engine.floor_damage",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Dano no assoalho, " + damage.floorDamagePercent() + " por cento.",
                    "m_floorDamage >= " + config.damageThresholdPercent() + "%",
                    20,
                    config
            );
            lastFloorDamage = damage.floorDamagePercent();
        } else if (damage.floorDamagePercent() == 0) {
            lastFloorDamage = 0;
        }

        if (damage.engineDamagePercent() >= config.damageThresholdPercent()
                && damage.engineDamagePercent() >= lastEngineDamage + 10) {
            tryEmit(
                    events,
                    "engine.unit_damage",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Dano na unidade de potência, " + damage.engineDamagePercent() + " por cento.",
                    "m_engineDamage >= " + config.damageThresholdPercent() + "%",
                    20,
                    config
            );
            lastEngineDamage = damage.engineDamagePercent();
        } else if (damage.engineDamagePercent() == 0) {
            lastEngineDamage = 0;
        }

        if (damage.gearboxDamagePercent() >= config.damageThresholdPercent()
                && damage.gearboxDamagePercent() >= lastGearboxDamage + 10) {
            tryEmit(
                    events,
                    "engine.gearbox_damage",
                    EngineerEventCategory.ENGINE,
                    EngineerEventPriority.CRITICAL,
                    "Dano na caixa de câmbio, " + damage.gearboxDamagePercent() + " por cento.",
                    "m_gearBoxDamage >= " + config.damageThresholdPercent() + "%",
                    20,
                    config
            );
            lastGearboxDamage = damage.gearboxDamagePercent();
        } else if (damage.gearboxDamagePercent() == 0) {
            lastGearboxDamage = 0;
        }

        // Stateful Tyre Wear (escalation +15%, resets on pit stop when wear drops below 20%)
        float[] wear = damage.tyresWearPercent();
        if (wear != null && wear.length == 4) {
            for (int i = 0; i < 4; i++) {
                float w = wear[i];
                StateTransition wearTr = tyreWearStates[i].evaluateHigh(
                        w, config.tyreHighWearPercent(), 15.0, 40.0
                );
                if (wearTr == StateTransition.INITIAL_ALERT) {
                    tryEmit(
                            events,
                            "tyres.high_wear." + i,
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.HIGH,
                            "Desgaste elevado no pneu " + WHEEL_NAMES_PT[i] + ", " + Math.round(w) + " por cento.",
                            "m_tyresWear >= " + config.tyreHighWearPercent() + "% (" + Math.round(w) + "%)",
                            Math.max(30, config.defaultCooldownSeconds()),
                            config
                    );
                } else if (wearTr == StateTransition.ESCALATION_ALERT) {
                    tryEmit(
                            events,
                            "tyres.critical_wear." + i,
                            EngineerEventCategory.TYRES,
                            EngineerEventPriority.CRITICAL,
                            "Desgaste crítico no pneu " + WHEEL_NAMES_PT[i] + ", " + Math.round(w) + " por cento.",
                            "m_tyresWear escalou para " + Math.round(w) + "%",
                            20,
                            config
                    );
                }
            }
        }

        return events;
    }

    private int[] selectAuthoritativeTyreTemps(int[] innerTemps, int[] surfaceTemps) {
        if (innerTemps != null && innerTemps.length == 4) {
            for (int t : innerTemps) {
                if (t > 0) {
                    return innerTemps;
                }
            }
        }
        if (surfaceTemps != null && surfaceTemps.length == 4) {
            return surfaceTemps;
        }
        return null;
    }

    private void tryEmit(
            List<EngineerEventDto> target,
            String eventKey,
            EngineerEventCategory category,
            EngineerEventPriority priority,
            String message,
            String triggerCondition,
            int cooldownSeconds,
            EngineerRuleConfigDto config
    ) {
        if (config == null || !config.enabled()) {
            return;
        }
        if (config.communicationProfile() == EngineerCommunicationProfile.SILENT) {
            return;
        }
        if (config.enabledCategories() != null && Boolean.FALSE.equals(config.enabledCategories().get(category))) {
            return;
        }

        // Profile filtering
        EngineerCommunicationProfile profile = config.communicationProfile();
        if (profile == EngineerCommunicationProfile.ALERTS_ONLY
                && priority.getWeight() < EngineerEventPriority.HIGH.getWeight()) {
            return;
        }
        if ((profile == EngineerCommunicationProfile.REDUCED || profile == EngineerCommunicationProfile.RACE_MODE)
                && priority == EngineerEventPriority.LOW) {
            return;
        }

        // RACE_MODE & Fast-Lap Quiet Mode: avoid non-critical chatter during intense driving
        boolean intenseDriving = Math.abs(lastSteerAngle) > 0.22f || lastBrakeInput > 0.40f;
        if (profile == EngineerCommunicationProfile.RACE_MODE
                && priority == EngineerEventPriority.MEDIUM
                && intenseDriving
                && category != EngineerEventCategory.SAFETY) {
            return;
        }

        if (config.fastLapQuietMode() && priority.getWeight() < EngineerEventPriority.HIGH.getWeight()) {
            boolean isQualifyingOrTimeTrial = lastSessionTypeId != null
                    && ((lastSessionTypeId >= 5 && lastSessionTypeId <= 14) || lastSessionTypeId == 18);
            if (intenseDriving && (category == EngineerEventCategory.LAPS || category == EngineerEventCategory.TELEMETRY)) {
                return;
            }
            if (isQualifyingOrTimeTrial && priority == EngineerEventPriority.LOW) {
                return;
            }
        }

        Instant now = clock.instant();
        Instant lastSent = cooldownMap.get(eventKey);
        if (lastSent != null && Duration.between(lastSent, now).getSeconds() < cooldownSeconds) {
            return;
        }

        cooldownMap.put(eventKey, now);
        target.add(new EngineerEventDto(
                UUID.randomUUID().toString(),
                eventKey,
                category,
                priority,
                message,
                now.toString(),
                cooldownSeconds,
                triggerCondition
        ));
    }

    private String translateWeatherPt(int weatherId) {
        return switch (weatherId) {
            case 0 -> "céu limpo";
            case 1 -> "poucas nuvens";
            case 2 -> "nublado";
            case 3 -> "chuva leve";
            case 4 -> "chuva forte";
            case 5 -> "tempestade";
            default -> "condição desconhecida";
        };
    }

    private String formatTenthsPt(long diffMs) {
        double seconds = diffMs / 1000.0;
        if (seconds < 1.0) {
            int tenths = (int) Math.round(diffMs / 100.0);
            if (tenths <= 1) return "um décimo";
            return tenths + " décimos";
        }
        return String.format(Locale.forLanguageTag("pt-BR"), "%.1f segundos", seconds);
    }

    private String formatLapTimePt(long ms) {
        long totalSeconds = ms / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        long tenths = (ms % 1000) / 100;
        if (minutes > 0) {
            return minutes + " minuto" + (minutes > 1 ? "s" : "") + " e " + seconds + " vírgula " + tenths + " segundos";
        }
        return seconds + " vírgula " + tenths + " segundos";
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
