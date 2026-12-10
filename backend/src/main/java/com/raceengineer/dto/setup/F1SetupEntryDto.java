package com.raceengineer.dto.setup;

/**
 * Curated offline F1 25 setup sheet entry loaded from classpath resources/setups_f125.json.
 */
public record F1SetupEntryDto(
        String id,
        int trackId,
        String trackName,
        String teamName,
        String sessionKind,
        String weatherKind,
        String inputDevice,
        String style,
        String source,
        String updatedDate,
        int frontWing,
        int rearWing,
        int onThrottleDiff,
        int offThrottleDiff,
        double frontCamber,
        double rearCamber,
        double frontToe,
        double rearToe,
        int frontSuspension,
        int rearSuspension,
        int frontAntiRollBar,
        int rearAntiRollBar,
        int frontRideHeight,
        int rearRideHeight,
        int brakePressure,
        int brakeBias,
        double frontTyrePsi,
        double rearTyrePsi,
        String notes
) {
}
