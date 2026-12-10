# Race Engineer Mobile — App Android Nativo (Standalone)

Aplicativo Android nativo em **Kotlin + Jetpack Compose** que recebe telemetria UDP do **EA SPORTS F1 25** diretamente do console (Xbox / PlayStation / PC) na rede Wi-Fi local — **100% independente de computador**, gratuito, offline e sem APIs pagas de IA.

---

## Arquitetura & Funcionalidades

```text
EA SPORTS F1 25 (Xbox / PlayStation / PC)
   ──► UDP porta 20777 direto para o IP Wi-Fi do celular
   ──► TelemetryForegroundService + UdpTelemetryReceiver (DatagramSocket + ConnectionMonitor)
   ──► TelemetryPacketDispatcher + Decoders F1 25 Format 2025 (Little-Endian)
         • Session (ID 1), LapData (ID 2), Event (ID 3), Participants (ID 4)
         • CarSetups (ID 5), CarTelemetry (ID 6), CarStatus (ID 7)
         • CarDamage (ID 10), SessionHistory (ID 11), TyreSets (ID 12)
   ──► TelemetryStateRepository + Room DB (persistência local)
   ──► RaceStrategyEngine (combustível, desgaste, janela de box, ERS, ritmo, danos)
   ──► SetupRecommendationEngine (catálogo offline assets/setups_f125.json)
   ──► OfflineSpeechRecognizer (Vosk vosk-model-small-pt-0.3, Push-to-Talk)
   ──► VoiceCommandInterpreter (14 intenções determinísticas em pt-BR)
   ──► EngineerRuleEngine 2.0 + AndroidVoiceEngineer (TextToSpeech offline pt-BR)
   ──► Interface Jetpack Compose (Dashboard, Estratégia, Engenheiro, Setup, Config + HUD)
```

### Destaques
- **Totalmente offline durante a corrida:** UDP local, reconhecimento de voz via Vosk (`pt-BR`), síntese de voz via Android TTS e catálogo de setups embutido.
- **Segundo plano confiável:** `TelemetryForegroundService` mantém a recepção UDP ativa com notificação persistente.
- **Voice Engineer 2.0:** controle de estado com histerese térmica (motor, freios, carcaça dos pneus), filtragem de voltas inválidas/pit-lane e perfil **RACE MODE**.
- **Comandos de voz + 12 atalhos rápidos:** pergunte sobre pneus, desgaste, combustível, ERS, freios, motor, danos, posição, ritmo, clima, setup ou estratégia de box.

---

## Como Compilar e Instalar

### Requisitos
- **Android Studio** (Koala / Ladybug ou superior) ou **JDK 17+** + **Android SDK (API 35)**
- Dispositivo Android com **Android 8.0 (API 26)** ou superior

### Opção 1 — Baixar APK pronto
Baixe o arquivo `.apk` mais recente na aba **Releases** deste repositório no GitHub e instale no seu celular Android.

### Opção 2 — Compilar no Android Studio
1. Abra a pasta `mobile-android/` no **Android Studio** (`File → Open`).
2. Aguarde a sincronização automática do Gradle.
3. Conecte seu celular via USB (com *Depuração USB* ativada) e clique em **Run ▶**, ou gere o APK em:
   - `Build → Build Bundle(s) / APK(s) → Build APK(s)`
   - O APK será gerado em `mobile-android/app/build/outputs/apk/debug/app-debug.apk`.

### Opção 3 — Compilar e Testar via Terminal
```powershell
cd mobile-android
.\gradlew.bat testDebugUnitTest assembleDebug
```

---

## Como Configurar o EA SPORTS F1 25 (Sem PC)

1. Conecte o **celular Android** e o **console/PC** na **mesma rede Wi-Fi**.
2. Abra o **Race Engineer** no celular — o **IPv4 Wi-Fi local do celular** é exibido automaticamente no Dashboard e na aba **Config**.
3. No **EA SPORTS F1 25**, acesse **Settings → Telemetry Settings**:
   - **UDP Telemetry:** `On`
   - **UDP Broadcast Mode:** `Off`
   - **UDP IP Address:** IP do celular exibido no app
   - **UDP Port:** `20777`
   - **UDP Send Rate:** `60Hz` (ou `20Hz` / `30Hz`)
   - **UDP Format:** `2025`
   - **Your Telemetry:** `Public`
4. (Opcional) Para usar a voz em português offline, verifique nas configurações do Android em **Sistema → Idiomas → Conversão de texto em voz** se o pacote **Português (Brasil)** está baixado.
