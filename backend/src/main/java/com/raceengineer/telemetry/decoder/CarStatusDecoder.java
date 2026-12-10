package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerCarStatus;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

@Component
public class CarStatusDecoder {

    public PlayerCarStatus decodePlayerCarStatus(PacketHeader header, byte[] data, int length) {
        int expected = PacketType.CAR_STATUS.getSizeFormat2025(); // 1239 bytes
        if (length < expected || data.length < expected) {
            throw new InvalidTelemetryPacketException("Invalid CarStatus length: " + length);
        }
        int playerIdx = header.playerCarIndex();
        if (playerIdx < 0 || playerIdx >= 22) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex: " + playerIdx);
        }

        int base = PacketHeader.HEADER_SIZE + (playerIdx * PlayerCarStatus.STRUCT_SIZE_2025);
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        int tc = Byte.toUnsignedInt(buf.get(base));
        boolean abs = Byte.toUnsignedInt(buf.get(base + 1)) == 1;
        int fuelMix = Byte.toUnsignedInt(buf.get(base + 2));
        int brakeBias = Byte.toUnsignedInt(buf.get(base + 3));
        boolean pitLimiter = Byte.toUnsignedInt(buf.get(base + 4)) == 1;
        float fuelInTank = buf.getFloat(base + 5);
        float fuelCap = buf.getFloat(base + 9);
        float fuelRemLaps = buf.getFloat(base + 13);
        boolean drsAllowed = Byte.toUnsignedInt(buf.get(base + 22)) == 1;
        int actualCompound = Byte.toUnsignedInt(buf.get(base + 25));
        int visualCompound = Byte.toUnsignedInt(buf.get(base + 26));
        int tyresAge = Byte.toUnsignedInt(buf.get(base + 27));
        int fiaFlags = buf.get(base + 28);
        float ersEnergy = buf.getFloat(base + 37);
        int ersMode = Byte.toUnsignedInt(buf.get(base + 41));
        float ersPercent = Math.max(0f, Math.min(100f, (ersEnergy / PlayerCarStatus.MAX_ERS_ENERGY_JOULES) * 100f));

        return new PlayerCarStatus(
                tc, abs, fuelMix, brakeBias, pitLimiter,
                fuelInTank, fuelCap, fuelRemLaps, drsAllowed,
                actualCompound, visualCompound, PlayerCarStatus.resolveVisualCompoundName(visualCompound),
                tyresAge, fiaFlags, ersEnergy, ersPercent, ersMode, PlayerCarStatus.resolveErsModeName(ersMode)
        );
    }
}
