package com.raceengineer.telemetry.packet;

/**
 * Official EA SPORTS F1 25 UDP PacketHeader (29 bytes, Little-Endian).
 *
 * C-Struct Layout:
 * <pre>
 * struct PacketHeader {
 *     uint16    m_packetFormat;            // Offset 0  (2 bytes) - 2025 or 2026
 *     uint8     m_gameYear;                // Offset 2  (1 byte)  - Game year - last two digits e.g. 25
 *     uint8     m_gameMajorVersion;        // Offset 3  (1 byte)  - Game major version - "X.00"
 *     uint8     m_gameMinorVersion;        // Offset 4  (1 byte)  - Game minor version - "1.XX"
 *     uint8     m_packetVersion;           // Offset 5  (1 byte)  - Version of this packet type, all start from 1
 *     uint8     m_packetId;                // Offset 6  (1 byte)  - Identifier for the packet type (0 to 16)
 *     uint64    m_sessionUID;              // Offset 7  (8 bytes) - Unique identifier for the session
 *     float     m_sessionTime;             // Offset 15 (4 bytes) - Session timestamp
 *     uint32    m_frameIdentifier;         // Offset 19 (4 bytes) - Identifier for the frame the data was retrieved on
 *     uint32    m_overallFrameIdentifier;  // Offset 23 (4 bytes) - Overall identifier for the frame
 *     uint8     m_playerCarIndex;          // Offset 27 (1 byte)  - Index of player's car in the array
 *     uint8     m_secondaryPlayerCarIndex; // Offset 28 (1 byte)  - Index of secondary player's car (255 if no second player)
 * };
 * </pre>
 */
public record PacketHeader(
        int packetFormat,
        int gameYear,
        int gameMajorVersion,
        int gameMinorVersion,
        int packetVersion,
        int packetId,
        String sessionUidUnsigned,
        long sessionUidRaw,
        float sessionTime,
        long frameIdentifier,
        long overallFrameIdentifier,
        int playerCarIndex,
        int secondaryPlayerCarIndex
) {
    public static final int HEADER_SIZE = 29;

    public String getGameVersionFormatted() {
        return String.format("%d.%02d", gameMajorVersion, gameMinorVersion);
    }

    public String getPacketTypeName() {
        return PacketType.fromId(packetId)
                .map(PacketType::getDisplayName)
                .orElse("Unknown (" + packetId + ")");
    }
}
