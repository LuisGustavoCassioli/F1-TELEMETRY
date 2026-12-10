## Descrição

Explique de forma objetiva o que este Pull Request altera e qual problema resolve.

## Tipo de alteração

- [ ] Correção de bug (`fix`)
- [ ] Nova funcionalidade (`feat`)
- [ ] Refatoração / melhoria técnica (`refactor`)
- [ ] Documentação (`docs`)
- [ ] CI / Infraestrutura (`ci` / `chore`)

## Áreas afetadas

- [ ] Backend (`backend/`)
- [ ] Frontend Web (`frontend/`)
- [ ] Aplicativo Android (`mobile-android/`)
- [ ] Documentação (`README.md`, `docs/`)

## Checklist antes de enviar

- [ ] Não inclui serviços pagos, chaves privadas, arquivos pessoais (`local.properties`, `*.db`) ou binários (`*.apk`).
- [ ] Respeita o protocolo oficial UDP (sem fabricar valores quando a telemetria está ausente).
- [ ] Testes executados e aprovados:
  - [ ] Backend: `cd backend && ./mvnw test`
  - [ ] Frontend: `cd frontend && npm test && npm run build`
  - [ ] Android: `cd mobile-android && gradle testDebugUnitTest assembleDebug`
