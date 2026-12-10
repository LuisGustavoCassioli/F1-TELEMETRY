package com.raceengineer.dto.engineer;

/**
 * Result of a deterministic pilot voice command processed by VoiceCommandInterpreterService.
 */
public record VoiceCommandResultDto(
        String transcript,
        String intent,
        String spokenResponse,
        boolean telemetryAvailable,
        String timestamp
) {
}
