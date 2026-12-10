package com.raceengineer.telemetry.packet;

import java.util.Map;

/**
 * Decoded session metadata from PacketSessionData (Packet ID 1).
 */
public record SessionTelemetryData(
        int weatherId,
        String weatherName,
        int trackTemperatureCelsius,
        int airTemperatureCelsius,
        int totalLaps,
        int trackLengthMeters,
        int sessionTypeId,
        String sessionTypeName,
        int trackId,
        String trackName,
        int safetyCarStatus,
        boolean yellowFlagActive
) {
    private static final Map<Integer, String> TRACK_NAMES = Map.ofEntries(
            Map.entry(0, "Melbourne (Albert Park)"),
            Map.entry(1, "Paul Ricard"),
            Map.entry(2, "Shanghai"),
            Map.entry(3, "Sakhir (Bahrain)"),
            Map.entry(4, "Catalunya (Barcelona)"),
            Map.entry(5, "Monaco"),
            Map.entry(6, "Montreal"),
            Map.entry(7, "Silverstone"),
            Map.entry(8, "Hockenheim"),
            Map.entry(9, "Hungaroring"),
            Map.entry(10, "Spa-Francorchamps"),
            Map.entry(11, "Monza"),
            Map.entry(12, "Singapore (Marina Bay)"),
            Map.entry(13, "Suzuka"),
            Map.entry(14, "Abu Dhabi (Yas Marina)"),
            Map.entry(15, "Texas (COTA)"),
            Map.entry(16, "Brazil (Interlagos)"),
            Map.entry(17, "Austria (Red Bull Ring)"),
            Map.entry(18, "Sochi"),
            Map.entry(19, "Mexico City"),
            Map.entry(20, "Baku (Azerbaijan)"),
            Map.entry(21, "Sakhir Short"),
            Map.entry(22, "Silverstone Short"),
            Map.entry(23, "Texas Short"),
            Map.entry(24, "Suzuka Short"),
            Map.entry(25, "Hanoi"),
            Map.entry(26, "Zandvoort"),
            Map.entry(27, "Imola"),
            Map.entry(28, "Portimao"),
            Map.entry(29, "Jeddah"),
            Map.entry(30, "Miami"),
            Map.entry(31, "Las Vegas"),
            Map.entry(32, "Losail (Qatar)")
    );

    private static final Map<Integer, String> WEATHER_NAMES = Map.of(
            0, "Clear",
            1, "Light Cloud",
            2, "Overcast",
            3, "Light Rain",
            4, "Heavy Rain",
            5, "Storm"
    );

    private static final Map<Integer, String> SESSION_TYPES = Map.ofEntries(
            Map.entry(0, "Unknown"),
            Map.entry(1, "Practice 1"),
            Map.entry(2, "Practice 2"),
            Map.entry(3, "Practice 3"),
            Map.entry(4, "Short Practice"),
            Map.entry(5, "Qualifying 1"),
            Map.entry(6, "Qualifying 2"),
            Map.entry(7, "Qualifying 3"),
            Map.entry(8, "Short Qualifying"),
            Map.entry(9, "One-Shot Qualifying"),
            Map.entry(10, "Sprint Shootout 1"),
            Map.entry(11, "Sprint Shootout 2"),
            Map.entry(12, "Sprint Shootout 3"),
            Map.entry(13, "Short Sprint Shootout"),
            Map.entry(14, "One-Shot Sprint Shootout"),
            Map.entry(15, "Race"),
            Map.entry(16, "Race 2"),
            Map.entry(17, "Race 3"),
            Map.entry(18, "Time Trial")
    );

    public static String resolveTrackName(int trackId) {
        if (trackId < 0) {
            return "Unknown Track";
        }
        return TRACK_NAMES.getOrDefault(trackId, "Track #" + trackId);
    }

    public static String resolveWeatherName(int weatherId) {
        return WEATHER_NAMES.getOrDefault(weatherId, "Unknown (" + weatherId + ")");
    }

    public static String resolveSessionTypeName(int sessionTypeId) {
        return SESSION_TYPES.getOrDefault(sessionTypeId, "Session #" + sessionTypeId);
    }
}
