package com.raceengineer.mobile.strategy

import com.raceengineer.mobile.telemetry.VehicleTelemetryState
import kotlin.math.roundToInt

data class RaceStrategyAnalysis(
    val hasFuelEstimate: Boolean,
    val fuelInTankKg: Float?,
    val avgFuelBurnPerLapKg: Float?,
    val estimatedFuelLapsRemaining: Float?,
    val raceLapsRemaining: Int?,
    val canFinishOnFuel: Boolean?,
    val fuelMarginLaps: Float?,
    val hasTyreWearData: Boolean,
    val maxTyreWearPercent: Float?,
    val mostWornWheelNamePt: String?,
    val avgWearPerLapPercent: Float?,
    val estimatedLapsToCriticalWear: Int?,
    val suggestedPitWindowText: String?,
    val paceTrendText: String?,
    val damageImpactSummary: String?
)

/**
 * Deterministic Race Strategy Engine.
 * Strictly separates real telemetry from mathematical estimates and never fabricates predictions
 * when insufficient valid lap samples exist.
 */
class RaceStrategyEngine {

    companion object {
        private val WHEEL_NAMES_PT = arrayOf(
            "traseiro esquerdo",
            "traseiro direito",
            "dianteiro esquerdo",
            "dianteiro direito"
        )
        private const val CRITICAL_WEAR_THRESHOLD = 75f
    }

    fun analyze(state: VehicleTelemetryState): RaceStrategyAnalysis {
        val status = state.carStatus
        val damage = state.carDamage
        val lap = state.lapData
        val session = state.session

        // 1. Fuel analysis
        val fuelKg = status?.fuelInTankKg
        val mfdFuelLaps = status?.fuelRemainingLaps
        val avgBurn = if (state.fuelPerLapSamplesKg.isNotEmpty()) {
            state.fuelPerLapSamplesKg.average().toFloat()
        } else null

        val estimatedFuelLaps = when {
            fuelKg != null && avgBurn != null && avgBurn > 0.1f -> fuelKg / avgBurn
            mfdFuelLaps != null && mfdFuelLaps > 0f -> mfdFuelLaps
            else -> null
        }

        val raceLapsRemaining = if (session != null && session.totalLaps > 0 && lap != null && lap.currentLapNum > 0) {
            (session.totalLaps - lap.currentLapNum + 1).coerceAtLeast(0)
        } else null

        val fuelMargin = if (estimatedFuelLaps != null && raceLapsRemaining != null && raceLapsRemaining > 0) {
            estimatedFuelLaps - raceLapsRemaining
        } else null

        val canFinish = fuelMargin?.let { it >= 0.2f }

        // 2. Tyre wear & degradation trend
        val wearArr = damage?.tyresWearPercent
        var maxWear: Float? = null
        var mostWornName: String? = null
        if (wearArr != null && wearArr.size == 4) {
            var bestIdx = 0
            for (i in 1..3) {
                if (wearArr[i] > wearArr[bestIdx]) bestIdx = i
            }
            maxWear = wearArr[bestIdx]
            mostWornName = WHEEL_NAMES_PT[bestIdx]
        }

        val avgWearPerLap = if (state.tyreWearPerLapSamples.isNotEmpty()) {
            state.tyreWearPerLapSamples.average().toFloat()
        } else null

        val lapsToCritical = if (maxWear != null && avgWearPerLap != null && avgWearPerLap > 0.2f) {
            ((CRITICAL_WEAR_THRESHOLD - maxWear) / avgWearPerLap).roundToInt().coerceAtLeast(0)
        } else null

        val pitWindowText = when {
            maxWear == null -> null
            maxWear >= CRITICAL_WEAR_THRESHOLD -> "Desgaste em ${maxWear.roundToInt()}%. Janela de parada imediata recomendada."
            lapsToCritical != null && lap != null && session != null && session.isRaceSession -> {
                val targetLap = lap.currentLapNum + lapsToCritical
                if (raceLapsRemaining != null && lapsToCritical >= raceLapsRemaining) {
                    "Estimativa de pneus suficientes até o fim da corrida (taxa de ${"%.1f".format(avgWearPerLap)}% por volta)."
                } else {
                    "Janela estimada de pit stop por volta da volta ${maxOf(lap.currentLapNum + 1, targetLap - 1)} a $targetLap (estimativa baseada em ${"%.1f".format(avgWearPerLap)}% por volta)."
                }
            }
            else -> null
        }

        // 3. Recent valid pace trend (requires >= 2 valid laps)
        val recentLaps = state.recentValidLapTimesMs
        val paceTrend = if (recentLaps.size >= 2) {
            val latest = recentLaps.last()
            val prevAvg = recentLaps.dropLast(1).takeLast(3).average().toLong()
            val diffMs = latest - prevAvg
            val diffSec = kotlin.math.abs(diffMs) / 1000.0
            when {
                diffMs <= -250 -> "Ritmo melhorando: última volta válida ${"%.2f".format(diffSec)}s mais rápida que sua média recente."
                diffMs >= 350 -> "Ritmo caindo: última volta válida ${"%.2f".format(diffSec)}s mais lenta que sua média recente."
                else -> "Ritmo consistente nas últimas ${recentLaps.size} voltas válidas."
            }
        } else null

        // 4. Damage impact summary
        val damageImpact = if (damage != null) {
            val issues = mutableListOf<String>()
            val wing = maxOf(damage.frontLeftWingDamagePercent, damage.frontRightWingDamagePercent, damage.rearWingDamagePercent)
            if (wing >= 10) issues.add("asa com $wing% de dano (perda aerodinâmica)")
            if (damage.floorDamagePercent >= 10) issues.add("assoalho com ${damage.floorDamagePercent}% de dano")
            if (damage.engineDamagePercent >= 15) issues.add("motor com ${damage.engineDamagePercent}% de desgaste")
            if (damage.gearboxDamagePercent >= 15) issues.add("câmbio com ${damage.gearboxDamagePercent}% de desgaste")
            if (damage.drsFault) issues.add("falha de DRS")
            if (damage.ersFault) issues.add("falha de ERS")
            if (issues.isEmpty()) null else issues.joinToString(", ")
        } else null

        return RaceStrategyAnalysis(
            hasFuelEstimate = estimatedFuelLaps != null,
            fuelInTankKg = fuelKg,
            avgFuelBurnPerLapKg = avgBurn,
            estimatedFuelLapsRemaining = estimatedFuelLaps,
            raceLapsRemaining = raceLapsRemaining,
            canFinishOnFuel = canFinish,
            fuelMarginLaps = fuelMargin,
            hasTyreWearData = maxWear != null,
            maxTyreWearPercent = maxWear,
            mostWornWheelNamePt = mostWornName,
            avgWearPerLapPercent = avgWearPerLap,
            estimatedLapsToCriticalWear = lapsToCritical,
            suggestedPitWindowText = pitWindowText,
            paceTrendText = paceTrend,
            damageImpactSummary = damageImpact
        )
    }
}
