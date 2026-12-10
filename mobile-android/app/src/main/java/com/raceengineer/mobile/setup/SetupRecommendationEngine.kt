package com.raceengineer.mobile.setup

/**
 * Deterministic Setup Recommendation Engine for EA SPORTS F1 25.
 *
 * Rules:
 * - Never selects a Time Trial setup for a Race session when a Race setup exists.
 * - Prioritizes controller-compatible setups when the pilot uses a controller.
 * - Prioritizes matching track, weather (dry/wet), session kind, and driving preference.
 * - Explicitly explains that the setup is a starting point based on public data and must be entered manually in F1 25.
 */
class SetupRecommendationEngine(
    private val database: SetupDatabase
) {
    fun recommend(
        trackId: Int?,
        teamName: String?,
        sessionKind: SetupSessionKind,
        weatherKind: SetupWeatherKind,
        inputDevice: InputDeviceType,
        drivingPreference: DrivingPreference
    ): SetupRecommendation? {
        val all = database.getAll()
        if (all.isEmpty()) return null

        val missing = mutableListOf<String>()
        if (trackId == null || trackId < 0) missing.add("Pista")
        if (teamName.isNullOrBlank()) missing.add("Equipe")

        val trackMatches = if (trackId != null && trackId >= 0) {
            all.filter { it.trackId == trackId }
        } else {
            emptyList()
        }

        val candidates = trackMatches.ifEmpty { all }

        // Strictly avoid Time Trial setups for Race sessions whenever any Race setup exists
        val sessionFiltered = if (sessionKind == SetupSessionKind.RACE) {
            val raceOnly = candidates.filter { it.sessionKind == "RACE" }
            raceOnly.ifEmpty { candidates }
        } else {
            val ttOnly = candidates.filter { it.sessionKind == "TIME_TRIAL" }
            ttOnly.ifEmpty { candidates }
        }

        val scored = sessionFiltered.map { entry ->
            var score = 0
            if (trackId != null && entry.trackId == trackId) score += 50
            if (entry.sessionKind == sessionKind.name) score += 30
            if (entry.weatherKind == weatherKind.name) score += 25
            if (entry.inputDevice == inputDevice.name || entry.inputDevice == "BOTH") score += 20
            if (entry.style == drivingPreference.name) score += 10
            if (!teamName.isNullOrBlank() && entry.teamName.equals(teamName, ignoreCase = true)) score += 8
            entry to score
        }.sortedByDescending { it.second }

        val best = scored.first().first
        val exactTrack = trackId != null && best.trackId == trackId
        val exactWeather = best.weatherKind == weatherKind.name
        val exactSession = best.sessionKind == sessionKind.name
        val compatibleInput = best.inputDevice == inputDevice.name || best.inputDevice == "BOTH"

        val confidence = when {
            exactTrack && exactWeather && exactSession && compatibleInput -> RecommendationConfidence.HIGH
            exactTrack && exactSession -> RecommendationConfidence.MEDIUM
            else -> RecommendationConfidence.LOW
        }

        val rationale = buildString {
            append("Ponto de partida baseado em dados públicos (${best.source}, ${best.updatedDate}). ")
            if (exactTrack) append("Calibrado para ${best.trackName}. ") else append("Base genérica (pista ainda não identificada). ")
            append("Sessão: ${sessionKind.labelPt} | Clima: ${weatherKind.labelPt} | Compatível com ${inputDevice.labelPt}. ")
            append("Insira os valores manualmente no menu de Setup do F1 25.")
        }

        return SetupRecommendation(
            setup = best,
            confidence = confidence,
            rationale = rationale,
            missingContextFields = missing
        )
    }
}
