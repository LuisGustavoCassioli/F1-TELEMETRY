package com.raceengineer.service.engineer;

import com.raceengineer.config.EngineerWebSocketHandler;
import com.raceengineer.dto.engineer.*;
import com.raceengineer.telemetry.packet.*;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Coordinates the Voice Engineer rule engine, manages bounded communication history,
 * stores runtime rule configuration, and broadcasts events asynchronously over WebSocket
 * without blocking the UDP receiver thread.
 */
@Service
public class EngineerEventService {

    private static final Logger log = LoggerFactory.getLogger(EngineerEventService.class);
    private static final int MAX_HISTORY_SIZE = 200;

    private final EngineerRuleEngine ruleEngine;
    private final EngineerWebSocketHandler webSocketHandler;

    private final AtomicReference<EngineerRuleConfigDto> configRef =
            new AtomicReference<>(EngineerRuleConfigDto.defaults());

    private final Deque<EngineerEventDto> eventHistory = new ConcurrentLinkedDeque<>();

    // Bounded single-thread executor so UDP ingestion is never blocked
    private final ExecutorService asyncEvaluator = new ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(256),
            r -> {
                Thread t = new Thread(r, "voice-engineer-evaluator");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.DiscardOldestPolicy()
    );

    public EngineerEventService(
            EngineerRuleEngine ruleEngine,
            EngineerWebSocketHandler webSocketHandler
    ) {
        this.ruleEngine = ruleEngine;
        this.webSocketHandler = webSocketHandler;
    }

    public void onSessionChanged(String sessionUid) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateSessionChange(sessionUid, configRef.get());
            publishEvents(events);
        });
    }

    public void onEventPacket(EventTelemetryData eventData) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateEventPacket(eventData, configRef.get());
            publishEvents(events);
        });
    }

    public void onSessionData(SessionTelemetryData sessionData) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateSessionData(sessionData, configRef.get());
            publishEvents(events);
        });
    }

    public void onLapData(PlayerLapData lapData) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateLapData(lapData, configRef.get());
            publishEvents(events);
        });
    }

    public void onCarTelemetry(PlayerCarTelemetry telemetry) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateCarTelemetry(telemetry, configRef.get());
            publishEvents(events);
        });
    }

    public void onCarDamage(PlayerCarDamage damage) {
        asyncEvaluator.execute(() -> {
            List<EngineerEventDto> events = ruleEngine.evaluateCarDamage(damage, configRef.get());
            publishEvents(events);
        });
    }

    public EngineerEventDto emitManualTestEvent() {
        EngineerEventDto testEvent = new EngineerEventDto(
                UUID.randomUUID().toString(),
                "system.radio_check",
                EngineerEventCategory.SESSION,
                EngineerEventPriority.HIGH,
                "Teste de rádio confirmado. Telemetria do engenheiro de pista operacional.",
                Instant.now().toString(),
                0,
                "Teste manual acionado pelo piloto"
        );
        publishEvents(List.of(testEvent));
        return testEvent;
    }

    public EngineerEventDto emitVoiceCommandResponse(VoiceCommandResultDto result) {
        EngineerEventDto event = new EngineerEventDto(
                UUID.randomUUID().toString(),
                "voice.command." + result.intent().toLowerCase(),
                EngineerEventCategory.SESSION,
                EngineerEventPriority.CRITICAL,
                result.spokenResponse(),
                result.timestamp(),
                0,
                "Comando do piloto: \"" + result.transcript() + "\""
        );
        publishEvents(List.of(event));
        return event;
    }

    private void publishEvents(List<EngineerEventDto> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        for (EngineerEventDto event : events) {
            eventHistory.addFirst(event);
            while (eventHistory.size() > MAX_HISTORY_SIZE) {
                eventHistory.pollLast();
            }
            log.info("Voice Engineer [{}][{}]: {}", event.priority(), event.category(), event.message());
            webSocketHandler.broadcastEvent(event);
        }
    }

    public EngineerRuleConfigDto getConfig() {
        return configRef.get();
    }

    public EngineerRuleConfigDto updateConfig(EngineerRuleConfigDto newConfig) {
        configRef.set(newConfig);
        log.info("Voice Engineer configuration updated: enabled={}, profile={}, fastLapQuiet={}, cooldown={}s",
                newConfig.enabled(), newConfig.communicationProfile(),
                newConfig.fastLapQuietMode(), newConfig.defaultCooldownSeconds());
        return newConfig;
    }

    public List<EngineerEventDto> getEventHistory() {
        return new ArrayList<>(eventHistory);
    }

    public void clearHistory() {
        eventHistory.clear();
    }

    public void resetState() {
        ruleEngine.reset();
    }

    @PreDestroy
    public void shutdown() {
        asyncEvaluator.shutdownNow();
    }
}
