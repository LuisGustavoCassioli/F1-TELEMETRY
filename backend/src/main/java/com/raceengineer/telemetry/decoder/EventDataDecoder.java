package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.EventTelemetryData;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Decoder for PacketEventData (Packet ID 3, 45 bytes).
 *
 * Official layout:
 * - Offset 0..28  : PacketHeader (29 bytes)
 * - Offset 29..32 : uint8 m_eventStringCode[4] (4 ASCII bytes)
 * - Offset 33..44 : EventDataDetails union (12 bytes)
 *   - For "SCAR": byte 33 = safetyCarType (0=No SC, 1=Full SC, 2=Virtual SC, 3=Formation)
 *                 byte 34 = eventType (0=Deployed, 1=Returning, 2=Returned, 3=Resume Race)
 */
@Component
public class EventDataDecoder {

    public EventTelemetryData decodeEventData(PacketHeader header, byte[] data, int length) {
        int expectedSize = PacketType.EVENT.getExpectedSize(header.packetFormat());
        if (length < expectedSize || data.length < expectedSize) {
            throw new InvalidTelemetryPacketException(
                    String.format("Event packet length invalid: expected %d bytes, got %d", expectedSize, length)
            );
        }

        String eventCode = new String(data, PacketHeader.HEADER_SIZE, 4, StandardCharsets.US_ASCII);
        int safetyCarType = 0;
        int safetyCarEventType = 0;

        if ("SCAR".equals(eventCode) && length >= PacketHeader.HEADER_SIZE + 6) {
            safetyCarType = Byte.toUnsignedInt(data[PacketHeader.HEADER_SIZE + 4]);
            safetyCarEventType = Byte.toUnsignedInt(data[PacketHeader.HEADER_SIZE + 5]);
        }

        return new EventTelemetryData(eventCode, safetyCarType, safetyCarEventType);
    }
}
