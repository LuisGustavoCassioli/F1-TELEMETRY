package com.raceengineer.dto.engineer;

public record EngineerEventDto(
        String id,
        String eventKey,
        EngineerEventCategory category,
        EngineerEventPriority priority,
        String message,
        String timestamp,
        int cooldownSeconds,
        String triggerCondition
) {
}
