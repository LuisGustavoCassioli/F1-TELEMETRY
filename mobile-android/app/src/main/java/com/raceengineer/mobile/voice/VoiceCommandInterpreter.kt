package com.raceengineer.mobile.voice

import com.raceengineer.mobile.engineer.EngineerRuleConfig
import com.raceengineer.mobile.strategy.RaceStrategyEngine
import com.raceengineer.mobile.telemetry.VehicleTelemetryState
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class VoiceIntent(val labelPt: String) {
    TYRE_CONDITION("Condição dos pneus"),
    ENGINE_TEMP("Temperatura do motor"),
    FUEL_STATUS("Combustível"),
    BEST_LAP("Melhor volta"),
    LAST_LAP("Última volta"),
    PACE_ANALYSIS("Ritmo de corrida"),
    DELTA_STATUS("Delta de tempo"),
    BRAKE_CONDITION("Condição dos freios"),
    CAR_SUMMARY("Situação do carro"),
    POSITION_STATUS("Posição"),
    ERS_STATUS("Estado do ERS"),
    WEATHER_STATUS("Clima e chuva"),
    TYRE_WEAR_STRATEGY("Desgaste de pneus"),
    PIT_WINDOW_STRATEGY("Janela de pit stop"),
    UNKNOWN("Comando não reconhecido")
}

data class CommandInterpretationResult(
    val rawTranscript: String,
    val normalizedText: String,
    val intent: VoiceIntent,
    val spokenResponse: String
)

/**
 * Deterministic Portuguese-BR voice command interpreter (NO AI/LLM, 100% local).
 * Tolerates minor offline transcription variations, checks telemetry freshness & availability,
 * and never invents missing values.
 */
class VoiceCommandInterpreter(
    private val strategyEngine: RaceStrategyEngine = RaceStrategyEngine(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {

    fun interpretAndAnswer(
        transcript: String,
        state: VehicleTelemetryState,
        gameConnected: Boolean,
        config: EngineerRuleConfig
    ): CommandInterpretationResult {
        val normalized = normalize(transcript)
        val intent = detectIntent(normalized)

        if (intent == VoiceIntent.UNKNOWN) {
            return CommandInterpretationResult(
                rawTranscript = transcript,
                normalizedText = normalized,
                intent = intent,
                spokenResponse = "Comando não reconhecido. Pergunte sobre pneus, motor, freios, combustível, ritmo, delta, posição, ERS ou clima."
            )
        }

        if (!gameConnected && state.lastHeader == null) {
            return CommandInterpretationResult(
                rawTranscript = transcript,
                normalizedText = normalized,
                intent = intent,
                spokenResponse = "Telemetria indisponível no momento. Aguardando conexão UDP com o F1 25."
            )
        }

        val stalePrefix = if (!gameConnected) "Atenção, últimos dados registrados antes da desconexão. " else ""
        val answer = buildDeterministicAnswer(intent, state, config)

        return CommandInterpretationResult(
            rawTranscript = transcript,
            normalizedText = normalized,
            intent = intent,
            spokenResponse = stalePrefix + answer
        )
    }

    fun detectIntent(normalized: String): VoiceIntent {
        if (normalized.isBlank()) return VoiceIntent.UNKNOWN

        // Strategy & Pit Stop
        if (containsAny(normalized, "quando devo parar", "quando parar", "janela de box", "janela de pit", "hora do box", "devo parar")) {
            return VoiceIntent.PIT_WINDOW_STRATEGY
        }
        if (containsAny(normalized, "desgaste", "pneu sofrendo", "sofrendo mais", "qual pneu", "gasto dos pneus")) {
            return VoiceIntent.TYRE_WEAR_STRATEGY
        }

        // Fuel
        if (containsAny(normalized, "combustivel", "gasolina", "tanque", "chegar ate o final", "chegar no final", "terminar a corrida")) {
            return VoiceIntent.FUEL_STATUS
        }

        // Tyres
        if (containsAny(normalized, "pneu", "pneus", "pineu", "borracha", "composto")) {
            return VoiceIntent.TYRE_CONDITION
        }

        // Brakes
        if (containsAny(normalized, "freio", "freios", "frenagem")) {
            return VoiceIntent.BRAKE_CONDITION
        }

        // Engine
        if (containsAny(normalized, "motor", "unidade de potencia")) {
            return VoiceIntent.ENGINE_TEMP
        }

        // Laps & Pace
        if (containsAny(normalized, "melhor volta", "recorde", "volta mais rapida")) {
            return VoiceIntent.BEST_LAP
        }
        if (containsAny(normalized, "ultima volta", "volta anterior")) {
            return VoiceIntent.LAST_LAP
        }
        if (containsAny(normalized, "ritmo", "pace", "meu tempo")) {
            return VoiceIntent.PACE_ANALYSIS
        }
        if (containsAny(normalized, "delta", "diferenca")) {
            return VoiceIntent.DELTA_STATUS
        }

        // Car summary & damage
        if (containsAny(normalized, "situacao do carro", "estado do carro", "dano", "danos", "como esta o carro", "resumo do carro")) {
            return VoiceIntent.CAR_SUMMARY
        }

        // Position
        if (containsAny(normalized, "posicao", "qual lugar", "em que lugar", "colocacao")) {
            return VoiceIntent.POSITION_STATUS
        }

        // ERS
        if (containsAny(normalized, "ers", "bateria", "energia", "eletrico")) {
            return VoiceIntent.ERS_STATUS
        }

        // Weather
        if (containsAny(normalized, "chuva", "chover", "clima", "tempo na pista", "molhada", "pista seca")) {
            return VoiceIntent.WEATHER_STATUS
        }

        return VoiceIntent.UNKNOWN
    }

    private fun buildDeterministicAnswer(
        intent: VoiceIntent,
        state: VehicleTelemetryState,
        config: EngineerRuleConfig
    ): String {
        val strategy = strategyEngine.analyze(state)
        return when (intent) {
            VoiceIntent.TYRE_CONDITION -> {
                val tel = state.carTelemetry ?: return "Dados de temperatura dos pneus ainda não recebidos."
                val inner = if (tel.tyresInnerTemperatureCelsius.any { it > 0 }) tel.tyresInnerTemperatureCelsius else tel.tyresSurfaceTemperatureCelsius
                val compound = state.carStatus?.visualTyreCompoundName
                val compoundPrefix = if (compound != null) "Composto $compound. " else ""
                val fl = inner[2]; val fr = inner[3]; val rl = inner[0]; val rr = inner[1]
                val maxT = inner.maxOrNull() ?: 0
                val statusMsg = when {
                    maxT >= config.tyreHighTempCelsius -> "Atenção, temperatura elevada."
                    inner.minOrNull()?.let { it <= config.tyreLowTempCelsius } == true -> "Pneus ainda frios."
                    else -> "Dentro da janela térmica."
                }
                "${compoundPrefix}Carcaça dianteira $fl e $fr graus, traseira $rl e $rr graus. $statusMsg"
            }

            VoiceIntent.ENGINE_TEMP -> {
                val temp = state.carTelemetry?.engineTemperatureCelsius
                    ?: return "Temperatura do motor indisponível na telemetria."
                val status = when {
                    temp >= config.engineHighTempCelsius + 6 -> "Em nível crítico."
                    temp >= config.engineHighTempCelsius -> "Acima do limite configurado de ${config.engineHighTempCelsius} graus."
                    else -> "Dentro da faixa normal."
                }
                "Motor em $temp graus. $status"
            }

            VoiceIntent.FUEL_STATUS -> {
                val fuelKg = strategy.fuelInTankKg
                    ?: return "Dados de combustível indisponíveis. Aguardando pacote Car Status."
                val estLaps = strategy.estimatedFuelLapsRemaining
                val lapsRem = strategy.raceLapsRemaining
                val margin = strategy.fuelMarginLaps
                val base = "Combustível no tanque: ${"%.1f".format(Locale.forLanguageTag("pt-BR"), fuelKg)} quilos."
                when {
                    estLaps != null && margin != null && lapsRem != null -> {
                        val finishText = if (margin >= 0.2f) {
                            "Estimativa suficiente para terminar, margem de ${"%.1f".format(Locale.forLanguageTag("pt-BR"), margin)} voltas."
                        } else {
                            "Atenção, estimativa de déficit de ${"%.1f".format(Locale.forLanguageTag("pt-BR"), abs(margin))} voltas. Economize combustível."
                        }
                        "$base Estimativa de ${"%.1f".format(Locale.forLanguageTag("pt-BR"), estLaps)} voltas restantes. $finishText"
                    }
                    estLaps != null -> "$base Estimativa de ${"%.1f".format(Locale.forLanguageTag("pt-BR"), estLaps)} voltas restantes."
                    else -> "$base Ainda sem voltas suficientes para estimar autonomia."
                }
            }

            VoiceIntent.BEST_LAP -> {
                val best = state.bestValidLapTimeMs
                    ?: return "Nenhuma volta válida registrada nesta sessão."
                "Sua melhor volta válida é ${formatLapTimeSpoken(best)}."
            }

            VoiceIntent.LAST_LAP -> {
                val last = state.lastValidLapTimeMs
                    ?: return "Ainda não há uma volta válida concluída."
                "Última volta válida em ${formatLapTimeSpoken(last)}."
            }

            VoiceIntent.PACE_ANALYSIS -> {
                strategy.paceTrendText
                    ?: "Dados insuficientes. Complete pelo menos duas voltas válidas para análise de ritmo."
            }

            VoiceIntent.DELTA_STATUS -> {
                val delta = state.deltaToBestLapMs()
                if (delta != null) {
                    val sec = "%.2f".format(Locale.forLanguageTag("pt-BR"), abs(delta) / 1000.0)
                    when {
                        delta < 0 -> "Delta negativo de $sec segundos em relação à sua melhor volta."
                        delta > 0 -> "Delta positivo de $sec segundos em relação à sua melhor volta."
                        else -> "Você igualou sua melhor volta de referência."
                    }
                } else {
                    "Delta indisponível. Ainda não há volta válida de referência."
                }
            }

            VoiceIntent.BRAKE_CONDITION -> {
                val brakes = state.carTelemetry?.brakesTemperatureCelsius
                    ?: return "Temperatura dos freios indisponível."
                val fl = brakes[2]; val fr = brakes[3]; val rl = brakes[0]; val rr = brakes[1]
                val maxB = brakes.maxOrNull() ?: 0
                val note = if (maxB >= config.brakeHighTempCelsius) "Acima do limite configurado." else "Dentro da faixa normal."
                "Freios dianteiros em $fl e $fr graus, traseiros em $rl e $rr graus. $note"
            }

            VoiceIntent.CAR_SUMMARY -> {
                val dmg = state.carDamage
                val temp = state.carTelemetry?.engineTemperatureCelsius
                val dmgText = strategy.damageImpactSummary ?: "Sem danos relevantes detectados."
                val engText = if (temp != null) "Motor em $temp graus." else ""
                "$dmgText $engText".trim()
            }

            VoiceIntent.POSITION_STATUS -> {
                val pos = state.lapData?.carPosition
                    ?: return "Posição atual indisponível."
                if (pos <= 0) return "Posição ainda não informada pela telemetria."
                val frontMs = state.lapData.deltaToCarInFrontMs
                val gapText = if (pos > 1 && frontMs in 1..60_000) {
                    " Diferença para o carro à frente: ${"%.1f".format(Locale.forLanguageTag("pt-BR"), frontMs / 1000.0)} segundos."
                } else ""
                "Você está na posição $pos.$gapText"
            }

            VoiceIntent.ERS_STATUS -> {
                val status = state.carStatus
                    ?: return "Dados de ERS indisponíveis. Aguardando pacote Car Status."
                "Bateria ERS em ${status.ersStorePercent.roundToInt()} por cento, modo ${status.ersDeployModeName}."
            }

            VoiceIntent.WEATHER_STATUS -> {
                val session = state.session
                    ?: return "Dados climáticos indisponíveis."
                "Clima atual: ${session.weatherName}. Temperatura da pista em ${session.trackTemperatureCelsius} graus."
            }

            VoiceIntent.TYRE_WEAR_STRATEGY -> {
                val maxWear = strategy.maxTyreWearPercent
                val wheel = strategy.mostWornWheelNamePt
                if (maxWear == null || wheel == null) {
                    return "Dados de desgaste de pneus indisponíveis. Aguardando pacote Car Damage."
                }
                val rateText = strategy.avgWearPerLapPercent?.let {
                    " Degradação média estimada em ${"%.1f".format(Locale.forLanguageTag("pt-BR"), it)} por cento por volta."
                } ?: ""
                "Maior desgaste no pneu $wheel com ${maxWear.roundToInt()} por cento.$rateText"
            }

            VoiceIntent.PIT_WINDOW_STRATEGY -> {
                strategy.suggestedPitWindowText
                    ?: "Dados insuficientes para estimar janela de pit stop. Complete mais voltas válidas."
            }

            VoiceIntent.UNKNOWN -> "Comando não reconhecido."
        }
    }

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }

    private fun formatLapTimeSpoken(ms: Long): String {
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        val tenths = (ms % 1000) / 100
        return if (min > 0) "$min minuto${if (min > 1) "s" else ""} e $sec vírgula $tenths" else "$sec vírgula $tenths segundos"
    }
}
