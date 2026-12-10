package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceengineer.mobile.ui.RaceEngineerUiState
import com.raceengineer.mobile.ui.formatLapTimeMs
import com.raceengineer.mobile.ui.theme.F1Colors
import kotlin.math.roundToInt

/**
 * Detailed real-time Telemetry & Race Strategy screen.
 * Shows only validated data received from F1 25 UDP packets (never invents missing values).
 */
@Composable
fun TelemetryDetailScreen(state: RaceEngineerUiState) {
    val t = state.telemetry
    val ct = t.carTelemetry
    val cs = t.carStatus
    val dmg = t.carDamage
    val lap = t.lapData
    val strat = state.strategy

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(F1Colors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TELEMETRIA & ESTRATÉGIA EM TEMPO REAL", color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)

        // Fuel & ERS Card (from PacketCarStatus ID 7)
        SectionCard("COMBUSTÍVEL & ERS (CAR STATUS)") {
            MetricRow("Combustível no tanque", cs?.let { "${"%.2f".format(it.fuelInTankKg)} kg" } ?: "Indisponível")
            MetricRow("Autonomia estimada", strat?.estimatedFuelLapsRemaining?.let { "${"%.1f".format(it)} voltas (estimativa)" } ?: "Aguardando voltas")
            MetricRow("Consumo médio / volta", strat?.avgFuelBurnPerLapKg?.let { "${"%.2f".format(it)} kg/volta" } ?: "Dados insuficientes")
            MetricRow("Voltas restantes (corrida)", strat?.raceLapsRemaining?.toString() ?: "---")
            MetricRow("Bateria ERS", cs?.let { "${it.ersStorePercent.roundToInt()}% (${it.ersDeployModeName})" } ?: "Indisponível")
            MetricRow("Composto / Idade", cs?.let { "${it.visualTyreCompoundName} (${it.tyresAgeLaps} voltas)" } ?: "Indisponível")
        }

        // Brakes & Engine Card
        SectionCard("FREIOS & MOTOR") {
            MetricRow("Temperatura do Motor", ct?.let { "${it.engineTemperatureCelsius}°C" } ?: "---")
            val b = ct?.brakesTemperatureCelsius
            MetricRow("Freios Dianteiros (FL / FR)", b?.let { "${it[2]}°C / ${it[3]}°C" } ?: "---")
            MetricRow("Freios Traseiros (RL / RR)", b?.let { "${it[0]}°C / ${it[1]}°C" } ?: "---")
            MetricRow("Balanço de Freio (Bias)", cs?.let { "${it.frontBrakeBias}%" } ?: "---")
        }

        // Tyre Wear & Strategy Card (from PacketCarDamage ID 10)
        SectionCard("DESGASTE DE PNEUS & JANELA DE BOX") {
            val w = dmg?.tyresWearPercent
            MetricRow("Dianteiro Esq. / Dir.", w?.let { "${it[2].roundToInt()}% / ${it[3].roundToInt()}%" } ?: "Aguardando Car Damage")
            MetricRow("Traseiro Esq. / Dir.", w?.let { "${it[0].roundToInt()}% / ${it[1].roundToInt()}%" } ?: "Aguardando Car Damage")
            MetricRow("Taxa média desgaste", strat?.avgWearPerLapPercent?.let { "${"%.1f".format(it)}% / volta (estimativa)" } ?: "Dados insuficientes")
            if (strat?.suggestedPitWindowText != null) {
                Text(strat.suggestedPitWindowText, color = F1Colors.Amber, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
            if (strat?.paceTrendText != null) {
                Text(strat.paceTrendText, color = F1Colors.Emerald, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        // Component Damage Card
        SectionCard("DANOS & COMPONENTES") {
            MetricRow("Asa Dianteira (E / D)", dmg?.let { "${it.frontLeftWingDamagePercent}% / ${it.frontRightWingDamagePercent}%" } ?: "---")
            MetricRow("Asa Traseira / Assoalho", dmg?.let { "${it.rearWingDamagePercent}% / ${it.floorDamagePercent}%" } ?: "---")
            MetricRow("Motor / Câmbio", dmg?.let { "${it.engineDamagePercent}% / ${it.gearboxDamagePercent}%" } ?: "---")
            MetricRow("Falhas DRS / ERS", dmg?.let { "${if (it.drsFault) "FALHA" else "OK"} / ${if (it.ersFault) "FALHA" else "OK"}" } ?: "---")
        }

        // Sectors & Valid Laps Card
        SectionCard("VOLTAS & SETORES VÁLIDOS") {
            MetricRow("Volta Atual / Posição", lap?.let { "Volta ${it.currentLapNum} • P${it.carPosition}" } ?: "---")
            MetricRow("Setor 1 / Setor 2", lap?.let { "${formatLapTimeMs(it.sector1TimeMs.toLong())} / ${formatLapTimeMs(it.sector2TimeMs.toLong())}" } ?: "---")
            MetricRow("Melhor Volta Válida", formatLapTimeMs(t.bestValidLapTimeMs))
            MetricRow("Última Volta Válida", formatLapTimeMs(t.lastValidLapTimeMs))
            MetricRow("Volta Atual Inválida", lap?.let { if (it.currentLapInvalid) "SIM (Descartada)" else "NÃO" } ?: "---")
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(F1Colors.Panel)
            .border(1.dp, F1Colors.Border)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        content()
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text(value, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}
