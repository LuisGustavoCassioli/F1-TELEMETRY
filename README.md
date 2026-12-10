# Race Engineer — F1 25 Telemetry & Voice Race Engineer

[![CI](https://github.com/LuisGustavoCassioli/F1-TELEMETRY/actions/workflows/ci.yml/badge.svg)](https://github.com/LuisGustavoCassioli/F1-TELEMETRY/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/LuisGustavoCassioli/F1-TELEMETRY)](https://github.com/LuisGustavoCassioli/F1-TELEMETRY/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

Plataforma **open source**, **100% local e gratuita** de engenharia de corrida, telemetria em tempo real, estratégia e engenheiro de pista por voz em português brasileiro para **EA SPORTS F1 25** (Xbox Series S / PlayStation / PC).

Sem nuvem, sem Docker, sem assinaturas e sem APIs pagas de IA — toda a interpretação de telemetria, comandos de voz, alertas e recomendações de setup é **determinística**.

---

## Plataformas Disponíveis (100% Paridade)

1. **Web / PC + Mobile PWA (`backend/` + `frontend/`):**
   - Backend Java 21 + Spring Boot 3.3 + SQLite + Receptor UDP (`DatagramSocket`, porta `20777`).
   - Dashboard React 18 + TypeScript + Tailwind CSS + Recharts, acessível no PC e no celular via Wi-Fi local.
2. **Android Standalone (`mobile-android/`):**
   - Aplicativo nativo em Kotlin + Jetpack Compose + Room + Foreground Service.
   - Recebe UDP diretamente do console na rede Wi-Fi, sem depender de PC.
   - Reconhecimento de voz offline via **Vosk (`vosk-model-small-pt-0.3`)** + síntese de voz offline via **Android TextToSpeech (`pt-BR`)**.

---

## Principais Funcionalidades

- **Decodificação Multi-Simulador (Auto-Detecção UDP na porta `20777`):**
  - **EA SPORTS F1 25 (Format 2025, Little-Endian):** `Session (ID 1)`, `Lap Data (ID 2)`, `Event (ID 3)`, `Participants (ID 4)`, `Car Setups (ID 5)`, `Car Telemetry (ID 6)`, `Car Status (ID 7)`, `Car Damage (ID 10)`, `Session History (ID 11)` e `Tyre Sets (ID 12)`.
  - **Forza Motorsport & Forza Horizon 4/5 (Data Out UDP):** auto-detecção para `Sled (232B)`, `FM Car Dash (311B)` e `FH4/5 Car Dash (324B)` — velocidade, RPM, marchas, pedais, temperatura de pneus (°F → °C), combustível e tempos de volta integrados ao Dashboard e ao Voice Engineer.
- **Análise de Voltas & Volta Teórica (`Session History` ID 11):**
  - Histórico completo de voltas da sessão, setores S1/S2/S3, validade de track limits, melhor volta teórica (`S1 + S2 + S3`), potencial de ganho, gráfico de ritmo e stints de pneus.
- **Voice Engineer 2.0 (Engenheiro de Pista Proativo em `pt-BR`):**
  - Alertas com controle de estado e histerese térmica (Motor, Freios, Carcaça dos Pneus), filtragem de voltas inválidas/pit-lane, fila com prioridades (`CRITICAL` interrompe inferiores) e perfil **RACE MODE**.
- **Rádio Interativo (Push-to-Talk + 12 Comandos Rápidos):**
  - Pergunte por voz (ou em 1 clique) sobre temperatura/desgaste de pneus, combustível, ERS, freios, motor, danos, posição/gaps, ritmo, clima, setup ou estratégia de box.
- **Engenharia & Estratégia de Corrida:**
  - Consumo médio por volta, autonomia de combustível, taxa de desgaste de pneus, janela de pit stop, estratégia de ERS, integridade aerodinâmica/mecânica e tendência de ritmo em voltas válidas.
- **Recomendação de Setup Pré-Sessão (Offline):**
  - Catálogo curado de setups F1 25 filtrado por pista, sessão (`RACE`, `QUALIFYING`, `TIME_TRIAL`), clima (`DRY`/`WET`), controle/volante e estilo de pilotagem + inspetor ao vivo do **Packet ID 5**.

---

## Estrutura do Repositório

```text
F1-TELEMETRY/
├── backend/            # Java 21 + Spring Boot 3.3 + SQLite + Decoders F1 25 + Estratégia/Setup/Comandos
├── frontend/           # React 18 + TypeScript + Vite + Tailwind + Web Speech API + PWA
├── mobile-android/     # App Android nativo Kotlin + Jetpack Compose + Vosk Offline + UDP direto
├── docs/               # Documentação de arquitetura e especificações
├── CONTRIBUTING.md     # Guia de contribuição
├── LICENSE             # Licença MIT
└── README.md
```

---

## Como Executar no PC (Web + Backend)

### Pré-requisitos
- **Java 21 LTS** (`java -version`) — o Maven Wrapper (`mvnw.cmd`) já está incluso em `backend/`.
- **Node.js 20+** e **npm** (`node -v`).

### 1. Iniciar o Backend (API + WebSocket + Receptor UDP `20777`)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
- API REST & WebSocket: `http://localhost:8080`
- Receptor UDP F1 25: `0.0.0.0:20777`
- Banco local SQLite: `backend/race_engineer.db` (criado automaticamente)

### 2. Iniciar o Frontend (Dashboard Web / Mobile PWA)
```powershell
cd frontend
npm install
npm run dev
```
- Acesse no PC: `http://localhost:5173`
- Acesse no celular (mesmo Wi-Fi): `http://<IP-DO-SEU-PC>:5173`

---

## Como Compilar o Aplicativo Android (`mobile-android/`)

Abra a pasta `mobile-android/` no **Android Studio** ou rode via terminal:
```powershell
cd mobile-android
.\gradlew.bat testDebugUnitTest assembleDebug
```
O APK gerado ficará em `mobile-android/app/build/outputs/apk/debug/app-debug.apk`.
Para distribuição pública, baixe ou publique o APK na aba **Releases** do GitHub.

---

## Configuração do EA SPORTS F1 25 (Xbox / PlayStation / PC)

No menu do jogo: **Settings → Telemetry Settings**:
- **UDP Telemetry:** `On`
- **UDP Broadcast Mode:** `Off`
- **UDP IP Address:** IPv4 local do seu PC (ou do seu celular, se usar o APK standalone)
- **UDP Port:** `20777`
- **UDP Send Rate:** `60Hz` (ou `20Hz` / `30Hz`)
- **UDP Format:** `2025`
- **Your Telemetry:** `Public`

### Firewall no Windows (se os pacotes ficarem em 0)
Execute no **PowerShell como Administrador**:
```powershell
New-NetFirewallRule -DisplayName "Race Engineer F1 25 UDP" `
  -Direction Inbound -Protocol UDP -LocalPort 20777 -Action Allow
```

---

## Testes Automatizados

```powershell
# Backend (JUnit 5)
cd backend; .\mvnw.cmd test

# Frontend (Vitest + Build)
cd frontend; npm test; npm run build

# Android (JUnit 4)
cd mobile-android; .\gradlew.bat testDebugUnitTest
```

---

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE) para mais detalhes.
