package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerLapData;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decoder for PacketLapData (Packet ID 2) in F1 25 (Little-Endian).
 *
 * Official LapData struct (57 bytes per car in F1 25 Format 2025):
 * - Offset 0  (uint32) : m_lastLapTimeInMS
 * - Offset 4  (uint32) : m_currentLapTimeInMS
 * - Offset 8  (uint16) : m_sector1TimeMSPart
 * - Offset 10 (uint8)  : m_sector1TimeMinutesPart
 * - Offset 11 (uint16) : m_sector2TimeMSPart
 * - Offset 13 (uint8)  : m_sector2TimeMinutesPart
 * - Offset 14 (uint16) : m_deltaToCarInFrontMSPart
 * - Offset 16 (uint8)  : m_deltaToCarInFrontMinutesPart
 * - Offset 17 (uint16) : m_deltaToRaceLeaderMSPart
 * - Offset 19 (uint8)  : m_deltaToRaceLeaderMinutesPart
 * - Offset 20 (float)  : m_lapDistance
 * - Offset 24 (float)  : m_totalDistance
 * - Offset 28 (float)  : m_safetyCarDelta
 * - Offset 32 (uint8)  : m_carPosition
 * - Offset 33 (uint8)  : m_currentLapNum
 * - Offset 34 (uint8)  : m_pitStatus
 * - Offset 35 (uint8)  : m_numPitStops
 * - Offset 36 (uint8)  : m_sector (0 = sector1, 1 = sector2, 2 = sector3)
 * - Offset 37 (uint8)  : m_currentLapInvalid (0 = valid, 1 = invalid)
 */
@Component
public class LapDataDecoder {

    public PlayerLapData decodePlayerLapData(PacketHeader header, byte[] data, int length) {
        int expectedSize = PacketType.LAP_DATA.getExpectedSize(header.packetFormat());
        int maxCars = header.packetFormat() == 2026 ? 24 : 22;

        if (length < expectedSize || data.length < expectedSize) {
            throw new InvalidTelemetryPacketException(
                    String.format("LapData packet length invalid: expected %d bytes, got %d", expectedSize, length)
            );
        }

        int playerIndex = header.playerCarIndex();
        if (playerIndex < 0 || playerIndex >= maxCars) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex in LapData packet: " + playerIndex);
        }

        int baseOffset = PacketHeader.HEADER_SIZE + (playerIndex * PlayerLapData.LAP_DATA_STRUCT_SIZE_2025);
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        long lastLapTimeInMs = Integer.toUnsignedLong(buf.getInt(baseOffset));
        long currentLapTimeInMs = Integer.toUnsignedLong(buf.getInt(baseOffset + 4));

        int s1Ms = Short.toUnsignedInt(buf.getShort(baseOffset + 8));
        int s1Min = Byte.toUnsignedInt(buf.get(baseOffset + 10));
        int sector1TimeMs = (s1Min * 60_000) + s1Ms;

        int s2Ms = Short.toUnsignedInt(buf.getShort(baseOffset + 11));
        int s2Min = Byte.toUnsignedInt(buf.get(baseOffset + 13));
        int sector2TimeMs = (s2Min * 60_000) + s2Ms;

        int deltaFrontMs = Short.toUnsignedInt(buf.getShort(baseOffset + 14));
        int deltaFrontMin = Byte.toUnsignedInt(buf.get(baseOffset + 16));
        int deltaToCarInFrontMs = (deltaFrontMin * 60_000) + deltaFrontMs;

        int deltaLeaderMs = Short.toUnsignedInt(buf.getShort(baseOffset + 17));
        int deltaLeaderMin = Byte.toUnsignedInt(buf.get(baseOffset + 19));
        int deltaToRaceLeaderMs = (deltaLeaderMin * 60_000) + deltaLeaderMs;

        float lapDistance = buf.getFloat(baseOffset + 20);
        float totalDistance = buf.getFloat(baseOffset + 24);
        int carPosition = Byte.toUnsignedInt(buf.get(baseOffset + 32));
        int currentLapNum = Byte.toUnsignedInt(buf.get(baseOffset + 33));
        int pitStatus = Byte.toUnsignedInt(buf.get(baseOffset + 34));
        int sector = Byte.toUnsignedInt(buf.get(baseOffset + 36)) + 1;
        boolean currentLapInvalid = Byte.toUnsignedInt(buf.get(baseOffset + 37)) == 1;

        return new PlayerLapData(
                lastLapTimeInMs,
                currentLapTimeInMs,
                sector1TimeMs,
                sector2TimeMs,
                deltaToCarInFrontMs,
                deltaToRaceLeaderMs,
                lapDistance,
                totalDistance,
                carPosition,
                currentLapNum,
                pitStatus,
                sector,
                currentLapInvalid
        );
    }
}
