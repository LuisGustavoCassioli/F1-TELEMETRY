package com.raceengineer.dto;

import com.raceengineer.dto.engineer.RaceStrategyAnalysisDto;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PlayerCarDamage;
import com.raceengineer.telemetry.packet.PlayerCarSetup;
import com.raceengineer.telemetry.packet.PlayerCarStatus;
import com.raceengineer.telemetry.packet.PlayerCarTelemetry;
import com.raceengineer.telemetry.packet.PlayerLapData;
import com.raceengineer.telemetry.packet.PlayerParticipantInfo;
import com.raceengineer.telemetry.packet.PlayerSessionHistory;
import com.raceengineer.telemetry.packet.SessionTelemetryData;

import java.util.Map;

public record ReceiverStatusDto(
        boolean receiverListening,
        boolean gameConnected,
        String bindAddress,
        int port,
        int expectedFormat,
        int sendRateHz,
        long totalPacketsReceived,
        long validPacketsReceived,
        long invalidPacketsReceived,
        double packetsPerSecond,
        String lastPacketReceivedAt,
        String lastSenderAddress,
        PacketHeader lastHeader,
        Map<String, Long> packetCountsByType,
        SessionTelemetryData currentSession,
        PlayerCarTelemetry playerTelemetry,
        PlayerLapData playerLapData,
        Long bestLapTimeMs,
        Integer deltaToBestLapMs,
        PlayerCarStatus playerCarStatus,
        PlayerCarDamage playerCarDamage,
        PlayerCarSetup playerCarSetup,
        PlayerParticipantInfo playerParticipant,
        RaceStrategyAnalysisDto strategy,
        boolean formatSupported,
        String decodingStatus,
        PlayerSessionHistory playerSessionHistory,
        String activeSimulator
) {
}
