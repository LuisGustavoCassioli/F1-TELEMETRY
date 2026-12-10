package com.raceengineer.mobile

import com.raceengineer.mobile.engineer.EngineerRuleConfig
import com.raceengineer.mobile.setup.*
import com.raceengineer.mobile.strategy.RaceStrategyEngine
import com.raceengineer.mobile.telemetry.*
import com.raceengineer.mobile.voice.VoiceCommandInterpreter
import com.raceengineer.mobile.voice.VoiceIntent
import org.junit.Assert.*
import org.junit.Test

class VoiceCommandAndStrategyTest {

    private val interpreter = VoiceCommandInterpreter(RaceStrategyEngine())
    private val defaultConfig = EngineerRuleConfig()

    private fun sampleState(): VehicleTelemetryState = VehicleTelemetryState(
        sessionUid = "99999",
        lastHeader = PacketHeader(2025, 25, 1, 5, 1, 6, "99999", 120f, 500, 500, 0, 255),
        session = SessionTelemetryData(0, "Limpo", false, 36, 25, 20, 6003, 15, "Corrida", true, false, 20, "Baku (Azerbaijan)", 0, false),
        carTelemetry = PlayerCarTelemetry(
            speedKmh = 322, throttle = 1f, steer = 0f, brake = 0f, clutch = 0, gear = 8,
            engineRpm = 11700, drsActive = true, revLightsPercent = 82,
            brakesTemperatureCelsius = intArrayOf(610, 615, 720, 710),
            tyresSurfaceTemperatureCelsius = intArrayOf(92, 93, 95, 94),
            tyresInnerTemperatureCelsius = intArrayOf(94, 94, 96, 95),
            engineTemperatureCelsius = 127,
            tyresPressurePsi = floatArrayOf(20.5f, 20.5f, 23.0f, 23.0f),
            suggestedGear = 8
        ),
        carStatus = PlayerCarStatus(
            tractionControl = 1, antiLockBrakes = true, fuelMix = 1, frontBrakeBias = 55,
            pitLimiterActive = false, fuelInTankKg = 22.0f, fuelCapacityKg = 110f,
            fuelRemainingLaps = 11.5f, drsAllowed = true, actualTyreCompound = 17,
            visualTyreCompound = 17, visualTyreCompoundName = "Médio", tyresAgeLaps = 7,
            vehicleFiaFlags = 0, ersStoreEnergyJoules = 2_400_000f, ersStorePercent = 60f,
            ersDeployMode = 1, ersDeployModeName = "Médio"
        ),
        carDamage = PlayerCarDamage(
            tyresWearPercent = floatArrayOf(38f, 36f, 44f, 42f),
            frontLeftWingDamagePercent = 0, frontRightWingDamagePercent = 0,
            rearWingDamagePercent = 0, floorDamagePercent = 0, diffuserDamagePercent = 0,
            sidepodDamagePercent = 0, drsFault = false, ersFault = false,
            gearboxDamagePercent = 5, engineDamagePercent = 4, engineBlown = false, engineSeized = false
        ),
        lapData = PlayerLapData(103_200L, 45_000L, 36_100, 41_000, 1400, 5200, 2500f, 52500f, 4, 10, 0, 2, false),
        bestValidLapTimeMs = 102_800L,
        lastValidLapTimeMs = 103_200L,
        recentValidLapTimesMs = listOf(103_500L, 103_100L, 102_800L, 103_200L),
        fuelPerLapSamplesKg = listOf(1.9f, 2.0f, 1.95f),
        tyreWearPerLapSamples = listOf(4.5f, 4.8f, 4.7f)
    )

    @Test
    fun recognizesNaturalPortugueseVoiceCommandsAndAnswersDeterministically() {
        val st = sampleState()

        val tyres = interpreter.interpretAndAnswer("Como estão os pneus?", st, true, defaultConfig)
        assertEquals(VoiceIntent.TYRE_CONDITION, tyres.intent)
        assertTrue(tyres.spokenResponse.contains("Médio"))
        assertTrue(tyres.spokenResponse.contains("96"))

        val fuel = interpreter.interpretAndAnswer("Quanto combustível tenho? Consigo chegar até o final?", st, true, defaultConfig)
        assertEquals(VoiceIntent.FUEL_STATUS, fuel.intent)
        assertTrue(fuel.spokenResponse.contains("22"))
        assertTrue(fuel.spokenResponse.contains("Estimativa"))

        val ers = interpreter.interpretAndAnswer("Como está a bateria ERS", st, true, defaultConfig)
        assertEquals(VoiceIntent.ERS_STATUS, ers.intent)
        assertTrue(ers.spokenResponse.contains("60 por cento"))

        val wear = interpreter.interpretAndAnswer("Qual pneu está sofrendo mais?", st, true, defaultConfig)
        assertEquals(VoiceIntent.TYRE_WEAR_STRATEGY, wear.intent)
        assertTrue(wear.spokenResponse.contains("dianteiro esquerdo"))

        val pos = interpreter.interpretAndAnswer("Em que posição estou?", st, true, defaultConfig)
        assertEquals(VoiceIntent.POSITION_STATUS, pos.intent)
        assertTrue(pos.spokenResponse.contains("posição 4"))
    }

    @Test
    fun warnsWhenTelemetryIsUnavailableInsteadOfInventingValues() {
        val empty = VehicleTelemetryState()
        val res = interpreter.interpretAndAnswer("Temperatura do motor", empty, false, defaultConfig)
        assertEquals(VoiceIntent.ENGINE_TEMP, res.intent)
        assertTrue(res.spokenResponse.contains("indisponível"))
    }

    @Test
    fun setupRecommendationNeverPicksTimeTrialForRaceAndPrefersController() {
        val raceDryCtrl = F1SetupEntry(
            "baku_race_ctrl", 20, "Baku (Azerbaijan)", "Geral", "RACE", "DRY", "CONTROLLER", "STABLE",
            "F1Laps", "2026-06", 16, 12, 55, 50, -3.5f, -2.0f, 0.01f, 0.12f, 36, 14, 14, 12, 23, 48, 100, 55, 23f, 20.5f, "Race"
        )
        val ttDryWheel = F1SetupEntry(
            "baku_tt_wheel", 20, "Baku (Azerbaijan)", "Geral", "TIME_TRIAL", "DRY", "WHEEL", "AGGRESSIVE",
            "F1Laps", "2026-06", 14, 8, 60, 45, -3.5f, -2.2f, 0.0f, 0.10f, 41, 16, 18, 14, 21, 45, 100, 56, 23.5f, 21f, "TT"
        )
        val engine = SetupRecommendationEngine(SetupDatabase(listOf(ttDryWheel, raceDryCtrl)))

        val rec = engine.recommend(
            trackId = 20,
            teamName = "Ferrari",
            sessionKind = SetupSessionKind.RACE,
            weatherKind = SetupWeatherKind.DRY,
            inputDevice = InputDeviceType.CONTROLLER,
            drivingPreference = DrivingPreference.STABLE
        )
        assertNotNull(rec)
        assertEquals("baku_race_ctrl", rec!!.setup.id)
        assertEquals(RecommendationConfidence.HIGH, rec.confidence)
    }
}
