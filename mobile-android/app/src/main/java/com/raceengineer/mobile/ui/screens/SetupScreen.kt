package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceengineer.mobile.setup.*
import com.raceengineer.mobile.ui.RaceEngineerUiState
import com.raceengineer.mobile.ui.theme.F1Colors

@Composable
fun SetupScreen(
    state: RaceEngineerUiState,
    onUpdateFilters: (
        trackIdOverride: Int?,
        sessionKind: SetupSessionKind,
        weatherKind: SetupWeatherKind,
        inputDevice: InputDeviceType,
        drivingPref: DrivingPreference
    ) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val rec = state.recommendedSetup
    val detectedSession = state.telemetry.session
    val detectedTeam = state.telemetry.participant?.teamName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(F1Colors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("SETUP ENGINEER // RECOMENDAÇÃO OFFLINE F1 25", color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)

        // Detected Session Context Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("CONTEXTO IDENTIFICADO PELA TELEMETRIA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text(
                "Pista: ${detectedSession?.trackName ?: "Selecione abaixo"} | Equipe: ${detectedTeam ?: "Geral"}",
                color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp
            )
            Text(
                "Clima: ${detectedSession?.weatherName ?: state.selectedWeatherKind.labelPt} | Sessão: ${detectedSession?.sessionTypeName ?: state.selectedSessionKind.labelPt}",
                color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp
            )
        }

        // Manual Selectors (Track, Session Kind, Weather, Input Device)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("PISTA (TOQUE PARA SELECIONAR ANTES DA SESSÃO)", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.availableSetupTracks.forEach { (id, name) ->
                    val selected = (state.selectedTrackIdOverride ?: detectedSession?.trackId) == id
                    FilterChipBox(name, selected) {
                        onUpdateFilters(id, state.selectedSessionKind, state.selectedWeatherKind, state.selectedInputDevice, state.selectedDrivingPref)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SetupSessionKind.entries.forEach { kind ->
                    FilterChipBox(kind.labelPt, state.selectedSessionKind == kind, Modifier.weight(1f)) {
                        onUpdateFilters(state.selectedTrackIdOverride, kind, state.selectedWeatherKind, state.selectedInputDevice, state.selectedDrivingPref)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SetupWeatherKind.entries.forEach { w ->
                    FilterChipBox(w.labelPt, state.selectedWeatherKind == w, Modifier.weight(1f)) {
                        onUpdateFilters(state.selectedTrackIdOverride, state.selectedSessionKind, w, state.selectedInputDevice, state.selectedDrivingPref)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InputDeviceType.entries.forEach { dev ->
                    FilterChipBox(dev.labelPt, state.selectedInputDevice == dev, Modifier.weight(1f)) {
                        onUpdateFilters(state.selectedTrackIdOverride, state.selectedSessionKind, state.selectedWeatherKind, dev, state.selectedDrivingPref)
                    }
                }
            }
        }

        // Recommended Setup Sheet
        if (rec != null) {
            val s = rec.setup
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.Panel)
                    .border(1.dp, F1Colors.Red)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.trackName.uppercase(), color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Text("CONFIANÇA: ${rec.confidence.labelPt.uppercase()}", color = F1Colors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }

                Text(rec.rationale, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp)
                Text("Nota: ${s.notes}", color = F1Colors.Text, fontFamily = FontFamily.Monospace, fontSize = 11.sp)

                SetupGroup("AERODINÂMICA") {
                    SetupRow("Asa Dianteira / Traseira", "${s.frontWing} / ${s.rearWing}")
                }
                SetupGroup("TRANSMISSÃO (DIFERENCIAL)") {
                    SetupRow("Acelerando / Desacelerando", "${s.onThrottleDiff}% / ${s.offThrottleDiff}%")
                }
                SetupGroup("GEOMETRIA DA SUSPENSÃO") {
                    SetupRow("Cambagem Diant. / Tras.", "${s.frontCamber}° / ${s.rearCamber}°")
                    SetupRow("Convergência Diant. / Tras.", "${s.frontToe}° / ${s.rearToe}°")
                }
                SetupGroup("SUSPENSÃO") {
                    SetupRow("Suspensão Diant. / Tras.", "${s.frontSuspension} / ${s.rearSuspension}")
                    SetupRow("Barra Estab. Diant. / Tras.", "${s.frontAntiRollBar} / ${s.rearAntiRollBar}")
                    SetupRow("Altura Diant. / Tras.", "${s.frontRideHeight} / ${s.rearRideHeight}")
                }
                SetupGroup("FREIOS & PNEUS") {
                    SetupRow("Pressão / Balanço Freio", "${s.brakePressure}% / ${s.brakeBias}%")
                    SetupRow("Pressão Pneus Diant. / Tras.", "${s.frontTyrePsi} PSI / ${s.rearTyrePsi} PSI")
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(F1Colors.PanelAlt)
                        .border(1.dp, F1Colors.Border)
                        .clickable {
                            val summary = "${s.trackName} (${s.sessionKind}/${s.weatherKind}): Asas ${s.frontWing}/${s.rearWing}, Diff ${s.onThrottleDiff}/${s.offThrottleDiff}, Susp ${s.frontSuspension}/${s.rearSuspension}, ARB ${s.frontAntiRollBar}/${s.rearAntiRollBar}, Altura ${s.frontRideHeight}/${s.rearRideHeight}, Freio ${s.brakePressure}%/${s.brakeBias}%, PSI ${s.frontTyrePsi}/${s.rearTyrePsi}"
                            clipboard.setText(AnnotatedString(summary))
                        }
                        .padding(12.dp)
                ) {
                    Text("COPIAR VALORES DO SETUP (INSERÇÃO MANUAL NO F1 25)", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun FilterChipBox(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selected) F1Colors.Red else F1Colors.Bg)
            .border(1.dp, if (selected) F1Colors.Red else F1Colors.Border)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.White else F1Colors.Muted, fontFamily = FontFamily.Monospace, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SetupGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(F1Colors.Bg)
            .border(1.dp, F1Colors.Border)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
        content()
    }
}

@Composable
private fun SetupRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text(value, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}
