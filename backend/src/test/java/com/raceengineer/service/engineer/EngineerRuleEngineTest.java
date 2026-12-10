package com.raceengineer.service.engineer;

import com.raceengineer.dto.engineer.*;
import com.raceengineer.telemetry.packet.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated unit tests for Voice Engineer 2.0 reproducing real Baku 13-lap session issues
 * using explicit test fixtures (state-based thermal alerting, 19.7s delta filtering,
 * RACE_MODE profile, session end/reset, and removal of driving narration).
 */
class EngineerRuleEngineTest {

    private MutableTestClock testClock;
    private EngineerRuleEngine ruleEngine;
    private EngineerRuleConfigDto fullConfig;
    private EngineerRuleConfigDto raceModeConfig;

    static class MutableTestClock extends Clock {
        private Instant current;

        MutableTestClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @BeforeEach
    void setUp() {
        testClock = new MutableTestClock(Instant.parse("2026-11-19T18:00:00Z"));
        ruleEngine = new EngineerRuleEngine(testClock);

        Map<EngineerEventCategory, Boolean> allCategories = new EnumMap<>(EngineerEventCategory.class);
        for (EngineerEventCategory c : EngineerEventCategory.values()) {
            allCategories.put(c, true);
        }

        raceModeConfig = EngineerRuleConfigDto.defaults();
        fullConfig = new EngineerRuleConfigDto(
                true, EngineerCommunicationProfile.FULL, true, 20,
                108, 65, 15, 70, 135, 1050, 15, 320, 80, 500, allCategories
        );
    }

    private PlayerCarTelemetry makeTelemetry(
            int speed, float throttle, float steer, float brake,
            int engineTemp, int[] brakeTemps, int[] surfTemps, int[] innerTemps
    ) {
        return new PlayerCarTelemetry(
                speed, throttle, steer, brake, 0, 7, 11500, false, 75, 0,
                brakeTemps, surfTemps, innerTemps, engineTemp,
                new float[]{21f, 21f, 23f, 23f}, new int[]{0, 0, 0, 0}, 7
        );
    }

    @Test
    @DisplayName("Should handle null telemetry safely without emitting events")
    void shouldHandleAbsenceOfTelemetry() {
        assertTrue(ruleEngine.evaluateCarTelemetry(null, fullConfig).isEmpty());
        assertTrue(ruleEngine.evaluateLapData(null, fullConfig).isEmpty());
        assertTrue(ruleEngine.evaluateSessionData(null, fullConfig).isEmpty());
        assertTrue(ruleEngine.evaluateCarDamage(null, fullConfig).isEmpty());
        assertTrue(ruleEngine.evaluateEventPacket(null, fullConfig).isEmpty());
        assertTrue(ruleEngine.evaluateSessionChange(null, fullConfig).isEmpty());
    }

    @Test
    @DisplayName("Baku Replay: should NOT narrate normal heavy braking, full throttle, or 340 km/h straight speed")
    void shouldNotNarrateNormalDrivingInputs() {
        int[] normalBrakes = {600, 600, 650, 650};
        int[] normalTyres = {92, 92, 94, 94};

        // 340 km/h full throttle down Baku main straight
        PlayerCarTelemetry mainStraight = makeTelemetry(340, 1.0f, 0.0f, 0.0f, 127, normalBrakes, normalTyres, normalTyres);
        assertTrue(ruleEngine.evaluateCarTelemetry(mainStraight, fullConfig).isEmpty());

        // Heavy braking into Turn 1
        PlayerCarTelemetry heavyBrake = makeTelemetry(290, 0.0f, 0.0f, 1.0f, 127, new int[]{850, 850, 960, 974}, normalTyres, normalTyres);
        assertTrue(ruleEngine.evaluateCarTelemetry(heavyBrake, fullConfig).isEmpty());

        // Exit acceleration
        PlayerCarTelemetry exitAccel = makeTelemetry(140, 1.0f, 0.05f, 0.0f, 127, normalBrakes, normalTyres, normalTyres);
        assertTrue(ruleEngine.evaluateCarTelemetry(exitAccel, fullConfig).isEmpty());
    }

    @Test
    @DisplayName("Baku Replay: Engine at 127°C is normal; stateful alert fires once at 136°C, escalates at 142°C, normalizes at 126°C")
    void shouldUseStatefulControlForEngineTemperature() {
        int[] brakes = {550, 550, 600, 600};
        int[] tyres = {92, 92, 94, 94};

        // 127°C observed in Baku is within normal race load (threshold 135°C) -> 0 alerts
        assertTrue(ruleEngine.evaluateCarTelemetry(makeTelemetry(310, 1f, 0f, 0f, 127, brakes, tyres, tyres), fullConfig).isEmpty());

        // Crosses threshold (136°C) -> 1 initial HIGH alert
        List<EngineerEventDto> initial = ruleEngine.evaluateCarTelemetry(makeTelemetry(310, 1f, 0f, 0f, 136, brakes, tyres, tyres), fullConfig);
        assertEquals(1, initial.size());
        assertEquals("engine.high_temp", initial.get(0).eventKey());
        assertEquals(EngineerEventPriority.HIGH, initial.get(0).priority());

        // Remains at 137°C even 60 seconds later (past cooldown) -> MUST NOT REPEAT!
        testClock.advanceSeconds(60);
        assertTrue(ruleEngine.evaluateCarTelemetry(makeTelemetry(310, 1f, 0f, 0f, 137, brakes, tyres, tyres), fullConfig).isEmpty());

        // Significant escalation (+6°C -> 142°C) -> CRITICAL escalation alert
        testClock.advanceSeconds(30);
        List<EngineerEventDto> escalated = ruleEngine.evaluateCarTelemetry(makeTelemetry(310, 1f, 0f, 0f, 142, brakes, tyres, tyres), fullConfig);
        assertEquals(1, escalated.size());
        assertEquals("engine.high_temp_escalation", escalated.get(0).eventKey());
        assertEquals(EngineerEventPriority.CRITICAL, escalated.get(0).priority());

        // Drops slightly to 132°C (within hysteresis band 128..135) -> stays alerted, no spam
        testClock.advanceSeconds(30);
        assertTrue(ruleEngine.evaluateCarTelemetry(makeTelemetry(280, 0.8f, 0f, 0f, 132, brakes, tyres, tyres), fullConfig).isEmpty());

        // Recovers safely below 128°C (126°C) -> normalization message
        testClock.advanceSeconds(30);
        List<EngineerEventDto> normalized = ruleEngine.evaluateCarTelemetry(makeTelemetry(280, 0.8f, 0f, 0f, 126, brakes, tyres, tyres), fullConfig);
        assertEquals(1, normalized.size());
        assertEquals("engine.temp_normalized", normalized.get(0).eventKey());
    }

    @Test
    @DisplayName("Baku Replay: Brakes at 900-974°C do not trigger false alerts; 1060°C triggers once and recovers below 900°C")
    void shouldHandleBrakeTemperaturesStatefully() {
        int[] tyres = {92, 92, 94, 94};

        // 974°C peak in Baku Turn 1 braking is normal for carbon brakes (< 1050°C)
        assertTrue(ruleEngine.evaluateCarTelemetry(
                makeTelemetry(210, 0f, 0f, 0.9f, 125, new int[]{880, 890, 974, 965}, tyres, tyres), fullConfig
        ).isEmpty());

        // Genuine overheating at 1060°C on Front Left (index 2)
        List<EngineerEventDto> alert = ruleEngine.evaluateCarTelemetry(
                makeTelemetry(200, 0f, 0f, 0.9f, 125, new int[]{880, 890, 1060, 965}, tyres, tyres), fullConfig
        );
        assertEquals(1, alert.size());
        assertEquals("engine.brake_high_temp.2", alert.get(0).eventKey());

        // Staying at 1070°C even 40s later must NOT repeat
        testClock.advanceSeconds(40);
        assertTrue(ruleEngine.evaluateCarTelemetry(
                makeTelemetry(200, 0f, 0f, 0.9f, 125, new int[]{880, 890, 1070, 965}, tyres, tyres), fullConfig
        ).isEmpty());

        // Cooling down to 850°C (< 1050 - 150) emits normalization
        testClock.advanceSeconds(30);
        List<EngineerEventDto> norm = ruleEngine.evaluateCarTelemetry(
                makeTelemetry(280, 1f, 0f, 0f, 125, new int[]{600, 600, 850, 700}, tyres, tyres), fullConfig
        );
        assertEquals(1, norm.size());
        assertEquals("engine.brake_normalized.2", norm.get(0).eventKey());
    }

    @Test
    @DisplayName("Baku Replay: Front tyres 42-70°C during Lap 1 / warmup or surface drop do not trigger false alerts; uses carcass temp")
    void shouldUseCarcassTempAndSkipColdAlertsOnOpeningLap() {
        int[] brakes = {550, 550, 600, 600};

        // Lap 1 (opening lap) with front tyres at 42-68°C -> 0 cold tyre alerts
        PlayerLapData lap1 = new PlayerLapData(0, 20000, 0, 0, 0, 0, 800f, 800f, 5, 1, 0, 1, false);
        ruleEngine.evaluateLapData(lap1, fullConfig);
        assertTrue(ruleEngine.evaluateCarTelemetry(
                makeTelemetry(240, 1f, 0f, 0f, 122, brakes, new int[]{75, 75, 42, 45}, new int[]{78, 78, 58, 60}), fullConfig
        ).isEmpty());

        // Lap 2, flying lap (> 600m): surface briefly cools to 62°C on Baku straight, but carcass is still 86°C -> 0 alerts
        PlayerLapData lap2 = new PlayerLapData(105000, 25000, 0, 0, 0, 0, 1200f, 7200f, 5, 2, 0, 1, false);
        ruleEngine.evaluateLapData(lap2, fullConfig);
        assertTrue(ruleEngine.evaluateCarTelemetry(
                makeTelemetry(320, 1f, 0f, 0f, 125, brakes, new int[]{84, 84, 62, 63}, new int[]{88, 88, 86, 86}), fullConfig
        ).isEmpty());

        // Lap 2, carcass genuinely overheats to 110°C on Front Left (index 2) -> 1 alert, no repeat
        List<EngineerEventDto> hot = ruleEngine.evaluateCarTelemetry(
                makeTelemetry(260, 1f, 0f, 0f, 125, brakes, new int[]{96, 96, 112, 98}, new int[]{98, 98, 110, 99}), fullConfig
        );
        assertTrue(hot.stream().anyMatch(e -> e.eventKey().equals("tyres.high_temp.2")));

        testClock.advanceSeconds(40);
        assertTrue(ruleEngine.evaluateCarTelemetry(
                makeTelemetry(260, 1f, 0f, 0f, 125, brakes, new int[]{96, 96, 111, 98}, new int[]{98, 98, 111, 99}), fullConfig
        ).isEmpty());
    }

    @Test
    @DisplayName("Baku Replay: Should prevent 19.7s bogus sector/lap deltas caused by pit laps, invalid laps, or session switches")
    void shouldPreventInvalidOrPitLapDeltasOf19Seconds() {
        // Lap 1 (opening lap) -> skipped for reference
        ruleEngine.evaluateLapData(new PlayerLapData(0, 40000, 0, 0, 0, 0, 2000f, 2000f, 5, 1, 0, 1, false), fullConfig);

        // Lap 2 starts (clean flying lap)
        ruleEngine.evaluateLapData(new PlayerLapData(110000, 1000, 0, 0, 0, 0, 100f, 6100f, 5, 2, 0, 1, false), fullConfig);
        // Lap 2 S1 = 36.500s (sets reference), S2 = 41.200s (sets reference)
        ruleEngine.evaluateLapData(new PlayerLapData(110000, 37000, 36500, 0, 0, 0, 2200f, 8200f, 5, 2, 0, 2, false), fullConfig);
        ruleEngine.evaluateLapData(new PlayerLapData(110000, 78000, 36500, 41200, 0, 0, 4500f, 10500f, 5, 2, 0, 3, false), fullConfig);

        // Lap 3 starts: Lap 2 completed cleanly in 103.500s -> sets sessionBestLapTimeMs
        List<EngineerEventDto> lap2Done = ruleEngine.evaluateLapData(
                new PlayerLapData(103500, 500, 0, 0, 0, 0, 50f, 12050f, 5, 3, 0, 1, false), fullConfig
        );
        assertTrue(lap2Done.stream().anyMatch(e -> e.eventKey().equals("laps.lap_completed")));

        // Lap 3: Car enters pit lane (pitStatus = 1) -> adds ~19.7 seconds!
        testClock.advanceSeconds(60);
        ruleEngine.evaluateLapData(new PlayerLapData(103500, 95000, 36600, 41300, 0, 0, 5800f, 17800f, 5, 3, 1, 3, false), fullConfig);

        // Lap 4 starts: Lap 3 finished in 123.200s (+19.7s pit lap) -> MUST NOT announce a 19.7s pace loss!
        testClock.advanceSeconds(30);
        List<EngineerEventDto> pitLapDone = ruleEngine.evaluateLapData(
                new PlayerLapData(123200, 500, 0, 0, 0, 0, 50f, 18050f, 8, 4, 0, 1, false), fullConfig
        );
        assertTrue(pitLapDone.stream().noneMatch(e -> e.eventKey().equals("laps.time_loss")));

        // Lap 4: Car runs a clean lap and improves Sector 2 by 0.3s (40.900s vs 41.200s)
        testClock.advanceSeconds(40);
        List<EngineerEventDto> s2Improved = ruleEngine.evaluateLapData(
                new PlayerLapData(123200, 77500, 36550, 40900, 0, 0, 4500f, 22500f, 8, 4, 0, 3, false), fullConfig
        );
        assertEquals(1, s2Improved.size());
        assertEquals("laps.sector2_best", s2Improved.get(0).eventKey());
        assertTrue(s2Improved.get(0).message().contains("3 décimos"));

        // Lap 4 becomes invalid before finish -> crossing line into Lap 5 must NOT record personal best or time loss
        ruleEngine.evaluateLapData(new PlayerLapData(123200, 95000, 36550, 40900, 0, 0, 5500f, 23500f, 8, 4, 0, 3, true), fullConfig);
        testClock.advanceSeconds(15);
        List<EngineerEventDto> invalidLapDone = ruleEngine.evaluateLapData(
                new PlayerLapData(101000, 500, 0, 0, 0, 0, 50f, 24050f, 8, 5, 0, 1, false), fullConfig
        );
        assertTrue(invalidLapDone.isEmpty());
    }

    @Test
    @DisplayName("RACE_MODE profile silences LOW priority, suppresses MEDIUM during cornering, keeps SAFETY/CRITICAL")
    void shouldEnforceRaceModeProfile() {
        // Simulate intense cornering (steer = 0.45)
        int[] normalBrakes = {600, 600, 650, 650};
        int[] normalTyres = {92, 92, 94, 94};
        ruleEngine.evaluateCarTelemetry(makeTelemetry(180, 0.5f, 0.45f, 0.0f, 125, normalBrakes, normalTyres, normalTyres), raceModeConfig);

        // Clean lap completion (MEDIUM) during cornering should be suppressed in RACE_MODE
        ruleEngine.evaluateLapData(new PlayerLapData(0, 40000, 0, 0, 0, 0, 2000f, 2000f, 1, 1, 0, 1, false), raceModeConfig);
        ruleEngine.evaluateLapData(new PlayerLapData(105000, 1000, 0, 0, 0, 0, 100f, 6100f, 1, 2, 0, 1, false), raceModeConfig);
        List<EngineerEventDto> lapInCorner = ruleEngine.evaluateLapData(
                new PlayerLapData(103000, 500, 0, 0, 0, 0, 50f, 12050f, 1, 3, 0, 1, false), raceModeConfig
        );
        assertTrue(lapInCorner.isEmpty());

        // Safety Car (CRITICAL) MUST still fire immediately even during cornering in RACE_MODE
        List<EngineerEventDto> sc = ruleEngine.evaluateEventPacket(new EventTelemetryData("SCAR", 1, 0), raceModeConfig);
        assertEquals(1, sc.size());
        assertEquals(EngineerEventPriority.CRITICAL, sc.get(0).priority());
    }

    @Test
    @DisplayName("Should emit session.ended on SEND and reset state cleanly on new session UID")
    void shouldHandleSessionEndAndResetOnNewSession() {
        List<EngineerEventDto> start = ruleEngine.evaluateSessionChange("10001", fullConfig);
        assertEquals(1, start.size());
        assertEquals("session.started", start.get(0).eventKey());

        testClock.advanceSeconds(20);
        List<EngineerEventDto> end = ruleEngine.evaluateEventPacket(new EventTelemetryData("SEND", 0, 0), fullConfig);
        assertEquals(1, end.size());
        assertEquals("session.ended", end.get(0).eventKey());

        // Switching to a new session resets all state and emits session.started again
        testClock.advanceSeconds(20);
        List<EngineerEventDto> nextSession = ruleEngine.evaluateSessionChange("20002", fullConfig);
        assertEquals(1, nextSession.size());
        assertEquals("session.started", nextSession.get(0).eventKey());
    }
}
