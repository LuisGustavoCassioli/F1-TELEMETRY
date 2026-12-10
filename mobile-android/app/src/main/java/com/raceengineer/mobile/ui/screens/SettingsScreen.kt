package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceengineer.mobile.engineer.EngineerCommunicationProfile
import com.raceengineer.mobile.ui.RaceEngineerUiState
import com.raceengineer.mobile.ui.theme.F1Colors

@Composable
fun SettingsScreen(
    state: RaceEngineerUiState,
    onStartReceiver: (Int) -> Unit,
    onStopReceiver: () -> Unit,
    onToggleForeground: (Boolean) -> Unit,
    onRefreshIp: () -> Unit,
    onSelectProfile: (EngineerCommunicationProfile) -> Unit,
    onUpdateVoiceAudio: (rate: Float, volume: Float) -> Unit,
    onReloadVosk: () -> Unit,
    onResetStats: () -> Unit
) {
    var portInput by remember(state.udpPort) { mutableStateOf(state.udpPort.toString()) }
    val diag = state.diagnostics

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(F1Colors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("CONFIGURAÇÕES UDP, VOZ & DIAGNÓSTICO", color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)

        // Phone IP Card (Direct Xbox -> Phone setup, ZERO PC)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Red)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("IP WI-FI DESTE CELULAR (DIGITE NO XBOX SERIES S)", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text(
                state.phoneWifiIp,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp
            )
            Text(
                "No F1 25 (Xbox) → Configurações → Telemetria:\n• Telemetria UDP: Ligado | Broadcast: Desligado\n• IP UDP: ${state.phoneWifiIp} | Porta: ${state.udpPort}\n• Taxa: 60Hz | Formato: 2025",
                color = F1Colors.Text,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            OutlinedButton(onClick = onRefreshIp, modifier = Modifier.fillMaxWidth()) {
                Text("ATUALIZAR IP DO WI-FI", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        // Connection & Decoding Diagnostics Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("DIAGNÓSTICO DE RECEPÇÃO & DECODIFICAÇÃO", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            DiagLine("Conexão Real", if (diag.gameConnected) "CONECTADO (${diag.packetsPerSecond} pkt/s)" else "DESCONECTADO")
            DiagLine("Formato Detectado", diag.detectedFormat?.toString() ?: "Nenhum")
            DiagLine("Decodificação", diag.decodingStatus)
            DiagLine("Pacotes Válidos / Inválidos", "${diag.validPackets} / ${diag.invalidPackets}")
            DiagLine("Último Pacote", diag.lastPacketTypeName ?: "---")
        }

        // UDP Receiver & Foreground Service Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("RECEPTOR UDP & SEGUNDO PLANO", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)

            OutlinedTextField(
                value = portInput,
                onValueChange = { portInput = it.filter { ch -> ch.isDigit() } },
                label = { Text("Porta UDP (Padrão 20777)", fontFamily = FontFamily.Monospace) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val port = portInput.toIntOrNull()?.coerceIn(1024, 65535) ?: 20777
                        if (state.receiverListening) onStopReceiver() else onStartReceiver(port)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.receiverListening) F1Colors.Red else F1Colors.Emerald
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (state.receiverListening) "PARAR UDP" else "INICIAR UDP",
                        color = if (state.receiverListening) Color.White else Color.Black,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                OutlinedButton(onClick = onResetStats, modifier = Modifier.weight(1f)) {
                    Text("ZERAR PACOTES", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.Bg)
                    .border(1.dp, F1Colors.Border)
                    .clickable { onToggleForeground(!state.foregroundServiceEnabled) }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("SERVIÇO EM SEGUNDO PLANO (NOTIFICAÇÃO)", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text(
                    if (state.foregroundServiceEnabled) "ATIVO" else "DESLIGADO",
                    color = if (state.foregroundServiceEnabled) F1Colors.Emerald else F1Colors.Muted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            if (state.receiverError != null) {
                Text(state.receiverError, color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        // Voice Audio & Offline Speech Model Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("VOZ TTS OFFLINE & VOSK (PT-BR)", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Text(
                "Voz TTS: ${state.voiceStatus.activeVoiceName ?: "---"} (${if (state.voiceStatus.offlineVoiceVerified) "Offline OK" else "Verificar pacote offline"})",
                color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp
            )
            if (state.voiceStatus.error != null) {
                Text(state.voiceStatus.error, color = F1Colors.Amber, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }

            Text("Volume: ${(state.voiceStatus.speechVolume * 100).toInt()}%", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Slider(
                value = state.voiceStatus.speechVolume,
                onValueChange = { onUpdateVoiceAudio(state.voiceStatus.speechRate, it) },
                valueRange = 0f..1f
            )

            Text("Velocidade da Fala: ${"%.2f".format(state.voiceStatus.speechRate)}x", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Slider(
                value = state.voiceStatus.speechRate,
                onValueChange = { onUpdateVoiceAudio(it, state.voiceStatus.speechVolume) },
                valueRange = 0.7f..1.4f
            )

            Text("Modelo Vosk: ${state.speechState.statusDetail}", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            OutlinedButton(onClick = onReloadVosk, modifier = Modifier.fillMaxWidth()) {
                Text("RECARREGAR MODELO VOSK OFFLINE", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        // Voice Engineer Profile Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("PERFIL DO VOICE ENGINEER", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            EngineerCommunicationProfile.entries.forEach { profile ->
                val selected = state.ruleConfig.profile == profile
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) F1Colors.PanelAlt else F1Colors.Bg)
                        .border(1.dp, if (selected) F1Colors.Red else F1Colors.Border)
                        .clickable { onSelectProfile(profile) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        profile.labelPt,
                        color = if (selected) Color.White else F1Colors.Muted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 12.sp
                    )
                    if (selected) {
                        Text("ATIVO", color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text(value, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}
