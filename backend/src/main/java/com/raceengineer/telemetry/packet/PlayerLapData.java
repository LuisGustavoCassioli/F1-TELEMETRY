package com.raceengineer.telemetry.packet;

/**
 * Decoded lap timing data for the player's car from PacketLapData (Packet ID 2).
 *
 * Official LapData struct size in F1 25 (Format 2025): 57 bytes per car (Little-Endian).
 */
public record PlayerLapData(
        long lastLapTimeInMs,
        long currentLapTimeInMs,
        int sector1TimeMs,
        int sector2TimeMs,
        int deltaToCarInFrontMs,
        int deltaToRaceLeaderMs,
        float lapDistanceMeters,
        float totalDistanceMeters,
        int carPosition,
        int currentLapNum,
        int pitStatus,
        int sector,
        boolean currentLapInvalid
) {
    public static final int LAP_DATA_STRUCT_SIZE_2025 = 57;
}
