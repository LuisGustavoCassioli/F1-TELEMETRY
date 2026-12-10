package com.raceengineer.service.engineer;

import com.raceengineer.dto.engineer.RaceStrategyAnalysisDto;
import com.raceengineer.telemetry.packet.PlayerCarDamage;
import com.raceengineer.telemetry.packet.PlayerCarStatus;
import com.raceengineer.telemetry.packet.PlayerLapData;
import com.raceengineer.telemetry.packet.SessionTelemetryData;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic, zero-AI race strategy engine for F1 25.
 * Computes fuel projections, tyre wear rates, pit window guidance, ERS strategy,
 * valid lap pace trends, and damage impact using only verified live telemetry.
 */
@Service
public class RaceStrategyService {

    public RaceStrategyAnalysisDto analyze(
            SessionTelemetryData session,
            PlayerLapData lap,
            PlayerCarStatus status,
            PlayerCarDamage damage,
            List<Long> recentValidLapsMs,
            List<Float> fuelBurnPerLapSamples,
            List<Float> tyreWearPerLapSamples
    ) {
        Integer remainingLaps = null;
        if (session != null && lap != null && session.totalLaps() > 0 && lap.currentLapNum() > 0) {
            remainingLaps = Math.max(0, session.totalLaps() - lap.currentLapNum() + 1);
        }

        // 1. Fuel analysis
        Float fuelKg = status != null ? status.fuelInTankKg() : null;
        Float burnPerLap = averagePositive(fuelBurnPerLapSamples);
        Float estFuelLaps = null;
        if (status != null) {
            if (burnPerLap != null && burnPerLap > 0.1f && fuelKg != null) {
                estFuelLaps = fuelKg / burnPerLap;
            } else if (status.fuelRemainingLaps() > 0f && remainingLaps != null) {
                estFuelLaps = remainingLaps + status.fuelRemainingLaps();
            }
        }

        Boolean canFinishOnFuel = null;
        String fuelRec;
        if (status == null) {
            fuelRec = "Aguardando pacote Car Status (ID 7) para análise de combustível.";
        } else if (remainingLaps != null && estFuelLaps != null) {
            float margin = estFuelLaps - remainingLaps;
            canFinishOnFuel = margin >= 0.0f;
            if (margin >= 0.8f) {
                fuelRec = String.format(Locale.US, "Combustível confortável (+%.1f voltas de sobra). Ritmo livre.", margin);
            } else if (margin >= 0.0f) {
                fuelRec = String.format(Locale.US, "Combustível no limite (+%.2f voltas). Mantenha consistência.", margin);
            } else {
                fuelRec = String.format(Locale.US, "Déficit de %.2f voltas! Faça lift and coast nas retas.", Math.abs(margin));
            }
        } else {
            fuelRec = String.format(Locale.US, "Tanque com %.2f kg (delta do jogo: %+.2f voltas).",
                    status.fuelInTankKg(), status.fuelRemainingLaps());
        }

        // 2. Tyre wear & pit window
        Float maxWear = null;
        if (damage != null && damage.tyresWearPercent() != null && damage.tyresWearPercent().length == 4) {
            float max = 0f;
            for (float w : damage.tyresWearPercent()) {
                if (w > max) max = w;
            }
            maxWear = max;
        }
        Float wearPerLap = averagePositive(tyreWearPerLapSamples);
        Integer lapsTo70 = null;
        if (maxWear != null && wearPerLap != null && wearPerLap > 0.2f) {
            lapsTo70 = maxWear >= 70f ? 0 : (int) Math.floor((70f - maxWear) / wearPerLap);
        }

        String pitRec;
        if (maxWear == null) {
            pitRec = "Aguardando pacote Car Damage (ID 10) para projeção de janela de box.";
        } else if (maxWear >= 72f) {
            pitRec = String.format(Locale.US, "Desgaste crítico (%.0f%%). Box recomendado imediatamente.", maxWear);
        } else if (maxWear >= 55f) {
            if (remainingLaps != null && lapsTo70 != null && lapsTo70 >= remainingLaps) {
                pitRec = String.format(Locale.US, "Desgaste em %.0f%%, mas dá para ir até o fim (%d voltas restantes).", maxWear, remainingLaps);
            } else if (lapsTo70 != null) {
                pitRec = String.format(Locale.US, "Janela de box se aproximando (~%d voltas até 70%% de desgaste).", Math.max(1, lapsTo70));
            } else {
                pitRec = String.format(Locale.US, "Desgaste moderado-alto (%.0f%%). Monitore aderência nas curvas lentas.", maxWear);
            }
        } else {
            pitRec = String.format(Locale.US, "Pneus saudáveis (máx. %.0f%%). Janela de box ainda fechada.", maxWear);
        }

        // 3. ERS recommendation
        String ersRec;
        if (status == null) {
            ersRec = "Aguardando dados de ERS (ID 7).";
        } else if (status.ersStorePercent() >= 85f) {
            ersRec = String.format(Locale.US, "Bateria alta (%.0f%%). Use Ultrapassagem na reta principal.", status.ersStorePercent());
        } else if (status.ersStorePercent() <= 18f) {
            ersRec = String.format(Locale.US, "Bateria baixa (%.0f%%). Recarregue em modo Médio ou Desligado.", status.ersStorePercent());
        } else {
            ersRec = String.format(Locale.US, "ERS equilibrado (%.0f%%, modo %s).", status.ersStorePercent(), status.ersDeployModeName());
        }

        // 4. Pace trend (only valid completed laps)
        List<Long> safeLaps = recentValidLapsMs != null ? new ArrayList<>(recentValidLapsMs) : List.of();
        String paceTrend;
        if (safeLaps.size() < 2) {
            paceTrend = "Complete ao menos 2 voltas válidas para análise de ritmo.";
        } else {
            long latest = safeLaps.get(safeLaps.size() - 1);
            long previous = safeLaps.get(safeLaps.size() - 2);
            double diffSec = (latest - previous) / 1000.0;
            if (Math.abs(diffSec) < 0.25) {
                paceTrend = String.format(Locale.US, "Ritmo muito consistente (variação de %+.2fs).", diffSec);
            } else if (diffSec < 0) {
                paceTrend = String.format(Locale.US, "Ritmo melhorando (%.2fs mais rápido que a volta anterior).", Math.abs(diffSec));
            } else {
                paceTrend = String.format(Locale.US, "Queda de ritmo (+%.2fs em relação à volta anterior).", diffSec);
            }
        }

        // 5. Damage impact
        String damageImpact = computeDamageImpact(damage);

        return new RaceStrategyAnalysisDto(
                fuelKg,
                burnPerLap,
                estFuelLaps,
                remainingLaps,
                canFinishOnFuel,
                fuelRec,
                maxWear,
                wearPerLap,
                lapsTo70,
                pitRec,
                paceTrend,
                damageImpact,
                ersRec,
                safeLaps
        );
    }

    private Float averagePositive(List<Float> samples) {
        if (samples == null || samples.isEmpty()) {
            return null;
        }
        float sum = 0f;
        int count = 0;
        for (Float s : samples) {
            if (s != null && s > 0f && !Float.isNaN(s) && !Float.isInfinite(s)) {
                sum += s;
                count++;
            }
        }
        return count > 0 ? sum / count : null;
    }

    private String computeDamageImpact(PlayerCarDamage d) {
        if (d == null) {
            return "Aguardando dados de danos (ID 10).";
        }
        if (d.engineBlown() || d.engineSeized()) {
            return "FALHA CRÍTICA DE MOTOR detectada!";
        }
        List<String> issues = new ArrayList<>();
        int maxFrontWing = Math.max(d.frontLeftWingDamagePercent(), d.frontRightWingDamagePercent());
        if (maxFrontWing >= 15) {
            issues.add("asa dianteira " + maxFrontWing + "%");
        }
        if (d.rearWingDamagePercent() >= 15) {
            issues.add("asa traseira " + d.rearWingDamagePercent() + "%");
        }
        if (d.floorDamagePercent() >= 15) {
            issues.add("assoalho " + d.floorDamagePercent() + "%");
        }
        if (d.diffuserDamagePercent() >= 15) {
            issues.add("difusor " + d.diffuserDamagePercent() + "%");
        }
        if (d.sidepodDamagePercent() >= 15) {
            issues.add("sidepod " + d.sidepodDamagePercent() + "%");
        }
        if (d.drsFault()) {
            issues.add("falha no DRS");
        }
        if (d.ersFault()) {
            issues.add("falha no ERS");
        }
        if (d.gearboxDamagePercent() >= 50) {
            issues.add("câmbio " + d.gearboxDamagePercent() + "%");
        }
        if (issues.isEmpty()) {
            return "Carro íntegro, sem danos aerodinâmicos ou mecânicos relevantes.";
        }
        return "Atenção: " + String.join(", ", issues) + ".";
    }
}
