package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerCarTelemetry;
import com.raceengineer.telemetry.packet.PlayerLapData;
import com.raceengineer.telemetry.packet.SessionTelemetryData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

class PacketHeaderDecoderTest {

    private PacketHeaderDecoder headerDecoder;
    private CarTelemetryDecoder carTelemetryDecoder;
    private LapDataDecoder lapDataDecoder;
    private SessionDataDecoder sessionDataDecoder;

    @BeforeEach
    void setUp() {
        headerDecoder = new PacketHeaderDecoder();
        carTelemetryDecoder = new CarTelemetryDecoder();
        lapDataDecoder = new LapDataDecoder();
        sessionDataDecoder = new SessionDataDecoder();
    }

    @Test
    @DisplayName("Should decode valid 29-byte F1 25 Little-Endian PacketHeader accurately")
    void shouldDecodeValidF125PacketHeader() {
        byte[] packet = new byte[PacketHeader.HEADER_SIZE];
        ByteBuffer buffer = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);

        buffer.putShort(0, (short) 2025);              // m_packetFormat = 2025
        buffer.put(2, (byte) 25);                      // m_gameYear = 25
        buffer.put(3, (byte) 1);                       // m_gameMajorVersion = 1
        buffer.put(4, (byte) 4);                       // m_gameMinorVersion = 4 (1.04)
        buffer.put(5, (byte) 1);                       // m_packetVersion = 1
        buffer.put(6, (byte) PacketType.CAR_TELEMETRY.getId()); // m_packetId = 6
        buffer.putLong(7, 987654321012345678L);        // m_sessionUID
        buffer.putFloat(15, 142.75f);                  // m_sessionTime
        buffer.putInt(19, 8540);                       // m_frameIdentifier
        buffer.putInt(23, 8540);                       // m_overallFrameIdentifier
        buffer.put(27, (byte) 3);                      // m_playerCarIndex = 3
        buffer.put(28, (byte) 255);                    // m_secondaryPlayerCarIndex = 255 (no splitscreen)

        PacketHeader decoded = headerDecoder.decode(packet, packet.length);

        assertEquals(2025, decoded.packetFormat());
        assertEquals(25, decoded.gameYear());
        assertEquals(1, decoded.gameMajorVersion());
        assertEquals(4, decoded.gameMinorVersion());
        assertEquals("1.04", decoded.getGameVersionFormatted());
        assertEquals(1, decoded.packetVersion());
        assertEquals(6, decoded.packetId());
        assertEquals("Car Telemetry", decoded.getPacketTypeName());
        assertEquals("987654321012345678", decoded.sessionUidUnsigned());
        assertEquals(142.75f, decoded.sessionTime(), 0.0001f);
        assertEquals(8540L, decoded.frameIdentifier());
        assertEquals(8540L, decoded.overallFrameIdentifier());
        assertEquals(3, decoded.playerCarIndex());
        assertEquals(255, decoded.secondaryPlayerCarIndex());
    }

    @Test
    @DisplayName("Should reject packet smaller than 29 bytes")
    void shouldRejectTruncatedHeader() {
        byte[] truncated = new byte[28];
        assertThrows(InvalidTelemetryPacketException.class, () ->
                headerDecoder.decode(truncated, truncated.length)
        );
    }

    @Test
    @DisplayName("Should decode PlayerCarTelemetry from official 1352-byte PacketCarTelemetryData")
    void shouldDecodeCarTelemetryForPlayerIndex() {
        int totalSize = PacketType.CAR_TELEMETRY.getSizeFormat2025(); // 1352 bytes
        byte[] packet = new byte[totalSize];
        ByteBuffer buffer = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);

        int playerCarIdx = 5;
        // Write Header
        buffer.putShort(0, (short) 2025);
        buffer.put(2, (byte) 25);
        buffer.put(3, (byte) 1);
        buffer.put(4, (byte) 2);
        buffer.put(5, (byte) 1);
        buffer.put(6, (byte) PacketType.CAR_TELEMETRY.getId());
        buffer.putLong(7, 1122334455667788L);
        buffer.putFloat(15, 65.5f);
        buffer.putInt(19, 1200);
        buffer.putInt(23, 1200);
        buffer.put(27, (byte) playerCarIdx);
        buffer.put(28, (byte) 255);

        // Write CarTelemetryData for car #5 (offset = 29 + 5 * 60 = 329)
        int offset = PacketHeader.HEADER_SIZE + (playerCarIdx * PlayerCarTelemetry.CAR_TELEMETRY_STRUCT_SIZE);
        buffer.putShort(offset, (short) 318);          // m_speed = 318 km/h
        buffer.putFloat(offset + 2, 1.0f);             // m_throttle = 100%
        buffer.putFloat(offset + 6, -0.05f);           // m_steer
        buffer.putFloat(offset + 10, 0.0f);            // m_brake = 0%
        buffer.put(offset + 14, (byte) 0);             // m_clutch
        buffer.put(offset + 15, (byte) 8);             // m_gear = 8th
        buffer.putShort(offset + 16, (short) 11850);   // m_engineRPM = 11850
        buffer.put(offset + 18, (byte) 1);             // m_drs = active
        buffer.put(offset + 19, (byte) 88);            // m_revLightsPercent = 88%
        buffer.putShort(offset + 20, (short) 0x3FFF);  // m_revLightsBitValue

        // Brakes temp [RL, RR, FL, FR]
        buffer.putShort(offset + 22, (short) 620);
        buffer.putShort(offset + 24, (short) 625);
        buffer.putShort(offset + 26, (short) 710);
        buffer.putShort(offset + 28, (short) 705);

        // Tyres surface temp [RL, RR, FL, FR]
        buffer.put(offset + 30, (byte) 98);
        buffer.put(offset + 31, (byte) 99);
        buffer.put(offset + 32, (byte) 102);
        buffer.put(offset + 33, (byte) 101);

        // Tyres inner temp [RL, RR, FL, FR]
        buffer.put(offset + 34, (byte) 104);
        buffer.put(offset + 35, (byte) 104);
        buffer.put(offset + 36, (byte) 106);
        buffer.put(offset + 37, (byte) 105);

        buffer.putShort(offset + 38, (short) 115);     // m_engineTemperature

        // Tyres pressure [RL, RR, FL, FR]
        buffer.putFloat(offset + 40, 20.5f);
        buffer.putFloat(offset + 44, 20.5f);
        buffer.putFloat(offset + 48, 22.8f);
        buffer.putFloat(offset + 52, 22.8f);

        PacketHeader header = headerDecoder.decode(packet, packet.length);
        PlayerCarTelemetry telemetry = carTelemetryDecoder.decodePlayerTelemetry(header, packet, packet.length);

        assertEquals(318, telemetry.speedKmh());
        assertEquals(1.0f, telemetry.throttle(), 0.001f);
        assertEquals(0.0f, telemetry.brake(), 0.001f);
        assertEquals(8, telemetry.gear());
        assertEquals(11850, telemetry.engineRpm());
        assertTrue(telemetry.drsActive());
        assertArrayEquals(new int[]{98, 99, 102, 101}, telemetry.tyresSurfaceTemperatureCelsius());
        assertArrayEquals(new int[]{104, 104, 106, 105}, telemetry.tyresInnerTemperatureCelsius());
    }

    @Test
    @DisplayName("Should decode Session and LapData packets according to F1 25 specification")
    void shouldDecodeSessionAndLapDataPackets() {
        // 1. Test Session Packet (753 bytes)
        byte[] sessionPacket = new byte[PacketType.SESSION.getSizeFormat2025()];
        ByteBuffer sBuf = ByteBuffer.wrap(sessionPacket).order(ByteOrder.LITTLE_ENDIAN);
        sBuf.putShort(0, (short) 2025);
        sBuf.put(6, (byte) PacketType.SESSION.getId());
        sBuf.put(29, (byte) 0);          // Clear weather
        sBuf.put(30, (byte) 38);         // Track temp 38C
        sBuf.put(31, (byte) 26);         // Air temp 26C
        sBuf.put(32, (byte) 50);         // 50 laps
        sBuf.putShort(33, (short) 4309); // Interlagos 4309m
        sBuf.put(35, (byte) 15);         // Race
        sBuf.put(36, (byte) 16);         // Track ID 16 = Brazil (Interlagos)

        PacketHeader sHeader = headerDecoder.decode(sessionPacket, sessionPacket.length);
        SessionTelemetryData sData = sessionDataDecoder.decodeSessionData(sHeader, sessionPacket, sessionPacket.length);

        assertEquals("Brazil (Interlagos)", sData.trackName());
        assertEquals("Race", sData.sessionTypeName());
        assertEquals(4309, sData.trackLengthMeters());
        assertEquals(38, sData.trackTemperatureCelsius());

        // 2. Test Lap Data Packet (1285 bytes)
        byte[] lapPacket = new byte[PacketType.LAP_DATA.getSizeFormat2025()];
        ByteBuffer lBuf = ByteBuffer.wrap(lapPacket).order(ByteOrder.LITTLE_ENDIAN);
        lBuf.putShort(0, (short) 2025);
        lBuf.put(6, (byte) PacketType.LAP_DATA.getId());
        lBuf.put(27, (byte) 0); // Player index 0

        int lapBase = PacketHeader.HEADER_SIZE;
        lBuf.putInt(lapBase, 71250);     // Last lap: 1:11.250 (71250 ms)
        lBuf.putInt(lapBase + 4, 34120); // Current lap: 34.120s
        lBuf.putShort(lapBase + 8, (short) 18400); // Sector 1: 18.400s
        lBuf.put(lapBase + 10, (byte) 0);
        lBuf.putFloat(lapBase + 20, 2150.5f); // Lap distance
        lBuf.put(lapBase + 32, (byte) 1);     // P1
        lBuf.put(lapBase + 33, (byte) 12);    // Lap 12

        PacketHeader lHeader = headerDecoder.decode(lapPacket, lapPacket.length);
        PlayerLapData lapData = lapDataDecoder.decodePlayerLapData(lHeader, lapPacket, lapPacket.length);

        assertEquals(71250L, lapData.lastLapTimeInMs());
        assertEquals(34120L, lapData.currentLapTimeInMs());
        assertEquals(18400, lapData.sector1TimeMs());
        assertEquals(1, lapData.carPosition());
        assertEquals(12, lapData.currentLapNum());
    }
}
