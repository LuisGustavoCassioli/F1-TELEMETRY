package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerCarDamage;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decoder for PacketCarDamageData (Packet ID 10) in F1 25 (Little-Endian).
 *
 * Official CarDamageData struct (46 bytes per car):
 * - Offset 0  (float[4]) : m_tyresWear (16 bytes)
 * - Offset 16 (uint8[4]) : m_tyresDamage (4 bytes)
 * - Offset 20 (uint8[4]) : m_brakesDamage (4 bytes)
 * - Offset 24 (uint8[4]) : m_tyreBlisters (4 bytes)
 * - Offset 28 (uint8)    : m_frontLeftWingDamage
 * - Offset 29 (uint8)    : m_frontRightWingDamage
 * - Offset 30 (uint8)    : m_rearWingDamage
 * - Offset 31 (uint8)    : m_floorDamage
 * - Offset 32 (uint8)    : m_diffuserDamage
 * - Offset 33 (uint8)    : m_sidepodDamage
 * - Offset 34 (uint8)    : m_drsFault
 * - Offset 35 (uint8)    : m_ersFault
 * - Offset 36 (uint8)    : m_gearBoxDamage
 * - Offset 37 (uint8)    : m_engineDamage
 * - Offset 38..43        : MGU-H, ES, CE, ICE, MGU-K, TC wear
 * - Offset 44 (uint8)    : m_engineBlown
 * - Offset 45 (uint8)    : m_engineSeized
 */
@Component
public class CarDamageDecoder {

    public PlayerCarDamage decodePlayerCarDamage(PacketHeader header, byte[] data, int length) {
        int expectedSize = PacketType.CAR_DAMAGE.getExpectedSize(header.packetFormat());
        int maxCars = header.packetFormat() == 2026 ? 24 : 22;

        if (length < expectedSize || data.length < expectedSize) {
            throw new InvalidTelemetryPacketException(
                    String.format("CarDamage packet length invalid: expected %d bytes, got %d", expectedSize, length)
            );
        }

        int playerIndex = header.playerCarIndex();
        if (playerIndex < 0 || playerIndex >= maxCars) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex in CarDamage packet: " + playerIndex);
        }

        int baseOffset = PacketHeader.HEADER_SIZE + (playerIndex * PlayerCarDamage.CAR_DAMAGE_STRUCT_SIZE);
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        float[] tyresWear = new float[4];
        for (int i = 0; i < 4; i++) {
            tyresWear[i] = buf.getFloat(baseOffset + (i * 4));
        }

        int[] tyresDamage = new int[4];
        for (int i = 0; i < 4; i++) {
            tyresDamage[i] = Byte.toUnsignedInt(buf.get(baseOffset + 16 + i));
        }

        int[] brakesDamage = new int[4];
        for (int i = 0; i < 4; i++) {
            brakesDamage[i] = Byte.toUnsignedInt(buf.get(baseOffset + 20 + i));
        }

        int frontLeftWingDamage = Byte.toUnsignedInt(buf.get(baseOffset + 28));
        int frontRightWingDamage = Byte.toUnsignedInt(buf.get(baseOffset + 29));
        int rearWingDamage = Byte.toUnsignedInt(buf.get(baseOffset + 30));
        int floorDamage = Byte.toUnsignedInt(buf.get(baseOffset + 31));
        int diffuserDamage = Byte.toUnsignedInt(buf.get(baseOffset + 32));
        int sidepodDamage = Byte.toUnsignedInt(buf.get(baseOffset + 33));
        boolean drsFault = Byte.toUnsignedInt(buf.get(baseOffset + 34)) == 1;
        boolean ersFault = Byte.toUnsignedInt(buf.get(baseOffset + 35)) == 1;
        int gearboxDamage = Byte.toUnsignedInt(buf.get(baseOffset + 36));
        int engineDamage = Byte.toUnsignedInt(buf.get(baseOffset + 37));
        boolean engineBlown = Byte.toUnsignedInt(buf.get(baseOffset + 44)) == 1;
        boolean engineSeized = Byte.toUnsignedInt(buf.get(baseOffset + 45)) == 1;

        return new PlayerCarDamage(
                tyresWear,
                tyresDamage,
                brakesDamage,
                frontLeftWingDamage,
                frontRightWingDamage,
                rearWingDamage,
                floorDamage,
                diffuserDamage,
                sidepodDamage,
                drsFault,
                ersFault,
                gearboxDamage,
                engineDamage,
                engineBlown,
                engineSeized
        );
    }
}
