package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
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
fun DashboardScreen(
    state: RaceEngineerUiState,
    onToggleMute: () -> Unit,
    onTestRadio: () -> Unit,
    onPushToTalkClick: () -> Unit,
    onOpenRaceMode: () -> Unit
) {
    val t = state.telemetry
    val pt = t.carTelemetry
    val lap = t.lapData
    val session = t.session
    val diag = state.diagnostics
    val isListening = state.speechState.state == SpeechRecognitionState.LISTENING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(F1Colors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status & Phone IP Banner
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                title = "CONEXÃO XBOX",
                value = if (diag.gameConnected) "RECEBENDO" else if (!diag.formatSupported) "FORMATO INV." else "AGUARDANDO",
                subtitle = "UDP :${state.udpPort} (${diag.packetsPerSecond} pkt/s)",
                accent = if (diag.gameConnected) F1Colors.Emerald else if (!diag.formatSupported) F1Colors.Red else F1Colors.Amber,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                title = "IP DESTE CELULAR",
                value = state.phoneWifiIp,
                subtitle = session?.trackName ?: "Configure no F1 25",
                accent = F1Colors.Red,
                modifier = Modifier.weight(1f)
            )
        }

        // Unsupported format warning if detected
        if (!diag.formatSupported) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.RedDark)
                    .padding(10.dp)
            ) {
                Text(
                    diag.decodingStatus,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        // Voice Engineer Live Radio & Push-to-Talk Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Headphones, contentDescription = null, tint = F1Colors.Red)
                    Column {
                        Text(
                            "VOICE ENGINEER OFFLINE",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            "Voz: ${if (state.voiceStatus.offlineVoiceVerified) "Offline pt-BR" else "Android TTS"} • Vosk: ${state.speechState.state.name}",
                            color = F1Colors.Muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Big Push-to-Talk Button
            Button(
                onClick = onPushToTalkClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) F1Colors.Emerald else F1Colors.Red
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = if (isListening) Color.Black else Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isListening) "OUVINDO... TOQUE PARA PARAR" else "FALAR COM O ENGENHEIRO (PUSH-TO-TALK)",
                    color = if (isListening) Color.Black else Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
            }

            val lastRadio = state.voiceStatus.currentMessage ?: state.radioHistory.firstOrNull()?.message
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.Bg)
                    .border(1.dp, F1Colors.Border)
                    .padding(10.dp)
            ) {
                Text(
                    text = lastRadio?.let { "\"$it\"" } ?: "Nenhuma comunicação emitida nesta sessão.",
                    color = if (lastRadio != null) Color.White else F1Colors.Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Icon(
                        if (state.voiceStatus.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = if (state.voiceStatus.muted) F1Colors.Red else F1Colors.Emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (state.voiceStatus.muted) "REATIVAR" else "SILENCIAR",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                OutlinedButton(
                    onClick = onTestRadio,
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text(
                        "TESTAR VOZ",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Primary Cockpit: Speed, Gear, RPM & Pedals
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "RPM: ${pt?.engineRpm ?: "---"}",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    "DRS: ${if (pt == null) "---" else if (pt.drsActive) "OPEN" else "CLOSED"}",
                    color = if (pt?.drsActive == true) F1Colors.Emerald else F1Colors.Muted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            val revFraction = ((pt?.revLightsPercent ?: 0) / 100f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(F1Colors.Bg)
                    .border(1.dp, F1Colors.Border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(revFraction)
                        .fillMaxHeight()
                        .background(F1Colors.Red)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(F1Colors.Bg)
                        .border(1.dp, F1Colors.Border)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("KM/H", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        Text(
                            text = pt?.speedKmh?.toString() ?: "---",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 44.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(F1Colors.Bg)
                        .border(1.dp, F1Colors.Red)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MARCHA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        Text(
                            text = formatGear(pt?.gear),
                            color = F1Colors.Red,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 44.sp
                        )
                    }
                }
            }

            TelemetryProgressBar("ACELERADOR", pt?.throttle ?: 0f, F1Colors.Emerald)
            TelemetryProgressBar("FREIO", pt?.brake ?: 0f, F1Colors.Red)
        }

        // Lap Timing & Delta Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CRONOMETRAGEM", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text(
                    if (lap != null) "VOLTA ${lap.currentLapNum} • P${lap.carPosition}" else "VOLTA --",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("ATUAL", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text(formatLapTimeMs(lap?.currentLapTimeInMs), color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MELHOR VÁLIDA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text(formatLapTimeMs(t.bestValidLapTimeMs), color = F1Colors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("DELTA", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                val delta = t.deltaToBestLapMs()
                val deltaColor = when {
                    delta == null -> F1Colors.Muted
                    delta <= 0 -> F1Colors.Emerald
                    else -> F1Colors.Red
                }
                Text(formatDeltaMs(delta), color = deltaColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }

        // 4-Wheel Tyre Temperatures (Carcass / Surface)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PNEUS (CARCAÇA / SUP.)", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text("MOTOR: ${pt?.engineTemperatureCelsius ?: "---"}°C", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TyreBox("FL (DIANT. ESQ)", pt?.tyresInnerTemperatureCelsius?.getOrNull(2), pt?.tyresSurfaceTemperatureCelsius?.getOrNull(2), pt?.tyresPressurePsi?.getOrNull(2), Modifier.weight(1f))
                TyreBox("FR (DIANT. DIR)", pt?.tyresInnerTemperatureCelsius?.getOrNull(3), pt?.tyresSurfaceTemperatureCelsius?.getOrNull(3), pt?.tyresPressurePsi?.getOrNull(3), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TyreBox("RL (TRAS. ESQ)", pt?.tyresInnerTemperatureCelsius?.getOrNull(0), pt?.tyresSurfaceTemperatureCelsius?.getOrNull(0), pt?.tyresPressurePsi?.getOrNull(0), Modifier.weight(1f))
                TyreBox("RR (TRAS. DIR)", pt?.tyresInnerTemperatureCelsius?.getOrNull(1), pt?.tyresSurfaceTemperatureCelsius?.getOrNull(1), pt?.tyresPressurePsi?.getOrNull(1), Modifier.weight(1f))
            }
        }

        Button(
            onClick = onOpenRaceMode,
            colors = ButtonDefaults.buttonColors(containerColor = F1Colors.PanelAlt),
            modifier = Modifier.fillMaxWidth().height(50.dp).border(1.dp, F1Colors.Red)
        ) {
            Text(
                "ABRIR HUD MODO CORRIDA (TELA CHEIA)",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(F1Colors.Panel)
            .border(1.dp, F1Colors.Border)
            .padding(12.dp)
    ) {
        Text(title, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun TelemetryProgressBar(label: String, value: Float, color: Color) {
    val pct = (value.coerceIn(0f, 1f) * 100).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("$pct%", color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(F1Colors.Bg)
                .border(1.dp, F1Colors.Border)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun TyreBox(label: String, inner: Int?, surf: Int?, psi: Float?, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(F1Colors.Bg)
            .border(1.dp, F1Colors.Border)
            .padding(10.dp)
    ) {
        Text(label, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = inner?.let { "$it°C" } ?: "---",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )
        Text(
            text = "Sup: ${surf?.let { "$it°C" } ?: "--"} | ${psi?.let { "%.1f".format(it) } ?: "--"} PSI",
            color = F1Colors.Muted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
        )
    }
}
