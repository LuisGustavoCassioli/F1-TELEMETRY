package com.raceengineer.telemetry.packet;

/**
 * Decoded event code from PacketEventData (Packet ID 3, 45 bytes).
 * Official 4-character ASCII codes: SSTA, SEND, SCAR, RDFL, CHQF, DRSE, DRSD, etc.
 */
public record EventTelemetryData(
        String eventCode,
        int safetyCarType,
        int safetyCarEventType
) {
}
