package com.raceengineer.service.engineer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.raceengineer.dto.ReceiverStatusDto;
import com.raceengineer.dto.engineer.RaceStrategyAnalysisDto;
import com.raceengineer.dto.engineer.VoiceCommandResultDto;
import com.raceengineer.dto.setup.SetupRecommendationDto;
import com.raceengineer.service.setup.SetupRecommendationService;
import com.raceengineer.telemetry.decoder.CarStatusDecoder;
import com.raceengineer.telemetry.packet.*;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VoiceCommandAndSetupTest {

    @Test
    void decodesOfficialF125CarStatusPacket1239Bytes() {
        byte[] packet = new byte[1239];
        ByteBuffer buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);
        int playerIdx = 2;
        int base = PacketHeader.HEADER_SIZE + (playerIdx * PlayerCarStatus.STRUCT_SIZE_2025);

        buf.put(base + 0, (byte) 1); // tractionControl
        buf.put(base + 1, (byte) 1); // ABS
        buf.put(base + 2, (byte) 1); // fuelMix
        buf.put(base + 3, (byte) 56); // frontBrakeBias
        buf.putFloat(base + 5, 18.5f); // fuelInTank
        buf.putFloat(base + 9, 110.0f); // fuelCapacity
        buf.putFloat(base + 13, 1.25f); // fuelRemainingLaps
        buf.put(base + 26, (byte) 17); // visualTyreCompound = Medium
        buf.put(base + 27, (byte) 8); // tyresAgeLaps
        buf.putFloat(base + 37, 2_400_000f); // ersStoreEnergy = 60%
        buf.put(base + 41, (byte) 3); // ersDeployMode = Overtake

        PacketHeader header = new PacketHeader(2025, 25, 1, 0, 1, 7, "1", 1L, 10f, 1L, 1L, playerIdx, 255);
        CarStatusDecoder decoder = new CarStatusDecoder();
        PlayerCarStatus status = decoder.decodePlayerCarStatus(header, packet, packet.length);

        assertEquals(56, status.frontBrakeBias());
        assertEquals(18.5f, status.fuelInTankKg(), 0.01f);
        assertEquals(1.25f, status.fuelRemainingLaps(), 0.01f);
        assertEquals("Médio", status.visualTyreCompoundName());
        assertEquals(8, status.tyresAgeLaps());
        assertEquals(60.0f, status.ersStorePercent(), 0.1f);
        assertEquals("Ultrapassagem", status.ersDeployModeName());
    }

    @Test
    void strategyServiceComputesFuelDeficitAndPitWindow() {
        RaceStrategyService service = new RaceStrategyService();
        SessionTelemetryData session = new SessionTelemetryData(0, "Clear", 35, 24, 20, 6003, 15, "Race", 20, "Baku", 0, false);
        PlayerLapData lap = new PlayerLapData(102_000, 50_000, 35_000, 41_000, 1200, 4500, 1000f, 50000f, 4, 15, 0, 1, false);
        PlayerCarStatus status = new PlayerCarStatus(0, false, 1, 55, false, 8.0f, 110f, -0.5f, false, 17, 17, "Médio", 14, 0, 3_600_000f, 90f, 1, "Médio");
        PlayerCarDamage damage = new PlayerCarDamage(
                new float[]{60f, 62f, 74f, 68f},
                new int[]{0, 0, 0, 0},
                new int[]{0, 0, 0, 0},
                20, 0, 0, 0, 0, 0,
                false, false, 10, 15, false, false
        );

        RaceStrategyAnalysisDto result = service.analyze(
                session, lap, status, damage,
                List.of(103_000L, 102_200L),
                List.of(1.8f, 1.9f),
                List.of(4.5f, 5.0f)
        );

        assertEquals(6, result.remainingRaceLaps());
        assertEquals(Boolean.FALSE, result.canFinishOnFuel());
        assertTrue(result.fuelRecommendation().contains("Déficit"));
        assertTrue(result.pitWindowRecommendation().contains("crítico"));
        assertTrue(result.damageImpact().contains("asa dianteira 20%"));
        assertTrue(result.paceTrend().contains("melhorando"));
    }

    @Test
    void voiceCommandInterpreterNeverFabricatesWhenDisconnected() {
        VoiceCommandInterpreterService interpreter = new VoiceCommandInterpreterService();
        ReceiverStatusDto disconnected = new ReceiverStatusDto(
                true, false, "0.0.0.0", 20777, 2025, 20,
                0, 0, 0, 0, null, null, null, Map.of(),
                null, null, null, null, null,
                null, null, null, null, null, true, "AGUARDANDO",
                null, null
        );

        VoiceCommandResultDto res = interpreter.interpret("Como está o combustível?", disconnected);
        assertEquals("NO_TELEMETRY", res.intent());
        assertFalse(res.telemetryAvailable());
        assertTrue(res.spokenResponse().contains("desconectada"));
    }

    @Test
    void setupServiceNeverSelectsTimeTrialForRaceWhenRaceExists() {
        SetupRecommendationService setupService = new SetupRecommendationService(new ObjectMapper());
        setupService.loadCatalog();

        SetupRecommendationDto rec = setupService.recommend(20, "Geral", "RACE", "DRY", "CONTROLLER", "STABLE");
        assertNotNull(rec.recommended());
        assertEquals(20, rec.recommended().trackId());
        assertEquals("RACE", rec.recommended().sessionKind());
        assertEquals("ALTA", rec.confidence());
    }
}
