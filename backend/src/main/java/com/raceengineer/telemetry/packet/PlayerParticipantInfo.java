package com.raceengineer.telemetry.packet;

import java.util.Map;

public record PlayerParticipantInfo(
        String driverName,
        int teamId,
        String teamName,
        int raceNumber,
        boolean isMyTeam
) {
    public static final int STRUCT_SIZE_2025 = 57;

    private static final Map<Integer, String> TEAM_NAMES = Map.of(
            0, "Mercedes",
            1, "Ferrari",
            2, "Red Bull Racing",
            3, "Williams",
            4, "Aston Martin",
            5, "Alpine",
            6, "RB (Visa Cash App)",
            7, "Haas",
            8, "McLaren",
            9, "Sauber (Kick)"
    );

    public static String resolveTeamName(int teamId, boolean isMyTeam) {
        if (isMyTeam) return "Minha Equipe";
        return TEAM_NAMES.getOrDefault(teamId, "Equipe #" + teamId);
    }
}
