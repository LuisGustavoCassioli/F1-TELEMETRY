package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.SessionTelemetryData;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decoder for PacketSessionData (Packet ID 1) in F1 25 (Little-Endian).
 *
 * Official PacketSessionData offsets right after the 29-byte PacketHeader:
 * - Offset 29 (uint8)  : m_weather
 * - Offset 30 (int8)   : m_trackTemperature
 * - Offset 31 (int8)   : m_airTemperature
 * - Offset 32 (uint8)  : m_totalLaps
 * - Offset 33 (uint16) : m_trackLength
 * - Offset 35 (uint8)  : m_sessionType
 * - Offset 36 (int8)   : m_trackId
 */
@Component
public class SessionDataDecoder {

    public SessionTelemetryData decodeSessionData(PacketHeader header, byte[] data, int length) {
        int expectedSize = PacketType.SESSION.getExpectedSize(header.packetFormat());
        if (length < expectedSize || data.length < expectedSize) {
            throw new InvalidTelemetryPacketException(
                    String.format("Session packet length invalid: expected %d bytes, got %d", expectedSize, length)
            );
        }

        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);
        int base = PacketHeader.HEADER_SIZE;

        int weatherId = Byte.toUnsignedInt(buf.get(base));
        int trackTemp = buf.get(base + 1); // signed int8
        int airTemp = buf.get(base + 2);   // signed int8
        int totalLaps = Byte.toUnsignedInt(buf.get(base + 3));
        int trackLengthMeters = Short.toUnsignedInt(buf.getShort(base + 4));
        int sessionTypeId = Byte.toUnsignedInt(buf.get(base + 6));
        int trackId = buf.get(base + 7);   // signed int8 (-1 for unknown)

        // Official F1 25 offsets after header (29):
        // Offset 47 (base + 18): uint8 m_numMarshalZones
        // Offset 48..152 (base + 19): MarshalZone[21] (each 5 bytes: float m_zoneStart, int8 m_zoneFlag)
        // Offset 153 (base + 124): uint8 m_safetyCarStatus (0=none, 1=full, 2=virtual, 3=formation)
        int numMarshalZones = Math.min(21, Byte.toUnsignedInt(buf.get(base + 18)));
        boolean yellowFlagActive = false;
        int marshalZonesStart = base + 19;
        for (int i = 0; i < numMarshalZones; i++) {
            byte zoneFlag = buf.get(marshalZonesStart + (i * 5) + 4);
            if (zoneFlag == 3) { // 3 = Yellow flag
                yellowFlagActive = true;
                break;
            }
        }
        int safetyCarStatus = Byte.toUnsignedInt(buf.get(base + 124));

        return new SessionTelemetryData(
                weatherId,
                SessionTelemetryData.resolveWeatherName(weatherId),
                trackTemp,
                airTemp,
                totalLaps,
                trackLengthMeters,
                sessionTypeId,
                SessionTelemetryData.resolveSessionTypeName(sessionTypeId),
                trackId,
                SessionTelemetryData.resolveTrackName(trackId),
                safetyCarStatus,
                yellowFlagActive
        );
    }
}
