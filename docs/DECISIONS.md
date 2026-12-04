# Registro de Decisões Arquiteturais (ADRs)

Este arquivo registra as decisões técnicas relevantes do **Libras Connect** em formato enxuto.

### Padrão para novos ADRs

```markdown
## ADR-XXX — Título curto da decisão
- **Data:** AAAA-MM-DD
- **Status:** Aceita | Substituída | Proposta
- **Contexto:** Problema técnico ou restrição que motivou a decisão.
- **Decisão:** Alternativa escolhida.
- **Consequências:** Benefícios, limitações aceitas e impactos futuros.
```

---

## ADR-001 — Plataforma Exclusivamente Android Nativo (Kotlin + Jetpack Compose)
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** O projeto demanda integração confiável com BLE, TextToSpeech em `pt-BR` e controle preciso de vibração, com foco em um MVP funcional rápido para testes com ESP32.
- **Decisão:** Desenvolver exclusivamente em Android nativo utilizando Kotlin e Jetpack Compose.
- **Consequências:** Acesso direto às APIs de hardware (`BluetoothGatt`, `TextToSpeech`, `VibratorManager`) sem pontes ou wrappers terceiros; menor latência e menor complexidade de build.

## ADR-002 — Comunicação BLE Desacoplada por Contrato com Suporte a Fonte Simulada
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** Os parâmetros definitivos do firmware ESP32 serão refinados posteriormente, mas o desenvolvimento da interface e das regras do aplicativo não deve ficar bloqueado pelo hardware físico.
- **Decisão:** Isolar a origem de dados atrás da interface `BleGloveClient`, permitindo alternar entre `SimulatedBleGloveClient` (desenvolvimento) e `AndroidBleGloveClient` (BLE nativo).
- **Consequências:** UI, fluxo de mensagens, TTS e vibração podem ser validados integralmente sem a luva física; integração BLE real entra de forma plugável na Etapa 04.

## ADR-003 — TTS Nativo Sob Demanda com Vibração no Smartphone Sincronizada ao Estado Real
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** O feedback tátil deve acompanhar a fala de forma fiel sem depender de hardware vibratório na luva e sem disparar áudio automaticamente a cada mensagem recebida.
- **Decisão:** Utilizar Android `TextToSpeech` (`pt-BR`) disparado exclusivamente por ação do usuário e controlar o `VibratorManager`/`Vibrator` do smartphone a partir dos callbacks reais de `UtteranceProgressListener` (`onStart`, `onDone`, `onError`, `onStop`).
- **Consequências:** Elimina imprecisão de temporizadores estimados e evita disparos indesejados ao receber sinais. Exige cancelamento redundante no ciclo de vida para nunca deixar a vibração ativa em segundo plano.

## ADR-004 — Clean Architecture Simplificada em Módulo Único com Injeção Manual
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** O aplicativo é de pequeno porte e prioriza entrega ágil de um MVP limpo, sem complexidade arquitetural excessiva.
- **Decisão:** Organizar o projeto em um único módulo `:app` com pacotes por camada (`domain`, `data`, `platform`, `presentation`, `di`) e utilizar um `AppContainer` manual em vez de frameworks de DI (Hilt/Dagger) ou banco de dados local.
- **Consequências:** Build rápido, zero dependências externas desnecessárias e alta testabilidade por injeção via construtor.

## ADR-005 — Reconhecimento Exclusivo no ESP32 e Substituição Integral das Mensagens
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** É necessário manter clara a divisão entre o processamento embarcado na luva e a apresentação no aplicativo.
- **Decisão:** O ESP32 é inteiramente responsável por ler sensores, reconhecer sinais e enviar o resultado pronto. No aplicativo, cada nova mensagem recebida substitui integralmente o texto exibido (ex.: `A` -> `B` -> `CASA`), nunca concatenando ou formando palavras.
- **Consequências:** Mantém o domínio do aplicativo simples, determinístico e livre de lógica duplicada do firmware.

## ADR-006 — Referência Visual Oficial do Stitch como Contrato de UI
- **Data:** 2026-12-04
- **Status:** Aceita
- **Contexto:** O aplicativo possui uma referência visual oficial criada no Stitch que ainda será adicionada ao repositório.
- **Decisão:** Reservar `docs/design/` para a imagem de referência e não inventar layout alternativo antes do arquivo estar disponível.
- **Consequências:** Evita retrabalho de UI e assegura fidelidade exata de cores, proporções, botões e hierarquia na Etapa 03.
