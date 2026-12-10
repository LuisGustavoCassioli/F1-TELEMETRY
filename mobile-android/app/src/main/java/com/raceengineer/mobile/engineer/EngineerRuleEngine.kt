package com.raceengineer.mobile.engineer

import com.raceengineer.mobile.telemetry.*
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Voice Engineer 2.0 — Standalone Kotlin deterministic rule engine running directly on Android.
 * State-machine thermal alerting (no spam), carcass tyre temps, strict lap/sector validation,
 * zero driving narration, and RACE_MODE profile.
 */
class EngineerRuleEngine(
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        private val WHEEL_NAMES_PT = arrayOf(
            "traseiro esquerdo",
            "traseiro direito",
            "dianteiro esquerdo",
            "dianteiro direito"
        )
        private const val MIN_VALID_SECTOR_MS = 10_000
        private const val MAX_COMPARABLE_SECTOR_DELTA_MS = 10_000
        private const val MIN_VALID_LAP_MS = 40_000L
        private const val MAX_COMPARABLE_LAP_DELTA_MS = 15_000L
    }

    private enum class StateTransition { NONE, INITIAL_ALERT, ESCALATION_ALERT, NORMALIZED }

    private class ThermalAlertState {
        var active = false
        var lastAlertedValue = 0.0

        fun reset() {
            active = false
            lastAlertedValue = 0.0
        }

        fun evaluateHigh(value: Double, threshold: Double, escalationStep: Double, hysteresis: Double): StateTransition {
            if (!active) {
                if (value >= threshold) {
                    active = true
                    lastAlertedValue = value
                    return StateTransition.INITIAL_ALERT
                }
                return StateTransition.NONE
            }
            if (value >= lastAlertedValue + escalationStep) {
                lastAlertedValue = value
                return StateTransition.ESCALATION_ALERT
            }
            if (value <= threshold - hysteresis) {
                active = false
                lastAlertedValue = 0.0
                return StateTransition.NORMALIZED
            }
            return StateTransition.NONE
        }

        fun evaluateLow(value: Double, threshold: Double, hysteresis: Double): StateTransition {
            if (!active) {
                if (value <= threshold) {
                    active = true
                    lastAlertedValue = value
                    return StateTransition.INITIAL_ALERT
                }
                return StateTransition.NONE
            }
            if (value >= threshold + hysteresis) {
                active = false
                lastAlertedValue = 0.0
                return StateTransition.NORMALIZED
            }
            return StateTransition.NONE
        }
    }

    private val cooldownMap = ConcurrentHashMap<String, Long>()

    private var activeSessionUid: String? = null
    private var lastWeatherId: Int? = null
    private var lastSafetyCarStatus: Int? = null
    private var lastYellowFlagActive: Boolean? = null
    private var lastSessionTypeId: Int? = null

    private var lastLapNumber: Int? = null
    private var lastLapDistanceMeters: Float = 0f
    private var lastCompletedLapTimeMs: Long? = null
    private var sessionBestLapTimeMs: Long? = null
    private var bestSector1Ms: Int? = null
    private var bestSector2Ms: Int? = null
    private var lastSector1ReportedLap: Int? = null
    private var lastSector2ReportedLap: Int? = null
    private var lastPitStatus: Int? = null

    private var currentLapWasInvalid = false
    private var currentLapHadPit = false
    private var currentLapHadSafetyCar = false
    private var currentLapIsOpeningLap = true

    private var lastSteerAngle = 0f
    private var lastBrakeInput = 0f
    private var lastSpeedKmh: Int? = null

    private val engineTempState = ThermalAlertState()
    private val brakeTempStates = Array(4) { ThermalAlertState() }
    private val tyreHighTempStates = Array(4) { ThermalAlertState() }
    private val tyreLowTempStates = Array(4) { ThermalAlertState() }
    private val tyreImbalanceState = ThermalAlertState()
    private val tyreWearStates = Array(4) { ThermalAlertState() }

    private var lastMaxWingDamage = 0
    private var lastFloorDamage = 0
    private var lastEngineDamage = 0
    private var lastGearboxDamage = 0
    private var lastDrsFault = false
    private var lastErsFault = false
    private var lastEngineBlown = false
    private var lastEngineSeized = false

    @Synchronized
    fun reset() {
        cooldownMap.clear()
        activeSessionUid = null
        lastWeatherId = null
        lastSafetyCarStatus = null
        lastYellowFlagActive = null
        lastSessionTypeId = null
        lastLapNumber = null
        lastLapDistanceMeters = 0f
        lastCompletedLapTimeMs = null
        sessionBestLapTimeMs = null
        bestSector1Ms = null
        bestSector2Ms = null
        lastSector1ReportedLap = null
        lastSector2ReportedLap = null
        lastPitStatus = null
        currentLapWasInvalid = false
        currentLapHadPit = false
        currentLapHadSafetyCar = false
        currentLapIsOpeningLap = true
        lastSteerAngle = 0f
        lastBrakeInput = 0f
        lastSpeedKmh = null
        engineTempState.reset()
        tyreImbalanceState.reset()
        for (i in 0..3) {
            brakeTempStates[i].reset()
            tyreHighTempStates[i].reset()
            tyreLowTempStates[i].reset()
            tyreWearStates[i].reset()
        }
        lastMaxWingDamage = 0
        lastFloorDamage = 0
        lastEngineDamage = 0
        lastGearboxDamage = 0
        lastDrsFault = false
        lastErsFault = false
        lastEngineBlown = false
        lastEngineSeized = false
    }

    @Synchronized
    fun evaluateSessionChange(sessionUid: String?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (sessionUid.isNullOrBlank() || sessionUid == "0") return events
        if (sessionUid != activeSessionUid) {
            reset()
            activeSessionUid = sessionUid
            tryEmit(
                events, "session.started", EngineerEventCategory.SESSION, EngineerEventPriority.HIGH,
                "Sessão iniciada. Telemetria ativa.", "Novo SessionUID", maxOf(15, config.defaultCooldownSeconds), config
            )
        }
        return events
    }

    @Synchronized
    fun evaluateEventPacket(eventData: EventTelemetryData?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (eventData == null) return events
        when (eventData.eventCode) {
            "SSTA" -> tryEmit(
                events, "session.started", EngineerEventCategory.SESSION, EngineerEventPriority.HIGH,
                "Sessão iniciada. Telemetria ativa.", "Evento SSTA", maxOf(15, config.defaultCooldownSeconds), config
            )
            "SEND", "CHQF" -> tryEmit(
                events, "session.ended", EngineerEventCategory.SESSION, EngineerEventPriority.HIGH,
                "Sessão encerrada. Recolha o carro aos boxes.", "Evento ${eventData.eventCode}", maxOf(15, config.defaultCooldownSeconds), config
            )
            "RDFL" -> tryEmit(
                events, "safety.red_flag", EngineerEventCategory.SAFETY, EngineerEventPriority.CRITICAL,
                "Bandeira vermelha. Reduza a velocidade e retorne aos boxes.", "Evento RDFL", 10, config
            )
            "SCAR" -> {
                if (eventData.safetyCarEventType == 0) {
                    currentLapHadSafetyCar = true
                    if (eventData.safetyCarType == 1) {
                        tryEmit(
                            events, "safety.sc_deployed", EngineerEventCategory.SAFETY, EngineerEventPriority.CRITICAL,
                            "Safety Car na pista. Controle o delta.", "SCAR Full SC", 15, config
                        )
                    } else if (eventData.safetyCarType == 2) {
                        tryEmit(
                            events, "safety.vsc_deployed", EngineerEventCategory.SAFETY, EngineerEventPriority.HIGH,
                            "Virtual Safety Car ativo. Mantenha o delta positivo.", "SCAR VSC", 15, config
                        )
                    }
                } else if (eventData.safetyCarEventType == 2 || eventData.safetyCarEventType == 3) {
                    tryEmit(
                        events, "safety.sc_ending", EngineerEventCategory.SAFETY, EngineerEventPriority.HIGH,
                        "Safety Car recolhendo. Prepare-se para a relargada.", "SCAR Ending", 15, config
                    )
                }
            }
        }
        return events
    }

    @Synchronized
    fun evaluateSessionData(session: SessionTelemetryData?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (session == null) return events
        lastSessionTypeId = session.sessionTypeId
        if (session.safetyCarStatus == 1 || session.safetyCarStatus == 2) currentLapHadSafetyCar = true

        if (lastWeatherId != null && lastWeatherId != session.weatherId) {
            tryEmit(
                events, "session.weather_change", EngineerEventCategory.SESSION, EngineerEventPriority.HIGH,
                "Clima alterado para ${session.weatherName.lowercase()}.", "m_weather alterado", maxOf(30, config.defaultCooldownSeconds), config
            )
        }
        lastWeatherId = session.weatherId

        if (lastSafetyCarStatus != null && lastSafetyCarStatus != session.safetyCarStatus) {
            when {
                session.safetyCarStatus == 1 -> tryEmit(
                    events, "safety.sc_deployed", EngineerEventCategory.SAFETY, EngineerEventPriority.CRITICAL,
                    "Safety Car na pista. Controle o delta.", "m_safetyCarStatus = 1", 15, config
                )
                session.safetyCarStatus == 2 -> tryEmit(
                    events, "safety.vsc_deployed", EngineerEventCategory.SAFETY, EngineerEventPriority.HIGH,
                    "Virtual Safety Car ativo. Mantenha o delta positivo.", "m_safetyCarStatus = 2", 15, config
                )
                session.safetyCarStatus == 0 && (lastSafetyCarStatus == 1 || lastSafetyCarStatus == 2) -> tryEmit(
                    events, "safety.track_clear", EngineerEventCategory.SAFETY, EngineerEventPriority.HIGH,
                    "Pista liberada. Bandeira verde.", "m_safetyCarStatus = 0", 15, config
                )
            }
        }
        lastSafetyCarStatus = session.safetyCarStatus

        if (lastYellowFlagActive == false && session.yellowFlagActive) {
            tryEmit(
                events, "safety.yellow_flag", EngineerEventCategory.SAFETY, EngineerEventPriority.HIGH,
                "Amarelas na pista. Atenção.", "MarshalZone Amarela", maxOf(15, config.defaultCooldownSeconds), config
            )
        }
        lastYellowFlagActive = session.yellowFlagActive
        return events
    }

    @Synchronized
    fun evaluateLapData(lapData: PlayerLapData?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (lapData == null) return events

        lastLapDistanceMeters = lapData.lapDistanceMeters
        if (lapData.pitStatus > 0) currentLapHadPit = true

        if (lastPitStatus == 0 && lapData.pitStatus > 0) {
            tryEmit(
                events, "session.pit_entry", EngineerEventCategory.SESSION, EngineerEventPriority.HIGH,
                "Entrada nos boxes confirmada. Atenção ao limitador.", "m_pitStatus > 0", maxOf(20, config.defaultCooldownSeconds), config
            )
        }
        lastPitStatus = lapData.pitStatus

        if (lastLapNumber != null && lapData.currentLapNum > lastLapNumber!!) {
            val completedLapClean = !currentLapWasInvalid && !currentLapHadPit && !currentLapHadSafetyCar && !currentLapIsOpeningLap
            val completedLapMs = lapData.lastLapTimeInMs

            if (completedLapClean && completedLapMs >= MIN_VALID_LAP_MS && completedLapMs != lastCompletedLapTimeMs) {
                lastCompletedLapTimeMs = completedLapMs
                val currentBest = sessionBestLapTimeMs
                if (currentBest == null) {
                    sessionBestLapTimeMs = completedLapMs
                    tryEmit(
                        events, "laps.lap_completed", EngineerEventCategory.LAPS, EngineerEventPriority.MEDIUM,
                        "Volta de referência registrada em ${formatLapTimePt(completedLapMs)}.",
                        "Primeira volta limpa", 5, config
                    )
                } else if (completedLapMs < currentBest) {
                    val gainMs = currentBest - completedLapMs
                    sessionBestLapTimeMs = completedLapMs
                    val msg = if (gainMs <= MAX_COMPARABLE_LAP_DELTA_MS) {
                        "Boa volta. Novo recorde pessoal, melhora de ${formatTenthsPt(gainMs)}."
                    } else {
                        "Boa volta. Novo recorde pessoal."
                    }
                    tryEmit(events, "laps.personal_best", EngineerEventCategory.LAPS, EngineerEventPriority.MEDIUM, msg, "Novo recorde pessoal", 5, config)
                } else {
                    val deltaMs = completedLapMs - currentBest
                    if (deltaMs >= config.lapDeltaSignificantMs && deltaMs <= MAX_COMPARABLE_LAP_DELTA_MS) {
                        tryEmit(
                            events, "laps.time_loss", EngineerEventCategory.LAPS, EngineerEventPriority.LOW,
                            "Volta concluída. Delta positivo de ${formatTenthsPt(deltaMs)}.",
                            "Delta positivo ${deltaMs}ms", 5, config
                        )
                    }
                }
            }

            currentLapWasInvalid = lapData.currentLapInvalid
            currentLapHadPit = lapData.pitStatus > 0
            currentLapHadSafetyCar = lastSafetyCarStatus == 1 || lastSafetyCarStatus == 2
            currentLapIsOpeningLap = lapData.currentLapNum <= 1
        } else {
            if (lapData.currentLapInvalid) currentLapWasInvalid = true
            if (lastLapNumber == null) currentLapIsOpeningLap = lapData.currentLapNum <= 1
        }
        lastLapNumber = lapData.currentLapNum

        val comparable = !currentLapWasInvalid && !lapData.currentLapInvalid && !currentLapHadPit &&
            lapData.pitStatus == 0 && !currentLapHadSafetyCar && !currentLapIsOpeningLap

        if (comparable) {
            if (lapData.sector == 2 && lapData.sector1TimeMs >= MIN_VALID_SECTOR_MS && lastSector1ReportedLap != lapData.currentLapNum) {
                lastSector1ReportedLap = lapData.currentLapNum
                evaluateSector(events, 1, lapData.sector1TimeMs, config)
            }
            if (lapData.sector == 3 && lapData.sector2TimeMs >= MIN_VALID_SECTOR_MS && lastSector2ReportedLap != lapData.currentLapNum) {
                lastSector2ReportedLap = lapData.currentLapNum
                evaluateSector(events, 2, lapData.sector2TimeMs, config)
            }
        }
        return events
    }

    private fun evaluateSector(events: MutableList<EngineerEvent>, sectorNum: Int, timeMs: Int, config: EngineerRuleConfig) {
        val ref = if (sectorNum == 1) bestSector1Ms else bestSector2Ms
        val label = if (sectorNum == 1) "primeiro setor" else "segundo setor"
        if (ref == null) {
            if (sectorNum == 1) bestSector1Ms = timeMs else bestSector2Ms = timeMs
            return
        }
        val diff = timeMs - ref
        if (abs(diff) > MAX_COMPARABLE_SECTOR_DELTA_MS) return

        if (diff < 0) {
            if (sectorNum == 1) bestSector1Ms = timeMs else bestSector2Ms = timeMs
            val gain = abs(diff).toLong()
            if (gain >= 150) {
                tryEmit(
                    events, "laps.sector${sectorNum}_best", EngineerEventCategory.LAPS, EngineerEventPriority.MEDIUM,
                    "Você melhorou ${formatTenthsPt(gain)} no $label.", "Setor $sectorNum melhorou ${gain}ms", 8, config
                )
            }
        } else if (diff >= config.lapDeltaSignificantMs) {
            tryEmit(
                events, "laps.sector${sectorNum}_loss", EngineerEventCategory.LAPS, EngineerEventPriority.LOW,
                "Perda de ${formatTenthsPt(diff.toLong())} no $label.", "Setor $sectorNum +${diff}ms", 10, config
            )
        }
    }

    @Synchronized
    fun evaluateCarTelemetry(telemetry: PlayerCarTelemetry?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (telemetry == null) return events

        val previousBrake = lastBrakeInput
        lastSteerAngle = telemetry.steer
        lastBrakeInput = telemetry.brake
        val speed = telemetry.speedKmh

        val effectiveTyres = if (telemetry.tyresInnerTemperatureCelsius.any { it > 0 }) {
            telemetry.tyresInnerTemperatureCelsius
        } else {
            telemetry.tyresSurfaceTemperatureCelsius
        }

        val canEvaluateCold = speed >= 100 && !currentLapIsOpeningLap && !currentLapHadPit &&
            !currentLapHadSafetyCar && lastLapDistanceMeters >= 600f

        var maxT = Int.MIN_VALUE
        var minT = Int.MAX_VALUE
        var hottestIdx = -1

        for (i in 0..3) {
            val t = effectiveTyres[i]
            if (t <= 0) continue
            if (t > maxT) { maxT = t; hottestIdx = i }
            if (t < minT) minT = t

            when (tyreHighTempStates[i].evaluateHigh(t.toDouble(), config.tyreHighTempCelsius.toDouble(), 6.0, 5.0)) {
                StateTransition.INITIAL_ALERT -> tryEmit(
                    events, "tyres.high_temp.$i", EngineerEventCategory.TYRES, EngineerEventPriority.HIGH,
                    "Temperatura do pneu ${WHEEL_NAMES_PT[i]} acima do limite, $t graus.",
                    "Carcaça >= ${config.tyreHighTempCelsius}°C", config.defaultCooldownSeconds, config
                )
                StateTransition.ESCALATION_ALERT -> tryEmit(
                    events, "tyres.high_temp_escalation.$i", EngineerEventCategory.TYRES, EngineerEventPriority.CRITICAL,
                    "Agravamento térmico no pneu ${WHEEL_NAMES_PT[i]}, $t graus. Gerencie o ritmo.",
                    "Carcaça escalou para $t°C", 15, config
                )
                StateTransition.NORMALIZED -> tryEmit(
                    events, "tyres.temp_normalized.$i", EngineerEventCategory.TYRES, EngineerEventPriority.LOW,
                    "Temperatura do pneu ${WHEEL_NAMES_PT[i]} normalizada.",
                    "Carcaça normalizada ($t°C)", config.defaultCooldownSeconds, config
                )
                StateTransition.NONE -> {}
            }

            if (canEvaluateCold) {
                if (tyreLowTempStates[i].evaluateLow(t.toDouble(), config.tyreLowTempCelsius.toDouble(), 6.0) == StateTransition.INITIAL_ALERT) {
                    tryEmit(
                        events, "tyres.low_temp.$i", EngineerEventCategory.TYRES, EngineerEventPriority.MEDIUM,
                        "Pneu ${WHEEL_NAMES_PT[i]} abaixo da janela térmica, $t graus.",
                        "Carcaça <= ${config.tyreLowTempCelsius}°C", config.defaultCooldownSeconds, config
                    )
                }
            }
        }

        if (canEvaluateCold && hottestIdx >= 0 && minT > 30 && maxT > minT) {
            val spread = maxT - minT
            if (tyreImbalanceState.evaluateHigh(spread.toDouble(), config.tyreTempDeltaCelsius.toDouble(), 8.0, 4.0) == StateTransition.INITIAL_ALERT) {
                tryEmit(
                    events, "tyres.temp_imbalance", EngineerEventCategory.TYRES, EngineerEventPriority.LOW,
                    "Desequilíbrio térmico entre os pneus. ${WHEEL_NAMES_PT[hottestIdx].replaceFirstChar { it.uppercase() }} está $spread graus acima.",
                    "Spread carcaça >= ${config.tyreTempDeltaCelsius}°C", maxOf(30, config.defaultCooldownSeconds), config
                )
            }
        }

        // Engine Temp (stateful)
        val engTemp = telemetry.engineTemperatureCelsius
        if (engTemp > 0) {
            when (engineTempState.evaluateHigh(engTemp.toDouble(), config.engineHighTempCelsius.toDouble(), 6.0, 7.0)) {
                StateTransition.INITIAL_ALERT -> tryEmit(
                    events, "engine.high_temp", EngineerEventCategory.ENGINE, EngineerEventPriority.HIGH,
                    "Temperatura do motor acima do limite configurado, $engTemp graus.",
                    "Motor >= ${config.engineHighTempCelsius}°C", config.defaultCooldownSeconds, config
                )
                StateTransition.ESCALATION_ALERT -> tryEmit(
                    events, "engine.high_temp_escalation", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                    "Atenção. Temperatura do motor subiu para $engTemp graus.",
                    "Motor escalou para $engTemp°C", 15, config
                )
                StateTransition.NORMALIZED -> tryEmit(
                    events, "engine.temp_normalized", EngineerEventCategory.ENGINE, EngineerEventPriority.MEDIUM,
                    "Temperatura do motor normalizada.",
                    "Motor normalizado ($engTemp°C)", config.defaultCooldownSeconds, config
                )
                StateTransition.NONE -> {}
            }
        }

        // Brake Temps (stateful)
        for (i in 0..3) {
            val bTemp = telemetry.brakesTemperatureCelsius[i]
            when (brakeTempStates[i].evaluateHigh(bTemp.toDouble(), config.brakeHighTempCelsius.toDouble(), 80.0, 150.0)) {
                StateTransition.INITIAL_ALERT -> tryEmit(
                    events, "engine.brake_high_temp.$i", EngineerEventCategory.ENGINE, EngineerEventPriority.HIGH,
                    "Temperatura do freio ${WHEEL_NAMES_PT[i]} acima do limite, $bTemp graus.",
                    "Freio >= ${config.brakeHighTempCelsius}°C", config.defaultCooldownSeconds, config
                )
                StateTransition.ESCALATION_ALERT -> tryEmit(
                    events, "engine.brake_high_temp_escalation.$i", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                    "Freio ${WHEEL_NAMES_PT[i]} em superaquecimento crítico, $bTemp graus.",
                    "Freio escalou para $bTemp°C", 15, config
                )
                StateTransition.NORMALIZED -> tryEmit(
                    events, "engine.brake_normalized.$i", EngineerEventCategory.ENGINE, EngineerEventPriority.LOW,
                    "Temperatura do freio ${WHEEL_NAMES_PT[i]} normalizada.",
                    "Freio normalizado ($bTemp°C)", config.defaultCooldownSeconds, config
                )
                StateTransition.NONE -> {}
            }
        }

        // Severe unbraked speed drop only
        val prevSpeed = lastSpeedKmh
        if (prevSpeed != null && prevSpeed > 140) {
            val drop = prevSpeed - speed
            if (drop >= config.speedDropVariationKmh && telemetry.brake < 0.15f && previousBrake < 0.15f) {
                tryEmit(
                    events, "telemetry.speed_variation", EngineerEventCategory.TELEMETRY, EngineerEventPriority.HIGH,
                    "Queda brusca de velocidade sem frenagem detectada. Verifique o carro.",
                    "Queda súbita de $drop km/h sem freio", maxOf(20, config.defaultCooldownSeconds), config
                )
            }
        }
        lastSpeedKmh = speed
        return events
    }

    @Synchronized
    fun evaluateCarDamage(damage: PlayerCarDamage?, config: EngineerRuleConfig): List<EngineerEvent> {
        val events = mutableListOf<EngineerEvent>()
        if (damage == null) return events

        if (damage.engineBlown && !lastEngineBlown) {
            tryEmit(events, "engine.blown", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Falha crítica no motor. Recolha o carro imediatamente.", "m_engineBlown = 1", 10, config)
        }
        lastEngineBlown = damage.engineBlown

        if (damage.engineSeized && !lastEngineSeized) {
            tryEmit(events, "engine.seized", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Motor travado detectado pela telemetria.", "m_engineSeized = 1", 10, config)
        }
        lastEngineSeized = damage.engineSeized

        if (damage.drsFault && !lastDrsFault) {
            tryEmit(events, "engine.drs_fault", EngineerEventCategory.ENGINE, EngineerEventPriority.HIGH,
                "Falha no sistema de DRS detectada.", "m_drsFault = 1", 20, config)
        }
        lastDrsFault = damage.drsFault

        if (damage.ersFault && !lastErsFault) {
            tryEmit(events, "engine.ers_fault", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Falha crítica no sistema ERS detectada.", "m_ersFault = 1", 20, config)
        }
        lastErsFault = damage.ersFault

        val maxWing = maxOf(damage.frontLeftWingDamagePercent, damage.frontRightWingDamagePercent, damage.rearWingDamagePercent)
        if (maxWing >= config.damageThresholdPercent && maxWing >= lastMaxWingDamage + 10) {
            val part = when {
                damage.rearWingDamagePercent == maxWing -> "asa traseira"
                damage.frontLeftWingDamagePercent >= damage.frontRightWingDamagePercent -> "asa dianteira esquerda"
                else -> "asa dianteira direita"
            }
            tryEmit(events, "engine.wing_damage", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Dano na $part, $maxWing por cento.", "Dano asa $maxWing%", 15, config)
            lastMaxWingDamage = maxWing
        } else if (maxWing == 0) {
            lastMaxWingDamage = 0
        }

        if (damage.floorDamagePercent >= config.damageThresholdPercent && damage.floorDamagePercent >= lastFloorDamage + 10) {
            tryEmit(events, "engine.floor_damage", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Dano no assoalho, ${damage.floorDamagePercent} por cento.", "Dano assoalho", 20, config)
            lastFloorDamage = damage.floorDamagePercent
        } else if (damage.floorDamagePercent == 0) lastFloorDamage = 0

        if (damage.engineDamagePercent >= config.damageThresholdPercent && damage.engineDamagePercent >= lastEngineDamage + 10) {
            tryEmit(events, "engine.unit_damage", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Dano na unidade de potência, ${damage.engineDamagePercent} por cento.", "Dano motor", 20, config)
            lastEngineDamage = damage.engineDamagePercent
        } else if (damage.engineDamagePercent == 0) lastEngineDamage = 0

        if (damage.gearboxDamagePercent >= config.damageThresholdPercent && damage.gearboxDamagePercent >= lastGearboxDamage + 10) {
            tryEmit(events, "engine.gearbox_damage", EngineerEventCategory.ENGINE, EngineerEventPriority.CRITICAL,
                "Dano na caixa de câmbio, ${damage.gearboxDamagePercent} por cento.", "Dano câmbio", 20, config)
            lastGearboxDamage = damage.gearboxDamagePercent
        } else if (damage.gearboxDamagePercent == 0) lastGearboxDamage = 0

        for (i in 0..3) {
            val w = damage.tyresWearPercent[i]
            when (tyreWearStates[i].evaluateHigh(w.toDouble(), config.tyreHighWearPercent.toDouble(), 15.0, 40.0)) {
                StateTransition.INITIAL_ALERT -> tryEmit(
                    events, "tyres.high_wear.$i", EngineerEventCategory.TYRES, EngineerEventPriority.HIGH,
                    "Desgaste elevado no pneu ${WHEEL_NAMES_PT[i]}, ${w.roundToInt()} por cento.",
                    "Desgaste ${w.roundToInt()}%", maxOf(30, config.defaultCooldownSeconds), config
                )
                StateTransition.ESCALATION_ALERT -> tryEmit(
                    events, "tyres.critical_wear.$i", EngineerEventCategory.TYRES, EngineerEventPriority.CRITICAL,
                    "Desgaste crítico no pneu ${WHEEL_NAMES_PT[i]}, ${w.roundToInt()} por cento.",
                    "Desgaste crítico ${w.roundToInt()}%", 20, config
                )
                else -> {}
            }
        }
        return events
    }

    private fun tryEmit(
        target: MutableList<EngineerEvent>,
        eventKey: String,
        category: EngineerEventCategory,
        priority: EngineerEventPriority,
        message: String,
        triggerCondition: String,
        cooldownSeconds: Int,
        config: EngineerRuleConfig
    ) {
        if (!config.enabled || config.profile == EngineerCommunicationProfile.SILENT) return
        if (config.enabledCategories[category] == false) return
        if (config.profile == EngineerCommunicationProfile.ALERTS_ONLY && priority.weight < EngineerEventPriority.HIGH.weight) return
        if ((config.profile == EngineerCommunicationProfile.REDUCED || config.profile == EngineerCommunicationProfile.RACE_MODE) &&
            priority == EngineerEventPriority.LOW
        ) return

        val intenseDriving = abs(lastSteerAngle) > 0.22f || lastBrakeInput > 0.40f
        if (config.profile == EngineerCommunicationProfile.RACE_MODE &&
            priority == EngineerEventPriority.MEDIUM &&
            intenseDriving &&
            category != EngineerEventCategory.SAFETY
        ) return

        if (config.fastLapQuietMode && priority.weight < EngineerEventPriority.HIGH.weight) {
            val isQualiOrTt = lastSessionTypeId != null && (lastSessionTypeId in 5..14 || lastSessionTypeId == 18)
            if (intenseDriving && (category == EngineerEventCategory.LAPS || category == EngineerEventCategory.TELEMETRY)) return
            if (isQualiOrTt && priority == EngineerEventPriority.LOW) return
        }

        val now = nowProvider()
        val lastSent = cooldownMap[eventKey]
        if (lastSent != null && (now - lastSent) < cooldownSeconds * 1000L) return

        cooldownMap[eventKey] = now
        target.add(
            EngineerEvent(
                id = UUID.randomUUID().toString(),
                eventKey = eventKey,
                category = category,
                priority = priority,
                message = message,
                timestampEpochMs = now,
                cooldownSeconds = cooldownSeconds,
                triggerCondition = triggerCondition
            )
        )
    }

    private fun formatTenthsPt(diffMs: Long): String {
        val seconds = diffMs / 1000.0
        if (seconds < 1.0) {
            val tenths = (diffMs / 100.0).roundToInt()
            return if (tenths <= 1) "um décimo" else "$tenths décimos"
        }
        return String.format(Locale.forLanguageTag("pt-BR"), "%.1f segundos", seconds)
    }

    private fun formatLapTimePt(ms: Long): String {
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        val tenths = (ms % 1000) / 100
        return if (min > 0) {
            "$min minuto${if (min > 1) "s" else ""} e $sec vírgula $tenths segundos"
        } else {
            "$sec vírgula $tenths segundos"
        }
    }
}
