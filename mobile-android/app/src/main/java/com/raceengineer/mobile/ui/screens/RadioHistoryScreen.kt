package com.raceengineer.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceengineer.mobile.engineer.EngineerEvent
import com.raceengineer.mobile.engineer.EngineerEventPriority
import com.raceengineer.mobile.ui.RaceEngineerUiState
import com.raceengineer.mobile.ui.theme.F1Colors
import com.raceengineer.mobile.voice.SpeechRecognitionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_COMMANDS = listOf(
    "Condição dos pneus",
    "Temperatura do motor",
    "Quanto combustível tenho",
    "Como está o desgaste",
    "Quando devo parar",
    "Melhor volta",
    "Como está meu ritmo",
    "ERS",
    "Condição dos freios",
    "Situação do carro",
    "Posição",
    "Chuva"
)

@Composable
fun RadioHistoryScreen(
    state: RaceEngineerUiState,
    onPushToTalkClick: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onTestRadio: () -> Unit,
    onClearHistory: () -> Unit
) {
    val isListening = state.speechState.state == SpeechRecognitionState.LISTENING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(F1Colors.Bg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("ENGENHEIRO DE VOZ OFFLINE // RÁDIO", color = F1Colors.Red, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)

        // Push-to-Talk & Vosk Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(F1Colors.Panel)
                .border(1.dp, F1Colors.Border)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPushToTalkClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) F1Colors.Emerald else F1Colors.Red
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = if (isListening) Color.Black else Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isListening) "OUVINDO COMANDO... TOQUE PARA PARAR" else "FALAR COM O ENGENHEIRO (VOSK OFFLINE)",
                    color = if (isListening) Color.Black else Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
            }

            Text(
                "Status Vosk: ${state.speechState.statusDetail}",
                color = F1Colors.Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )

            if (state.speechState.partialText.isNotBlank()) {
                Text(
                    "Ouvindo: \"${state.speechState.partialText}\"",
                    color = F1Colors.Emerald,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            state.lastCommandResult?.let { cmd ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(F1Colors.Bg)
                        .border(1.dp, F1Colors.Border)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Reconhecido: \"${cmd.rawTranscript}\" → ${cmd.intent.labelPt}", color = F1Colors.Amber, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("Resposta: \"${cmd.spokenResponse}\"", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }

        // Quick Deterministic Commands Strip (1-tap access during driving or without Vosk model)
        Text("PERGUNTAS RÁPIDAS (1 TOQUE)", color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_COMMANDS.forEach { cmd ->
                Box(
                    modifier = Modifier
                        .background(F1Colors.PanelAlt)
                        .border(1.dp, F1Colors.Border)
                        .clickable { onQuickCommand(cmd) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(cmd, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onTestRadio, modifier = Modifier.weight(1f)) {
                Text("TESTAR TTS", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onClearHistory, modifier = Modifier.weight(1f)) {
                Text("LIMPAR LOG", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        if (state.radioHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(F1Colors.Panel)
                    .border(1.dp, F1Colors.Border)
                    .padding(20.dp)
            ) {
                Text(
                    "Nenhuma comunicação registrada ainda. Use o botão Falar ou as Perguntas Rápidas acima.",
                    color = F1Colors.Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.radioHistory, key = { it.id }) { event ->
                    RadioEventCard(event)
                }
            }
        }
    }
}

@Composable
private fun RadioEventCard(event: EngineerEvent) {
    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestampEpochMs))
    val prioColor = when (event.priority) {
        EngineerEventPriority.CRITICAL -> F1Colors.Red
        EngineerEventPriority.HIGH -> F1Colors.Amber
        EngineerEventPriority.MEDIUM -> F1Colors.Emerald
        EngineerEventPriority.LOW -> F1Colors.Muted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(F1Colors.Panel)
            .border(1.dp, F1Colors.Border)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "${event.priority.labelPt} • ${event.category.labelPt.uppercase()}",
                color = prioColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Text(timeStr, color = F1Colors.Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
        Text(
            "\"${event.message}\"",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
        Text(
            event.triggerCondition,
            color = F1Colors.Muted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
    }
}
