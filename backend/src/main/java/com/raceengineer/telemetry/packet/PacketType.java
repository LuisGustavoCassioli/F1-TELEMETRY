package com.raceengineer.telemetry.packet;

import java.util.Arrays;
import java.util.Optional;

/**
 * Official EA SPORTS F1 25 UDP Packet Types and Sizes (Format 2025 & 2026 Season Pack).
 * Reference: https://forums.ea.com/blog/f1-games-game-info-hub-en/ea-sports%E2%84%A2-f1%C2%AE25-2026-season-pack-udp-specification/12187347
 */
public enum PacketType {
    MOTION(0, "Motion", "Contains all motion data for player's car and other cars", 1349, 1469),
    SESSION(1, "Session", "Data about the session - track, time left, weather", 753, 926),
    LAP_DATA(2, "Lap Data", "Data about all the lap times of cars in the session", 1285, 1399),
    EVENT(3, "Event", "Various notable events that happen during a session", 45, 45),
    PARTICIPANTS(4, "Participants", "List of participants in the session", 1284, 1470),
    CAR_SETUPS(5, "Car Setups", "Packet detailing car setups for cars in the race", 1133, 1233),
    CAR_TELEMETRY(6, "Car Telemetry", "Telemetry data for all cars (Speed, RPM, Gear, Throttle, Brake, Temps)", 1352, 1472),
    CAR_STATUS(7, "Car Status", "Status data for all cars (Fuel, ERS, Tyres, Assists)", 1239, 1445),
    FINAL_CLASSIFICATION(8, "Final Classification", "Final classification confirmation at the end of a race", 1042, 1134),
    LOBBY_INFO(9, "Lobby Info", "Information about players in a multiplayer lobby", 954, 1041),
    CAR_DAMAGE(10, "Car Damage", "Damage status for all cars", 1041, 1133),
    SESSION_HISTORY(11, "Session History", "Lap and tyre data for session", 1460, 1460),
    TYRE_SETS(12, "Tyre Sets", "Extended tyre set data", 231, 231),
    MOTION_EX(13, "Motion Ex", "Extended motion data for player car", 273, 273),
    TIME_TRIAL(14, "Time Trial", "Time Trial specific data", 101, 104),
    LAP_POSITIONS(15, "Lap Positions", "Lap positions on each lap for chart generation", 1131, 1231),
    CAR_TELEMETRY_2(16, "Car Telemetry 2", "Extended telemetry introduced in 2026 Season Pack", 29, 245);

    private final int id;
    private final String displayName;
    private final String description;
    private final int sizeFormat2025;
    private final int sizeFormat2026;

    PacketType(int id, String displayName, String description, int sizeFormat2025, int sizeFormat2026) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.sizeFormat2025 = sizeFormat2025;
        this.sizeFormat2026 = sizeFormat2026;
    }

    public int getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public int getSizeFormat2025() {
        return sizeFormat2025;
    }

    public int getSizeFormat2026() {
        return sizeFormat2026;
    }

    public int getExpectedSize(int packetFormat) {
        if (packetFormat == 2026) {
            return sizeFormat2026;
        }
        return sizeFormat2025;
    }

    public boolean isValidSize(int packetFormat, int actualLength) {
        if (actualLength < PacketHeader.HEADER_SIZE) {
            return false;
        }
        if (packetFormat == 2025) {
            return actualLength == sizeFormat2025;
        }
        if (packetFormat == 2026) {
            return actualLength == sizeFormat2026 || actualLength >= PacketHeader.HEADER_SIZE;
        }
        return actualLength >= PacketHeader.HEADER_SIZE;
    }

    public static Optional<PacketType> fromId(int id) {
        return Arrays.stream(values())
                .filter(type -> type.id == id)
                .findFirst();
    }
}
