package com.raceengineer.mobile.telemetry

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Official EA SPORTS F1 25 (Format 2025) Little-Endian binary decoders.
 * Never interprets packets from an unsupported protocol format.
 */
object F1Decoders {

    fun decodeHeader(data: ByteArray, length: Int): PacketHeader {
        require(length >= PacketHeader.HEADER_SIZE && data.size >= PacketHeader.HEADER_SIZE) {
            "Packet too short for 29-byte F1 25 header: $length bytes"
        }
        val buf = ByteBuffer.wrap(data, 0, PacketHeader.HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        val packetFormat = buf.getShort(0).toInt() and 0xFFFF
        val gameYear = buf.get(2).toInt() and 0xFF
        val gameMajorVersion = buf.get(3).toInt() and 0xFF
        val gameMinorVersion = buf.get(4).toInt() and 0xFF
        val packetVersion = buf.get(5).toInt() and 0xFF
        val packetId = buf.get(6).toInt() and 0xFF
        val sessionUidRaw = buf.getLong(7)
        val sessionUidUnsigned = java.lang.Long.toUnsignedString(sessionUidRaw)
        val sessionTime = buf.getFloat(15)
        val frameIdentifier = buf.getInt(19).toLong() and 0xFFFFFFFFL
        val overallFrameIdentifier = buf.getInt(23).toLong() and 0xFFFFFFFFL
        val playerCarIndex = buf.get(27).toInt() and 0xFF
        val secondaryPlayerCarIndex = buf.get(28).toInt() and 0xFF

        return PacketHeader(
            packetFormat = packetFormat,
            gameYear = gameYear,
            gameMajorVersion = gameMajorVersion,
            gameMinorVersion = gameMinorVersion,
            packetVersion = packetVersion,
            packetId = packetId,
            sessionUidUnsigned = sessionUidUnsigned,
            sessionTime = sessionTime,
            frameIdentifier = frameIdentifier,
            overallFrameIdentifier = overallFrameIdentifier,
            playerCarIndex = playerCarIndex,
            secondaryPlayerCarIndex = secondaryPlayerCarIndex
        )
    }

    fun decodeCarTelemetry(header: PacketHeader, data: ByteArray, length: Int): PlayerCarTelemetry {
        requireSupportedFormat(header)
        val expected = PacketType.CAR_TELEMETRY.sizeFormat2025
        require(length >= expected && data.size >= expected) { "Invalid CarTelemetry size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        val base = PacketHeader.HEADER_SIZE + (header.playerCarIndex * PlayerCarTelemetry.STRUCT_SIZE)
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)

        val speedKmh = buf.getShort(base).toInt() and 0xFFFF
        val throttle = buf.getFloat(base + 2)
        val steer = buf.getFloat(base + 6)
        val brake = buf.getFloat(base + 10)
        val clutch = buf.get(base + 14).toInt() and 0xFF
        val gear = buf.get(base + 15).toInt()
        val engineRpm = buf.getShort(base + 16).toInt() and 0xFFFF
        val drsActive = (buf.get(base + 18).toInt() and 0xFF) == 1
        val revLightsPercent = buf.get(base + 19).toInt() and 0xFF

        val brakesTemp = IntArray(4) { i -> buf.getShort(base + 22 + i * 2).toInt() and 0xFFFF }
        val tyresSurface = IntArray(4) { i -> buf.get(base + 30 + i).toInt() and 0xFF }
        val tyresInner = IntArray(4) { i -> buf.get(base + 34 + i).toInt() and 0xFF }
        val engineTemp = buf.getShort(base + 38).toInt() and 0xFFFF
        val tyresPressure = FloatArray(4) { i -> buf.getFloat(base + 40 + i * 4) }

        val trailerOffset = PacketHeader.HEADER_SIZE + (22 * PlayerCarTelemetry.STRUCT_SIZE)
        val suggestedGear = buf.get(trailerOffset + 2).toInt()

        return PlayerCarTelemetry(
            speedKmh = speedKmh,
            throttle = throttle,
            steer = steer,
            brake = brake,
            clutch = clutch,
            gear = gear,
            engineRpm = engineRpm,
            drsActive = drsActive,
            revLightsPercent = revLightsPercent,
            brakesTemperatureCelsius = brakesTemp,
            tyresSurfaceTemperatureCelsius = tyresSurface,
            tyresInnerTemperatureCelsius = tyresInner,
            engineTemperatureCelsius = engineTemp,
            tyresPressurePsi = tyresPressure,
            suggestedGear = suggestedGear
        )
    }

    fun decodeCarStatus(header: PacketHeader, data: ByteArray, length: Int): PlayerCarStatus {
        requireSupportedFormat(header)
        val expected = PacketType.CAR_STATUS.sizeFormat2025 // 1239 bytes
        require(length >= expected && data.size >= expected) { "Invalid CarStatus size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        val base = PacketHeader.HEADER_SIZE + (header.playerCarIndex * PlayerCarStatus.STRUCT_SIZE_2025)
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)

        val tractionControl = buf.get(base).toInt() and 0xFF
        val antiLockBrakes = (buf.get(base + 1).toInt() and 0xFF) == 1
        val fuelMix = buf.get(base + 2).toInt() and 0xFF
        val frontBrakeBias = buf.get(base + 3).toInt() and 0xFF
        val pitLimiter = (buf.get(base + 4).toInt() and 0xFF) == 1
        val fuelInTank = buf.getFloat(base + 5)
        val fuelCapacity = buf.getFloat(base + 9)
        val fuelRemainingLaps = buf.getFloat(base + 13)
        val drsAllowed = (buf.get(base + 22).toInt() and 0xFF) == 1
        val actualCompound = buf.get(base + 25).toInt() and 0xFF
        val visualCompound = buf.get(base + 26).toInt() and 0xFF
        val tyresAgeLaps = buf.get(base + 27).toInt() and 0xFF
        val fiaFlags = buf.get(base + 28).toInt()
        val ersStoreEnergy = buf.getFloat(base + 37)
        val ersDeployMode = buf.get(base + 41).toInt() and 0xFF
        val ersPercent = ((ersStoreEnergy / PlayerCarStatus.MAX_ERS_ENERGY_JOULES) * 100f).coerceIn(0f, 100f)

        return PlayerCarStatus(
            tractionControl = tractionControl,
            antiLockBrakes = antiLockBrakes,
            fuelMix = fuelMix,
            frontBrakeBias = frontBrakeBias,
            pitLimiterActive = pitLimiter,
            fuelInTankKg = fuelInTank,
            fuelCapacityKg = fuelCapacity,
            fuelRemainingLaps = fuelRemainingLaps,
            drsAllowed = drsAllowed,
            actualTyreCompound = actualCompound,
            visualTyreCompound = visualCompound,
            visualTyreCompoundName = PlayerCarStatus.resolveVisualCompoundName(visualCompound),
            tyresAgeLaps = tyresAgeLaps,
            vehicleFiaFlags = fiaFlags,
            ersStoreEnergyJoules = ersStoreEnergy,
            ersStorePercent = ersPercent,
            ersDeployMode = ersDeployMode,
            ersDeployModeName = PlayerCarStatus.resolveErsModeName(ersDeployMode)
        )
    }

    fun decodeCarSetup(header: PacketHeader, data: ByteArray, length: Int): PlayerCarSetup {
        requireSupportedFormat(header)
        val expected = PacketType.CAR_SETUPS.sizeFormat2025 // 1133 bytes
        require(length >= expected && data.size >= expected) { "Invalid CarSetup size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        val base = PacketHeader.HEADER_SIZE + (header.playerCarIndex * PlayerCarSetup.STRUCT_SIZE_2025)
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)

        return PlayerCarSetup(
            frontWing = buf.get(base).toInt() and 0xFF,
            rearWing = buf.get(base + 1).toInt() and 0xFF,
            onThrottleDiff = buf.get(base + 2).toInt() and 0xFF,
            offThrottleDiff = buf.get(base + 3).toInt() and 0xFF,
            frontCamber = buf.getFloat(base + 4),
            rearCamber = buf.getFloat(base + 8),
            frontToe = buf.getFloat(base + 12),
            rearToe = buf.getFloat(base + 16),
            frontSuspension = buf.get(base + 20).toInt() and 0xFF,
            rearSuspension = buf.get(base + 21).toInt() and 0xFF,
            frontAntiRollBar = buf.get(base + 22).toInt() and 0xFF,
            rearAntiRollBar = buf.get(base + 23).toInt() and 0xFF,
            frontRideHeight = buf.get(base + 24).toInt() and 0xFF,
            rearRideHeight = buf.get(base + 25).toInt() and 0xFF,
            brakePressure = buf.get(base + 26).toInt() and 0xFF,
            brakeBias = buf.get(base + 27).toInt() and 0xFF,
            engineBraking = buf.get(base + 28).toInt() and 0xFF,
            rearLeftTyrePsi = buf.getFloat(base + 29),
            rearRightTyrePsi = buf.getFloat(base + 33),
            frontLeftTyrePsi = buf.getFloat(base + 37),
            frontRightTyrePsi = buf.getFloat(base + 41),
            ballast = buf.get(base + 45).toInt() and 0xFF,
            fuelLoadKg = buf.getFloat(base + 46)
        )
    }

    fun decodePlayerParticipant(header: PacketHeader, data: ByteArray, length: Int): PlayerParticipantInfo {
        requireSupportedFormat(header)
        val expected = PacketType.PARTICIPANTS.sizeFormat2025 // 1284 bytes
        require(length >= expected && data.size >= expected) { "Invalid Participants size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        // Offset 29 = uint8 m_numActiveCars; Offset 30 = ParticipantData[22] (57 bytes each)
        val base = PacketHeader.HEADER_SIZE + 1 + (header.playerCarIndex * PlayerParticipantInfo.STRUCT_SIZE_2025)
        val teamId = data[base + 3].toInt() and 0xFF
        val isMyTeam = (data[base + 4].toInt() and 0xFF) == 1
        val raceNumber = data[base + 5].toInt() and 0xFF

        val nameBytes = ByteArray(32)
        System.arraycopy(data, base + 7, nameBytes, 0, 32)
        val nullIdx = nameBytes.indexOf(0)
        val cleanLen = if (nullIdx >= 0) nullIdx else 32
        val driverName = String(nameBytes, 0, cleanLen, StandardCharsets.UTF_8).trim()

        return PlayerParticipantInfo(
            driverName = driverName.ifBlank { "Piloto" },
            teamId = teamId,
            teamName = PlayerParticipantInfo.resolveTeamName(teamId, isMyTeam),
            raceNumber = raceNumber,
            isMyTeam = isMyTeam
        )
    }

    fun decodeSessionHistory(header: PacketHeader, data: ByteArray, length: Int): PlayerSessionHistory? {
        requireSupportedFormat(header)
        val expected = PacketType.SESSION_HISTORY.sizeFormat2025 // 1460 bytes
        require(length >= expected && data.size >= expected) { "Invalid SessionHistory size: $length" }

        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        val carIdx = buf.get(PacketHeader.HEADER_SIZE).toInt() and 0xFF
        if (carIdx != header.playerCarIndex) return null

        val numLaps = minOf(100, buf.get(PacketHeader.HEADER_SIZE + 1).toInt() and 0xFF)
        val bestLapNum = buf.get(PacketHeader.HEADER_SIZE + 3).toInt() and 0xFF

        val lapsStart = PacketHeader.HEADER_SIZE + 7 // offset 36
        val laps = ArrayList<LapHistoryEntry>(numLaps)
        for (i in 0 until numLaps) {
            val offset = lapsStart + (i * PlayerSessionHistory.LAP_HISTORY_STRUCT_SIZE)
            val lapTimeMs = buf.getInt(offset).toLong() and 0xFFFFFFFFL
            val s1Ms = (buf.get(offset + 6).toInt() and 0xFF) * 60_000 + (buf.getShort(offset + 4).toInt() and 0xFFFF)
            val s2Ms = (buf.get(offset + 9).toInt() and 0xFF) * 60_000 + (buf.getShort(offset + 7).toInt() and 0xFFFF)
            val s3Ms = (buf.get(offset + 12).toInt() and 0xFF) * 60_000 + (buf.getShort(offset + 10).toInt() and 0xFFFF)
            val validFlags = buf.get(offset + 13).toInt() and 0xFF
            val lapValid = (validFlags and 0x01) == 1
            if (lapTimeMs > 0L) {
                laps.add(LapHistoryEntry(i + 1, lapTimeMs, s1Ms, s2Ms, s3Ms, lapValid))
            }
        }

        return PlayerSessionHistory(
            carIdx = carIdx,
            numLaps = numLaps,
            bestLapTimeLapNum = bestLapNum,
            laps = laps
        )
    }

    fun decodeTyreSets(header: PacketHeader, data: ByteArray, length: Int): PlayerTyreSets? {
        requireSupportedFormat(header)
        val expected = PacketType.TYRE_SETS.sizeFormat2025 // 231 bytes
        require(length >= expected && data.size >= expected) { "Invalid TyreSets size: $length" }

        val carIdx = data[PacketHeader.HEADER_SIZE].toInt() and 0xFF
        if (carIdx != header.playerCarIndex) return null

        val setsStart = PacketHeader.HEADER_SIZE + 1 // offset 30
        val sets = ArrayList<TyreSetInfo>(20)
        for (i in 0 until 20) {
            val offset = setsStart + (i * TyreSetInfo.TYRE_SET_STRUCT_SIZE)
            val actual = data[offset].toInt() and 0xFF
            val visual = data[offset + 1].toInt() and 0xFF
            val wear = data[offset + 2].toInt() and 0xFF
            val available = (data[offset + 3].toInt() and 0xFF) == 1
            val lifeSpan = data[offset + 5].toInt() and 0xFF
            val usableLife = data[offset + 6].toInt() and 0xFF
            val fitted = (data[offset + 9].toInt() and 0xFF) == 1
            sets.add(
                TyreSetInfo(
                    actualCompound = actual,
                    visualCompound = visual,
                    compoundName = PlayerCarStatus.resolveVisualCompoundName(visual),
                    wearPercent = wear,
                    available = available,
                    lifeSpanLaps = lifeSpan,
                    usableLifeLaps = usableLife,
                    fitted = fitted
                )
            )
        }
        val fittedIdx = data[230].toInt() and 0xFF
        return PlayerTyreSets(carIdx, fittedIdx, sets)
    }

    fun decodeLapData(header: PacketHeader, data: ByteArray, length: Int): PlayerLapData {
        requireSupportedFormat(header)
        val expected = PacketType.LAP_DATA.sizeFormat2025
        require(length >= expected && data.size >= expected) { "Invalid LapData size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        val base = PacketHeader.HEADER_SIZE + (header.playerCarIndex * PlayerLapData.STRUCT_SIZE_2025)
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)

        val lastLapTimeInMs = buf.getInt(base).toLong() and 0xFFFFFFFFL
        val currentLapTimeInMs = buf.getInt(base + 4).toLong() and 0xFFFFFFFFL

        val s1Ms = buf.getShort(base + 8).toInt() and 0xFFFF
        val s1Min = buf.get(base + 10).toInt() and 0xFF
        val sector1TimeMs = (s1Min * 60_000) + s1Ms

        val s2Ms = buf.getShort(base + 11).toInt() and 0xFFFF
        val s2Min = buf.get(base + 13).toInt() and 0xFF
        val sector2TimeMs = (s2Min * 60_000) + s2Ms

        val deltaFrontMs = (buf.get(base + 16).toInt() and 0xFF) * 60_000 + (buf.getShort(base + 14).toInt() and 0xFFFF)
        val deltaLeaderMs = (buf.get(base + 19).toInt() and 0xFF) * 60_000 + (buf.getShort(base + 17).toInt() and 0xFFFF)

        val lapDistance = buf.getFloat(base + 20)
        val totalDistance = buf.getFloat(base + 24)
        val carPosition = buf.get(base + 32).toInt() and 0xFF
        val currentLapNum = buf.get(base + 33).toInt() and 0xFF
        val pitStatus = buf.get(base + 34).toInt() and 0xFF
        val sector = (buf.get(base + 36).toInt() and 0xFF) + 1
        val currentLapInvalid = (buf.get(base + 37).toInt() and 0xFF) == 1

        return PlayerLapData(
            lastLapTimeInMs = lastLapTimeInMs,
            currentLapTimeInMs = currentLapTimeInMs,
            sector1TimeMs = sector1TimeMs,
            sector2TimeMs = sector2TimeMs,
            deltaToCarInFrontMs = deltaFrontMs,
            deltaToRaceLeaderMs = deltaLeaderMs,
            lapDistanceMeters = lapDistance,
            totalDistanceMeters = totalDistance,
            carPosition = carPosition,
            currentLapNum = currentLapNum,
            pitStatus = pitStatus,
            sector = sector,
            currentLapInvalid = currentLapInvalid
        )
    }

    fun decodeSessionData(header: PacketHeader, data: ByteArray, length: Int): SessionTelemetryData {
        requireSupportedFormat(header)
        val expected = PacketType.SESSION.sizeFormat2025
        require(length >= expected && data.size >= expected) { "Invalid Session size: $length" }

        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        val base = PacketHeader.HEADER_SIZE

        val weatherId = buf.get(base).toInt() and 0xFF
        val trackTemp = buf.get(base + 1).toInt()
        val airTemp = buf.get(base + 2).toInt()
        val totalLaps = buf.get(base + 3).toInt() and 0xFF
        val trackLengthMeters = buf.getShort(base + 4).toInt() and 0xFFFF
        val sessionTypeId = buf.get(base + 6).toInt() and 0xFF
        val trackId = buf.get(base + 7).toInt()

        val numMarshalZones = minOf(21, buf.get(base + 18).toInt() and 0xFF)
        var yellowFlagActive = false
        val marshalZonesStart = base + 19
        for (i in 0 until numMarshalZones) {
            if (buf.get(marshalZonesStart + (i * 5) + 4).toInt() == 3) {
                yellowFlagActive = true
                break
            }
        }
        val safetyCarStatus = buf.get(base + 124).toInt() and 0xFF

        return SessionTelemetryData(
            weatherId = weatherId,
            weatherName = SessionTelemetryData.resolveWeatherName(weatherId),
            isWetCondition = weatherId >= 3,
            trackTemperatureCelsius = trackTemp,
            airTemperatureCelsius = airTemp,
            totalLaps = totalLaps,
            trackLengthMeters = trackLengthMeters,
            sessionTypeId = sessionTypeId,
            sessionTypeName = SessionTelemetryData.resolveSessionTypeName(sessionTypeId),
            isRaceSession = sessionTypeId in 15..17,
            isTimeTrialSession = sessionTypeId == 18,
            trackId = trackId,
            trackName = SessionTelemetryData.resolveTrackName(trackId),
            safetyCarStatus = safetyCarStatus,
            yellowFlagActive = yellowFlagActive
        )
    }

    fun decodeCarDamage(header: PacketHeader, data: ByteArray, length: Int): PlayerCarDamage {
        requireSupportedFormat(header)
        val expected = PacketType.CAR_DAMAGE.sizeFormat2025
        require(length >= expected && data.size >= expected) { "Invalid CarDamage size: $length" }
        require(header.playerCarIndex in 0 until 22) { "Invalid playerCarIndex: ${header.playerCarIndex}" }

        val base = PacketHeader.HEADER_SIZE + (header.playerCarIndex * PlayerCarDamage.STRUCT_SIZE)
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN)

        val tyresWear = FloatArray(4) { i -> buf.getFloat(base + i * 4) }
        val flWing = buf.get(base + 28).toInt() and 0xFF
        val frWing = buf.get(base + 29).toInt() and 0xFF
        val rearWing = buf.get(base + 30).toInt() and 0xFF
        val floorDamage = buf.get(base + 31).toInt() and 0xFF
        val diffuserDamage = buf.get(base + 32).toInt() and 0xFF
        val sidepodDamage = buf.get(base + 33).toInt() and 0xFF
        val drsFault = (buf.get(base + 34).toInt() and 0xFF) == 1
        val ersFault = (buf.get(base + 35).toInt() and 0xFF) == 1
        val gearboxDamage = buf.get(base + 36).toInt() and 0xFF
        val engineDamage = buf.get(base + 37).toInt() and 0xFF
        val engineBlown = (buf.get(base + 44).toInt() and 0xFF) == 1
        val engineSeized = (buf.get(base + 45).toInt() and 0xFF) == 1

        return PlayerCarDamage(
            tyresWearPercent = tyresWear,
            frontLeftWingDamagePercent = flWing,
            frontRightWingDamagePercent = frWing,
            rearWingDamagePercent = rearWing,
            floorDamagePercent = floorDamage,
            diffuserDamagePercent = diffuserDamage,
            sidepodDamagePercent = sidepodDamage,
            drsFault = drsFault,
            ersFault = ersFault,
            gearboxDamagePercent = gearboxDamage,
            engineDamagePercent = engineDamage,
            engineBlown = engineBlown,
            engineSeized = engineSeized
        )
    }

    fun decodeEvent(header: PacketHeader, data: ByteArray, length: Int): EventTelemetryData {
        requireSupportedFormat(header)
        val expected = PacketType.EVENT.sizeFormat2025
        require(length >= expected && data.size >= expected) { "Invalid Event size: $length" }
        val code = String(data, PacketHeader.HEADER_SIZE, 4, StandardCharsets.US_ASCII)
        var scType = 0
        var scEventType = 0
        if (code == "SCAR" && length >= PacketHeader.HEADER_SIZE + 6) {
            scType = data[PacketHeader.HEADER_SIZE + 4].toInt() and 0xFF
            scEventType = data[PacketHeader.HEADER_SIZE + 5].toInt() and 0xFF
        }
        return EventTelemetryData(code, scType, scEventType)
    }

    private fun requireSupportedFormat(header: PacketHeader) {
        require(PacketType.isSupportedFormat(header.packetFormat)) {
            "Formato UDP não suportado: ${header.packetFormat}. Configure o F1 25 para Formato 2025."
        }
    }
}
