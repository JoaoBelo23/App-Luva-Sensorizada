# Libras Connect

Aplicativo Android nativo para comunicação assistiva integrado a uma luva inteligente baseada em ESP32 com comunicação Bluetooth Low Energy (BLE).

## Objetivo

O **Libras Connect** recebe via BLE palavras ou frases **já reconhecidas pelo firmware do ESP32** e as apresenta de forma clara, acessível e imediata ao usuário.

### Fronteira de responsabilidades (Hardware vs. Aplicativo)

- **ESP32 (Firmware):** captura sensores flexíveis e MPU6050, reconhece o sinal realizado e envia o resultado pronto.
- **Aplicativo Android:** recebe o resultado pronto, substitui integralmente o texto exibido na tela e permite reprodução de áudio (`pt-BR`) sob demanda com vibração sincronizada no smartphone.

O aplicativo **não** realiza reconhecimento de gestos, interpretação de movimentos ou formação/concatenação de palavras.

## Stack Tecnológica

- **Plataforma:** Android nativo (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)
- **Linguagem:** Kotlin (built-in no AGP 9.1.1)
- **Interface:** Jetpack Compose (Material 3)
- **Assincronismo / Estado:** Kotlin Coroutines e `StateFlow`
- **Comunicação:** Android BLE nativo (`android.bluetooth.*`), desacoplado por interface e compatível com fonte simulada para testes sem a luva
- **Áudio e Vibração:** Android `TextToSpeech` (`pt-BR`) e `VibratorManager` / `Vibrator` do smartphone

## Documentação Técnica

- [Arquitetura do Projeto](docs/ARCHITECTURE.md)
- [Estrutura de Diretórios](docs/DIRECTORY_STRUCTURE.md)
- [Protocolo Bluetooth (BLE)](docs/BLUETOOTH_PROTOCOL.md)
- [Requisitos Funcionais e Não Funcionais](docs/REQUIREMENTS.md)
- [Registro de Decisões Arquiteturais (ADRs)](docs/DECISIONS.md)
- [Referência Visual (Stitch)](docs/design/README.md)

## Status Atual (Etapa 05)

- [x] Etapa 01 — Planejamento arquitetural aprovado
- [x] Etapa 02 — Estrutura Android Gradle, documentação técnica, modelos/contratos base e contêiner de dependências
- [x] Etapa 03 — Interface Jetpack Compose fiel à referência do Stitch (`docs/design/referencia-interface.png.png`), `LibrasConnectViewModel` e testes
- [x] Etapa 04 — Integração BLE real validada fisicamente com ESP32 (`AndroidBleGloveClient`, seleção manual de dispositivo e característica `NOTIFY`/`INDICATE`, CCCD `0x2902` e `BleDataDecoder`)
- [x] Etapa 05 — Controle toggle ON/OFF de áudio, `TextToSpeech` (`pt-BR`) automático para novas mensagens quando ON e vibração sincronizada validados em celular físico
- [x] Etapa 06 — Planejamento arquitetural da expansão bidirecional aprovado ([planning_arquitetural.md](planning_arquitetural.md))
- [x] Etapa 07 — Infraestrutura local offline com Room Database, repositórios do Catálogo Clínico e Alfabeto (`A–Z`), `ExpressionNormalizer`/`ExpressionMatcher` determinístico e `AndroidLibrasMediaStorage`
- [ ] Etapa 08 — Player de vídeo Media3 e interface do Catálogo de Libras

## Como Abrir e Compilar

1. Abra a pasta raiz do repositório no **Android Studio** (compatível com AGP 9.1+ e Gradle 9.3.1) com **Android SDK 35** instalado.
2. Para compilar via linha de comando (com `ANDROID_HOME` configurado):

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
