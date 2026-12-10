package com.raceengineer.service.engineer;

import com.raceengineer.dto.ReceiverStatusDto;
import com.raceengineer.dto.engineer.RaceStrategyAnalysisDto;
import com.raceengineer.dto.engineer.VoiceCommandResultDto;
import com.raceengineer.telemetry.packet.*;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;

/**
 * Deterministic pt-BR voice command interpreter (zero AI, zero external APIs).
 * Mirrors the Android APK's VoiceCommandInterpreter with 14 intents and strict
 * protection against fabricating telemetry when the game is disconnected.
 */
@Service
public class VoiceCommandInterpreterService {

    public VoiceCommandResultDto interpret(String rawTranscript, ReceiverStatusDto status) {
        String transcript = rawTranscript == null ? "" : rawTranscript.trim();
        String norm = normalize(transcript);
        String now = Instant.now().toString();

        if (norm.isEmpty()) {
            return new VoiceCommandResultDto(
                    transcript,
                    "EMPTY",
                    "Não ouvi o comando. Tente perguntar sobre pneus, combustível, ERS, freios, danos ou estratégia.",
                    status != null && status.gameConnected(),
                    now
            );
        }

        boolean connected = status != null && status.gameConnected();
        if (!connected) {
            return new VoiceCommandResultDto(
                    transcript,
                    "NO_TELEMETRY",
                    "Telemetria desconectada do F1 25. Conecte o Xbox na porta UDP 20777 para consultar dados ao vivo.",
                    false,
                    now
            );
        }

        // Order matters: more specific intents first
        if (containsAny(norm, "desgaste", "vida util", "gasto", "borracha")) {
            return buildResult(transcript, "TYRE_WEAR", handleTyreWear(status), now);
        }
        if (containsAny(norm, "temperatura", "quente", "frio", "superaquec") && containsAny(norm, "pneu", "pneus", "carcaca")) {
            return buildResult(transcript, "TYRE_TEMP", handleTyreTemp(status), now);
        }
        if (containsAny(norm, "combustivel", "gasolina", "tanque", "chego ate o fim", "chega ate o fim", "lift")) {
            return buildResult(transcript, "FUEL", handleFuel(status), now);
        }
        if (containsAny(norm, "ers", "bateria", "energia", "deploy", "ultrapassagem")) {
            return buildResult(transcript, "ERS", handleErs(status), now);
        }
        if (containsAny(norm, "freio", "freios", "balanco de freio", "bias")) {
            return buildResult(transcript, "BRAKES", handleBrakes(status), now);
        }
        if (containsAny(norm, "motor", "unidade de potencia", "temperatura do motor")) {
            return buildResult(transcript, "ENGINE", handleEngine(status), now);
        }
        if (containsAny(norm, "dano", "danos", "asa", "assoalho", "quebrado", "batida", "integridade")) {
            return buildResult(transcript, "DAMAGE", handleDamage(status), now);
        }
        if (containsAny(norm, "box", "pit", "parada", "estrategia", "janela")) {
            return buildResult(transcript, "PIT_STRATEGY", handlePitStrategy(status), now);
        }
        if (containsAny(norm, "clima", "chuva", "tempo", "pista", "asfalto")) {
            return buildResult(transcript, "WEATHER", handleWeather(status), now);
        }
        if (containsAny(norm, "posicao", "diferenca", "frente", "lider", "gap")) {
            return buildResult(transcript, "POSITION_GAPS", handlePositionGaps(status), now);
        }
        if (containsAny(norm, "ritmo", "delta", "volta", "melhor volta", "perdi", "ganhei")) {
            return buildResult(transcript, "PACE_DELTA", handlePaceDelta(status), now);
        }
        if (containsAny(norm, "setup", "acerto", "pressao")) {
            return buildResult(transcript, "SETUP_QUERY", handleSetup(status), now);
        }
        if (containsAny(norm, "pneu", "pneus")) {
            return buildResult(transcript, "TYRE_STATUS", handleTyreCombined(status), now);
        }
        if (containsAny(norm, "resumo", "status", "como esta o carro", "relatorio", "situacao", "carro")) {
            return buildResult(transcript, "CAR_SUMMARY", handleSummary(status), now);
        }

        return buildResult(
                transcript,
                "UNKNOWN",
                "Comando não reconhecido. Pergunte sobre pneus, desgaste, combustível, ERS, freios, motor, danos, clima, posição, ritmo ou estratégia.",
                now
        );
    }

    private VoiceCommandResultDto buildResult(String transcript, String intent, String response, String now) {
        return new VoiceCommandResultDto(transcript, intent, response, true, now);
    }

    private String handleTyreTemp(ReceiverStatusDto s) {
        PlayerCarTelemetry t = s.playerTelemetry();
        if (t == null || t.tyresInnerTemperatureCelsius() == null || t.tyresInnerTemperatureCelsius().length < 4) {
            return "Temperatura interna dos pneus indisponível no momento.";
        }
        int[] inner = t.tyresInnerTemperatureCelsius(); // [0]=RL, [1]=RR, [2]=FL, [3]=FR
        return String.format(Locale.US,
                "Carcaça dos pneus: dianteiros %d e %d graus, traseiros %d e %d graus.",
                inner[2], inner[3], inner[0], inner[1]);
    }

    private String handleTyreWear(ReceiverStatusDto s) {
        PlayerCarDamage d = s.playerCarDamage();
        if (d == null || d.tyresWearPercent() == null || d.tyresWearPercent().length < 4) {
            return "Desgaste dos pneus indisponível. Aguardando pacote de danos.";
        }
        float[] w = d.tyresWearPercent(); // [0]=RL, [1]=RR, [2]=FL, [3]=FR
        String comp = s.playerCarStatus() != null ? s.playerCarStatus().visualTyreCompoundName() : "atual";
        int age = s.playerCarStatus() != null ? s.playerCarStatus().tyresAgeLaps() : 0;
        return String.format(Locale.US,
                "Composto %s com %d voltas. Desgaste dianteiro %.0f e %.0f por cento, traseiro %.0f e %.0f por cento.",
                comp, age, w[2], w[3], w[0], w[1]);
    }

    private String handleTyreCombined(ReceiverStatusDto s) {
        String temp = handleTyreTemp(s);
        String wear = handleTyreWear(s);
        return wear + " " + temp;
    }

    private String handleFuel(ReceiverStatusDto s) {
        PlayerCarStatus cs = s.playerCarStatus();
        if (cs == null) {
            return "Dados de combustível indisponíveis. Aguardando pacote Car Status.";
        }
        RaceStrategyAnalysisDto strat = s.strategy();
        if (strat != null && strat.fuelRecommendation() != null) {
            return String.format(Locale.US, "Combustível em %.1f quilos. %s", cs.fuelInTankKg(), strat.fuelRecommendation());
        }
        return String.format(Locale.US, "Tanque com %.1f quilos, margem de %+.2f voltas.", cs.fuelInTankKg(), cs.fuelRemainingLaps());
    }

    private String handleErs(ReceiverStatusDto s) {
        PlayerCarStatus cs = s.playerCarStatus();
        if (cs == null) {
            return "Dados de ERS indisponíveis no momento.";
        }
        return String.format(Locale.US, "Bateria do ERS em %.0f por cento, modo %s.",
                cs.ersStorePercent(), cs.ersDeployModeName());
    }

    private String handleBrakes(ReceiverStatusDto s) {
        PlayerCarTelemetry t = s.playerTelemetry();
        if (t == null || t.brakesTemperatureCelsius() == null || t.brakesTemperatureCelsius().length < 4) {
            return "Temperatura dos freios indisponível no momento.";
        }
        int[] b = t.brakesTemperatureCelsius();
        int maxBrake = Math.max(Math.max(b[0], b[1]), Math.max(b[2], b[3]));
        String biasStr = s.playerCarStatus() != null
                ? String.format(" Balanço dianteiro em %d por cento.", s.playerCarStatus().frontBrakeBias())
                : "";
        return String.format(Locale.US, "Freio mais quente a %d graus (dianteiros %d e %d).%s",
                maxBrake, b[2], b[3], biasStr);
    }

    private String handleEngine(ReceiverStatusDto s) {
        PlayerCarTelemetry t = s.playerTelemetry();
        if (t == null) {
            return "Temperatura do motor indisponível no momento.";
        }
        String dmg = s.playerCarDamage() != null
                ? String.format(" Desgaste do motor em %d por cento.", s.playerCarDamage().engineDamagePercent())
                : "";
        return String.format(Locale.US, "Motor a %d graus Celsius.%s", t.engineTemperatureCelsius(), dmg);
    }

    private String handleDamage(ReceiverStatusDto s) {
        RaceStrategyAnalysisDto strat = s.strategy();
        if (strat != null && strat.damageImpact() != null) {
            return strat.damageImpact();
        }
        return "Dados de danos indisponíveis no momento.";
    }

    private String handlePitStrategy(ReceiverStatusDto s) {
        RaceStrategyAnalysisDto strat = s.strategy();
        if (strat == null) {
            return "Análise de estratégia ainda sem dados suficientes.";
        }
        return strat.pitWindowRecommendation() + " " + strat.fuelRecommendation();
    }

    private String handleWeather(ReceiverStatusDto s) {
        SessionTelemetryData ses = s.currentSession();
        if (ses == null) {
            return "Dados de clima e pista indisponíveis.";
        }
        return String.format(Locale.US, "Pista %s em %s, asfalto a %d graus e ar a %d graus.",
                ses.trackName(), ses.weatherName(), ses.trackTemperatureCelsius(), ses.airTemperatureCelsius());
    }

    private String handlePositionGaps(ReceiverStatusDto s) {
        PlayerLapData lap = s.playerLapData();
        if (lap == null) {
            return "Dados de posição e diferenças indisponíveis.";
        }
        String front = lap.deltaToCarInFrontMs() > 0
                ? String.format(Locale.US, "%.1f segundos para o carro da frente", lap.deltaToCarInFrontMs() / 1000.0)
                : "sem referência do carro à frente";
        String leader = lap.deltaToRaceLeaderMs() > 0
                ? String.format(Locale.US, " e %.1f segundos para o líder", lap.deltaToRaceLeaderMs() / 1000.0)
                : "";
        return String.format(Locale.US, "Você está em P%d na volta %d, %s%s.",
                lap.carPosition(), lap.currentLapNum(), front, leader);
    }

    private String handlePaceDelta(ReceiverStatusDto s) {
        PlayerLapData lap = s.playerLapData();
        if (lap == null) {
            return "Dados de ritmo indisponíveis.";
        }
        String best = s.bestLapTimeMs() != null && s.bestLapTimeMs() > 0
                ? "Melhor volta válida em " + formatLapMs(s.bestLapTimeMs()) + "."
                : "Ainda sem melhor volta válida registrada.";
        String trend = s.strategy() != null ? " " + s.strategy().paceTrend() : "";
        return best + trend;
    }

    private String handleSetup(ReceiverStatusDto s) {
        PlayerCarSetup setup = s.playerCarSetup();
        if (setup == null) {
            return "Setup ao vivo ainda não recebido do jogo. Consulte a aba Setup de Carro para recomendações.";
        }
        return String.format(Locale.US,
                "Setup atual: asas %d dianteira e %d traseira, diferencial %d por cento acelerando, pressão de freio %d por cento e balanço %d por cento.",
                setup.frontWing(), setup.rearWing(), setup.onThrottleDiff(), setup.brakePressure(), setup.brakeBias());
    }

    private String handleSummary(ReceiverStatusDto s) {
        StringBuilder sb = new StringBuilder();
        if (s.playerLapData() != null) {
            sb.append(String.format("P%d, volta %d. ", s.playerLapData().carPosition(), s.playerLapData().currentLapNum()));
        }
        if (s.playerCarStatus() != null) {
            sb.append(String.format(Locale.US, "Combustível %.1f kg, ERS %.0f%%. ",
                    s.playerCarStatus().fuelInTankKg(), s.playerCarStatus().ersStorePercent()));
        }
        if (s.strategy() != null) {
            if (s.strategy().maxTyreWearPercent() != null) {
                sb.append(String.format(Locale.US, "Desgaste máximo de pneus %.0f%%. ", s.strategy().maxTyreWearPercent()));
            }
            sb.append(s.strategy().damageImpact());
        }
        return sb.isEmpty() ? "Telemetria conectada, aguardando pacotes completos do carro." : sb.toString().trim();
    }

    private String formatLapMs(long ms) {
        long minutes = ms / 60000;
        long seconds = (ms % 60000) / 1000;
        long millis = ms % 1000;
        return String.format("%d minuto%s e %d vírgula %03d segundos",
                minutes, minutes == 1 ? "" : "s", seconds, millis);
    }

    private String normalize(String input) {
        String n = Normalizer.normalize(input.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").trim();
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }
}
