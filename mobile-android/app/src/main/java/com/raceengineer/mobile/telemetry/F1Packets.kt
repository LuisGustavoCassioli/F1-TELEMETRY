package com.raceengineer.mobile.telemetry

/**
 * Official EA SPORTS F1 25 UDP Packet Types and Byte Sizes (Little-Endian, Format 2025).
 * Strict format validation prevents interpreting bytes from an unsupported protocol version.
 */
enum class PacketType(
    val id: Int,
    val displayName: String,
    val sizeFormat2025: Int,
    val sizeFormat2026: Int
) {
    MOTION(0, "Motion", 1349, 1469),
    SESSION(1, "Session", 753, 926),
    LAP_DATA(2, "Lap Data", 1285, 1399),
    EVENT(3, "Event", 45, 45),
    PARTICIPANTS(4, "Participants", 1284, 1470),
    CAR_SETUPS(5, "Car Setups", 1133, 1233),
    CAR_TELEMETRY(6, "Car Telemetry", 1352, 1472),
    CAR_STATUS(7, "Car Status", 1239, 1445),
    FINAL_CLASSIFICATION(8, "Final Classification", 1042, 1134),
    LOBBY_INFO(9, "Lobby Info", 954, 1041),
    CAR_DAMAGE(10, "Car Damage", 1041, 1133),
    SESSION_HISTORY(11, "Session History", 1460, 1460),
    TYRE_SETS(12, "Tyre Sets", 231, 231),
    MOTION_EX(13, "Motion Ex", 273, 273),
    TIME_TRIAL(14, "Time Trial", 101, 104),
    LAP_POSITIONS(15, "Lap Positions", 1131, 1231),
    CAR_TELEMETRY_2(16, "Car Telemetry 2", 29, 245);

    fun expectedSize(packetFormat: Int): Int =
        if (packetFormat == 2026) sizeFormat2026 else sizeFormat2025

    fun isValidSize(packetFormat: Int, actualLength: Int): Boolean {
        if (actualLength < PacketHeader.HEADER_SIZE) return false
        return when (packetFormat) {
            2025 -> actualLength == sizeFormat2025
            2026 -> actualLength == sizeFormat2026
            else -> false
        }
    }

    companion object {
        val SUPPORTED_FORMATS = setOf(2025)
        fun isSupportedFormat(format: Int): Boolean = format in SUPPORTED_FORMATS
        fun fromId(id: Int): PacketType? = entries.firstOrNull { it.id == id }
    }
}

data class PacketHeader(
    val packetFormat: Int,
    val gameYear: Int,
    val gameMajorVersion: Int,
    val gameMinorVersion: Int,
    val packetVersion: Int,
    val packetId: Int,
    val sessionUidUnsigned: String,
    val sessionTime: Float,
    val frameIdentifier: Long,
    val overallFrameIdentifier: Long,
    val playerCarIndex: Int,
    val secondaryPlayerCarIndex: Int
) {
    val gameVersionFormatted: String
        get() = "%d.%02d".format(gameMajorVersion, gameMinorVersion)

    val packetTypeName: String
        get() = PacketType.fromId(packetId)?.displayName ?: "Unknown ($packetId)"

    companion object {
        const val HEADER_SIZE = 29
    }
}

data class PlayerCarTelemetry(
    val speedKmh: Int,
    val throttle: Float,
    val steer: Float,
    val brake: Float,
    val clutch: Int,
    val gear: Int,
    val engineRpm: Int,
    val drsActive: Boolean,
    val revLightsPercent: Int,
    val brakesTemperatureCelsius: IntArray,
    val tyresSurfaceTemperatureCelsius: IntArray,
    val tyresInnerTemperatureCelsius: IntArray,
    val engineTemperatureCelsius: Int,
    val tyresPressurePsi: FloatArray,
    val suggestedGear: Int
) {
    companion object {
        const val STRUCT_SIZE = 60
    }
}

data class PlayerCarStatus(
    val tractionControl: Int,
    val antiLockBrakes: Boolean,
    val fuelMix: Int,
    val frontBrakeBias: Int,
    val pitLimiterActive: Boolean,
    val fuelInTankKg: Float,
    val fuelCapacityKg: Float,
    val fuelRemainingLaps: Float,
    val drsAllowed: Boolean,
    val actualTyreCompound: Int,
    val visualTyreCompound: Int,
    val visualTyreCompoundName: String,
    val tyresAgeLaps: Int,
    val vehicleFiaFlags: Int,
    val ersStoreEnergyJoules: Float,
    val ersStorePercent: Float,
    val ersDeployMode: Int,
    val ersDeployModeName: String
) {
    companion object {
        const val STRUCT_SIZE_2025 = 55
        const val MAX_ERS_ENERGY_JOULES = 4_000_000f

        fun resolveVisualCompoundName(id: Int): String = when (id) {
            16 -> "Macio"
            17 -> "Médio"
            18 -> "Duro"
            7 -> "Intermediário"
            8 -> "Chuva"
            else -> "Composto #$id"
        }

        fun resolveErsModeName(mode: Int): String = when (mode) {
            0 -> "Desligado"
            1 -> "Médio"
            2 -> "Hotlap"
            3 -> "Ultrapassagem"
            else -> "Modo #$mode"
        }
    }
}

data class PlayerCarSetup(
    val frontWing: Int,
    val rearWing: Int,
    val onThrottleDiff: Int,
    val offThrottleDiff: Int,
    val frontCamber: Float,
    val rearCamber: Float,
    val frontToe: Float,
    val rearToe: Float,
    val frontSuspension: Int,
    val rearSuspension: Int,
    val frontAntiRollBar: Int,
    val rearAntiRollBar: Int,
    val frontRideHeight: Int,
    val rearRideHeight: Int,
    val brakePressure: Int,
    val brakeBias: Int,
    val engineBraking: Int,
    val rearLeftTyrePsi: Float,
    val rearRightTyrePsi: Float,
    val frontLeftTyrePsi: Float,
    val frontRightTyrePsi: Float,
    val ballast: Int,
    val fuelLoadKg: Float
) {
    companion object {
        const val STRUCT_SIZE_2025 = 50
    }
}

data class PlayerParticipantInfo(
    val driverName: String,
    val teamId: Int,
    val teamName: String,
    val raceNumber: Int,
    val isMyTeam: Boolean
) {
    companion object {
        const val STRUCT_SIZE_2025 = 57

        private val TEAM_NAMES = mapOf(
            0 to "Mercedes",
            1 to "Ferrari",
            2 to "Red Bull Racing",
            3 to "Williams",
            4 to "Aston Martin",
            5 to "Alpine",
            6 to "RB (Visa Cash App)",
            7 to "Haas",
            8 to "McLaren",
            9 to "Sauber (Kick)"
        )

        fun resolveTeamName(teamId: Int, isMyTeam: Boolean): String {
            if (isMyTeam) return "Minha Equipe"
            return TEAM_NAMES[teamId] ?: "Equipe #$teamId"
        }
    }
}

data class LapHistoryEntry(
    val lapNumber: Int,
    val lapTimeInMs: Long,
    val sector1TimeMs: Int,
    val sector2TimeMs: Int,
    val sector3TimeMs: Int,
    val lapValid: Boolean
)

data class PlayerSessionHistory(
    val carIdx: Int,
    val numLaps: Int,
    val bestLapTimeLapNum: Int,
    val laps: List<LapHistoryEntry>
) {
    companion object {
        const val LAP_HISTORY_STRUCT_SIZE = 14
    }
}

data class TyreSetInfo(
    val actualCompound: Int,
    val visualCompound: Int,
    val compoundName: String,
    val wearPercent: Int,
    val available: Boolean,
    val lifeSpanLaps: Int,
    val usableLifeLaps: Int,
    val fitted: Boolean
) {
    companion object {
        const val TYRE_SET_STRUCT_SIZE = 10
    }
}

data class PlayerTyreSets(
    val carIdx: Int,
    val fittedIdx: Int,
    val sets: List<TyreSetInfo>
)

data class PlayerLapData(
    val lastLapTimeInMs: Long,
    val currentLapTimeInMs: Long,
    val sector1TimeMs: Int,
    val sector2TimeMs: Int,
    val deltaToCarInFrontMs: Int,
    val deltaToRaceLeaderMs: Int,
    val lapDistanceMeters: Float,
    val totalDistanceMeters: Float,
    val carPosition: Int,
    val currentLapNum: Int,
    val pitStatus: Int,
    val sector: Int,
    val currentLapInvalid: Boolean
) {
    companion object {
        const val STRUCT_SIZE_2025 = 57
    }
}

data class SessionTelemetryData(
    val weatherId: Int,
    val weatherName: String,
    val isWetCondition: Boolean,
    val trackTemperatureCelsius: Int,
    val airTemperatureCelsius: Int,
    val totalLaps: Int,
    val trackLengthMeters: Int,
    val sessionTypeId: Int,
    val sessionTypeName: String,
    val isRaceSession: Boolean,
    val isTimeTrialSession: Boolean,
    val trackId: Int,
    val trackName: String,
    val safetyCarStatus: Int,
    val yellowFlagActive: Boolean
) {
    companion object {
        private val TRACK_NAMES = mapOf(
            0 to "Melbourne (Albert Park)",
            1 to "Paul Ricard",
            2 to "Shanghai",
            3 to "Sakhir (Bahrain)",
            4 to "Catalunya (Barcelona)",
            5 to "Monaco",
            6 to "Montreal",
            7 to "Silverstone",
            8 to "Hockenheim",
            9 to "Hungaroring",
            10 to "Spa-Francorchamps",
            11 to "Monza",
            12 to "Singapore (Marina Bay)",
            13 to "Suzuka",
            14 to "Abu Dhabi (Yas Marina)",
            15 to "Texas (COTA)",
            16 to "Brazil (Interlagos)",
            17 to "Austria (Red Bull Ring)",
            18 to "Sochi",
            19 to "Mexico City",
            20 to "Baku (Azerbaijan)",
            26 to "Zandvoort",
            27 to "Imola",
            28 to "Portimao",
            29 to "Jeddah",
            30 to "Miami",
            31 to "Las Vegas",
            32 to "Losail (Qatar)"
        )

        private val WEATHER_NAMES = mapOf(
            0 to "Limpo",
            1 to "Poucas Nuvens",
            2 to "Nublado",
            3 to "Chuva Leve",
            4 to "Chuva Forte",
            5 to "Tempestade"
        )

        private val SESSION_TYPES = mapOf(
            0 to "Desconhecida",
            1 to "Treino Livre 1",
            2 to "Treino Livre 2",
            3 to "Treino Livre 3",
            4 to "Treino Curto",
            5 to "Classificação 1",
            6 to "Classificação 2",
            7 to "Classificação 3",
            8 to "Classificação Curta",
            9 to "Classificação 1 Volta",
            10 to "Sprint Shootout 1",
            11 to "Sprint Shootout 2",
            12 to "Sprint Shootout 3",
            15 to "Corrida",
            16 to "Corrida 2",
            17 to "Corrida 3",
            18 to "Tomada de Tempo"
        )

        fun resolveTrackName(id: Int): String =
            if (id < 0) "Pista Desconhecida" else TRACK_NAMES[id] ?: "Circuito #$id"

        fun resolveWeatherName(id: Int): String = WEATHER_NAMES[id] ?: "Clima #$id"
        fun resolveSessionTypeName(id: Int): String = SESSION_TYPES[id] ?: "Sessão #$id"
    }
}

data class PlayerCarDamage(
    val tyresWearPercent: FloatArray,
    val frontLeftWingDamagePercent: Int,
    val frontRightWingDamagePercent: Int,
    val rearWingDamagePercent: Int,
    val floorDamagePercent: Int,
    val diffuserDamagePercent: Int,
    val sidepodDamagePercent: Int,
    val drsFault: Boolean,
    val ersFault: Boolean,
    val gearboxDamagePercent: Int,
    val engineDamagePercent: Int,
    val engineBlown: Boolean,
    val engineSeized: Boolean
) {
    companion object {
        const val STRUCT_SIZE = 46
    }
}

data class EventTelemetryData(
    val eventCode: String,
    val safetyCarType: Int,
    val safetyCarEventType: Int
)
