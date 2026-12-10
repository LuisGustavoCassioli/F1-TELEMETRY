package com.raceengineer.dto.engineer;

import java.util.List;

/**
 * Deterministic race strategy & vehicle health analysis computed from live F1 25 telemetry.
 */
public record RaceStrategyAnalysisDto(
        Float fuelRemainingKg,
        Float fuelBurnPerLapKg,
        Float estimatedFuelLaps,
        Integer remainingRaceLaps,
        Boolean canFinishOnFuel,
        String fuelRecommendation,
        Float maxTyreWearPercent,
        Float wearPerLapPercent,
        Integer estimatedLapsTo70PercentWear,
        String pitWindowRecommendation,
        String paceTrend,
        String damageImpact,
        String ersRecommendation,
        List<Long> recentValidLapsMs
) {
}
