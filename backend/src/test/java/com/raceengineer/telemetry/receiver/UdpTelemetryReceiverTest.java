package com.raceengineer.telemetry.receiver;

import com.raceengineer.config.UdpReceiverProperties;
import com.raceengineer.dto.ReceiverStatusDto;
import com.raceengineer.service.TelemetryProcessingService;
import com.raceengineer.telemetry.packet.PacketType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "race-engineer.udp.auto-start=false",
        "spring.datasource.url=jdbc:sqlite:target/test_race_engineer.db"
})
class UdpTelemetryReceiverTest {

    @Autowired
    private UdpTelemetryReceiver udpReceiver;

    @Autowired
    private TelemetryProcessingService processingService;

    @Autowired
    private UdpReceiverProperties properties;

    private static final int TEST_UDP_PORT = 20799;

    @BeforeEach
    void setUp() {
        processingService.resetStatistics();
        udpReceiver.updateConfiguration("127.0.0.1", TEST_UDP_PORT, 2025, 60);
    }

    @AfterEach
    void tearDown() {
        udpReceiver.stopReceiver();
    }

    @Test
    @DisplayName("Should receive real UDP datagram over socket, decode F1 25 header and update status")
    void shouldReceiveAndDecodeUdpPacketOverSocket() throws Exception {
        assertTrue(udpReceiver.isRunning(), "UDP Receiver should be running on test port");

        // Build an official 1349-byte F1 25 Motion packet (ID 0)
        int motionSize = PacketType.MOTION.getSizeFormat2025();
        byte[] payload = new byte[motionSize];
        ByteBuffer buf = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN);

        buf.putShort(0, (short) 2025);                 // m_packetFormat
        buf.put(2, (byte) 25);                         // m_gameYear
        buf.put(3, (byte) 1);                          // m_gameMajorVersion
        buf.put(4, (byte) 5);                          // m_gameMinorVersion
        buf.put(5, (byte) 1);                          // m_packetVersion
        buf.put(6, (byte) PacketType.MOTION.getId());  // m_packetId = 0 (Motion)
        buf.putLong(7, 555666777888999L);              // m_sessionUID
        buf.putFloat(15, 12.5f);                       // m_sessionTime
        buf.putInt(19, 450);                           // m_frameIdentifier
        buf.putInt(23, 450);                           // m_overallFrameIdentifier
        buf.put(27, (byte) 0);                         // m_playerCarIndex
        buf.put(28, (byte) 255);                       // m_secondaryPlayerCarIndex

        try (DatagramSocket sender = new DatagramSocket()) {
            DatagramPacket datagram = new DatagramPacket(
                    payload,
                    payload.length,
                    InetAddress.getByName("127.0.0.1"),
                    TEST_UDP_PORT
            );
            sender.send(datagram);
        }

        // Wait up to 1.5s for async UDP listener thread to process the datagram
        long deadline = System.currentTimeMillis() + 1500;
        while (System.currentTimeMillis() < deadline && processingService.getCurrentStatus().validPacketsReceived() == 0) {
            Thread.sleep(25);
        }

        ReceiverStatusDto status = processingService.getCurrentStatus();
        assertTrue(status.receiverListening());
        assertTrue(status.gameConnected());
        assertEquals(1L, status.totalPacketsReceived());
        assertEquals(1L, status.validPacketsReceived());
        assertEquals(0L, status.invalidPacketsReceived());
        assertNotNull(status.lastHeader());
        assertEquals(2025, status.lastHeader().packetFormat());
        assertEquals(0, status.lastHeader().packetId());
        assertEquals("Motion", status.lastHeader().getPacketTypeName());
        assertEquals(1L, status.packetCountsByType().get("Motion"));
    }

    @Test
    @DisplayName("Should increment invalid packet counter when malformed UDP packet is received")
    void shouldHandleInvalidUdpPacketGracefully() throws Exception {
        byte[] malformed = new byte[]{0x01, 0x02, 0x03, 0x04}; // Only 4 bytes (< 29-byte header)

        try (DatagramSocket sender = new DatagramSocket()) {
            DatagramPacket datagram = new DatagramPacket(
                    malformed,
                    malformed.length,
                    InetAddress.getByName("127.0.0.1"),
                    TEST_UDP_PORT
            );
            sender.send(datagram);
        }

        long deadline = System.currentTimeMillis() + 1500;
        while (System.currentTimeMillis() < deadline && processingService.getCurrentStatus().invalidPacketsReceived() == 0) {
            Thread.sleep(25);
        }

        ReceiverStatusDto status = processingService.getCurrentStatus();
        assertEquals(1L, status.totalPacketsReceived());
        assertEquals(0L, status.validPacketsReceived());
        assertEquals(1L, status.invalidPacketsReceived());
    }
}
