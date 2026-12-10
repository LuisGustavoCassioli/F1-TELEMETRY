package com.raceengineer.controller;

import com.raceengineer.config.UdpReceiverProperties;
import com.raceengineer.dto.ReceiverStatusDto;
import com.raceengineer.dto.UdpConfigDto;
import com.raceengineer.entity.TelemetrySessionEntity;
import com.raceengineer.service.TelemetryProcessingService;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.receiver.UdpTelemetryReceiver;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/telemetry")
public class TelemetryController {

    private final TelemetryProcessingService processingService;
    private final UdpTelemetryReceiver udpReceiver;
    private final UdpReceiverProperties properties;

    public TelemetryController(
            TelemetryProcessingService processingService,
            UdpTelemetryReceiver udpReceiver,
            UdpReceiverProperties properties
    ) {
        this.processingService = processingService;
        this.udpReceiver = udpReceiver;
        this.properties = properties;
    }

    @GetMapping("/status")
    public ResponseEntity<ReceiverStatusDto> getStatus() {
        return ResponseEntity.ok(processingService.getCurrentStatus());
    }

    @GetMapping("/config")
    public ResponseEntity<UdpConfigDto> getConfig() {
        return ResponseEntity.ok(new UdpConfigDto(
                properties.getBindAddress(),
                properties.getPort(),
                properties.getExpectedFormat(),
                properties.getSendRateHz(),
                udpReceiver.getDetectedLocalIpv4Addresses()
        ));
    }

    @PutMapping("/config")
    public ResponseEntity<UdpConfigDto> updateConfig(@Valid @RequestBody UdpConfigDto request) {
        udpReceiver.updateConfiguration(
                request.bindAddress(),
                request.port(),
                request.expectedFormat(),
                request.sendRateHz()
        );
        return ResponseEntity.ok(new UdpConfigDto(
                properties.getBindAddress(),
                properties.getPort(),
                properties.getExpectedFormat(),
                properties.getSendRateHz(),
                udpReceiver.getDetectedLocalIpv4Addresses()
        ));
    }

    @PostMapping("/receiver/start")
    public ResponseEntity<ReceiverStatusDto> startReceiver() {
        udpReceiver.startReceiver();
        return ResponseEntity.ok(processingService.getCurrentStatus());
    }

    @PostMapping("/receiver/stop")
    public ResponseEntity<ReceiverStatusDto> stopReceiver() {
        udpReceiver.stopReceiver();
        return ResponseEntity.ok(processingService.getCurrentStatus());
    }

    @PostMapping("/receiver/reset-stats")
    public ResponseEntity<ReceiverStatusDto> resetStatistics() {
        processingService.resetStatistics();
        return ResponseEntity.ok(processingService.getCurrentStatus());
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<TelemetrySessionEntity>> getSessions() {
        return ResponseEntity.ok(processingService.getSavedSessions());
    }

    @GetMapping("/packet-specs")
    public ResponseEntity<List<Map<String, Object>>> getOfficialPacketSpecifications() {
        List<Map<String, Object>> specs = Arrays.stream(PacketType.values()).map(type -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", type.getId());
            item.put("name", type.getDisplayName());
            item.put("description", type.getDescription());
            item.put("sizeFormat2025", type.getSizeFormat2025());
            item.put("sizeFormat2026", type.getSizeFormat2026());
            return item;
        }).toList();
        return ResponseEntity.ok(specs);
    }
}
