package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerCarSetup;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

@Component
public class CarSetupDecoder {

    public PlayerCarSetup decodePlayerCarSetup(PacketHeader header, byte[] data, int length) {
        int expected = PacketType.CAR_SETUPS.getSizeFormat2025(); // 1133 bytes
        if (length < expected || data.length < expected) {
            throw new InvalidTelemetryPacketException("Invalid CarSetup length: " + length);
        }
        int playerIdx = header.playerCarIndex();
        if (playerIdx < 0 || playerIdx >= 22) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex: " + playerIdx);
        }

        int base = PacketHeader.HEADER_SIZE + (playerIdx * PlayerCarSetup.STRUCT_SIZE_2025);
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        return new PlayerCarSetup(
                Byte.toUnsignedInt(buf.get(base)),
                Byte.toUnsignedInt(buf.get(base + 1)),
                Byte.toUnsignedInt(buf.get(base + 2)),
                Byte.toUnsignedInt(buf.get(base + 3)),
                buf.getFloat(base + 4),
                buf.getFloat(base + 8),
                buf.getFloat(base + 12),
                buf.getFloat(base + 16),
                Byte.toUnsignedInt(buf.get(base + 20)),
                Byte.toUnsignedInt(buf.get(base + 21)),
                Byte.toUnsignedInt(buf.get(base + 22)),
                Byte.toUnsignedInt(buf.get(base + 23)),
                Byte.toUnsignedInt(buf.get(base + 24)),
                Byte.toUnsignedInt(buf.get(base + 25)),
                Byte.toUnsignedInt(buf.get(base + 26)),
                Byte.toUnsignedInt(buf.get(base + 27)),
                Byte.toUnsignedInt(buf.get(base + 28)),
                buf.getFloat(base + 29),
                buf.getFloat(base + 33),
                buf.getFloat(base + 37),
                buf.getFloat(base + 41),
                Byte.toUnsignedInt(buf.get(base + 45)),
                buf.getFloat(base + 46)
        );
    }
}
