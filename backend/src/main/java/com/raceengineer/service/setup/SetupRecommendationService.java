package com.raceengineer.service.setup;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.raceengineer.dto.setup.F1SetupEntryDto;
import com.raceengineer.dto.setup.SetupRecommendationDto;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic, 100% offline F1 25 setup recommendation engine backed by curated JSON baselines.
 * Mirrors the Android APK's SetupRecommendationEngine:
 * - Never selects TIME_TRIAL setup for RACE when a RACE baseline exists for the track.
 * - Prioritizes weather (DRY/WET), input device (CONTROLLER/WHEEL/BOTH), and driving style.
 */
@Service
public class SetupRecommendationService {

    private static final Logger log = LoggerFactory.getLogger(SetupRecommendationService.class);

    private final ObjectMapper objectMapper;
    private List<F1SetupEntryDto> catalog = List.of();

    public SetupRecommendationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void loadCatalog() {
        try (InputStream is = new ClassPathResource("setups_f125.json").getInputStream()) {
            catalog = objectMapper.readValue(is, new TypeReference<>() {});
            log.info("Loaded {} offline F1 25 setup baselines from setups_f125.json", catalog.size());
        } catch (Exception e) {
            log.error("Failed to load setups_f125.json: {}", e.getMessage());
            catalog = List.of();
        }
    }

    public List<F1SetupEntryDto> getAllSetups() {
        return catalog;
    }

    public List<Map<String, Object>> getAvailableTracks() {
        Map<Integer, String> unique = new LinkedHashMap<>();
        for (F1SetupEntryDto entry : catalog) {
            unique.putIfAbsent(entry.trackId(), entry.trackName());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Integer, String> e : unique.entrySet()) {
            result.add(Map.of("trackId", e.getKey(), "trackName", e.getValue()));
        }
        return result;
    }

    public SetupRecommendationDto recommend(
            Integer trackId,
            String teamName,
            String sessionKind,
            String weatherKind,
            String inputDevice,
            String drivingPref
    ) {
        List<String> missing = new ArrayList<>();
        if (trackId == null || trackId < 0) missing.add("Circuito");
        if (sessionKind == null || sessionKind.isBlank()) missing.add("Tipo de Sessão");
        if (weatherKind == null || weatherKind.isBlank()) missing.add("Clima");

        String reqSession = normalizeUpper(sessionKind, "RACE");
        String reqWeather = normalizeUpper(weatherKind, "DRY");
        String reqDevice = normalizeUpper(inputDevice, "CONTROLLER");
        String reqStyle = normalizeUpper(drivingPref, "STABLE");
        String reqTeam = (teamName == null || teamName.isBlank()) ? "Geral" : teamName.trim();

        if (catalog.isEmpty()) {
            return new SetupRecommendationDto(
                    null,
                    "BAIXA",
                    "Catálogo offline de setups não está carregado.",
                    missing,
                    List.of()
            );
        }

        List<F1SetupEntryDto> trackMatches = trackId != null
                ? catalog.stream().filter(s -> s.trackId() == trackId).toList()
                : List.of();

        boolean exactTrack = !trackMatches.isEmpty();
        List<F1SetupEntryDto> candidates = exactTrack ? new ArrayList<>(trackMatches) : new ArrayList<>(catalog);

        // Rule: Never pick TIME_TRIAL for RACE if a RACE setup exists in candidate set
        if ("RACE".equals(reqSession)) {
            boolean hasRace = candidates.stream().anyMatch(s -> "RACE".equalsIgnoreCase(s.sessionKind()));
            if (hasRace) {
                candidates = new ArrayList<>(candidates.stream()
                        .filter(s -> !"TIME_TRIAL".equalsIgnoreCase(s.sessionKind()))
                        .toList());
            }
        }

        candidates.sort(Comparator.comparingInt(
                (F1SetupEntryDto s) -> score(s, reqTeam, reqSession, reqWeather, reqDevice, reqStyle)
        ).reversed());

        F1SetupEntryDto best = candidates.get(0);
        List<F1SetupEntryDto> alternatives = candidates.size() > 1
                ? candidates.subList(1, Math.min(4, candidates.size()))
                : List.of();

        String confidence;
        if (exactTrack && best.weatherKind().equalsIgnoreCase(reqWeather)
                && (best.sessionKind().equalsIgnoreCase(reqSession) || "QUALIFYING".equals(reqSession))) {
            confidence = "ALTA";
        } else if (exactTrack) {
            confidence = "MEDIA";
        } else {
            confidence = "BAIXA";
        }

        String rationale = buildRationale(best, exactTrack, reqSession, reqWeather, reqDevice, reqStyle);
        return new SetupRecommendationDto(best, confidence, rationale, missing, alternatives);
    }

    private int score(
            F1SetupEntryDto s,
            String team,
            String session,
            String weather,
            String device,
            String style
    ) {
        int pts = 0;
        if (s.weatherKind().equalsIgnoreCase(weather)) pts += 40;
        if (s.sessionKind().equalsIgnoreCase(session)) pts += 30;
        else if ("QUALIFYING".equals(session) && "RACE".equalsIgnoreCase(s.sessionKind())) pts += 15;
        if (s.inputDevice().equalsIgnoreCase(device)) pts += 20;
        else if ("BOTH".equalsIgnoreCase(s.inputDevice())) pts += 12;
        if (s.style().equalsIgnoreCase(style)) pts += 10;
        if (s.teamName().equalsIgnoreCase(team)) pts += 8;
        return pts;
    }

    private String buildRationale(
            F1SetupEntryDto best,
            boolean exactTrack,
            String session,
            String weather,
            String device,
            String style
    ) {
        StringBuilder sb = new StringBuilder();
        if (exactTrack) {
            sb.append("Baseline oficial encontrada para ").append(best.trackName()).append(". ");
        } else {
            sb.append("Circuito sem baseline dedicada no catálogo local; usando referência de ").append(best.trackName()).append(". ");
        }
        if (best.weatherKind().equalsIgnoreCase(weather)) {
            sb.append("Clima compatível (").append(weather).append("). ");
        } else {
            sb.append("Atenção: setup calibrado para ").append(best.weatherKind()).append(", ajuste asas e altura para ").append(weather).append(". ");
        }
        sb.append("Perfil ").append(best.style()).append(" (dispositivo ").append(best.inputDevice()).append(").");
        return sb.toString();
    }

    private String normalizeUpper(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim().toUpperCase();
    }
}
