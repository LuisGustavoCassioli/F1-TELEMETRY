package com.raceengineer.mobile.telemetry

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for the player's car telemetry state.
 * Every domain block is nullable and timestamped so consumers never invent missing values
 * or speak stale data without warning.
 */
data class VehicleTelemetryState(
    val sessionUid: String? = null,
    val lastHeader: PacketHeader? = null,
    val session: SessionTelemetryData? = null,
    val sessionUpdatedAtMs: Long? = null,
    val carTelemetry: PlayerCarTelemetry? = null,
    val carTelemetryUpdatedAtMs: Long? = null,
    val carStatus: PlayerCarStatus? = null,
    val carStatusUpdatedAtMs: Long? = null,
    val carDamage: PlayerCarDamage? = null,
    val carDamageUpdatedAtMs: Long? = null,
    val carSetup: PlayerCarSetup? = null,
    val carSetupUpdatedAtMs: Long? = null,
    val lapData: PlayerLapData? = null,
    val lapDataUpdatedAtMs: Long? = null,
    val participant: PlayerParticipantInfo? = null,
    val sessionHistory: PlayerSessionHistory? = null,
    val tyreSets: PlayerTyreSets? = null,
    val bestValidLapTimeMs: Long? = null,
    val lastValidLapTimeMs: Long? = null,
    val recentValidLapTimesMs: List<Long> = emptyList(),
    val fuelPerLapSamplesKg: List<Float> = emptyList(),
    val tyreWearPerLapSamples: List<Float> = emptyList()
) {
    fun isDataFresh(updatedAtMs: Long?, nowMs: Long = System.currentTimeMillis(), maxAgeMs: Long = 10_000L): Boolean =
        updatedAtMs != null && (nowMs - updatedAtMs) <= maxAgeMs

    fun deltaToBestLapMs(): Int? {
        val last = lastValidLapTimeMs ?: return null
        val best = bestValidLapTimeMs ?: return null
        if (last <= 0 || best <= 0) return null
        return (last - best).toInt()
    }
}

class TelemetryStateRepository(
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val _state = MutableStateFlow(VehicleTelemetryState())
    val state: StateFlow<VehicleTelemetryState> = _state.asStateFlow()

    private var lastTrackedLapNum: Int? = null
    private var currentLapInvalidFlag = false
    private var currentLapHadPit = false
    private var fuelAtLapStartKg: Float? = null
    private var maxWearAtLapStart: Float? = null

    @Synchronized
    fun apply(packet: DecodedPacket): Boolean {
        val now = nowProvider()
        var current = _state.value
        var sessionChanged = false

        val uid = packet.header.sessionUidUnsigned
        if (uid != "0" && uid != current.sessionUid) {
            resetForNewSession(uid)
            current = _state.value
            sessionChanged = true
        }

        current = current.copy(lastHeader = packet.header)

        current = when (packet) {
            is DecodedPacket.Session -> current.copy(session = packet.data, sessionUpdatedAtMs = now)
            is DecodedPacket.CarTelemetry -> current.copy(carTelemetry = packet.data, carTelemetryUpdatedAtMs = now)
            is DecodedPacket.CarStatus -> current.copy(carStatus = packet.data, carStatusUpdatedAtMs = now)
            is DecodedPacket.CarDamage -> current.copy(carDamage = packet.data, carDamageUpdatedAtMs = now)
            is DecodedPacket.CarSetup -> current.copy(carSetup = packet.data, carSetupUpdatedAtMs = now)
            is DecodedPacket.Participant -> current.copy(participant = packet.data)
            is DecodedPacket.SessionHistory -> {
                val validLaps = packet.data.laps.filter { it.lapValid && it.lapTimeInMs >= 40_000L }
                val bestFromHist = validLaps.minOfOrNull { it.lapTimeInMs }
                current.copy(
                    sessionHistory = packet.data,
                    bestValidLapTimeMs = listOfNotNull(current.bestValidLapTimeMs, bestFromHist).minOrNull()
                )
            }
            is DecodedPacket.TyreSets -> current.copy(tyreSets = packet.data)
            is DecodedPacket.LapData -> applyLapData(current, packet.data, now)
            is DecodedPacket.Event, is DecodedPacket.HeaderOnly -> current
        }

        _state.value = current
        return sessionChanged
    }

    private fun applyLapData(
        current: VehicleTelemetryState,
        lap: PlayerLapData,
        now: Long
    ): VehicleTelemetryState {
        var updated = current.copy(lapData = lap, lapDataUpdatedAtMs = now)
        if (lap.pitStatus > 0) currentLapHadPit = true

        val prevLap = lastTrackedLapNum
        if (prevLap != null && lap.currentLapNum > prevLap) {
            val cleanLap = !currentLapInvalidFlag && !currentLapHadPit && lap.lastLapTimeInMs >= 40_000L
            if (cleanLap) {
                val newBest = updated.bestValidLapTimeMs?.let { minOf(it, lap.lastLapTimeInMs) } ?: lap.lastLapTimeInMs
                val recent = (updated.recentValidLapTimesMs + lap.lastLapTimeInMs).takeLast(10)
                updated = updated.copy(
                    bestValidLapTimeMs = newBest,
                    lastValidLapTimeMs = lap.lastLapTimeInMs,
                    recentValidLapTimesMs = recent
                )
            }

            // Record fuel burn per lap (only if tank decreased cleanly without pit refuel)
            val currentFuel = updated.carStatus?.fuelInTankKg
            val startFuel = fuelAtLapStartKg
            if (currentFuel != null && startFuel != null && !currentLapHadPit) {
                val burn = startFuel - currentFuel
                if (burn in 0.2f..6.0f) {
                    updated = updated.copy(
                        fuelPerLapSamplesKg = (updated.fuelPerLapSamplesKg + burn).takeLast(12)
                    )
                }
            }
            fuelAtLapStartKg = currentFuel

            // Record tyre wear rate per lap (only if wear increased cleanly without pit tyre change)
            val currentMaxWear = updated.carDamage?.tyresWearPercent?.maxOrNull()
            val startWear = maxWearAtLapStart
            if (currentMaxWear != null && startWear != null && !currentLapHadPit) {
                val deltaWear = currentMaxWear - startWear
                if (deltaWear in 0.2f..25.0f) {
                    updated = updated.copy(
                        tyreWearPerLapSamples = (updated.tyreWearPerLapSamples + deltaWear).takeLast(12)
                    )
                }
            }
            maxWearAtLapStart = currentMaxWear

            currentLapInvalidFlag = lap.currentLapInvalid
            currentLapHadPit = lap.pitStatus > 0
        } else {
            if (lap.currentLapInvalid) currentLapInvalidFlag = true
            if (fuelAtLapStartKg == null) fuelAtLapStartKg = updated.carStatus?.fuelInTankKg
            if (maxWearAtLapStart == null) maxWearAtLapStart = updated.carDamage?.tyresWearPercent?.maxOrNull()
        }

        lastTrackedLapNum = lap.currentLapNum
        return updated
    }

    @Synchronized
    fun resetForNewSession(newSessionUid: String? = null) {
        lastTrackedLapNum = null
        currentLapInvalidFlag = false
        currentLapHadPit = false
        fuelAtLapStartKg = null
        maxWearAtLapStart = null
        _state.value = VehicleTelemetryState(sessionUid = newSessionUid)
    }
}
