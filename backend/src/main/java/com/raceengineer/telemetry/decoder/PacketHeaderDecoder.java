package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decoder for the 29-byte EA SPORTS F1 25 PacketHeader (Little-Endian).
 *
 * Strictly adheres to the official binary offsets:
 * - Offset 0  (uint16) : m_packetFormat
 * - Offset 2  (uint8)  : m_gameYear
 * - Offset 3  (uint8)  : m_gameMajorVersion
 * - Offset 4  (uint8)  : m_gameMinorVersion
 * - Offset 5  (uint8)  : m_packetVersion
 * - Offset 6  (uint8)  : m_packetId
 * - Offset 7  (uint64) : m_sessionUID
 * - Offset 15 (float)  : m_sessionTime
 * - Offset 19 (uint32) : m_frameIdentifier
 * - Offset 23 (uint32) : m_overallFrameIdentifier
 * - Offset 27 (uint8)  : m_playerCarIndex
 * - Offset 28 (uint8)  : m_secondaryPlayerCarIndex
 */
@Component
public class PacketHeaderDecoder {

    public PacketHeader decode(byte[] data, int length) {
        if (data == null) {
            throw new InvalidTelemetryPacketException("Packet data cannot be null.");
        }
        if (length < PacketHeader.HEADER_SIZE || data.length < PacketHeader.HEADER_SIZE) {
            throw new InvalidTelemetryPacketException(
                    String.format("Packet too short to contain F1 25 header: expected at least %d bytes, received %d bytes.",
                            PacketHeader.HEADER_SIZE, Math.min(length, data.length))
            );
        }

        ByteBuffer buffer = ByteBuffer.wrap(data, 0, PacketHeader.HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN);

        int packetFormat = Short.toUnsignedInt(buffer.getShort(0));
        int gameYear = Byte.toUnsignedInt(buffer.get(2));
        int gameMajorVersion = Byte.toUnsignedInt(buffer.get(3));
        int gameMinorVersion = Byte.toUnsignedInt(buffer.get(4));
        int packetVersion = Byte.toUnsignedInt(buffer.get(5));
        int packetId = Byte.toUnsignedInt(buffer.get(6));
        long sessionUidRaw = buffer.getLong(7);
        String sessionUidUnsigned = Long.toUnsignedString(sessionUidRaw);
        float sessionTime = buffer.getFloat(15);
        long frameIdentifier = Integer.toUnsignedLong(buffer.getInt(19));
        long overallFrameIdentifier = Integer.toUnsignedLong(buffer.getInt(23));
        int playerCarIndex = Byte.toUnsignedInt(buffer.get(27));
        int secondaryPlayerCarIndex = Byte.toUnsignedInt(buffer.get(28));

        return new PacketHeader(
                packetFormat,
                gameYear,
                gameMajorVersion,
                gameMinorVersion,
                packetVersion,
                packetId,
                sessionUidUnsigned,
                sessionUidRaw,
                sessionTime,
                frameIdentifier,
                overallFrameIdentifier,
                playerCarIndex,
                secondaryPlayerCarIndex
        );
    }
}
