# Arquitetura do Sistema — Race Engineer

## 1. Visão Geral

O **Race Engineer** é uma plataforma local de engenharia de corrida e análise de telemetria para simuladores automobilísticos, inicialmente projetada para o **EA SPORTS F1 25** (Xbox Series S / PC).

A plataforma opera 100% localmente no Windows 11, sem custos (`R$ 0`), sem uso de Docker, sem dependência de nuvem e sem APIs de Inteligência Artificial. Toda a decodificação e processamento seguem algoritmos determinísticos e cálculos matemáticos baseados na especificação binária oficial Little-Endian da EA/Codemasters.

---

## 2. Fluxo de Dados em Tempo Real

```text
F1 25 (Xbox Series S / PC)
   │  Datagramas UDP (Little-Endian, porta padrão 20777, 20Hz-120Hz)
   ▼
UdpTelemetryReceiver (Java 21 DatagramSocket)
   │  Bufferização e cópia segura do pacote binário
   ▼
PacketHeaderDecoder & Decoders Especializados
   │  Validação de tamanho oficial (Formato 2025 / 2026) + Extração de Offsets
   ▼
TelemetryProcessingService
   ├──► Persistência Local (Spring Data JPA + Hibernate + SQLite)
   └──► Broadcast WebSocket (/ws/telemetry até 20Hz) + API REST (/api/telemetry/*)
           │
           ▼
Dashboard React + TypeScript + Tailwind CSS + Recharts
```

---

## 3. Especificação Binária F1 25 (Little-Endian)

Todos os pacotes UDP transmitidos pelo EA SPORTS F1 25 iniciam com o cabeçalho `PacketHeader` de **29 bytes**:

| Offset | Tipo C | Tipo Java Decodificado | Campo Oficial | Descrição |
| :--- | :--- | :--- | :--- | :--- |
| `0` | `uint16` | `int` (`Short.toUnsignedInt`) | `m_packetFormat` | `2025` (ou `2026` no Season Pack) |
| `2` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_gameYear` | Ano do jogo (`25`) |
| `3` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_gameMajorVersion` | Versão principal (`X.00`) |
| `4` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_gameMinorVersion` | Versão secundária (`1.XX`) |
| `5` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_packetVersion` | Versão do tipo de pacote |
| `6` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_packetId` | Identificador do pacote (`0` a `16`) |
| `7` | `uint64` | `String` (`Long.toUnsignedString`) | `m_sessionUID` | Identificador único da sessão |
| `15` | `float` | `float` (`buffer.getFloat`) | `m_sessionTime` | Timestamp da sessão em segundos |
| `19` | `uint32` | `long` (`Integer.toUnsignedLong`) | `m_frameIdentifier` | Frame em que o dado foi gerado |
| `23` | `uint32` | `long` (`Integer.toUnsignedLong`) | `m_overallFrameIdentifier` | Frame global sem recuo em flashback |
| `27` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_playerCarIndex` | Índice do carro do jogador (`0`..`21`) |
| `28` | `uint8` | `int` (`Byte.toUnsignedInt`) | `m_secondaryPlayerCarIndex` | Índice do 2º jogador (`255` se inativo) |

### Tamanhos Oficiais dos Pacotes (Formato 2025 — 22 Carros)

| Packet ID | Nome Oficial | Tamanho (Formato 2025) | Tamanho (Season Pack 2026) |
| :--- | :--- | :--- | :--- |
| `0` | **Motion** | `1349` bytes | `1469` bytes |
| `1` | **Session** | `753` bytes | `926` bytes |
| `2` | **Lap Data** | `1285` bytes | `1399` bytes |
| `3` | **Event** | `45` bytes | `45` bytes |
| `4` | **Participants** | `1284` bytes | `1470` bytes |
| `5` | **Car Setups** | `1133` bytes | `1233` bytes |
| `6` | **Car Telemetry** | `1352` bytes | `1472` bytes |
| `7` | **Car Status** | `1239` bytes | `1445` bytes |
| `8` | **Final Classification** | `1042` bytes | `1134` bytes |
| `9` | **Lobby Info** | `954` bytes | `1041` bytes |
| `10` | **Car Damage** | `1041` bytes | `1133` bytes |
| `11` | **Session History** | `1460` bytes | `1460` bytes |
| `12` | **Tyre Sets** | `231` bytes | `231` bytes |
| `13` | **Motion Ex** | `273` bytes | `273` bytes |
| `14` | **Time Trial** | `101` bytes | `104` bytes |
| `15` | **Lap Positions** | `1131` bytes | `1231` bytes |
| `16` | **Car Telemetry 2** | N/A | `245` bytes |

---

## 4. Documentação da API REST & WebSocket

### WebSocket
- **Endpoint**: `ws://localhost:8080/ws/telemetry`
- **Comportamento**: Envia snapshots `ReceiverStatusDto` em tempo real (até 20Hz quando há tráfego UDP e 1Hz em standby).

### Endpoints REST (`http://localhost:8080/api/telemetry`)
- `GET /status`: Retorna o estado completo do receptor UDP, último cabeçalho decodificado, contadores por tipo de pacote e telemetria do jogador.
- `GET /config`: Retorna a configuração UDP persistida no SQLite e a lista de endereços IPv4 locais detectados nas placas de rede do Windows.
- `PUT /config`: Atualiza endereço de bind, porta UDP, formato do protocolo e taxa em Hz, persistindo no SQLite e reiniciando o `DatagramSocket` sem reiniciar a aplicação.
- `POST /receiver/start`: Inicia a escuta UDP.
- `POST /receiver/stop`: Interrompe a escuta UDP.
- `POST /receiver/reset-stats`: Zera os contadores de pacotes e métricas acumuladas.
- `GET /sessions`: Lista as sessões persistidas no banco SQLite (`race_engineer.db`).
- `GET /packet-specs`: Lista todos os pacotes da especificação oficial F1 25 e seus tamanhos em bytes.
