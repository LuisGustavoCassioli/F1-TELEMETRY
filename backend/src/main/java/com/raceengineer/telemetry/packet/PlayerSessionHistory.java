package com.raceengineer.telemetry.packet;

import java.util.List;

/**
 * Decoded session lap history and tyre stints for the player's car from
 * PacketSessionHistoryData (Packet ID 11, 1460 bytes in F1 25 Format 2025).
 */
public record PlayerSessionHistory(
        int carIdx,
        int numLaps,
        int bestLapTimeLapNum,
        int bestSector1LapNum,
        int bestSector2LapNum,
        int bestSector3LapNum,
        Long bestLapTimeMs,
        Integer bestSector1Ms,
        Integer bestSector2Ms,
        Integer bestSector3Ms,
        Long theoreticalBestLapMs,
        List<LapHistoryEntry> laps,
        List<TyreStintEntry> tyreStints
) {
    public static final int EXPECTED_PACKET_SIZE_2025 = 1460;
    public static final int MAX_LAPS = 100;
    public static final int LAP_HISTORY_STRUCT_SIZE = 14;
    public static final int MAX_TYRE_STINTS = 8;
    public static final int TYRE_STINT_STRUCT_SIZE = 3;

    public record LapHistoryEntry(
            int lapNumber,
            long lapTimeMs,
            int sector1Ms,
            int sector2Ms,
            int sector3Ms,
            boolean lapValid,
            boolean sector1Valid,
            boolean sector2Valid,
            boolean sector3Valid
    ) {}

    public record TyreStintEntry(
            int endLap,
            int actualCompound,
            int visualCompound,
            String visualCompoundName
    ) {}
}
