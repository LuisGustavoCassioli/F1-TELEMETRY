package com.raceengineer.service;

import com.raceengineer.config.TelemetryWebSocketHandler;
import com.raceengineer.config.UdpReceiverProperties;
import com.raceengineer.dto.ReceiverStatusDto;
import com.raceengineer.dto.engineer.RaceStrategyAnalysisDto;
import com.raceengineer.entity.TelemetrySessionEntity;
import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.repository.TelemetrySessionRepository;
import com.raceengineer.service.engineer.EngineerEventService;
import com.raceengineer.service.engineer.RaceStrategyService;
import com.raceengineer.telemetry.decoder.CarDamageDecoder;
import com.raceengineer.telemetry.decoder.CarSetupDecoder;
import com.raceengineer.telemetry.decoder.CarStatusDecoder;
import com.raceengineer.telemetry.decoder.CarTelemetryDecoder;
import com.raceengineer.telemetry.decoder.EventDataDecoder;
import com.raceengineer.telemetry.decoder.ForzaTelemetryDecoder;
import com.raceengineer.telemetry.decoder.LapDataDecoder;
import com.raceengineer.telemetry.decoder.PacketHeaderDecoder;
import com.raceengineer.telemetry.decoder.ParticipantsDecoder;
import com.raceengineer.telemetry.decoder.SessionDataDecoder;
import com.raceengineer.telemetry.decoder.SessionHistoryDecoder;
import com.raceengineer.telemetry.packet.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class TelemetryProcessingService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryProcessingService.class);
    private static final int MAX_RECENT_SAMPLES = 8;

    private final PacketHeaderDecoder headerDecoder;
    private final CarTelemetryDecoder carTelemetryDecoder;
    private final LapDataDecoder lapDataDecoder;
    private final SessionDataDecoder sessionDataDecoder;
    private final CarDamageDecoder carDamageDecoder;
    private final CarStatusDecoder carStatusDecoder;
    private final CarSetupDecoder carSetupDecoder;
    private final ParticipantsDecoder participantsDecoder;
    private final SessionHistoryDecoder sessionHistoryDecoder;
    private final ForzaTelemetryDecoder forzaTelemetryDecoder;
    private final EventDataDecoder eventDataDecoder;
    private final EngineerEventService engineerEventService;
    private final RaceStrategyService raceStrategyService;
    private final TelemetrySessionRepository sessionRepository;
    private final TelemetryWebSocketHandler webSocketHandler;
    private final UdpReceiverProperties properties;

    private final AtomicBoolean receiverListening = new AtomicBoolean(false);
    private final AtomicLong totalPacketsReceived = new AtomicLong(0);
    private final AtomicLong validPacketsReceived = new AtomicLong(0);
    private final AtomicLong invalidPacketsReceived = new AtomicLong(0);
    private final AtomicLong packetsInCurrentSecond = new AtomicLong(0);
    private volatile double currentPacketsPerSecond = 0.0;

    private final Map<PacketType, AtomicLong> packetCountsByType = new EnumMap<>(PacketType.class);

    private final AtomicReference<Instant> lastPacketReceivedAt = new AtomicReference<>(null);
    private final AtomicReference<String> lastSenderAddress = new AtomicReference<>(null);
    private final AtomicReference<PacketHeader> lastHeader = new AtomicReference<>(null);
    private final AtomicReference<SessionTelemetryData> currentSession = new AtomicReference<>(null);
    private final AtomicReference<PlayerCarTelemetry> playerTelemetry = new AtomicReference<>(null);
    private final AtomicReference<PlayerLapData> playerLapData = new AtomicReference<>(null);
    private final AtomicReference<PlayerCarStatus> playerCarStatus = new AtomicReference<>(null);
    private final AtomicReference<PlayerCarDamage> playerCarDamage = new AtomicReference<>(null);
    private final AtomicReference<PlayerCarSetup> playerCarSetup = new AtomicReference<>(null);
    private final AtomicReference<PlayerParticipantInfo> playerParticipant = new AtomicReference<>(null);
    private final AtomicReference<PlayerSessionHistory> playerSessionHistory = new AtomicReference<>(null);
    private final AtomicReference<String> activeSimulator = new AtomicReference<>(null);
    private final AtomicReference<Long> bestLapTimeMs = new AtomicReference<>(null);
    private final AtomicReference<String> activeSessionUid = new AtomicReference<>(null);

    private final Object strategyLock = new Object();
    private final Deque<Long> recentValidLapsMs = new ArrayDeque<>();
    private final Deque<Float> fuelBurnPerLapSamples = new ArrayDeque<>();
    private final Deque<Float> tyreWearPerLapSamples = new ArrayDeque<>();
    private int lastRecordedLapNum = 0;
    private boolean lastLapWasInvalidOrPit = false;
    private Float fuelAtLapStartKg = null;
    private Float maxWearAtLapStart = null;

    private volatile long lastWebSocketBroadcastEpochMs = 0L;
    private volatile long lastDatabaseSyncEpochMs = 0L;

    public TelemetryProcessingService(
            PacketHeaderDecoder headerDecoder,
            CarTelemetryDecoder carTelemetryDecoder,
            LapDataDecoder lapDataDecoder,
            SessionDataDecoder sessionDataDecoder,
            CarDamageDecoder carDamageDecoder,
            CarStatusDecoder carStatusDecoder,
            CarSetupDecoder carSetupDecoder,
            ParticipantsDecoder participantsDecoder,
            SessionHistoryDecoder sessionHistoryDecoder,
            ForzaTelemetryDecoder forzaTelemetryDecoder,
            EventDataDecoder eventDataDecoder,
            EngineerEventService engineerEventService,
            RaceStrategyService raceStrategyService,
            TelemetrySessionRepository sessionRepository,
            TelemetryWebSocketHandler webSocketHandler,
            UdpReceiverProperties properties
    ) {
        this.headerDecoder = headerDecoder;
        this.carTelemetryDecoder = carTelemetryDecoder;
        this.lapDataDecoder = lapDataDecoder;
        this.sessionDataDecoder = sessionDataDecoder;
        this.carDamageDecoder = carDamageDecoder;
        this.carStatusDecoder = carStatusDecoder;
        this.carSetupDecoder = carSetupDecoder;
        this.participantsDecoder = participantsDecoder;
        this.sessionHistoryDecoder = sessionHistoryDecoder;
        this.forzaTelemetryDecoder = forzaTelemetryDecoder;
        this.eventDataDecoder = eventDataDecoder;
        this.engineerEventService = engineerEventService;
        this.raceStrategyService = raceStrategyService;
        this.sessionRepository = sessionRepository;
        this.webSocketHandler = webSocketHandler;
        this.properties = properties;

        for (PacketType type : PacketType.values()) {
            packetCountsByType.put(type, new AtomicLong(0));
        }
    }

    public void setReceiverListening(boolean listening) {
        this.receiverListening.set(listening);
    }

    public boolean isReceiverListening() {
        return receiverListening.get();
    }

    /**
     * Processes an incoming raw UDP packet received from F1 25 or Forza Motorsport / Horizon.
     */
    public PacketHeader processPacket(byte[] data, int length, String senderAddress) {
        totalPacketsReceived.incrementAndGet();
        packetsInCurrentSecond.incrementAndGet();

        try {
            // Auto-detect Forza Data Out UDP packets (232B Sled, 311B FM Dash, 324B FH4/5 Dash)
            if (forzaTelemetryDecoder.isForzaPacket(data, length)) {
                return processForzaPacket(data, length, senderAddress);
            }

            PacketHeader header = headerDecoder.decode(data, length);

            PacketType packetType = PacketType.fromId(header.packetId())
                    .orElseThrow(() -> new InvalidTelemetryPacketException("Unknown F1 25 packetId: " + header.packetId()));

            if (!packetType.isValidSize(header.packetFormat(), length)) {
                throw new InvalidTelemetryPacketException(
                        String.format("Invalid packet size for %s (Format %d): expected %d bytes, received %d bytes",
                                packetType.getDisplayName(), header.packetFormat(),
                                packetType.getExpectedSize(header.packetFormat()), length)
                );
            }

            validPacketsReceived.incrementAndGet();
            packetCountsByType.get(packetType).incrementAndGet();
            lastPacketReceivedAt.set(Instant.now());
            lastSenderAddress.set(senderAddress);
            lastHeader.set(header);
            activeSimulator.set("EA SPORTS F1 25");

            handleSessionSwitchIfNeeded(header);

            switch (packetType) {
                case SESSION -> {
                    SessionTelemetryData sessionData = sessionDataDecoder.decodeSessionData(header, data, length);
                    currentSession.set(sessionData);
                    engineerEventService.onSessionData(sessionData);
                }
                case CAR_TELEMETRY -> {
                    PlayerCarTelemetry carTelemetry = carTelemetryDecoder.decodePlayerTelemetry(header, data, length);
                    playerTelemetry.set(carTelemetry);
                    engineerEventService.onCarTelemetry(carTelemetry);
                }
                case LAP_DATA -> {
                    PlayerLapData lapData = lapDataDecoder.decodePlayerLapData(header, data, length);
                    playerLapData.set(lapData);
                    updateLapAndStrategySamples(lapData);
                    engineerEventService.onLapData(lapData);
                }
                case CAR_DAMAGE -> {
                    PlayerCarDamage carDamage = carDamageDecoder.decodePlayerCarDamage(header, data, length);
                    playerCarDamage.set(carDamage);
                    engineerEventService.onCarDamage(carDamage);
                }
                case CAR_STATUS -> {
                    PlayerCarStatus carStatus = carStatusDecoder.decodePlayerCarStatus(header, data, length);
                    playerCarStatus.set(carStatus);
                }
                case CAR_SETUPS -> {
                    PlayerCarSetup carSetup = carSetupDecoder.decodePlayerCarSetup(header, data, length);
                    playerCarSetup.set(carSetup);
                }
                case PARTICIPANTS -> {
                    PlayerParticipantInfo participant = participantsDecoder.decodePlayerParticipant(header, data, length);
                    playerParticipant.set(participant);
                }
                case SESSION_HISTORY -> {
                    sessionHistoryDecoder.decodeIfPlayer(header, data, length)
                            .ifPresent(playerSessionHistory::set);
                }
                case EVENT -> {
                    EventTelemetryData eventData = eventDataDecoder.decodeEventData(header, data, length);
                    engineerEventService.onEventPacket(eventData);
                }
                default -> {
                    // Motion, Tyre Sets, etc. are validated and counted.
                }
            }

            long now = System.currentTimeMillis();
            if (now - lastWebSocketBroadcastEpochMs >= 50) {
                lastWebSocketBroadcastEpochMs = now;
                webSocketHandler.broadcastStatus(getCurrentStatus());
            }

            if (now - lastDatabaseSyncEpochMs >= 3000) {
                lastDatabaseSyncEpochMs = now;
                persistActiveSessionMetadata(header);
            }

            return header;
        } catch (InvalidTelemetryPacketException ex) {
            invalidPacketsReceived.incrementAndGet();
            log.debug("Discarded invalid UDP packet from {}: {}", senderAddress, ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            invalidPacketsReceived.incrementAndGet();
            log.warn("Unexpected error decoding UDP packet from {}: {}", senderAddress, ex.getMessage());
            throw new InvalidTelemetryPacketException("Error decoding packet", ex);
        }
    }

    private PacketHeader processForzaPacket(byte[] data, int length, String senderAddress) {
        ForzaTelemetryDecoder.ForzaDecodedFrame frame = forzaTelemetryDecoder.decode(data, length);
        validPacketsReceived.incrementAndGet();
        packetCountsByType.get(PacketType.CAR_TELEMETRY).incrementAndGet();
        lastPacketReceivedAt.set(Instant.now());
        lastSenderAddress.set(senderAddress);
        activeSimulator.set(frame.simulatorName());

        currentSession.set(frame.session());
        playerTelemetry.set(frame.telemetry());
        playerLapData.set(frame.lapData());
        if (frame.carStatus() != null) {
            playerCarStatus.set(frame.carStatus());
        }
        if (frame.lapData().lastLapTimeInMs() > 0) {
            bestLapTimeMs.updateAndGet(cur ->
                    (cur == null || frame.lapData().lastLapTimeInMs() < cur) ? frame.lapData().lastLapTimeInMs() : cur
            );
        }

        if (frame.raceOn()) {
            engineerEventService.onCarTelemetry(frame.telemetry());
            engineerEventService.onLapData(frame.lapData());
        }

        long now = System.currentTimeMillis();
        if (now - lastWebSocketBroadcastEpochMs >= 50) {
            lastWebSocketBroadcastEpochMs = now;
            webSocketHandler.broadcastStatus(getCurrentStatus());
        }

        PacketHeader syntheticHeader = new PacketHeader(
                length, 0, 1, 0, 1, PacketType.CAR_TELEMETRY.getId(),
                "forza", 0L, frame.timestampMs() / 1000f, frame.timestampMs(), frame.timestampMs(), 0, 255
        );
        lastHeader.set(syntheticHeader);
        return syntheticHeader;
    }

    private void handleSessionSwitchIfNeeded(PacketHeader header) {
        String incomingUid = header.sessionUidUnsigned();
        if (incomingUid == null || "0".equals(incomingUid)) {
            return;
        }
        String currentUid = activeSessionUid.get();
        if (!incomingUid.equals(currentUid)) {
            activeSessionUid.set(incomingUid);
            bestLapTimeMs.set(null);
            playerSessionHistory.set(null);
            resetStrategySamples();
            engineerEventService.onSessionChanged(incomingUid);
            persistActiveSessionMetadata(header);
        }
    }

    private void resetStrategySamples() {
        synchronized (strategyLock) {
            recentValidLapsMs.clear();
            fuelBurnPerLapSamples.clear();
            tyreWearPerLapSamples.clear();
            lastRecordedLapNum = 0;
            lastLapWasInvalidOrPit = false;
            fuelAtLapStartKg = null;
            maxWearAtLapStart = null;
        }
    }

    private void updateLapAndStrategySamples(PlayerLapData lapData) {
        synchronized (strategyLock) {
            if (lapData.currentLapInvalid() || lapData.pitStatus() > 0) {
                lastLapWasInvalidOrPit = true;
            }

            int currentLap = lapData.currentLapNum();
            if (currentLap > 0 && lastRecordedLapNum == 0) {
                lastRecordedLapNum = currentLap;
                captureLapStartSnapshots();
                return;
            }

            if (currentLap > lastRecordedLapNum && lastRecordedLapNum > 0) {
                long completedLapMs = lapData.lastLapTimeInMs();
                if (!lastLapWasInvalidOrPit && completedLapMs > 20_000L && completedLapMs < 300_000L) {
                    bestLapTimeMs.updateAndGet(currentBest ->
                            (currentBest == null || completedLapMs < currentBest) ? completedLapMs : currentBest
                    );
                    recentValidLapsMs.addLast(completedLapMs);
                    while (recentValidLapsMs.size() > MAX_RECENT_SAMPLES) {
                        recentValidLapsMs.pollFirst();
                    }
                }

                if (!lastLapWasInvalidOrPit) {
                    PlayerCarStatus cs = playerCarStatus.get();
                    if (cs != null && fuelAtLapStartKg != null) {
                        float deltaFuel = fuelAtLapStartKg - cs.fuelInTankKg();
                        if (deltaFuel > 0.2f && deltaFuel < 6.0f) {
                            fuelBurnPerLapSamples.addLast(deltaFuel);
                            while (fuelBurnPerLapSamples.size() > MAX_RECENT_SAMPLES) {
                                fuelBurnPerLapSamples.pollFirst();
                            }
                        }
                    }

                    Float currentMaxWear = currentMaxTyreWear();
                    if (currentMaxWear != null && maxWearAtLapStart != null) {
                        float deltaWear = currentMaxWear - maxWearAtLapStart;
                        if (deltaWear > 0.2f && deltaWear < 25.0f) {
                            tyreWearPerLapSamples.addLast(deltaWear);
                            while (tyreWearPerLapSamples.size() > MAX_RECENT_SAMPLES) {
                                tyreWearPerLapSamples.pollFirst();
                            }
                        }
                    }
                }

                lastRecordedLapNum = currentLap;
                lastLapWasInvalidOrPit = lapData.currentLapInvalid() || lapData.pitStatus() > 0;
                captureLapStartSnapshots();
            } else if (currentLap < lastRecordedLapNum) {
                lastRecordedLapNum = currentLap;
                lastLapWasInvalidOrPit = lapData.currentLapInvalid() || lapData.pitStatus() > 0;
                captureLapStartSnapshots();
            }
        }
    }

    private void captureLapStartSnapshots() {
        PlayerCarStatus cs = playerCarStatus.get();
        fuelAtLapStartKg = cs != null ? cs.fuelInTankKg() : null;
        maxWearAtLapStart = currentMaxTyreWear();
    }

    private Float currentMaxTyreWear() {
        PlayerCarDamage dmg = playerCarDamage.get();
        if (dmg == null || dmg.tyresWearPercent() == null || dmg.tyresWearPercent().length < 4) {
            return null;
        }
        float max = 0f;
        for (float w : dmg.tyresWearPercent()) {
            if (w > max) max = w;
        }
        return max;
    }

    private void persistActiveSessionMetadata(PacketHeader header) {
        String uid = header.sessionUidUnsigned();
        if (uid == null || "0".equals(uid) || "forza".equals(uid)) {
            return;
        }
        try {
            TelemetrySessionEntity entity = sessionRepository.findBySessionUid(uid)
                    .orElseGet(() -> new TelemetrySessionEntity(
                            uid,
                            header.packetFormat(),
                            header.gameYear(),
                            header.getGameVersionFormatted()
                    ));
            entity.setPacketFormat(header.packetFormat());
            entity.setGameYear(header.gameYear());
            entity.setGameVersion(header.getGameVersionFormatted());
            entity.setLastPacketAt(Instant.now());
            entity.setTotalPacketsReceived(validPacketsReceived.get());

            SessionTelemetryData sessionData = currentSession.get();
            if (sessionData != null) {
                entity.setTrackName(sessionData.trackName());
                entity.setSessionTypeName(sessionData.sessionTypeName());
                entity.setWeatherName(sessionData.weatherName());
            }

            Long bestLap = bestLapTimeMs.get();
            if (bestLap != null && bestLap > 0) {
                entity.setBestLapTimeMs(bestLap);
            }

            sessionRepository.save(entity);
        } catch (Exception e) {
            log.warn("Could not persist telemetry session metadata to SQLite: {}", e.getMessage());
        }
    }

    @Scheduled(fixedRate = 1000)
    public void updateThroughputAndBroadcast() {
        long count = packetsInCurrentSecond.getAndSet(0);
        currentPacketsPerSecond = count;
        webSocketHandler.broadcastStatus(getCurrentStatus());
    }

    public ReceiverStatusDto getCurrentStatus() {
        Instant lastPacket = lastPacketReceivedAt.get();
        boolean connected = lastPacket != null &&
                (Instant.now().toEpochMilli() - lastPacket.toEpochMilli()) <= properties.getConnectionTimeoutMs();

        Map<String, Long> countsMap = new LinkedHashMap<>();
        for (PacketType type : PacketType.values()) {
            countsMap.put(type.getDisplayName(), packetCountsByType.get(type).get());
        }

        SessionTelemetryData session = currentSession.get();
        PlayerLapData lap = playerLapData.get();
        PlayerCarStatus carStatus = playerCarStatus.get();
        PlayerCarDamage carDamage = playerCarDamage.get();
        Long bestLap = bestLapTimeMs.get();
        Integer deltaToBest = null;
        if (lap != null && bestLap != null && lap.lastLapTimeInMs() > 0 && bestLap > 0) {
            deltaToBest = (int) (lap.lastLapTimeInMs() - bestLap);
        }

        List<Long> validLapsCopy;
        List<Float> fuelSamplesCopy;
        List<Float> wearSamplesCopy;
        synchronized (strategyLock) {
            validLapsCopy = new ArrayList<>(recentValidLapsMs);
            fuelSamplesCopy = new ArrayList<>(fuelBurnPerLapSamples);
            wearSamplesCopy = new ArrayList<>(tyreWearPerLapSamples);
        }

        RaceStrategyAnalysisDto strategy = raceStrategyService.analyze(
                session, lap, carStatus, carDamage, validLapsCopy, fuelSamplesCopy, wearSamplesCopy
        );

        PacketHeader header = lastHeader.get();
        String sim = activeSimulator.get();
        boolean isForza = sim != null && sim.startsWith("Forza");
        boolean formatSupported = header == null || isForza || header.packetFormat() == 2025 || header.packetFormat() == 2026;
        String decodingStatus;
        if (!receiverListening.get()) {
            decodingStatus = "RECEPTOR PARADO";
        } else if (!connected) {
            decodingStatus = "AGUARDANDO PACOTES UDP (F1 25 / FORZA) NA PORTA " + properties.getPort();
        } else if (isForza) {
            decodingStatus = "DECODIFICAÇÃO ATIVA (" + sim.toUpperCase() + " DATA OUT)";
        } else if (!formatSupported) {
            decodingStatus = "FORMATO NÃO SUPORTADO (" + header.packetFormat() + ") — USE FORMAT 2025";
        } else {
            decodingStatus = "DECODIFICAÇÃO ATIVA (F1 25 FORMAT " + header.packetFormat() + ")";
        }

        return new ReceiverStatusDto(
                receiverListening.get(),
                connected,
                properties.getBindAddress(),
                properties.getPort(),
                properties.getExpectedFormat(),
                properties.getSendRateHz(),
                totalPacketsReceived.get(),
                validPacketsReceived.get(),
                invalidPacketsReceived.get(),
                currentPacketsPerSecond,
                lastPacket != null ? lastPacket.toString() : null,
                lastSenderAddress.get(),
                header,
                countsMap,
                session,
                playerTelemetry.get(),
                lap,
                bestLap,
                deltaToBest,
                carStatus,
                carDamage,
                playerCarSetup.get(),
                playerParticipant.get(),
                strategy,
                formatSupported,
                decodingStatus,
                playerSessionHistory.get(),
                sim
        );
    }

    public void resetStatistics() {
        totalPacketsReceived.set(0);
        validPacketsReceived.set(0);
        invalidPacketsReceived.set(0);
        packetsInCurrentSecond.set(0);
        currentPacketsPerSecond = 0.0;
        lastPacketReceivedAt.set(null);
        lastSenderAddress.set(null);
        lastHeader.set(null);
        currentSession.set(null);
        playerTelemetry.set(null);
        playerLapData.set(null);
        playerCarStatus.set(null);
        playerCarDamage.set(null);
        playerCarSetup.set(null);
        playerParticipant.set(null);
        playerSessionHistory.set(null);
        activeSimulator.set(null);
        bestLapTimeMs.set(null);
        resetStrategySamples();
        for (AtomicLong counter : packetCountsByType.values()) {
            counter.set(0);
        }
        engineerEventService.resetState();
        webSocketHandler.broadcastStatus(getCurrentStatus());
    }

    public List<TelemetrySessionEntity> getSavedSessions() {
        return sessionRepository.findAllByOrderByLastPacketAtDesc();
    }
}
