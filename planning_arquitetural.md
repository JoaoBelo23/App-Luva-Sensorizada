# Planejamento Arquitetural — Libras Connect (Etapa 01)

> [!IMPORTANT]
> **Documento de planejamento para revisão e aprovação.** Nenhuma estrutura de código, dependência ou configuração de ambiente foi criada no repositório nesta etapa. A implementação só será iniciada após sua aprovação e o envio da imagem de referência visual oficial.

---

## 1. Análise Inicial do Repositório

A inspeção da pasta raiz `c:\Users\Admin\Downloads\App-Luva-Sensorizada` revelou o seguinte estado:

| Item Verificado | Situação Atual |
| :--- | :--- |
| **Diretório raiz** | Vazio de arquivos de projeto (contém apenas a pasta oculta `.git`). |
| **Branch atual** | `main` (sem commits — `No commits yet`). |
| **Repositório remoto (`origin`)** | `https://github.com/JoaoBelo23/App-Luva-Sensorizada.git`. |
| **Código-fonte / Build** | Nenhum arquivo Android, Gradle, Flutter ou de configuração presente. |
| **Documentação / Assets** | Nenhum arquivo `.md` nem imagem de referência visual presente na pasta. |

> [!WARNING]
> **Pendência crítica identificada:** As instruções definem que a interface deve reproduzir fielmente a *imagem de interface fornecida como referência visual oficial*, porém **nenhuma imagem foi anexada à mensagem nem encontrada no repositório**. Antes de iniciar a implementação da UI, será necessário anexar a imagem ou salvá-la no projeto. Nenhum layout novo será proposto para substituí-la.

---

## 2. Decisões Definitivas e Análise Comparativa de Plataforma

As decisões estratégicas abaixo já estão **consolidadas e fixadas** para o projeto:

- **Plataforma:** Exclusivamente **Android nativo**.
- **Linguagem e UI:** **Kotlin** com **Jetpack Compose**.
- **Comunicação com ESP32:** **Bluetooth Low Energy (BLE)** usando a API nativa do Android (`android.bluetooth.*`).
- **Síntese de voz:** **Android `TextToSpeech`** nativo com prioridade para `pt-BR`.
- **Feedback háptico:** **Vibração do próprio smartphone** (`VibratorManager` / `Vibrator`), sincronizada ao estado real do `TextToSpeech` (não haverá motor vibratório na luva).
- **Prioridade imediata:** Entregar um **MVP funcional para testes reais com o ESP32 ainda hoje**, com código limpo, sem abstrações supérfluas e sem bibliotecas externas desnecessárias.

### Validação técnica: Android Nativo (Kotlin + Compose) vs. Flutter (Dart)

A tabela a seguir registra a comparação técnica solicitada, confirmando o alto alinhamento da escolha definitiva com os objetivos do projeto:

| Critério | Android Nativo (Kotlin + Jetpack Compose) — **Adotado** | Multiplataforma (Flutter + Dart) |
| :--- | :--- | :--- |
| **BLE com ESP32** | Acesso direto a `BluetoothLeScanner`, `BluetoothGatt`, negociação de MTU, CCCD (`0x2902`) e permissões Android 12+. Zero camada intermediária sujeita a bugs de plugin. | Depende de plugins terceiros (`flutter_blue_plus`, etc.) com pontes Platform Channel e maior atrito para depurar erros GATT do Android (ex.: status `133`). |
| **TTS em `pt-BR`** | Uso direto de `android.speech.tts.TextToSpeech` e `UtteranceProgressListener`, dando acesso fiel e imediato aos eventos `onStart`, `onDone`, `onError` e `onStop`. | Plugins de TTS frequentemente abstraem ou atrasam callbacks de estado real, prejudicando a sincronização estrita com a vibração. |
| **Controle de vibração** | Controle determinístico via `VibratorManager` / `VibrationEffect` (início contínuo e `cancel()` instantâneo no término/interrupção da fala). | Plugins hápticos possuem suporte inconsistente a waveforms contínuos e cancelamento sincronizado entre versões do Android. |
| **Velocidade de entrega (MVP hoje)** | Setup único de SDK/Gradle Android, ciclo de build direto e sem ponte nativa para configurar. | Exige SDK Flutter + SDK Android + compatibilização de múltiplos plugins nativos. |
| **Desempenho e footprint** | Binário menor, latência mínima entre evento BLE -> estado -> Compose e acesso direto à API do sistema. | Excelente desempenho de UI, porém com overhead do engine gráfico (Impeller/Skia) desnecessário para alvo exclusivamente Android. |
| **Complexidade arquitetural** | Baixa: uma única linguagem (Kotlin), Coroutines/StateFlow nativos e ciclo de vida previsível (`ViewModel`). | Média: mistura Dart + código nativo/manifests Android para permissões BLE e ajustes de hardware. |
| **Expansão futura (vídeos em Libras)** | Integração direta com Jetpack Media3 (ExoPlayer) e recursos nativos de acessibilidade do Android. | Viável via `video_player`, porém sempre dependente de wrappers externos. |

---

## 3. Arquitetura de Software Recomendada

Para equilibrar **qualidade estrutural** e **entrega rápida do MVP hoje**, a recomendação é **Clean Architecture Simplificada + MVVM com Unidirectional Data Flow (UDF)**.

### Princípios e Justificativas (sem over-engineering)

1. **Módulo único Gradle (`:app`) com fronteiras claras por pacotes:** Criar múltiplos módulos Gradle no primeiro dia atrasa o MVP sem ganho real para um app pequeno. A separação por pacotes bem definidos já garante baixo acoplamento e permite modularização futura se o app crescer.
2. **Sem framework pesado de Injeção de Dependência (Hilt/Dagger) no MVP:** Um `AppContainer` simples (injeção manual por construtor na classe `Application`) entrega 100% da testabilidade e inversão de dependência sem plugins KSP/KAPT, sem annotations mágicas e com compilação mais rápida.
3. **Sem UseCases artificiais de repasse:** Apenas regras que coordenam múltiplos componentes ou carregam lógica real viram classes no domínio (como o `SpeechFeedbackCoordinator`, que garante a sincronia estrita TTS + Vibração, e o `GloveMessageParser`, que sanitiza payloads BLE). Chamadas simples de estado vão direto do `ViewModel` para os contratos.
4. **Sem banco de dados (Room/SQLite) nem backend:** Não há requisito de persistência offline nem API remota. O estado vive em memória via `StateFlow`.
5. **Zero bibliotecas externas além do conjunto oficial AndroidX/Compose/Coroutines:** Reduz riscos de conflito e dependências quebradas no dia dos testes com o ESP32.

### Diagrama de Arquitetura

```mermaid
flowchart TD
    subgraph UI["Camada de Apresentacao (Jetpack Compose)"]
        Screen["LibrasConnectScreen\n(Layout fiel a referencia + Tela Cheia)"]
        VM["LibrasConnectViewModel\n(UiState via StateFlow)"]
    end

    subgraph Domain["Camada de Dominio (Kotlin Puro)"]
        Models["Modelos de Dominio\n(ConnectionState, GloveMessage, SpeechState)"]
        Parser["GloveMessageParser\n(Decodificacao UTF-8 e sanitizacao)"]
        Coord["SpeechFeedbackCoordinator\n(Regra: audio sob demanda + vibracao sincronizada)"]
        Ifaces["Contratos / Interfaces\n(BleGloveClient, SpeechEngine, VibrationController)"]
    end

    subgraph Data["Camada de Dados (Memoria / Fluxo Reativo)"]
        Repo["BleGloveRepository\n(Orquestra BLE -> GloveMessage)"]
    end

    subgraph Platform["Camada de Plataforma (Android APIs)"]
        BLE["AndroidBleGloveClient\n(BluetoothLeScanner + BluetoothGatt)"]
        TTS["AndroidTtsEngine\n(TextToSpeech pt-BR + UtteranceProgressListener)"]
        Vib["AndroidVibrationController\n(VibratorManager / Vibrator)"]
    end

    ESP32["Hardware ESP32\n(Luva_Libras via BLE)"]

    Screen -->|"Acoes do usuario"| VM
    VM -->|"UiState reativo"| Screen

    VM -->|"Conectar / Desconectar"| Repo
    VM -->|"Falar / Parar (somente por clique)"| Coord

    Repo -->|"Usa"| Parser
    Repo -->|"Comanda e observa"| Ifaces
    Coord -->|"Orquestra estado real"| Ifaces

    BLE -.->|"Implementa BleGloveClient"| Ifaces
    TTS -.->|"Implementa SpeechEngine"| Ifaces
    Vib -.->|"Implementa VibrationController"| Ifaces

    ESP32 <-->|"GATT Notify (UTF-8)"| BLE
```

### Regra arquitetural crítica de isolamento

- O fluxo **BLE -> `BleGloveRepository` -> `LibrasConnectViewModel` -> UI** atualiza exclusivamente o texto exibido e o indicador de conexão. Ele **não tem referência** ao `SpeechFeedbackCoordinator`.
- O fluxo **UI (botão de áudio) -> `LibrasConnectViewModel` -> `SpeechFeedbackCoordinator`** é o **único caminho existente** para acionar `AndroidTtsEngine` e `AndroidVibrationController`. Assim, a proibição de reprodução automática é garantida estruturalmente, não apenas por um `if`.

---

## 4. Organização de Diretórios Proposta

A estrutura abaixo organiza o projeto por responsabilidades claras, mantém o domínio livre de imports do Android (`android.*`), evita diretórios genéricos ("utils", "helpers", "managers") e **não cria pastas vazias** para recursos futuros (como o módulo de vídeos em Libras, que entrará apenas como espaço reservado no componente visual conforme a referência).

```text
App-Luva-Sensorizada/
├── README.md
├── docs/
│   ├── ARCHITECTURE.md
│   ├── DIRECTORY_STRUCTURE.md
│   ├── BLUETOOTH_PROTOCOL.md
│   ├── REQUIREMENTS.md
│   └── DECISIONS.md
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   └── java/com/librasconnect/
        │       ├── LibrasConnectApp.kt
        │       ├── MainActivity.kt
        │       ├── di/
        │       │   └── AppContainer.kt
        │       ├── domain/
        │       │   ├── model/
        │       │   │   ├── ConnectionState.kt
        │       │   │   ├── GloveMessage.kt
        │       │   │   └── SpeechState.kt
        │       │   ├── bluetooth/
        │       │   │   ├── BleGloveClient.kt
        │       │   │   └── GloveMessageParser.kt
        │       │   ├── feedback/
        │       │   │   ├── SpeechEngine.kt
        │       │   │   ├── VibrationController.kt
        │       │   │   └── SpeechFeedbackCoordinator.kt
        │       │   └── repository/
        │       │       └── GloveRepository.kt
        │       ├── data/
        │       │   └── BleGloveRepository.kt
        │       ├── platform/
        │       │   ├── bluetooth/
        │       │   │   ├── BleConfig.kt
        │       │   │   └── AndroidBleGloveClient.kt
        │       │   ├── audio/
        │       │   │   └── AndroidTtsEngine.kt
        │       │   └── haptics/
        │       │       └── AndroidVibrationController.kt
        │       └── presentation/
        │           ├── theme/
        │           │   ├── Color.kt
        │           │   ├── Theme.kt
        │           │   └── Type.kt
        │           └── home/
        │               ├── LibrasConnectUiState.kt
        │               ├── LibrasConnectViewModel.kt
        │               ├── LibrasConnectScreen.kt
        │               └── components/
        │                   ├── ConnectionHeader.kt
        │                   ├── TranslationPanel.kt
        │                   ├── FullscreenTranslationOverlay.kt
        │                   └── LibrasVideoPlaceholder.kt
        ├── test/java/com/librasconnect/
        │   ├── domain/
        │   │   ├── bluetooth/
        │   │   │   └── GloveMessageParserTest.kt
        │   │   └── feedback/
        │   │       └── SpeechFeedbackCoordinatorTest.kt
        │   ├── data/
        │   │   └── BleGloveRepositoryTest.kt
        │   └── presentation/home/
        │       └── LibrasConnectViewModelTest.kt
        └── androidTest/java/com/librasconnect/
            └── presentation/home/
                └── LibrasConnectScreenTest.kt
```

### Finalidade de cada diretório

| Diretório | Responsabilidade |
| :--- | :--- |
| `docs/` | Documentação técnica viva do projeto (arquitetura, protocolo BLE, requisitos e ADRs), mantendo a raiz do repositório limpa. |
| `di/` | `AppContainer` responsável pela montagem manual das instâncias (BLE, TTS, Vibração, Repositório e Coordenador) e descarte limpo de recursos. |
| `domain/model/` | Modelos imutáveis em Kotlin puro (`ConnectionState`, `GloveMessage`, `SpeechState`), sem dependência do SDK Android. |
| `domain/bluetooth/` | Contrato de comunicação BLE (`BleGloveClient`) e parser/normalizador de mensagens (`GloveMessageParser`). |
| `domain/feedback/` | Contratos de áudio (`SpeechEngine`) e vibração (`VibrationController`) e o coordenador (`SpeechFeedbackCoordinator`) que vincula ambos ao ciclo real da fala. |
| `domain/repository/` | Interface de consumo de estado e mensagens da luva pela camada de apresentação. |
| `data/` | Implementação concreta `BleGloveRepository`, convertendo eventos/bytes do cliente BLE em fluxos de domínio. |
| `platform/bluetooth/` | Implementação Android BLE (scan, GATT, MTU, CCCD, tratamento de desconexão e constantes preliminares em `BleConfig`). |
| `platform/audio/` | Implementação Android `TextToSpeech` configurada para `pt-BR` com `UtteranceProgressListener`. |
| `platform/haptics/` | Implementação Android de vibração (`VibratorManager` / `Vibrator`) compatível com múltiplas versões do sistema. |
| `presentation/theme/` | Paleta de cores, tipografia e tema extraídos exatamente da imagem de referência oficial. |
| `presentation/home/` | `UiState`, `ViewModel`, tela principal e componentes visuais coesos (cabeçalho de conexão, painel central, expansão em tela cheia e espaço reservado para Libras). |
| `src/test/` | Testes unitários e de integração em memória (JVM), espelhando os pacotes testados. |
| `src/androidTest/` | Testes instrumentados de interface Jetpack Compose em dispositivo/emulador. |

---

## 5. Responsabilidade de Cada Módulo / Camada

| Camada / Componente | Faz | NÃO Faz |
| :--- | :--- | :--- |
| **Apresentação (`presentation`)** | Renderiza UI fiel à referência visual; gerencia tela cheia; solicita permissões runtime de Bluetooth; traduz cliques em intenções para o `ViewModel`. | Não acessa `BluetoothGatt`, `TextToSpeech` ou `Vibrator`; não interpreta bytes crus; não decide quando vibrar. |
| **Domínio (`domain`)** | Define estados imutáveis; sanitiza texto UTF-8; garante sincronismo real entre TTS e vibração; expõe contratos testáveis. | Não importa classes `android.*`; não conhece layouts nem ciclos de vida de `Activity`. |
| **Dados (`data`)** | Conecta o `BleGloveClient` ao `GloveMessageParser`; mantém o último estado e mensagem em `StateFlow`. | Não aciona TTS nem vibração; não persiste em banco sem requisito. |
| **BLE (`platform/bluetooth`)** | Executa scan BLE, conexão `TRANSPORT_LE`, `requestMtu`, `discoverServices`, habilitação do descritor `0x2902`, leitura de notificações e `gatt.close()` seguro. | Não decide regras de tela; não manipula UI; não engole erros silenciosamente. |
| **Áudio (`platform/audio`)** | Inicializa `TextToSpeech`, valida `pt-BR`, dispara síntese sob demanda e emite eventos reais (`onStart`, `onDone`, `onError`, `onStop`). | Não controla vibração diretamente; não escuta o Bluetooth. |
| **Vibração (`platform/haptics`)** | Inicia vibração contínua/padrão enquanto solicitada e cancela instantaneamente quando comandada. | Não estima duração da fala por timer; não conhece `TextToSpeech`. |

---

## 6. Arquitetura da Comunicação Bluetooth Low Energy (BLE)

### Parâmetros Preliminares (Pendentes de Validação com o Firmware ESP32)

| Parâmetro | Valor Preliminar | Status |
| :--- | :--- | :--- |
| **Nome do dispositivo** | `Luva_Libras` | Preliminar — confirmar no firmware |
| **Service UUID** | `12345678-1234-1234-1234-123456789000` | Preliminar — confirmar no firmware |
| **Characteristic UUID** | `12345678-1234-1234-1234-123456789001` | Preliminar — confirmar no firmware |
| **Formato do payload** | Texto simples (assumindo UTF-8) | Preliminar — confirmar codificação, delimitador e tamanho máximo |

### Máquina de Estados da Conexão BLE

```mermaid
stateDiagram-v2
    [*] --> Disconnected
    Disconnected --> PermissionRequired : Permissao negada
    Disconnected --> BluetoothDisabled : Adaptador desligado
    PermissionRequired --> Disconnected : Permissao concedida
    BluetoothDisabled --> Disconnected : Bluetooth ligado

    Disconnected --> Scanning : Usuario toca Conectar
    Scanning --> Connecting : Dispositivo Luva_Libras encontrado
    Scanning --> Error : Timeout sem encontrar luva
    Scanning --> Disconnected : Usuario cancela

    Connecting --> DiscoveringServices : GATT conectado
    Connecting --> Error : Falha de conexao ou timeout

    DiscoveringServices --> Connected : Servico e Notify 0x2902 ativos
    DiscoveringServices --> Error : UUID ausente ou falha CCCD

    Connected --> Disconnected : Usuario toca Desconectar
    Connected --> Error : Queda inesperada de link

    Error --> Scanning : Usuario tenta reconectar
    Error --> Disconnected : Reset de estado
```

### Fluxo Ponta a Ponta: ESP32 até a Interface

```mermaid
sequenceDiagram
    participant ESP as ESP32 (Luva_Libras)
    participant BLE as AndroidBleGloveClient
    participant Repo as BleGloveRepository
    participant Parser as GloveMessageParser
    participant VM as LibrasConnectViewModel
    participant UI as LibrasConnectScreen

    UI->>VM: onConnectClick()
    VM->>Repo: connect()
    Repo->>BLE: scanAndConnect()
    BLE->>ESP: Scan (filtro Service UUID / nome Luva_Libras)
    ESP-->>BLE: Advertising packet
    BLE->>ESP: connectGatt(TRANSPORT_LE)
    BLE->>ESP: requestMtu(247)
    BLE->>ESP: discoverServices()
    BLE->>ESP: Enable Notify + write CCCD (0x2902)
    BLE-->>Repo: ConnectionState.Connected
    Repo-->>VM: StateFlow(Connected)
    VM-->>UI: Atualiza indicador visual para Conectado

    Note over ESP,UI: Usuario executa um sinal na luva
    ESP-->>BLE: Characteristic Notification (bytes UTF-8)
    BLE-->>Repo: emit(rawBytes)
    Repo->>Parser: parse(rawBytes)
    Parser-->>Repo: GloveMessage(text, timestamp)
    Repo-->>VM: StateFlow(latestMessage)
    VM-->>UI: Exibe palavra/frase em tipografia grande (SEM audio)
```

### Detalhes Técnicos Críticos de Implementação BLE no Android

1. **Permissões por versão do Android:**
   - **Android 12+ (API 31+):** `BLUETOOTH_SCAN` (com `android:usesPermissionFlags="neverForLocation"` para não exigir GPS) e `BLUETOOTH_CONNECT`.
   - **Android 8 a 11 (API 26–30):** `BLUETOOTH`, `BLUETOOTH_ADMIN` e `ACCESS_FINE_LOCATION` (além da verificação se o serviço de localização está ativo).
2. **Descoberta segura:** Filtrar prioritariamente pelo `Service UUID` anunciado e validar pelo nome `Luva_Libras` como contingência (alguns firmwares ESP32 omitem o Service UUID de 128 bits no advertising packet principal por limite de 31 bytes e o enviam apenas no *Scan Response*). Timeout de scan de ~12 segundos para evitar drenagem de bateria.
3. **Conexão com `TRANSPORT_LE`:** Como o ESP32 é dual-mode (Classic + BLE), chamar `connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)` evita erros intermitentes de pareamento/status `133`.
4. **Negociação de MTU:** O MTU padrão do BLE é 23 bytes (apenas **20 bytes úteis** de texto). Frases em português com acentuação UTF-8 excedem facilmente 20 bytes. Após conectar, solicitar `requestMtu(247)` antes de `discoverServices()`, mantendo fallback caso o ESP32 mantenha MTU padrão.
5. **Habilitação de notificações (CCCD):** Chamar `setCharacteristicNotification(characteristic, true)` **e** escrever `ENABLE_NOTIFICATION_VALUE` no descritor `00002902-0000-1000-8000-00805f9b34fb` (usando a assinatura não depreciada na API 33+ e a legada na API < 33).
6. **Transformação de dados:** `GloveMessageParser` decodifica UTF-8, remove caracteres de controle (`\0`, `\r`, `\n`), aplica `trim()` e descarta payloads vazios ou corrompidos antes de emitir `GloveMessage`.
7. **Desconexão limpa e recuperação de falhas:** Sempre encerrar com `gatt.disconnect()` seguido de `gatt.close()` no callback de estado desconectado, liberando o slot GATT do Android. Em queda inesperada (`status != GATT_SUCCESS`), fechar o objeto GATT antigo antes de permitir nova tentativa de conexão (reconexão manual imediata no MVP; reconexão automática com backoff opcional apenas após estabilizar o firmware).

### Checklist de Validação Obrigatória com o Firmware ESP32

- [ ] O dispositivo anuncia exatamente o nome `Luva_Libras`?
- [ ] O Service UUID `12345678-1234-1234-1234-123456789000` é anunciado no advertising packet ou apenas após conectar?
- [ ] A Characteristic `12345678-1234-1234-1234-123456789001` possui propriedade `NOTIFY` (ou `INDICATE`) e inclui o descritor `BLE2902`?
- [ ] Qual a codificação enviada pelo ESP32 (UTF-8 com acentos ou ASCII puro)?
- [ ] Cada notificação BLE representa uma palavra/frase completa ou existe delimitador de fim de linha (`\n`) para mensagens fragmentadas?
- [ ] O firmware suporta negociação de MTU acima de 23 bytes?
- [ ] Existe debounce no ESP32 para evitar envio repetitivo do mesmo sinal várias vezes por segundo?

---

## 7. Planejamento de Áudio (TTS) e Vibração Sincronizada

### Arquitetura Desacoplada

- **`SpeechEngine` / `AndroidTtsEngine`**: encapsula `android.speech.tts.TextToSpeech`, inicializa com `Locale("pt", "BR")`, verifica `LANG_MISSING_DATA` / `LANG_NOT_SUPPORTED` e traduz os callbacks reais do `UtteranceProgressListener` em eventos de domínio (`Started`, `Completed`, `Stopped`, `Error`).
- **`VibrationController` / `AndroidVibrationController`**: encapsula `VibratorManager` (API 31+) e `Vibrator` (API < 31). Verifica `hasVibrator()` e expõe apenas duas operações explícitas: `startWhileSpeaking()` e `stop()`.
- **`SpeechFeedbackCoordinator`**: única peça que conhece ambos os contratos. Não recebe eventos do Bluetooth; responde apenas a comandos explícitos da ação do usuário (`speak(text)` e `stop()`).

### Sincronização Real com o Estado do TTS (Sem Temporizador Aproximado)

```mermaid
sequenceDiagram
    participant User as Usuario
    participant VM as LibrasConnectViewModel
    participant Coord as SpeechFeedbackCoordinator
    participant TTS as AndroidTtsEngine
    participant Vib as AndroidVibrationController

    User->>VM: Toca no botao de audio
    VM->>Coord: speak(currentText)
    Coord->>TTS: speak(text, QUEUE_FLUSH, utteranceId)

    TTS-->>Coord: onStart(utteranceId)
    Coord->>Vib: startWhileSpeaking()
    Note over TTS,Vib: Vibracao ativa continuamente enquanto o TTS fala

    alt Fala conclui normalmente
        TTS-->>Coord: onDone(utteranceId)
        Coord->>Vib: stop()
        Coord-->>VM: SpeechState.Idle
    else Usuario interrompe ou fecha tela
        User->>VM: Toca Parar / Sai da tela
        VM->>Coord: stop()
        Coord->>TTS: stop()
        Coord->>Vib: stop()
        TTS-->>Coord: onStop(utteranceId)
        Coord->>Vib: stop()
        Coord-->>VM: SpeechState.Idle
    else Erro de sintese
        TTS-->>Coord: onError(utteranceId)
        Coord->>Vib: stop()
        Coord-->>VM: SpeechState.Error
    end
```

### Salvaguardas Técnicas Definidas

1. **Vibração contínua sem estimativa de tempo:** Utilizar `VibrationEffect.createWaveform(timings, amplitudes, repeat = 0)` (padrão rítmico/contínuo em loop infinito) que inicia no callback `onStart` e é encerrado instantaneamente por `vibrator.cancel()` em `onDone`, `onError`, `onStop` ou cancelamento manual.
2. **Proteção contra vibração presa (Fail-Safe):**
   - Chamar `vibrationController.stop()` tanto no comando `stop()` quanto nos callbacks `onDone`/`onError`/`onStop` (operação idempotente).
   - Registrar limpeza obrigatória quando a `Activity` entra em segundo plano (`ON_STOP`) e quando o `ViewModel` é destruído (`onCleared()`), além de `tts.shutdown()` no encerramento do `AppContainer`.
3. **Gestão de requisições concorrentes:** Se o usuário tocar no botão enquanto o TTS estiver falando, interromper a fala e a vibração imediatamente (comportamento toggle Falar/Parar), evitando sobreposição de utterances com IDs conflitantes (o coordenador rastreia o `activeUtteranceId` para ignorar callbacks atrasados de falas anteriores).
4. **Configuração de áudio e permissão:** Declarar `<uses-permission android:name="android.permission.VIBRATE" />` no `AndroidManifest.xml` e configurar `AudioAttributes` adequados para voz/acessibilidade.

---

## 8. Estratégia de Testes

Os testes serão organizados em três níveis complementares, mantendo foco alto nas regras críticas do MVP:

| Nível | Ambiente / Ferramentas | O que testa | Exemplos de Cenários Críticos |
| :--- | :--- | :--- | :--- |
| **Testes Unitários (`src/test/`)** | JVM pura, JUnit + `kotlinx-coroutines-test` (execução em milissegundos, sem aparelho) | Regras de negócio isoladas, parser BLE, coordenador de áudio+vibração com fakes | • `GloveMessageParser`: UTF-8 com acentos (`"Olá, tudo bem?"`), remoção de `\r\n\0`, descarte de payload vazio.<br>• `SpeechFeedbackCoordinator`: vibração **não** inicia antes de `onStart`; inicia em `onStart`; para em `onDone`, `onError`, `onStop` e cancelamento manual; ignora texto vazio.<br>• Transições válidas de `ConnectionState`. |
| **Testes de Integração (`src/test/`)** | JVM com fakes de fronteira (`FakeBleGloveClient`, `FakeSpeechEngine`, `FakeVibrationController`) | Fluxo integrado `BleClient -> Repository -> ViewModel -> Coordinator` | • Ao receber nova mensagem BLE, `UiState.currentText` atualiza **e** `FakeSpeechEngine.speakCount` permanece `0` (garantia automatizada contra reprodução automática).<br>• Queda de conexão BLE atualiza `UiState` sem derrubar estado de texto nem deixar vibração ativa.<br>• Alternância de modo tela cheia preserva mensagem e controles. |
| **Testes Instrumentados (`src/androidTest/`)** | Emulador ou smartphone Android com Compose UI Test (`createComposeRule`) | Renderização, interações e acessibilidade da UI Compose | • Exibição do indicador de status em cada estado (`Disconnected`, `Scanning`, `Connected`).<br>• Exibição da mensagem na área central e abertura/fechamento da tela cheia.<br>• Clique no botão de áudio aciona o callback esperado; botão desabilitado quando não há texto.<br>• Presença do espaço reservado para vídeos em Libras. |

### Validação Física em Hardware Real (Checklist do MVP)

Como emuladores Android não simulam rádio BLE real nem motor háptico físico, o MVP contará com um roteiro de teste assistido no smartphone Android + ESP32:
- Descoberta e conexão com `Luva_Libras` em Android real.
- Recebimento de palavras curtas e frases > 20 bytes com acentuação pt-BR.
- Verificação de silêncio absoluto ao receber sinais (sem autoplay).
- Acionamento manual de áudio pt-BR com verificação tátil do início e término exatos da vibração (incluindo cancelamento no meio de uma frase longa e envio do app para segundo plano durante a fala).

---

## 9. Documentação Prevista e Padrão ADR

Os documentos técnicos planejados para o repositório são:

| Arquivo | Objetivo |
| :--- | :--- |
| `README.md` | Apresentação do Libras Connect, visão geral do sistema (ESP32 + Android), requisitos de ambiente, como compilar/executar e status do MVP. |
| `docs/ARCHITECTURE.md` | Visão das camadas, diagrama Mermaid, fluxo UDF e regras de isolamento (áudio sob demanda, domínio puro). |
| `docs/DIRECTORY_STRUCTURE.md` | Mapa de pastas, convenções de pacotes e critérios para evolução futura. |
| `docs/BLUETOOTH_PROTOCOL.md` | Contrato BLE entre app e ESP32 (UUIDs, MTU, CCCD, formato de payload, máquina de estados e changelog de protocolo). |
| `docs/REQUIREMENTS.md` | Requisitos funcionais (RF), requisitos não funcionais (RNF), escopo do MVP e itens futuros (vídeos em Libras). |
| `docs/DECISIONS.md` | Registro cronológico de decisões técnicas (ADRs) com justificativas. |

### Padrão Simples de ADR (`docs/DECISIONS.md`)

Cada decisão será registrada em formato curto e objetivo:

```markdown
## ADR-XXX — Título curto da decisão
- **Data:** AAAA-MM-DD
- **Status:** Aceita | Substituída | Proposta
- **Contexto:** Qual problema técnico ou restrição motivou a decisão.
- **Decisão:** O que foi escolhido.
- **Consequências:** Benefícios imediatos, limitações aceitas e impacto em evoluções futuras.
```

ADRs iniciais já prontos para registro na próxima etapa:
- **ADR-001:** Desenvolvimento exclusivo em Android nativo (Kotlin + Jetpack Compose).
- **ADR-002:** Comunicação BLE com API nativa do Android (`BluetoothGatt`) sem wrappers terceiros.
- **ADR-003:** TTS nativo (`pt-BR`) sob demanda com vibração sincronizada no smartphone via `UtteranceProgressListener`.
- **ADR-004:** Clean Architecture simplificada em módulo único com injeção manual (`AppContainer`) visando entrega de MVP no mesmo dia.

---

## 10. Riscos Técnicos e Decisões Pendentes

### Decisões Pendentes (Precisam de Confirmação)

1. **Imagem de referência visual oficial (Bloqueante para UI):** A imagem citada nas instruções não foi anexada nem consta no repositório. Precisa ser fornecida para que cores, proporções, botões, espaçamentos e hierarquia sejam reproduzidos fielmente.
2. **Parâmetros reais do firmware ESP32:** Confirmar nome `Luva_Libras`, Service UUID, Characteristic UUID, propriedade `NOTIFY` + descritor `2902`, codificação UTF-8 e se há suporte a MTU > 23 bytes.
3. **Regra de exibição de novas mensagens:** Quando uma nova palavra/frase chega da luva, ela **substitui** o texto atual na área central ou **concatena** ao texto existente? (E se houver botão de limpar na referência visual, como deve agir.)
4. **Versão do Android do aparelho de teste de hoje:** Recomendação padrão `minSdk = 26` (Android 8.0, com `VibrationEffect` nativo) e `targetSdk = 34/35`. Confirmar se o aparelho de teste roda Android 8.0 ou superior.

### Riscos Técnicos e Mitigações

| Risco | Impacto | Mitigação Planejada |
| :--- | :--- | :--- |
| **Truncamento de frases em 20 bytes (MTU padrão BLE)** | Frases em português chegam cortadas na tela. | Solicitar `requestMtu(247)` ao conectar e validar suporte no firmware ESP32. |
| **Erro Android `GATT_ERROR (133)` em conexões BLE** | Falha intermitente ao conectar/reconectar no ESP32. | Usar `TRANSPORT_LE`, garantir `gatt.close()` antes de reconectar e serializar operações GATT (nunca disparar MTU + discoverServices simultaneamente). |
| **Pacote de voz `pt-BR` ausente no smartphone de teste** | TTS falha ou fala com sotaque inglês. | Verificar retorno de `setLanguage(Locale("pt", "BR"))` e exibir aviso claro na interface se faltar pacote de voz instalado no aparelho. |
| **Vibração ficar presa após interrupção/background** | Má experiência tátil e consumo de bateria. | Cancelamento redundante em `stop()`, `onDone`, `onError`, `onStop` e no lifecycle `ON_STOP` da `Activity`. |
| **Permissões BLE variando entre Android <= 11 e 12+** | Scan retorna lista vazia silenciosamente. | Tratamento explícito por `Build.VERSION.SDK_INT` e indicador claro quando permissão ou Bluetooth estiverem desativados. |

---

## 11. Roadmap de Desenvolvimento (Foco no MVP Hoje)

| Etapa | Escopo | Critério de Conclusão |
| :--- | :--- | :--- |
| **Etapa 01 (Atual)** | Planejamento arquitetural e validação de pendências. | Aprovação deste plano + envio da imagem de referência visual + confirmação básica do protocolo ESP32. |
| **Etapa 02** | Bootstrap do projeto Android (Kotlin + Compose) + criação da documentação (`README.md` e `docs/*`) + `AppContainer`. | Projeto compila com sucesso no Android Studio/Gradle e estrutura base está versionada. |
| **Etapa 03** | Modelos de domínio + `LibrasConnectViewModel` + UI fiel à referência visual oficial (incluindo tela cheia e espaço reservado para Libras). | Tela renderiza fielmente à imagem em dispositivo/preview com dados de estado controlados. |
| **Etapa 04** | Camada BLE (`AndroidBleGloveClient` + `BleGloveRepository` + `GloveMessageParser`) e fluxo de permissões runtime. | Smartphone conecta ao ESP32 (`Luva_Libras`), exibe status real e mostra palavras/frases recebidas na tela sem áudio automático. |
| **Etapa 05** | Camada de áudio (`AndroidTtsEngine`), vibração (`AndroidVibrationController`) e `SpeechFeedbackCoordinator`. | Botão de áudio reproduz texto em `pt-BR` com vibração sincronizada ao estado real do TTS e parada imediata em término/cancelamento. |
| **Etapa 06** | Testes unitários/integração das regras críticas, testes Compose e validação ponta a ponta com a luva física. | Suite de testes passando e MVP validado em teste real com o ESP32. |
| **Etapa 07 (Pós-MVP)** | Evolução incremental: player de vídeos em Libras no espaço reservado e melhorias de reconexão/histórico conforme necessidade. | Definida após validação prática do MVP com a luva. |

---

## Próximo Passo

Revise este planejamento e me informe:
1. Se a arquitetura, a estrutura de diretórios e o roadmap estão **aprovados** (ou se deseja algum ajuste).
2. A **imagem de referência visual oficial** da interface (anexada na resposta ou colocada no repositório).
3. Se já há confirmação dos parâmetros do firmware do ESP32 (UUIDs, nome `Luva_Libras`, formato UTF-8 e se novas mensagens substituem ou concatenam o texto atual) e da versão do Android no smartphone que será usado nos testes hoje.


---

# Expansão Arquitetural — Etapa 06: Catálogo de Libras, Alfabeto e Reconhecimento de Voz

> [!IMPORTANT]
> **Planejamento da Etapa 06 (aguardando aprovação).** Nenhum arquivo de código existente, configuração Gradle ou `AndroidManifest.xml` foi modificado nesta etapa. Todo o funcionamento já validado em hardware físico (BLE com ESP32, recepção de letras/palavras, controle toggle ON/OFF de TTS `pt-BR` e vibração sincronizada) permanece 100% preservado.

---

## 12. Diagnóstico da Estrutura Atual e Reaproveitamento

### 12.1 Estrutura encontrada no repositório (pós-Etapa 05)

- **Configuração de build atual (`gradle/libs.versions.toml` e `app/build.gradle.kts`):**
  - `AGP = 9.1.1` (com suporte Kotlin `2.2.10` integrado nativamente — sem plugin separado `org.jetbrains.kotlin.android`), `Gradle = 9.3.1`, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, `Compose BOM = 2025.12.01`, `Coroutines = 1.10.2`, `Lifecycle = 2.9.4`, `Activity Compose = 1.10.1`, `Core KTX = 1.15.0`.
  - Ainda **não** há Room, KSP, Media3/ExoPlayer nem permissão `RECORD_AUDIO` configurados.
- **Verificação de recursos existentes do alfabeto:**
  - Foram inspecionados todos os pacotes em `app/src/main/`, `app/src/test/`, `app/src/androidTest/` e `docs/`.
  - **Não existem** modelos, tabelas, imagens ou vídeos específicos de alfabeto cadastrados no projeto (apenas exemplos de strings `"A"` e `"B"` no simulador BLE). Assim, o módulo de **Alfabeto em Libras** nascerá limpo e independente, sem conflito com estruturas legadas e sem tocar na recepção de letras da luva.

### 12.2 Componentes existentes que serão reutilizados integralmente

| Componente Atual | Papel na Expansão | Alteração Necessária? |
| :--- | :--- | :--- |
| `AndroidBleGloveClient`, `BleTransportAdapter`, `BlePermissions`, `Utf8BleDataDecoder`, `GloveMessageParser`, `BleGloveRepository` | Continua responsável pela conexão BLE e recepção de letras/palavras vindas do ESP32. | **Nenhuma.** Permanece 100% intocado. |
| `AndroidTtsEngine`, `AndroidVibrationController`, `SpeechFeedbackCoordinator` | Continua responsável pelo toggle ON/OFF de voz `pt-BR` e vibração sincronizada das mensagens da luva. | **Nenhuma** na lógica interna; apenas recebe `stopCurrentPlayback()` se o microfone da pessoa ouvinte for iniciado durante uma fala. |
| `AppContainer` (`di/AppContainer.kt`) | Permanece como contêiner manual único de dependências, recebendo instâncias `lazy` do Room, `LibrasMediaStorage`, repositórios e motor de voz. | Apenas acréscimo das novas dependências (sem introduzir Hilt/Dagger). |
| `LibrasColors`, `LibrasTypography`, `LibrasConnectTheme` | Paleta e tipografia oficiais preservadas em todas as novas áreas e abas. | Apenas tokens semânticos adicionais se necessários, sem alterar cores existentes. |
| `ConnectionHeader`, `BleConnectionSheet`, `TranslationPanel`, `FullscreenTranslationOverlay` | Mantidos integralmente no topo e centro da tela de Comunicação. | **Nenhuma.** |
| `LibrasVideoPlaceholder` | Evolui para ser o estado vazio padrão dentro do novo `LibrasVideoPanel` quando nenhum vídeo estiver em exibição. | Reutilizado como subcomponente visual fiel ao design do Stitch. |

---

## 13. Arquitetura Proposta para a Expansão Bidirecional

A expansão mantém a mesma **Clean Architecture Simplificada + MVVM + Unidirectional Data Flow (UDF)** em módulo único (`:app`), dividindo as novas responsabilidades em fronteiras completamente desacopladas:

1. **Comunicação pela Luva (Surdo -> Ouvinte):** `BLE -> BleGloveRepository -> LibrasConnectViewModel -> Texto + TTS/Vibração`.
2. **Comunicação por Voz (Ouvinte -> Surdo):** `VoiceRecognitionEngine -> ExpressionMatcher -> LibrasCatalogRepository -> VoiceToLibrasState (Texto reconhecido + Vídeo validado opcional)`.
3. **Catálogo Clínico de Vídeos em Libras:** CRUD local de categorias, vídeos e expressões/aliases em português via `LibrasCatalogRepository` + `Room` + `LibrasMediaStorage`.
4. **Alfabeto em Libras (`A–Z`):** seção e repositório próprios (`LibrasAlphabetRepository` + `LibrasAlphabetDao` + `LibrasMediaStorage`), totalmente independentes do catálogo clínico e do BLE.
5. **Reprodução de Mídia (`LibrasVideoPlayer`) e Armazenamento (`LibrasMediaStorage`):** componentes transversais de infraestrutura na camada `platform/` / `presentation/components/`, sem regra de negócio acoplada.

### 13.1 Diagrama de Arquitetura da Expansão

```mermaid
flowchart TD
    subgraph UI["Camada de Apresentacao (Jetpack Compose + ViewModels)"]
        CommScreen["Secao Comunicacao\n(Luva BLE + Painel Video + Voz Ouvinte)"]
        CatScreen["Secao Catalogo de Libras\n(Categorias Clinicas + Cadastro de Videos/Aliases)"]
        AlphaScreen["Secao Alfabeto A-Z\n(Consulta e Gestao de Imagem/Video por Letra)"]
        PlayerUI["LibrasVideoPlayer\n(Componente Media3 ExoPlayer Local)"]
    end

    subgraph Domain["Camada de Dominio (Kotlin Puro)"]
        GloveDom["Fluxo Luva Existente\n(GloveRepository + SpeechFeedbackCoordinator)"]
        Matcher["ExpressionNormalizer + ExpressionMatcher\n(Match Deterministico Exato)"]
        CatRepoIface["LibrasCatalogRepository\n(Contrato do Catalogo)"]
        AlphaRepoIface["LibrasAlphabetRepository\n(Contrato do Alfabeto)"]
        VoiceIface["VoiceRecognitionEngine\n(Contrato Speech-to-Text)"]
        StorageIface["LibrasMediaStorage\n(Contrato de Arquivos Privados)"]
    end

    subgraph Data["Camada de Dados Local (Offline)"]
        CatRepo["RoomLibrasCatalogRepository"]
        AlphaRepo["RoomLibrasAlphabetRepository"]
        DB["LibrasDatabase (Room)\n(LibrasVideoDao + LibrasCategoryDao + LibrasAlphabetDao)"]
    end

    subgraph Platform["Camada de Plataforma (Android APIs)"]
        BLE["AndroidBleGloveClient + TTS + Vibrator\n(Ja validados)"]
        STT["AndroidVoiceRecognitionEngine\n(android.speech.SpeechRecognizer pt-BR)"]
        MediaStore["AndroidLibrasMediaStorage\n(SAF OpenDocument -> filesDir/libras_media)"]
    end

    CommScreen --> GloveDom
    CommScreen --> VoiceIface
    CommScreen --> Matcher
    CommScreen --> PlayerUI
    Matcher --> CatRepoIface

    CatScreen --> CatRepoIface
    CatScreen --> PlayerUI
    AlphaScreen --> AlphaRepoIface
    AlphaScreen --> PlayerUI

    CatRepo -.-> CatRepoIface
    AlphaRepo -.-> AlphaRepoIface
    CatRepo --> DB
    CatRepo --> StorageIface
    AlphaRepo --> DB
    AlphaRepo --> StorageIface

    STT -.-> VoiceIface
    MediaStore -.-> StorageIface
    GloveDom --> BLE
```

### 13.2 Estrutura de Pacotes Planejada (Incremental, Sem Pastas Vazias)

```text
app/src/main/java/com/librasconnect/
├── di/
│   └── AppContainer.kt                         # Estendido com database, storage, repos e voiceEngine (lazy)
├── domain/
│   ├── bluetooth/ ...                          # Intocado
│   ├── feedback/ ...                           # Intocado
│   ├── model/
│   │   ├── ...                                 # Modelos atuais intocados
│   │   ├── LibrasCategory.kt
│   │   ├── LibrasVideo.kt
│   │   ├── LibrasVideoAlias.kt
│   │   ├── LibrasAlphabetEntry.kt
│   │   └── VoiceRecognitionState.kt
│   ├── catalog/
│   │   ├── ExpressionNormalizer.kt
│   │   └── ExpressionMatcher.kt
│   ├── voice/
│   │   └── VoiceRecognitionEngine.kt
│   ├── storage/
│   │   └── LibrasMediaStorage.kt
│   └── repository/
│       ├── GloveRepository.kt                  # Intocado
│       ├── LibrasCatalogRepository.kt
│       └── LibrasAlphabetRepository.kt
├── data/
│   ├── BleGloveRepository.kt                   # Intocado
│   ├── SimulatedBleGloveClient.kt              # Intocado
│   ├── local/
│   │   ├── LibrasDatabase.kt
│   │   ├── entity/
│   │   │   ├── LibrasCategoryEntity.kt
│   │   │   ├── LibrasVideoEntity.kt
│   │   │   ├── LibrasVideoAliasEntity.kt
│   │   │   └── LibrasAlphabetEntryEntity.kt
│   │   └── dao/
│   │       ├── LibrasCategoryDao.kt
│   │       ├── LibrasVideoDao.kt
│   │       └── LibrasAlphabetDao.kt
│   ├── catalog/
│   │   └── RoomLibrasCatalogRepository.kt
│   └── alphabet/
│       └── RoomLibrasAlphabetRepository.kt
├── platform/
│   ├── audio/ ...                              # Intocado
│   ├── bluetooth/ ...                          # Intocado
│   ├── haptics/ ...                            # Intocado
│   ├── voice/
│   │   └── AndroidVoiceRecognitionEngine.kt
│   └── storage/
│       └── AndroidLibrasMediaStorage.kt
└── presentation/
    ├── theme/ ...                              # Intocado
    ├── components/
    │   └── LibrasVideoPlayer.kt                # Wrapper Jetpack Compose + Media3 ExoPlayer
    ├── navigation/
    │   └── AppSection.kt                       # COMMUNICATION, CATALOG, ALPHABET
    ├── home/
    │   ├── ...                                 # Tela principal preservada + VoiceToLibrasPanel abaixo do video
    │   ├── VoiceToLibrasViewModel.kt           # Coordena voz ouvinte + busca de video sem inflar LibrasConnectViewModel
    │   └── components/
    │       ├── ...                             # Componentes atuais preservados
    │       ├── LibrasVideoPanel.kt             # Exibe LibrasVideoPlaceholder ou LibrasVideoPlayer
    │       └── VoiceToLibrasPanel.kt           # Botao microfone + estados + texto reconhecido sempre visivel
    ├── catalog/
    │   ├── LibrasCatalogViewModel.kt
    │   └── LibrasCatalogScreen.kt
    └── alphabet/
        ├── LibrasAlphabetViewModel.kt
        └── LibrasAlphabetScreen.kt
```

> **Por que separar `VoiceToLibrasViewModel` de `LibrasConnectViewModel`?**
> Mantém o `LibrasConnectViewModel` atual enxuto, estável e focado exclusivamente na luva BLE + TTS/vibração, enquanto `VoiceToLibrasViewModel` cuida apenas do reconhecimento de voz e da resolução de vídeos clínicos. Na tela de Comunicação, a rota observa os dois estados de forma independente, coordenando apenas um detalhe de áudio: ao iniciar o microfone, solicita pausa de eventual fala TTS ativa para que o microfone não capte o próprio alto-falante do celular.

---

## 14. Modelo de Dados Local (Room Database) e Correspondência Determinística

### 14.1 Diagrama Entidade-Relacionamento (Room)

```mermaid
erDiagram
    LIBRAS_CATEGORY ||--o{ LIBRAS_VIDEO : "classifica (RESTRICT)"
    LIBRAS_VIDEO ||--o{ LIBRAS_VIDEO_ALIAS : "possui expressoes (CASCADE)"

    LIBRAS_CATEGORY {
        long id PK
        string name UK
        string description
        int displayOrder
    }

    LIBRAS_VIDEO {
        long id PK
        string title
        string description
        long categoryId FK
        string videoPath
        string thumbnailPath
        boolean isActive
        long createdAt
        long updatedAt
    }

    LIBRAS_VIDEO_ALIAS {
        long id PK
        long videoId FK
        string expression
        string normalizedExpression
    }

    LIBRAS_ALPHABET_ENTRY {
        long id PK
        string letter UK
        string imagePath
        string videoPath
        string description
        boolean isActive
        long createdAt
        long updatedAt
    }
```

### 14.2 Definição Detalhada das Entidades e Seeds Iniciais

1. **`LibrasCategoryEntity` (`libras_categories`)**
   - Campos: `id`, `name` (único), `description`, `displayOrder`.
   - **Carga inicial automática (Callback de criação do banco):** cria as 7 categorias sugeridas para saúde (*Sintomas*, *Partes do corpo*, *Doenças*, *Medicamentos*, *Tratamentos*, *Profissionais de saúde*, *Comunicação clínica*), permitindo adicionar novas categorias posteriormente.

2. **`LibrasVideoEntity` (`libras_videos`)**
   - Campos: `id`, `title`, `description`, `categoryId` (`ForeignKey.RESTRICT`), `videoPath` (caminho **relativo** ao diretório privado de mídia do app, nunca o binário MP4), `thumbnailPath` (opcional, caminho relativo), `isActive`, `createdAt`, `updatedAt`.
   - Índices: `categoryId` e `isActive`.

3. **`LibrasVideoAliasEntity` (`libras_video_aliases`)**
   - Campos: `id`, `videoId` (`ForeignKey.CASCADE`), `expression` (ex.: `"Estou com dor."`), `normalizedExpression` (ex.: `"estou com dor"`).
   - Índice em `normalizedExpression` e `videoId`.
   - **Validação de unicidade no cadastro:** impede que dois vídeos **ativos** diferentes cadastrem exatamente a mesma `normalizedExpression`, evitando ambiguidade clínica.

4. **`LibrasAlphabetEntryEntity` (`libras_alphabet_entries`) — Entidade própria e independente**
   - Campos: `id`, `letter` (`UNIQUE`, `"A"`..`"Z"`), `imagePath: String?` (opcional), `videoPath: String?` (opcional), `description: String?`, `isActive`, `createdAt`, `updatedAt`.
   - **Decisão sobre imagens e vídeos opcionais:** ambos (`imagePath` e `videoPath`) serão opcionais (`nullable`). Isso evita duplicar tabelas e atende à natureza real da Libras (letras estáticas como `A`, `B`, `C` podem usar apenas imagem, enquanto letras dinâmicas como `H`, `J`, `K`, `X`, `Z` podem usar vídeo; se ambos existirem para uma letra, a interface prioriza o vídeo e permite alternar para a imagem).
   - **Carga inicial automática:** pré-cadastra os 26 registros (`A` a `Z`) sem mídia associada (`imagePath = null`, `videoPath = null`), prontos para o usuário importar, substituir ou remover a representação visual de cada letra.

### 14.3 Algoritmo Determinístico de Correspondência (`ExpressionNormalizer` + `ExpressionMatcher`)

Sem uso de IA, tradução automática ou busca semântica aproximada:

1. **Normalização (`ExpressionNormalizer`):**
   - `lowercase(Locale("pt", "BR"))` -> decomposição Unicode `NFD` removendo marcas de acento (`\p{Mn}`) -> remoção de pontuação (`.,!?;:"'()-`) -> colapso de espaços múltiplos -> `trim()`.
   - Exemplo: `"Está doendo!"` -> `"esta doendo"`.
2. **Consulta determinística (`ExpressionMatcher`):**
   - Considera **apenas** vídeos com `isActive = true` cujo arquivo `videoPath` exista fisicamente no armazenamento privado.
   - Recebe a lista ordenada de transcrições retornadas pelo `SpeechRecognizer` para aquela captura.
   - Verifica igualdade **exata** (`==`) da frase normalizada contra `LibrasVideoAlias.normalizedExpression` (e contra `LibrasVideo.title` normalizado).
   - **Segurança clínica intencional:** **não** faz match por substring parcial solta (por exemplo: *"Não estou com dor"* normaliza para `"nao estou com dor"`, que **não** bate com `"estou com dor"` nem com `"dor"`, evitando exibir indevidamente o sinal afirmativo de dor). Nesse caso, o aplicativo exibe apenas o texto reconhecido *"Não estou com dor"* de forma clara para leitura.

---

## 15. Estratégia de Armazenamento e Gerenciamento de Arquivos (`LibrasMediaStorage`)

Todos os binários ficam fora do SQLite/Room, dentro do armazenamento interno privado do aplicativo (`context.filesDir`), inacessível a outros aplicativos e incluído automaticamente na limpeza de desinstalação do Android:

```text
<context.filesDir>/
└── libras_media/
    ├── catalog/
    │   ├── videos/          # vid_<uuid>.mp4
    │   └── thumbnails/      # thumb_<uuid>.jpg
    └── alphabet/
        ├── images/          # alpha_img_<letter>_<uuid>.<ext>
        └── videos/          # alpha_vid_<letter>_<uuid>.mp4
```

### Regras de Importação, Substituição e Prevenção de Órfãos

1. **Seleção via SAF (`ActivityResultContracts.OpenDocument`):**
   - Vídeos: filtro MIME `video/mp4`.
   - Imagens / Thumbnails: filtro MIME `image/png`, `image/jpeg`, `image/webp`.
   - Não exige permissões invasivas de leitura de galeria inteira.
2. **Validação prévia (`Dispatchers.IO`):**
   - Confirma tipo MIME real no `ContentResolver`, tamanho `> 0` bytes, espaço livre disponível e abertura válida dos metadados do MP4 via `MediaMetadataRetriever` (rejeitando arquivos corrompidos antes de gravar no banco).
3. **Transação segura na Importação (Add):**
   - Copia o stream da `Uri` externa para um novo arquivo com UUID único em `filesDir/libras_media/...`.
   - Persiste o caminho relativo no Room; se a operação no Room lançar exceção, remove imediatamente o arquivo recém-criado.
4. **Transação segura na Substituição (Replace):**
   - Copia primeiro o **novo** arquivo -> atualiza o registro no Room para o novo caminho -> **somente após sucesso no banco**, exclui o arquivo antigo.
5. **Transação segura na Remoção (Delete):**
   - Exclui o registro no Room e remove `videoPath` / `thumbnailPath` / `imagePath` associados.
6. **Proteção estrita de escopo (`isManagedPath`):**
   - Antes de qualquer `File.delete()`, valida via `canonicalPath` que o arquivo está contido dentro de `<context.filesDir>/libras_media/`. Arquivos externos selecionados pelo usuário no aparelho **jamais** são modificados ou removidos.
7. **Varredura anti-órfãos (`cleanupOrphanFiles`):**
   - Rotina leve que compara os caminhos relativos ativos no Room (`libras_videos` + `libras_alphabet_entries`) com os arquivos em `filesDir/libras_media/`, limpando eventuais sobras de falhas inesperadas.

---

## 16. Organização da Interface e Máquina de Estados de Voz

### 16.1 Estrutura das 3 Seções do Aplicativo

Para acomodar as novas funcionalidades sem descaracterizar o layout validado do Google Stitch:

- **Barra de navegação inferior discreta (`NavigationBar` Material 3)** com 3 destinos:
  1. **Comunicação** *(tela inicial padrão)*:
     - Mantém no topo o `ConnectionHeader` (Bluetooth), no centro o `TranslationPanel` + botão circular toggle ON/OFF de TTS + tela cheia, e logo abaixo o `LibrasVideoPanel` (`190.dp+`, exibindo o placeholder original quando ocioso ou o vídeo em Libras quando encontrado).
     - **Nova área abaixo do painel de vídeos (`VoiceToLibrasPanel`):** cartão na mesma linguagem visual (`#EFF4F3` / `#E3ECEB`, bordas `24.dp`, botão circular de microfone em `#396664`), com rolagem vertical suave (`verticalScroll`) em telas menores para que nenhum painel fique espremido.
  2. **Catálogo**:
     - Filtro horizontal por categorias de saúde (`FilterChip`), busca rápida textual, listagem de vídeos (indicando ativo/inativo e quantidade de expressões associadas), visualização do vídeo e formulário modal/tela para cadastrar/editar vídeo, selecionar MP4, gerenciar categorias e adicionar/remover expressões em português (`LibrasVideoAlias`).
  3. **Alfabeto**:
     - Grade organizada de `A` a `Z`. Ao tocar em uma letra, abre o painel/detalhe da letra exibindo sua imagem ou vídeo em Libras (com opção direta de importar, substituir ou remover a imagem/vídeo daquela letra).

### 16.2 Máquina de Estados da Comunicação por Voz (`VoiceRecognitionState`)

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> PermissionDenied : Usuario toca Microfone sem RECORD_AUDIO
    PermissionDenied --> Listening : Permissao concedida
    PermissionDenied --> Idle : Usuario fecha aviso

    Idle --> Listening : Usuario toca Microfone (inicia captura explicita)
    Listening --> Processing : Usuario encerra captura ou fim de fala detectado
    Listening --> Idle : Usuario cancela
    Listening --> Error : Falha de audio / rede / silencio

    Processing --> Matched : Alias exato encontrado (exibe Texto + Video)
    Processing --> NoMatch : Sem alias cadastrado (exibe somente Texto)
    Processing --> Error : Falha na transcricao

    Matched --> Listening : Nova captura pelo Microfone
    NoMatch --> Listening : Nova captura pelo Microfone
    Error --> Listening : Tentar novamente
```

> **Regra visual obrigatória:** tanto em `Matched` quanto em `NoMatch`, o **texto reconhecido permanece visível e legível** no `VoiceToLibrasPanel`. Em `NoMatch`, nenhum vídeo anterior permanece aberto no `LibrasVideoPanel`, evitando associação incorreta entre o texto novo e um sinal antigo.

---

## 17. Permissões Android e Dependências Gradle Previstas

### 17.1 Permissões e Visibilidade de Pacotes (`AndroidManifest.xml`)

| Item no Manifest | Finalidade | Observação Técnica |
| :--- | :--- | :--- |
| `android.permission.RECORD_AUDIO` | Captura de voz da pessoa ouvinte quando acionar o botão de microfone. | Permissão perigosa (`runtime`), solicitada apenas no primeiro clique no microfone. |
| `<queries>` com `android.speech.RecognitionService` e `android.intent.action.TTS_SERVICE` | Visibilidade de serviços de fala no Android 11+ (`API 30+` com `targetSdk = 35`). | **Essencial:** sem `<queries>`, `SpeechRecognizer.isRecognitionAvailable(context)` pode retornar `false` em Android 11–15 mesmo com Google Speech Services instalado. |
| *Permissões de mídia/arquivos* | **Nenhuma necessária.** | O seletor do sistema (`OpenDocument`) concede URI com permissão temporária por arquivo escolhido. |
| *Permissão `INTERNET`* | **Nenhuma necessária no app.** | O app opera 100% sem backend; eventual uso de rede pelo reconhecedor de fala ocorre dentro do processo do serviço de voz do próprio sistema Android. |

### 17.2 Dependências Gradle Previstas (Compatíveis com AGP `9.1.1` + Kotlin `2.2.10` + `compileSdk = 35`)

| Biblioteca / Plugin | Artefatos | Versão Recomendada | Justificativa |
| :--- | :--- | :--- | :--- |
| **Google KSP** | `com.google.devtools.ksp` | `2.2.10-2.0.2` | Processador de anotações oficial compatível com o Kotlin `2.2.10` integrado ao AGP `9.1.1` (necessário para gerar código do Room sem `kapt`). |
| **AndroidX Room** | `room-runtime`, `room-ktx`, `room-compiler` (`ksp`), `room-testing` (`testImplementation`) | `2.7.2` | Persistência relacional local robusta para categorias, vídeos, aliases normalizados e entradas do alfabeto. |
| **Jetpack Media3 (ExoPlayer)** | `media3-exoplayer`, `media3-ui` | `1.6.1` | Reprodução local confiável de vídeos MP4 curtos de sinais em Libras (suporte limpo a replay/loop sem tela preta entre trocas de vídeo). |
| *Carregamento de imagens* | `BitmapFactory` nativo Android + Compose `ImageBitmap` | Nativo SDK | Evita adicionar bibliotecas externas (Coil/Glide) apenas para carregar imagens locais do alfabeto e thumbnails. |

---

## 18. Riscos Técnicos, Limitações e Decisões Pendentes

### 18.1 Riscos Técnicos e Mitigações

| Risco / Limitação | Impacto | Mitigação Arquitetural |
| :--- | :--- | :--- |
| **Dependência de rede ou pacote offline do `SpeechRecognizer` em alguns aparelhos** | Reconhecimento de voz pode falhar quando o celular estiver offline sem voz `pt-BR` baixada no sistema. | Isolar totalmente em `AndroidVoiceRecognitionEngine`; exibir orientação clara para baixar voz offline do Android e manter Luva BLE, TTS, Catálogo e Alfabeto 100% funcionais offline. |
| **Microfone captar o próprio áudio do TTS da luva** | Transcrição indevida da fala sintética se ambos rodarem juntos. | Ao iniciar `startListening()`, interromper imediatamente eventual fala ativa no `SpeechFeedbackCoordinator`. |
| **Falsos-positivos clínicos na busca de sinais (ex.: negações como *"não sinto dor"*)** | Exibir vídeo de sinal oposto ao falado. | Matching determinístico por igualdade exata de expressão normalizada (`ExpressionMatcher`), sem busca aproximada/substring livre; sem correspondência validada, exibe apenas o texto. |
| **Consumo de armazenamento interno por vídeos MP4 grandes** | Crescimento do diretório privado `filesDir/libras_media/`. | Importar apenas vídeos selecionados pelo usuário (nunca embutir o dataset V-LIBRASIL no APK), limpar arquivos antigos em substituições/remoções e validar espaço disponível antes da cópia. |
| **Ciclo de vida do `SpeechRecognizer` e do `ExoPlayer`** | Vazamento de recursos de áudio/decodificador de vídeo ao trocar de aba ou minimizar o app. | Criar/encerrar `SpeechRecognizer` na Main thread, cancelar escuta e pausar `ExoPlayer` em `ON_STOP` / `DisposableEffect`. |
| **Rolagem vertical na tela principal com a nova área de voz** | Em telas compactas, os 3 blocos (Tradução Luva + Vídeo Libras + Voz Ouvinte) podem ultrapassar a altura da janela. | Preservar proporções mínimas confortáveis de cada painel com `verticalScroll` fluido na coluna da tela de Comunicação. |

### 18.2 Decisões Pendentes para Alinhamento Antes da Implementação

1. **Navegação entre as 3 seções (`Comunicação`, `Catálogo`, `Alfabeto`):** confirma a adoção de uma `NavigationBar` inferior discreta com essas 3 abas (preservando o layout interno da aba *Comunicação* fiel ao Stitch + o novo painel de voz abaixo do painel de vídeos)?
2. **Reprodução dos vídeos em Libras (`LibrasVideoPlayer`):** os vídeos de sinais devem repetir automaticamente em loop (`REPEAT_MODE_ONE`, comum em dicionários de Libras para facilitar a visualização do movimento) ou tocar uma vez e exibir botão de repetir?
3. **Interação entre Luva BLE e Catálogo/Alfabeto (confirmação de isolamento):** conforme especificado, a recepção da luva permanecerá exibindo o texto e falando via TTS sem acionar automaticamente vídeos do catálogo/alfabeto — correto? (Ou deseja no futuro que palavras da luva também consultem vídeos opcionalmente? Por padrão manteremos estritamente isolados conforme as instruções desta etapa.)

---

## 19. Sequência Recomendada das Próximas Etapas de Implementação

Para manter entregas curtas, compiláveis, testáveis e seguras (sem quebrar o que já foi validado em campo):

| Etapa | Escopo Técnico | Entrega Verificável |
| :--- | :--- | :--- |
| **Etapa 07 — Infraestrutura Local (Room + Armazenamento de Mídia)** | Adicionar KSP + Room; implementar entidades, DAOs, seeds das 7 categorias clínicas e das 26 letras (`A–Z`), `ExpressionNormalizer`, `ExpressionMatcher` e `AndroidLibrasMediaStorage` (importação/substituição/remoção sem órfãos) + testes unitários completos. | Banco local, normalizador/matcher determinístico e gerenciador de arquivos validados por testes automatizados, sem alterar a UI atual. |
| **Etapa 08 — Player de Vídeo + Seção Catálogo de Libras** | Adicionar Media3 ExoPlayer (`LibrasVideoPlayer`); implementar navegação das seções e a tela/ViewModel do **Catálogo de Libras** (categorias, cadastro/edição/ativação/remoção de vídeos MP4 via seletor do Android e gerenciamento de múltiplas expressões `LibrasVideoAlias`). | Usuário consegue cadastrar vídeos médicos reais no celular, associar expressões (`"Estou com dor"`, `"Sinto dor"`) e assistir aos sinais localmente. |
| **Etapa 09 — Seção Independente do Alfabeto em Libras (`A–Z`)** | Implementar `LibrasAlphabetViewModel` e `LibrasAlphabetScreen` com grade `A–Z`, visualização por imagem ou vídeo e importação/substituição/remoção de arquivos por letra. | Consulta completa do alfabeto em Libras funcionando de forma 100% independente do catálogo médico e da luva BLE. |
| **Etapa 10 — Comunicação por Voz (Ouvinte -> Texto + Vídeo em Libras)** | Adicionar `RECORD_AUDIO` + `<queries>`; implementar `AndroidVoiceRecognitionEngine`, `VoiceToLibrasViewModel` e `VoiceToLibrasPanel` abaixo do painel de vídeos na tela principal, integrando os 7 estados e o `LibrasVideoPanel`. | Fluxo bidirecional completo: pessoa ouvinte fala -> texto aparece e permanece visível -> vídeo correspondente em Libras toca se houver alias ativo (ou apenas texto quando não houver). |
| **Etapa 11 — Estabilização Integrada e Validação em Dispositivo Físico** | Testes integrados de ciclo de vida (BLE + TTS + Vibração + Microfone + ExoPlayer + Room), revisão de privacidade/offline e validação prática no smartphone com a luva física. | Versão bidirecional completa validada em hardware real. |


---

# Consolidação da Etapa 08 — Implementação Funcional Bidirecional

## 20. Estado Implementado na Etapa 08

1. **Evolução do Banco Local (`LibrasDatabase` `v1 → v2 → v3`):**
   - **`v2` (`MIGRATION_1_2`):** separação estrutural entre conceito/sinal (`LibrasSignEntity`), expressões em português (`LibrasSignAliasEntity` com unicidade global de `normalized_expression` entre sinais distintos) e gravações/variantes de vídeo (`LibrasVideoEntity`, permitindo múltiplos articuladores para o mesmo sinal com seleção inicial determinística `isPrimary -> displayOrder -> id`).
   - **`v3` (`MIGRATION_2_3`):** adição da tabela `communication_history` (`CommunicationHistoryEntity`) para histórico temporário local das falas reconhecidas com expiração automática após **24 horas** baseada em timestamps persistidos (`expires_at <= now`), sem duplicar vídeos `.mp4`, sem gravar áudio e sem registrar falas em logs.
2. **Player Local de Vídeos (`LibrasVideoPlaybackCoordinator` + `ExoPlayerVideoEngine`):**
   - Baseado em Jetpack Media3 (`1.6.1`), operando sobre instância ativa única por contexto com autoplay, repetição contínua (`REPEAT_MODE_ONE`), pausa/retomada, replay imediato (`seekTo(0L)`), `RESIZE_MODE_FIT` (sem restrição ao número de mãos ou movimentos corporais) e liberação segura no ciclo de vida.
3. **Reconhecimento de Voz Manual (`AndroidVoiceRecognitionEngine` + `VoiceToLibrasViewModel`):**
   - Acionado exclusivamente por botão (sem escuta contínua), interrompendo eventual fala TTS ativa antes de abrir o microfone.
   - Mantém o texto reconhecido sempre visível; em caso de correspondência exata normalizada com sinal ativo e arquivo válido, reproduz o vídeo correspondente; sem correspondência, encerra qualquer vídeo anterior e orienta o uso de expressões curtas e objetivas.
4. **Navegação Inferior e Áreas Dedicadas (`LibrasAppShell`):**
   - Três áreas organizadas na barra inferior: **Comunicação**, **Catálogo** (7 categorias médicas, busca, cadastro via SAF e variantes de gravação) e **Alfabeto (`A–Z`)** (totalmente independente do catálogo médico).
5. **Espaço Reservado para Vídeo Introdutório em Libras (`IntroLibrasPlaceholderDialog`):**
   - Estrutura de interface reservada e documentada para receber futuramente o vídeo oficial validado de apresentação e instruções em Libras (sem uso de vídeo genérico/fictício e sem gerenciamento de mídia nesta etapa).
6. **Pendências Documentadas para Validação Prática e Continuidade Futura:**
   - Seleção, curadoria e importação manual no aplicativo dos vídeos médicos validados (pelo menos 15 sinais prioritários para a demonstração).
   - Gravação, validação linguística em Libras e integração futura do vídeo introdutório oficial.
   - Testes integrados em smartphone físico (microfone real + `SpeechRecognizer` `pt-BR`, vídeos MP4 reais no Media3 e convivência simultânea com o ESP32 via BLE).
