# Arquitetura — Libras Connect

O **Libras Connect** adota **Clean Architecture Simplificada + MVVM com Unidirectional Data Flow (UDF)** em módulo único (`:app`), priorizando baixo acoplamento, testabilidade e velocidade de evolução do MVP sem abstrações desnecessárias.

## Separação de Responsabilidades

1. **Apresentação (`presentation/`):** telas Jetpack Compose fiéis à referência visual oficial (`docs/design/`) e `ViewModel` expondo estado imutável via `StateFlow`. Não acessa diretamente `BluetoothGatt`, `TextToSpeech` ou `Vibrator`.
2. **Domínio (`domain/`):** modelos puros Kotlin (`ConnectionState`, `GloveMessage`), parser de payload (`GloveMessageParser`) e contratos independentes do Android (`BleGloveClient`, `GloveRepository`, e na Etapa 05 os contratos de áudio/vibração).
3. **Dados (`data/`):** `BleGloveRepository` recebe eventos do `BleGloveClient` (real ou simulado), decodifica o texto pronto e **substitui integralmente** o estado da última mensagem. Sem banco de dados local nem backend remoto.
4. **Plataforma (`platform/`):** implementações concretas das APIs Android (BLE nativo na Etapa 04; `TextToSpeech` `pt-BR` e `VibratorManager`/`Vibrator` na Etapa 05).
5. **Injeção de Dependências (`di/`):** `AppContainer` manual instanciado na `LibrasConnectApp`, eliminando boilerplate e tempo extra de compilação no MVP.

## Diagrama de Camadas

```mermaid
flowchart TD
    UI["Apresentacao (Compose + ViewModel)"] --> Repo["GloveRepository (Dominio)"]
    UI -->|"Somente por clique do usuario"| Feedback["SpeechFeedbackCoordinator (Etapa 05)"]
    Repo --> ImplRepo["BleGloveRepository (Dados)"]
    ImplRepo --> Parser["GloveMessageParser (Dominio)"]
    ImplRepo --> BleContract["BleGloveClient (Contrato)"]
    BleReal["AndroidBleGloveClient (Etapa 04)"] -.-> BleContract
    BleSim["SimulatedBleGloveClient (Desenvolvimento)"] -.-> BleContract
```

## Regras Arquiteturais Invioláveis

- **Reconhecimento exclusivo no ESP32:** o app nunca analisa sensores, gestos, movimentos nem tenta montar palavras a partir de letras recebidas.
- **Substituição integral da mensagem:** toda nova mensagem válida substitui completamente o texto atualmente exibido (`A` -> `B` -> `CASA`).
- **Áudio exclusivamente sob demanda:** o recebimento de mensagens via Bluetooth/fonte simulada nunca dispara `TextToSpeech` automaticamente.
- **Vibração vinculada ao estado real do TTS:** inicia no callback real de início da fala e encerra imediatamente em conclusão, erro, interrupção ou cancelamento (nunca por temporizador estimado).
