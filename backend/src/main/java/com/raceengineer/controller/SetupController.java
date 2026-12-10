package com.raceengineer.controller;

import com.raceengineer.dto.setup.F1SetupEntryDto;
import com.raceengineer.dto.setup.SetupRecommendationDto;
import com.raceengineer.service.setup.SetupRecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/setup")
public class SetupController {

    private final SetupRecommendationService setupRecommendationService;

    public SetupController(SetupRecommendationService setupRecommendationService) {
        this.setupRecommendationService = setupRecommendationService;
    }

    @GetMapping("/tracks")
    public ResponseEntity<List<Map<String, Object>>> getTracks() {
        return ResponseEntity.ok(setupRecommendationService.getAvailableTracks());
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<F1SetupEntryDto>> getCatalog() {
        return ResponseEntity.ok(setupRecommendationService.getAllSetups());
    }

    @GetMapping("/recommend")
    public ResponseEntity<SetupRecommendationDto> recommend(
            @RequestParam(required = false) Integer trackId,
            @RequestParam(required = false, defaultValue = "Geral") String teamName,
            @RequestParam(required = false, defaultValue = "RACE") String sessionKind,
            @RequestParam(required = false, defaultValue = "DRY") String weatherKind,
            @RequestParam(required = false, defaultValue = "CONTROLLER") String inputDevice,
            @RequestParam(required = false, defaultValue = "STABLE") String drivingPref
    ) {
        return ResponseEntity.ok(setupRecommendationService.recommend(
                trackId, teamName, sessionKind, weatherKind, inputDevice, drivingPref
        ));
    }
}
