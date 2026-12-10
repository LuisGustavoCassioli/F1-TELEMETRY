package com.raceengineer.dto.engineer;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.EnumMap;
import java.util.Map;

/**
 * Configurable deterministic thresholds and behavior for the Voice Engineer rule engine.
 * No universal tyre/engine thresholds are hardcoded without user visibility or override.
 */
public record EngineerRuleConfigDto(
        boolean enabled,

        @NotNull
        EngineerCommunicationProfile communicationProfile,

        boolean fastLapQuietMode,

        @Min(2) @Max(120)
        int defaultCooldownSeconds,

        @Min(70) @Max(140)
        int tyreHighTempCelsius,

        @Min(30) @Max(95)
        int tyreLowTempCelsius,

        @Min(5) @Max(40)
        int tyreTempDeltaCelsius,

        @Min(20) @Max(95)
        int tyreHighWearPercent,

        @Min(90) @Max(160)
        int engineHighTempCelsius,

        @Min(500) @Max(1300)
        int brakeHighTempCelsius,

        @Min(5) @Max(80)
        int damageThresholdPercent,

        @Min(150) @Max(360)
        int speedThresholdKmh,

        @Min(20) @Max(150)
        int speedDropVariationKmh,

        @Min(100) @Max(5000)
        int lapDeltaSignificantMs,

        @NotNull
        Map<EngineerEventCategory, Boolean> enabledCategories
) {
    /**
     * Technically justified default limits for EA SPORTS F1 25:
     * - Engine: 135°C (normal operating range under race load is 115-130°C; 127°C at Baku is normal).
     * - Brakes: 1050°C (carbon-carbon brakes normally spike 900-1000°C in heavy braking zones like Baku T1/T3).
     * - Tyres (carcass/inner): High 108°C, Low 65°C (after warmup), Delta 15°C.
     */
    public static EngineerRuleConfigDto defaults() {
        Map<EngineerEventCategory, Boolean> categories = new EnumMap<>(EngineerEventCategory.class);
        for (EngineerEventCategory category : EngineerEventCategory.values()) {
            categories.put(category, true);
        }
        return new EngineerRuleConfigDto(
                true,
                EngineerCommunicationProfile.RACE_MODE,
                true,
                20,
                108,
                65,
                15,
                70,
                135,
                1050,
                15,
                320,
                80,
                500,
                categories
        );
    }
}
