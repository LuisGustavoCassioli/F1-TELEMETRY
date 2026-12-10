package com.raceengineer.telemetry.receiver;

import com.raceengineer.config.UdpReceiverProperties;
import com.raceengineer.entity.UdpConfigurationEntity;
import com.raceengineer.repository.UdpConfigurationRepository;
import com.raceengineer.service.TelemetryProcessingService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Configurable UDP DatagramSocket Receiver for EA SPORTS F1 25 telemetry streams.
 * Listens on the configured local IP and UDP port (default 20777) for packets transmitted by Xbox Series S / PC.
 */
@Component
public class UdpTelemetryReceiver {

    private static final Logger log = LoggerFactory.getLogger(UdpTelemetryReceiver.class);

    private final UdpReceiverProperties properties;
    private final TelemetryProcessingService processingService;
    private final UdpConfigurationRepository configRepository;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile DatagramSocket socket;
    private ExecutorService listenerExecutor;

    public UdpTelemetryReceiver(
            UdpReceiverProperties properties,
            TelemetryProcessingService processingService,
            UdpConfigurationRepository configRepository
    ) {
        this.properties = properties;
        this.processingService = processingService;
        this.configRepository = configRepository;
    }

    @PostConstruct
    public void init() {
        configRepository.findTopByOrderByIdDesc().ifPresentOrElse(saved -> {
            properties.setBindAddress(saved.getBindAddress());
            properties.setPort(saved.getPort());
            properties.setExpectedFormat(saved.getExpectedFormat());
            properties.setSendRateHz(saved.getSendRateHz());
            log.info("Loaded persisted UDP configuration from SQLite: {}:{} (Format {})",
                    saved.getBindAddress(), saved.getPort(), saved.getExpectedFormat());
        }, () -> {
            UdpConfigurationEntity initial = new UdpConfigurationEntity(
                    properties.getBindAddress(),
                    properties.getPort(),
                    properties.getExpectedFormat(),
                    properties.getSendRateHz()
            );
            configRepository.save(initial);
        });

        if (properties.isAutoStart()) {
            startReceiver();
        }
    }

    public synchronized void startReceiver() {
        if (running.get()) {
            log.info("UDP Telemetry Receiver is already running on {}:{}", properties.getBindAddress(), properties.getPort());
            return;
        }

        try {
            InetAddress bindInet = "0.0.0.0".equals(properties.getBindAddress())
                    ? new InetSocketAddress(properties.getPort()).getAddress()
                    : InetAddress.getByName(properties.getBindAddress());

            socket = new DatagramSocket(null);
            socket.setReuseAddress(true);
            socket.setReceiveBufferSize(256 * 1024);
            socket.bind(new InetSocketAddress(bindInet, properties.getPort()));

            running.set(true);
            processingService.setReceiverListening(true);

            listenerExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "f1-25-udp-receiver");
                t.setDaemon(true);
                return t;
            });
            listenerExecutor.submit(this::receiveLoop);

            log.info("F1 25 UDP Telemetry Receiver started on {}:{} (Expected Format: {}, Send Rate: {}Hz)",
                    properties.getBindAddress(), properties.getPort(),
                    properties.getExpectedFormat(), properties.getSendRateHz());
        } catch (IOException e) {
            running.set(false);
            processingService.setReceiverListening(false);
            log.error("Failed to bind UDP Telemetry Receiver on {}:{} - {}",
                    properties.getBindAddress(), properties.getPort(), e.getMessage());
            throw new IllegalStateException("Could not bind UDP port " + properties.getPort() + ": " + e.getMessage(), e);
        }
    }

    private void receiveLoop() {
        byte[] buffer = new byte[properties.getMaxPacketSize()];
        while (running.get() && socket != null && !socket.isClosed()) {
            try {
                DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
                socket.receive(datagram);

                int length = datagram.getLength();
                byte[] packetCopy = new byte[length];
                System.arraycopy(datagram.getData(), datagram.getOffset(), packetCopy, 0, length);

                String senderAddress = datagram.getAddress() != null
                        ? datagram.getAddress().getHostAddress() + ":" + datagram.getPort()
                        : "unknown";

                try {
                    processingService.processPacket(packetCopy, length, senderAddress);
                } catch (Exception ignored) {
                    // Invalid packets are already counted and logged by TelemetryProcessingService
                }
            } catch (SocketException se) {
                if (running.get()) {
                    log.warn("UDP socket closed or interrupted: {}", se.getMessage());
                }
                break;
            } catch (IOException ioe) {
                if (running.get()) {
                    log.error("I/O error while receiving UDP packet: {}", ioe.getMessage());
                }
            }
        }
        processingService.setReceiverListening(false);
    }

    public synchronized void stopReceiver() {
        running.set(false);
        processingService.setReceiverListening(false);
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        if (listenerExecutor != null) {
            listenerExecutor.shutdownNow();
        }
        log.info("F1 25 UDP Telemetry Receiver stopped.");
    }

    public synchronized void updateConfiguration(String bindAddress, int port, int expectedFormat, int sendRateHz) {
        boolean wasRunning = running.get();
        if (wasRunning) {
            stopReceiver();
        }

        properties.setBindAddress(bindAddress);
        properties.setPort(port);
        properties.setExpectedFormat(expectedFormat);
        properties.setSendRateHz(sendRateHz);

        UdpConfigurationEntity entity = configRepository.findTopByOrderByIdDesc()
                .orElseGet(UdpConfigurationEntity::new);
        entity.setBindAddress(bindAddress);
        entity.setPort(port);
        entity.setExpectedFormat(expectedFormat);
        entity.setSendRateHz(sendRateHz);
        entity.setUpdatedAt(Instant.now());
        configRepository.save(entity);

        startReceiver();
    }

    public boolean isRunning() {
        return running.get();
    }

    public List<String> getDetectedLocalIpv4Addresses() {
        List<String> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (NetworkInterface ni : Collections.list(interfaces)) {
                    if (!ni.isUp() || ni.isLoopback()) {
                        continue;
                    }
                    for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                        if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                            addresses.add(addr.getHostAddress());
                        }
                    }
                }
            }
        } catch (SocketException e) {
            log.warn("Could not enumerate local network interfaces: {}", e.getMessage());
        }
        if (addresses.isEmpty()) {
            addresses.add("127.0.0.1");
        }
        return addresses;
    }

    @PreDestroy
    public void shutdown() {
        stopReceiver();
    }
}
