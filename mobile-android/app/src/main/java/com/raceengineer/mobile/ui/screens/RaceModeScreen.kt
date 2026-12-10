package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceengineer.mobile.ui.RaceEngineerUiState
import com.raceengineer.mobile.ui.formatDeltaMs
import com.raceengineer.mobile.ui.formatGear
import com.raceengineer.mobile.ui.formatLapTimeMs
import com.raceengineer.mobile.ui.theme.F1Colors
import com.raceengineer.mobile.voice.SpeechRecognitionState

@Composable
fun RaceModeScreen(
    state: RaceEngineerUiState,
    onToggleMute: () -> Unit,
    onPushToTalkClick: () -> Unit,
    onExitHud: () -> Unit
) {
    val t = state.telemetry
    val pt = t.carTelemetry
    val lap = t.lapData
    val lastMsg = state.voiceStatus.currentMessage ?: state.radioHistory.firstOrNull()?.message
    val isListening = state.speechState.state == SpeechRecognitionState.LISTENING
    val delta = t.deltaToBestLapMs()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header + RPM Bar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t.session?.trackName?.uppercase() ?: "RACE MODE HUD",
                    color = F1Colors.Red,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
                OutlinedButton(onClick = onExitHud) {
                    Text("SAIR", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            val revFraction = ((pt?.revLightsPercent ?: 0) / 100f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .background(F1Colors.Panel)
                    .border(1.dp, F1Colors.Border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(revFraction)
                        .fillMaxHeight()
                        .background(F1Colors.Red)
                )
            }
        }

        // Giant Gear + Speed
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(F1Colors.Panel)
                    .border(2.dp, F1Colors.Border)
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("KM/H", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Text(
                        pt?.speedKmh?.toString() ?: "---",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 58.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(F1Colors.Panel)
                    .border(2.dp, F1Colors.Red)
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("MARCHA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Text(
                        formatGear(pt?.gear),
                        color = F1Colors.Red,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 66.sp
                    )
                }
            }
        }

        // Lap & Delta + Pedals
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("VOLTA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text(
                        formatLapTimeMs(lap?.currentLapTimeInMs),
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("DELTA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text(
                        formatDeltaMs(delta),
                        color = if ((delta ?: 1) <= 0) F1Colors.Emerald else F1Colors.Red,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(10.dp).background(Color.Black)) {
                Box(modifier = Modifier.fillMaxWidth((pt?.throttle ?: 0f).coerceIn(0f, 1f)).fillMaxHeight().background(F1Colors.Emerald))
            }
            Box(modifier = Modifier.fillMaxWidth().height(10.dp).background(Color.Black)) {
                Box(modifier = Modifier.fillMaxWidth((pt?.brake ?: 0f).coerceIn(0f, 1f)).fillMaxHeight().background(F1Colors.Red))
            }
        }

        // Latest Engineer Radio + Big Pilot Controls (Push-to-Talk + Mute)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.Panel)
                    .border(1.dp, F1Colors.Border)
                    .padding(12.dp)
            ) {
                Text(
                    lastMsg ?: "Rádio do engenheiro pronto. Aguardando telemetria.",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPushToTalkClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening) F1Colors.Emerald else F1Colors.Red
                    ),
                    modifier = Modifier.weight(1f).height(58.dp)
                ) {
                    Text(
                        if (isListening) "OUVINDO..." else "FALAR (PTT)",
                        color = if (isListening) Color.Black else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
                OutlinedButton(
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f).height(58.dp)
                ) {
                    Text(
                        if (state.voiceStatus.muted) "REATIVAR" else "SILENCIAR",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
