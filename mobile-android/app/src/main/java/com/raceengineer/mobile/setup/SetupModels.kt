package com.raceengineer.mobile.setup

enum class InputDeviceType(val labelPt: String) {
    CONTROLLER("Controle (Xbox)"),
    WHEEL("Volante")
}

enum class DrivingPreference(val labelPt: String) {
    STABLE("Estável (Consistência)"),
    BALANCED("Equilibrado"),
    AGGRESSIVE("Agressivo (Ataque)")
}

enum class SetupSessionKind(val labelPt: String) {
    RACE("Corrida"),
    TIME_TRIAL("Time Trial")
}

enum class SetupWeatherKind(val labelPt: String) {
    DRY("Pista Seca"),
    WET("Pista Molhada")
}

enum class RecommendationConfidence(val labelPt: String) {
    HIGH("Alta"),
    MEDIUM("Média"),
    LOW("Baixa (Base genérica)")
}

data class F1SetupEntry(
    val id: String,
    val trackId: Int,
    val trackName: String,
    val teamName: String,
    val sessionKind: String,   // "RACE" or "TIME_TRIAL"
    val weatherKind: String,   // "DRY" or "WET"
    val inputDevice: String,   // "CONTROLLER", "WHEEL", or "BOTH"
    val style: String,         // "STABLE", "BALANCED", "AGGRESSIVE"
    val source: String,
    val updatedDate: String,
    val frontWing: Int,
    val rearWing: Int,
    val onThrottleDiff: Int,
    val offThrottleDiff: Int,
    val frontCamber: Float,
    val rearCamber: Float,
    val frontToe: Float,
    val rearToe: Float,
    val frontSuspension: Int,
    val rearSuspension: Int,
    val frontAntiRollBar: Int,
    val rearAntiRollBar: Int,
    val frontRideHeight: Int,
    val rearRideHeight: Int,
    val brakePressure: Int,
    val brakeBias: Int,
    val frontTyrePsi: Float,
    val rearTyrePsi: Float,
    val notes: String
)

data class SetupRecommendation(
    val setup: F1SetupEntry,
    val confidence: RecommendationConfidence,
    val rationale: String,
    val missingContextFields: List<String>
)
