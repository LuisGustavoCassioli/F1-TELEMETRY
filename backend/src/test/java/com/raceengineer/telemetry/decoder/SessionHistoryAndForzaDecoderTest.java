package com.raceengineer.telemetry.decoder;

import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PlayerSessionHistory;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SessionHistoryAndForzaDecoderTest {

    @Test
    void decodesOfficialF125SessionHistory1460BytesAndComputesTheoreticalBest() {
        byte[] packet = new byte[PlayerSessionHistory.EXPECTED_PACKET_SIZE_2025];
        ByteBuffer buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);

        int playerIdx = 3;
        int base = PacketHeader.HEADER_SIZE; // 29
        buf.put(base + 0, (byte) playerIdx); // carIdx
        buf.put(base + 1, (byte) 2); // numLaps
        buf.put(base + 2, (byte) 1); // numTyreStints
        buf.put(base + 3, (byte) 2); // bestLapTimeLapNum

        // Lap 1 (valid): S1 = 30.000s, S2 = 40.500s, S3 = 25.000s -> 95.500s
        int lap1 = base + 7; // 36
        buf.putInt(lap1 + 0, 95_500);
        buf.putShort(lap1 + 4, (short) 30_000);
        buf.put(lap1 + 6, (byte) 0);
        buf.putShort(lap1 + 7, (short) 40_500);
        buf.put(lap1 + 9, (byte) 0);
        buf.putShort(lap1 + 10, (short) 25_000);
        buf.put(lap1 + 12, (byte) 0);
        buf.put(lap1 + 13, (byte) 0x0F); // all valid

        // Lap 2 (valid): S1 = 30.400s, S2 = 39.800s, S3 = 24.900s -> 95.100s
        int lap2 = lap1 + PlayerSessionHistory.LAP_HISTORY_STRUCT_SIZE;
        buf.putInt(lap2 + 0, 95_100);
        buf.putShort(lap2 + 4, (short) 30_400);
        buf.put(lap2 + 6, (byte) 0);
        buf.putShort(lap2 + 7, (short) 39_800);
        buf.put(lap2 + 9, (byte) 0);
        buf.putShort(lap2 + 10, (short) 24_900);
        buf.put(lap2 + 12, (byte) 0);
        buf.put(lap2 + 13, (byte) 0x0F);

        // Stint 1: Soft (visual 16), current stint (endLap 255)
        int stint1 = 36 + (100 * 14); // 1436
        buf.put(stint1 + 0, (byte) 255);
        buf.put(stint1 + 1, (byte) 16);
        buf.put(stint1 + 2, (byte) 16);

        PacketHeader header = new PacketHeader(2025, 25, 1, 0, 1, 11, "1", 1L, 100f, 1L, 1L, playerIdx, 255);
        SessionHistoryDecoder decoder = new SessionHistoryDecoder();

        Optional<PlayerSessionHistory> decodedOpt = decoder.decodeIfPlayer(header, packet, packet.length);
        assertTrue(decodedOpt.isPresent());

        PlayerSessionHistory history = decodedOpt.get();
        assertEquals(2, history.laps().size());
        assertEquals(95_100L, history.bestLapTimeMs());
        assertEquals(30_000, history.bestSector1Ms());
        assertEquals(39_800, history.bestSector2Ms());
        assertEquals(24_900, history.bestSector3Ms());
        assertEquals(94_700L, history.theoreticalBestLapMs()); // 30000 + 39800 + 24900
        assertEquals(1, history.tyreStints().size());
        assertEquals("Macio", history.tyreStints().get(0).visualCompoundName());
    }

    @Test
    void decodesForzaHorizonCarDash324BytesAndConvertsUnits() {
        byte[] packet = new byte[ForzaTelemetryDecoder.FORZA_FH_DASH_SIZE];
        ByteBuffer buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);

        buf.putInt(0, 1); // isRaceOn = 1
        buf.putInt(4, 12345); // timestampMS
        buf.putFloat(8, 8000f); // maxRpm
        buf.putFloat(16, 6000f); // currentRpm -> 75%

        int dash = 244; // FH4/5 offset
        buf.putFloat(dash + 12, 50.0f); // 50 m/s -> 180 km/h
        buf.putFloat(dash + 24, 194f); // FL = 194F -> 90C
        buf.putFloat(dash + 28, 212f); // FR = 212F -> 100C
        buf.putFloat(dash + 32, 176f); // RL = 176F -> 80C
        buf.putFloat(dash + 36, 176f); // RR = 176F -> 80C
        buf.putFloat(dash + 44, 0.75f); // 75% fuel
        buf.putFloat(dash + 56, 82.5f); // lastLap = 82500ms
        buf.putShort(dash + 68, (short) 2); // lapNumber 0-based -> lap 3
        buf.put(dash + 70, (byte) 4); // P4
        buf.put(dash + 71, (byte) 255); // full throttle
        buf.put(dash + 72, (byte) 0); // no brake
        buf.put(dash + 75, (byte) 5); // 5th gear

        ForzaTelemetryDecoder decoder = new ForzaTelemetryDecoder();
        assertTrue(decoder.isForzaPacket(packet, packet.length));

        ForzaTelemetryDecoder.ForzaDecodedFrame frame = decoder.decode(packet, packet.length);
        assertEquals("Forza Horizon 4/5", frame.simulatorName());
        assertTrue(frame.raceOn());
        assertEquals(180, frame.telemetry().speedKmh());
        assertEquals(6000, frame.telemetry().engineRpm());
        assertEquals(75, frame.telemetry().revLightsPercent());
        assertEquals(5, frame.telemetry().gear());
        assertEquals(1.0f, frame.telemetry().throttle(), 0.01f);
        // Wheel order: [0]=RL, [1]=RR, [2]=FL, [3]=FR
        assertArrayEquals(new int[]{80, 80, 90, 100}, frame.telemetry().tyresInnerTemperatureCelsius());
        assertEquals(82_500L, frame.lapData().lastLapTimeInMs());
        assertEquals(3, frame.lapData().currentLapNum());
        assertEquals(4, frame.lapData().carPosition());
        assertEquals(75.0f, frame.carStatus().fuelInTankKg(), 0.1f);
    }
}
