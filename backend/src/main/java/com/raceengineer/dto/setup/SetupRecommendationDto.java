package com.raceengineer.dto.setup;

import java.util.List;

/**
 * Deterministic setup recommendation response including rationale, confidence, and alternatives.
 */
public record SetupRecommendationDto(
        F1SetupEntryDto recommended,
        String confidence,
        String rationale,
        List<String> missingFields,
        List<F1SetupEntryDto> alternatives
) {
}
