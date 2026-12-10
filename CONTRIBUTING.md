# Contribuindo com o Race Engineer (F1 25)

Obrigado pelo interesse em contribuir! Este projeto é **100% open source, gratuito, local e determinístico** (sem nuvem, sem Docker obrigatório e sem APIs pagas de IA).

## Princípios do Projeto
- **Zero custo / 100% local:** não introduza serviços pagos, APIs de nuvem ou chaves privadas.
- **Telemetria real:** nunca fabrique valores quando o pacote UDP não estiver disponível.
- **Protocolo oficial:** respeite os offsets binários oficiais Little-Endian do **EA SPORTS F1 25 (Format 2025)**.
- **Testes antes do PR:** toda alteração em decoders, regras de voz, estratégia ou setup deve vir acompanhada de testes automatizados.

## Como Rodar os Testes Localmente

### 1. Backend (Java 21 + Spring Boot)
```powershell
cd backend
.\mvnw.cmd test
```

### 2. Frontend Web / PWA (React + TypeScript + Vite)
```powershell
cd frontend
npm install
npm test
npm run build
```

### 3. Aplicativo Android Standalone (Kotlin + Jetpack Compose)
```powershell
cd mobile-android
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Fluxo de Pull Request
1. Faça um fork do repositório e crie uma branch descritiva (`feat/meu-recurso` ou `fix/minha-correcao`).
2. Mantenha commits focados e limpos (nunca suba `*.apk`, `local.properties`, `*.db`, `build/`, `target/` ou `node_modules/`).
3. Execute os testes das áreas afetadas.
4. Abra o Pull Request descrevendo claramente o problema resolvido ou a funcionalidade adicionada.
