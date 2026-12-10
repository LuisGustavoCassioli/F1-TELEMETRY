# Voice Engineer 2.0 — Documentação Técnica

O **Voice Engineer** é o módulo determinístico de comunicação por voz do **Race Engineer**, desenvolvido para atuar como um engenheiro de pista objetivo e profissional durante sessões do **EA SPORTS F1 25** (Xbox Series S / PC).

Opera **100% localmente** (custo `R$ 0`), sem Inteligência Artificial, sem APIs pagas e sem serviços em nuvem.

---

## 1. Arquitetura do Módulo

```text
F1 25 (Xbox Series S) ──► UDP (20777) ──► UdpTelemetryReceiver
                                                │
                                                ▼
                                    TelemetryProcessingService
                                    (Session, LapData, CarTelemetry,
                                     CarDamage, Event)
                                                │
                             (Assíncrono - ThreadPoolExecutor limitado)
                                                ▼
                                       EngineerEventService
                                                │
                                                ▼
                                    EngineerRuleEngine (2.0)
                            (Controle por Estado + Histerese + Validação
                             Rigorosa de Voltas/Setores + RACE_MODE)
                                                │
                                  WebSocket (/ws/engineer)
                                                ▼
                                   VoiceProvider (React Context)
                                                │
                                                ▼
                          VoiceQueue (Máx. 3 pendentes + TTL + Deduplicação)
                                                │
                                                ▼
                       VoiceEngineer (Web Speech API + Watchdog 12s)
```

---

## 2. Critérios Térmicos F1 25 (Origem dos Limites Configuráveis)

Com base na especificação binária oficial do **EA SPORTS F1 25** (`PacketCarTelemetryData`, ID 6, 60 bytes/carro, Little-Endian) e na análise real de 13 voltas no circuito de Baku:

- **Ordem das 4 rodas na especificação F1 25**: `[0] Traseiro Esquerdo (RL)`, `[1] Traseiro Direito (RR)`, `[2] Dianteiro Esquerdo (FL)`, `[3] Dianteiro Direito (FR)`.
- **Temperatura do Motor (`m_engineTemperature`, `uint16`, °C)**:
  - Em carga de corrida no F1 25 (especialmente na reta de 2,2 km de Baku ou em vácuo), o motor opera normalmente entre **115 °C e 130 °C** (`127 °C` é faixa operacional normal).
  - **Limite padrão configurável**: `135 °C` (alerta inicial `HIGH`), agravamento em `+6 °C` (`CRITICAL`), normalização por histerese em `-7 °C` (`<= 128 °C`).
- **Temperatura dos Freios (`m_brakesTemperature[4]`, `uint16`, °C)**:
  - Discos de carbono-carbono no F1 25 atingem picos transitórios normais de **900 °C a 1000 °C** em freadas fortes como as Curvas 1 e 3 de Baku.
  - **Limite padrão configurável**: `1050 °C` (alerta inicial `HIGH`), agravamento em `+80 °C` (`CRITICAL`), normalização por histerese em `-150 °C` (`<= 900 °C`).
- **Temperatura dos Pneus (`m_tyresInnerTemperature[4]` vs `m_tyresSurfaceTemperature[4]`, `uint8`, °C)**:
  - A temperatura **superficial** varia bruscamente em retas longas (resfriamento aerodinâmico em Baku para 42–70 °C) ou em travadas de roda.
  - O **Voice Engineer 2.0** utiliza a **temperatura interna/carcaça (`m_tyresInnerTemperature`)** como métrica principal (usando superfície apenas como fallback se carcaça estiver zerada).
  - **Limites padrão configuráveis**:
    - Alta: `108 °C` (agravamento `+6 °C`, normalização `-5 °C`).
    - Baixa: `65 °C` (avaliada **somente após aquecimento**, a partir da volta 2, acima de 600 m de pista, velocidade `>= 100 km/h`, fora de boxes e sem Safety Car).
    - Desequilíbrio térmico: `15 °C` entre carcaças (avaliado somente após aquecimento, histerese `-4 °C`).

---

## 3. Regras de Controle por Estado, Setores e Fila (2.0)

1. **Zero narração de pilotagem**: Eventos automáticos de frenagem forte, aceleração plena, limite de velocidade e variações normais de pedais foram removidos da comunicação por voz (continuam visíveis no Dashboard e em Live Telemetry).
2. **Controle por Estado (Máquina de Estados)**: Alertas térmicos e de desgaste disparam **1 única vez** ao cruzar o limite; não se repetem enquanto a condição persistir; disparam novamente apenas em **agravamento significativo** e emitem **normalização** ao retornar abaixo do limite com histerese.
3. **Validação Rigorosa de Voltas e Setores**:
   - Exclui automaticamente voltas com `m_currentLapInvalid = 1`, voltas com passagem nos boxes (`m_pitStatus > 0`), voltas sob Safety Car/VSC e a volta de abertura/saída dos boxes.
   - Exige setores completos (`>= 10s`) e voltas válidas (`>= 40s`), descartando deltas anômalos (`> 10s` em setor ou `> 15s` em volta) que não representam ritmo comparável.
   - Reseta integralmente referências ao trocar `m_sessionUID`.
4. **Fila de Mensagens Estrita**:
   - Máximo de **3 mensagens pendentes**, TTL curto (`LOW` 5s, `MEDIUM` 8s, `HIGH` 12s, `CRITICAL` 18s).
   - Mensagens `LOW` nunca acumulam enquanto o engenheiro está falando ou com fila ocupada.
   - Cancelamento automático da fila ao receber `session.ended`, desconexão do jogo (`gameConnected = false`) ou desconexão do WebSocket.
   - Watchdog de `12s` recupera automaticamente a fila caso o navegador congele a `speechSynthesis` em segundo plano.
5. **Perfil `RACE_MODE` (Padrão)**:
   - Bloqueia mensagens `LOW`.
   - Suprime mensagens `MEDIUM` durante trechos de pilotagem intensa (`|steer| > 0.22` ou `brake > 0.40`).
   - Mantém alertas de segurança, bandeiras e problemas técnicos graves (`HIGH` e `CRITICAL`).

---

## 4. Instalação de Vozes `pt-BR` no Windows 11 e Limitações da Web Speech API

- **Configurações padrão**: `pt-BR`, velocidade `1.0`, pitch `0.95`, volume `0.85`.
- **Instalar voz pt-BR no Windows 11**: *Configurações → Hora e idioma → Fala → Gerenciar vozes → Adicionar vozes → Português (Brasil)*. Depois reinicie o navegador (Microsoft Edge ou Google Chrome) e clique em **Atualizar Vozes** em **Settings**.
- **Limitações**:
  - Navegadores exigem 1 clique inicial (**Ativar Voz do Engenheiro** ou **Testar Voz**) por política de autoplay.
  - Minimizar completamente a janela do navegador pode fazer o sistema operacional desacelerar a `speechSynthesis`; mantenha a janela aberta em segundo plano ou no **Modo Corrida**.
