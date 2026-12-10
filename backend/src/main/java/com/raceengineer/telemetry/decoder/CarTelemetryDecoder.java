package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerCarTelemetry;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decoder for PacketCarTelemetryData (Packet ID 6) in F1 25 (Little-Endian).
 *
 * Official CarTelemetryData struct (60 bytes per car):
 * - Offset 0  (uint16)   : m_speed
 * - Offset 2  (float)    : m_throttle
 * - Offset 6  (float)    : m_steer
 * - Offset 10 (float)    : m_brake
 * - Offset 14 (uint8)    : m_clutch
 * - Offset 15 (int8)     : m_gear
 * - Offset 16 (uint16)   : m_engineRPM
 * - Offset 18 (uint8)    : m_drs
 * - Offset 19 (uint8)    : m_revLightsPercent
 * - Offset 20 (uint16)   : m_revLightsBitValue
 * - Offset 22 (uint16[4]): m_brakesTemperature (8 bytes)
 * - Offset 30 (uint8[4]) : m_tyresSurfaceTemperature (4 bytes)
 * - Offset 34 (uint8[4]) : m_tyresInnerTemperature (4 bytes)
 * - Offset 38 (uint16)   : m_engineTemperature
 * - Offset 40 (float[4]) : m_tyresPressure (16 bytes)
 * - Offset 56 (uint8[4]) : m_surfaceType (4 bytes)
 *
 * Trailer after all car structs (22 cars in format 2025 = offset 29 + 1320 = 1349):
 * - uint8 m_mfdPanelIndex
 * - uint8 m_mfdPanelIndexSecondaryPlayer
 * - int8  m_suggestedGear
 */
@Component
public class CarTelemetryDecoder {

    public PlayerCarTelemetry decodePlayerTelemetry(PacketHeader header, byte[] data, int length) {
        int expectedSize = PacketType.CAR_TELEMETRY.getExpectedSize(header.packetFormat());
        int maxCars = header.packetFormat() == 2026 ? 24 : 22;

        if (length < expectedSize || data.length < expectedSize) {
            throw new InvalidTelemetryPacketException(
                    String.format("CarTelemetry packet length invalid: expected %d bytes, got %d", expectedSize, length)
            );
        }

        int playerIndex = header.playerCarIndex();
        if (playerIndex < 0 || playerIndex >= maxCars) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex in CarTelemetry packet: " + playerIndex);
        }

        int baseOffset = PacketHeader.HEADER_SIZE + (playerIndex * PlayerCarTelemetry.CAR_TELEMETRY_STRUCT_SIZE);
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        int speedKmh = Short.toUnsignedInt(buf.getShort(baseOffset));
        float throttle = buf.getFloat(baseOffset + 2);
        float steer = buf.getFloat(baseOffset + 6);
        float brake = buf.getFloat(baseOffset + 10);
        int clutch = Byte.toUnsignedInt(buf.get(baseOffset + 14));
        int gear = buf.get(baseOffset + 15); // signed int8 (-1 = R, 0 = N, 1..8)
        int engineRpm = Short.toUnsignedInt(buf.getShort(baseOffset + 16));
        boolean drsActive = Byte.toUnsignedInt(buf.get(baseOffset + 18)) == 1;
        int revLightsPercent = Byte.toUnsignedInt(buf.get(baseOffset + 19));
        int revLightsBitValue = Short.toUnsignedInt(buf.getShort(baseOffset + 20));

        int[] brakesTemp = new int[4];
        for (int i = 0; i < 4; i++) {
            brakesTemp[i] = Short.toUnsignedInt(buf.getShort(baseOffset + 22 + (i * 2)));
        }

        int[] tyresSurfaceTemp = new int[4];
        for (int i = 0; i < 4; i++) {
            tyresSurfaceTemp[i] = Byte.toUnsignedInt(buf.get(baseOffset + 30 + i));
        }

        int[] tyresInnerTemp = new int[4];
        for (int i = 0; i < 4; i++) {
            tyresInnerTemp[i] = Byte.toUnsignedInt(buf.get(baseOffset + 34 + i));
        }

        int engineTemp = Short.toUnsignedInt(buf.getShort(baseOffset + 38));

        float[] tyresPressure = new float[4];
        for (int i = 0; i < 4; i++) {
            tyresPressure[i] = buf.getFloat(baseOffset + 40 + (i * 4));
        }

        int[] surfaceType = new int[4];
        for (int i = 0; i < 4; i++) {
            surfaceType[i] = Byte.toUnsignedInt(buf.get(baseOffset + 56 + i));
        }

        int trailerOffset = PacketHeader.HEADER_SIZE + (maxCars * PlayerCarTelemetry.CAR_TELEMETRY_STRUCT_SIZE);
        int suggestedGear = buf.get(trailerOffset + 2);

        return new PlayerCarTelemetry(
                speedKmh,
                throttle,
                steer,
                brake,
                clutch,
                gear,
                engineRpm,
                drsActive,
                revLightsPercent,
                revLightsBitValue,
                brakesTemp,
                tyresSurfaceTemp,
                tyresInnerTemp,
                engineTemp,
                tyresPressure,
                surfaceType,
                suggestedGear
        );
    }
}
