package com.raceengineer.controller;

import com.raceengineer.dto.engineer.EngineerEventDto;
import com.raceengineer.dto.engineer.EngineerRuleConfigDto;
import com.raceengineer.dto.engineer.VoiceCommandResultDto;
import com.raceengineer.service.TelemetryProcessingService;
import com.raceengineer.service.engineer.EngineerEventService;
import com.raceengineer.service.engineer.VoiceCommandInterpreterService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/engineer")
public class EngineerController {

    private final EngineerEventService engineerEventService;
    private final VoiceCommandInterpreterService voiceCommandInterpreter;
    private final TelemetryProcessingService telemetryProcessingService;

    public EngineerController(
            EngineerEventService engineerEventService,
            VoiceCommandInterpreterService voiceCommandInterpreter,
            TelemetryProcessingService telemetryProcessingService
    ) {
        this.engineerEventService = engineerEventService;
        this.voiceCommandInterpreter = voiceCommandInterpreter;
        this.telemetryProcessingService = telemetryProcessingService;
    }

    @GetMapping("/config")
    public ResponseEntity<EngineerRuleConfigDto> getConfig() {
        return ResponseEntity.ok(engineerEventService.getConfig());
    }

    @PutMapping("/config")
    public ResponseEntity<EngineerRuleConfigDto> updateConfig(@Valid @RequestBody EngineerRuleConfigDto request) {
        return ResponseEntity.ok(engineerEventService.updateConfig(request));
    }

    @GetMapping("/events")
    public ResponseEntity<List<EngineerEventDto>> getEvents() {
        return ResponseEntity.ok(engineerEventService.getEventHistory());
    }

    @DeleteMapping("/events")
    public ResponseEntity<Void> clearEvents() {
        engineerEventService.clearHistory();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test-event")
    public ResponseEntity<EngineerEventDto> triggerTestEvent() {
        return ResponseEntity.ok(engineerEventService.emitManualTestEvent());
    }

    @PostMapping("/command")
    public ResponseEntity<VoiceCommandResultDto> processVoiceCommand(@RequestBody Map<String, String> payload) {
        String transcript = payload != null ? payload.getOrDefault("transcript", "") : "";
        VoiceCommandResultDto result = voiceCommandInterpreter.interpret(
                transcript,
                telemetryProcessingService.getCurrentStatus()
        );
        engineerEventService.emitVoiceCommandResponse(result);
        return ResponseEntity.ok(result);
    }
}
