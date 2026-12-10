package com.raceengineer.mobile.engineer

enum class EngineerEventPriority(val weight: Int, val labelPt: String) {
    CRITICAL(4, "CRÍTICA"),
    HIGH(3, "ALTA"),
    MEDIUM(2, "MÉDIA"),
    LOW(1, "BAIXA")
}

enum class EngineerEventCategory(val labelPt: String) {
    LAPS("Voltas e Setores"),
    TELEMETRY("Telemetria"),
    TYRES("Pneus"),
    ENGINE("Motor e Componentes"),
    SESSION("Sessão"),
    SAFETY("Segurança")
}

enum class EngineerCommunicationProfile(val labelPt: String) {
    RACE_MODE("Race Mode (Corrida Profissional)"),
    FULL("Comunicação Completa"),
    REDUCED("Comunicação Reduzida"),
    ALERTS_ONLY("Apenas Alertas Importantes"),
    SILENT("Silencioso")
}

data class EngineerEvent(
    val id: String,
    val eventKey: String,
    val category: EngineerEventCategory,
    val priority: EngineerEventPriority,
    val message: String,
    val timestampEpochMs: Long,
    val cooldownSeconds: Int,
    val triggerCondition: String
)

data class EngineerRuleConfig(
    val enabled: Boolean = true,
    val profile: EngineerCommunicationProfile = EngineerCommunicationProfile.RACE_MODE,
    val fastLapQuietMode: Boolean = true,
    val defaultCooldownSeconds: Int = 20,
    val tyreHighTempCelsius: Int = 108,
    val tyreLowTempCelsius: Int = 65,
    val tyreTempDeltaCelsius: Int = 15,
    val tyreHighWearPercent: Int = 70,
    val engineHighTempCelsius: Int = 135,
    val brakeHighTempCelsius: Int = 1050,
    val damageThresholdPercent: Int = 15,
    val speedDropVariationKmh: Int = 80,
    val lapDeltaSignificantMs: Int = 500,
    val enabledCategories: Map<EngineerEventCategory, Boolean> = EngineerEventCategory.entries.associateWith { true }
)
