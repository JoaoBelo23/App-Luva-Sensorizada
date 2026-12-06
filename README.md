# Libras Connect

Aplicativo Android nativo local-first para comunicação assistiva bidirecional entre uma pessoa usuária de Libras (com luva sensorizada ESP32 via BLE) e uma pessoa ouvinte, com foco inicial no contexto de saúde.

## Fluxos de Comunicação

1. **Pessoa usuária da luva → Pessoa ouvinte:** o firmware do ESP32 reconhece os sinais na luva e envia o texto via BLE; o aplicativo exibe a mensagem em destaque (com modo tela cheia) e oferece reprodução opcional `TextToSpeech` (`pt-BR`) com vibração sincronizada no smartphone.
2. **Pessoa ouvinte → Pessoa usuária de Libras:** a pessoa ouvinte toca manualmente no botão de microfone e fala em português; o aplicativo exibe o texto reconhecido e, quando há correspondência exata normalizada no catálogo local, reproduz o vídeo correspondente em Libras com repetição contínua e botão de replay.

O aplicativo funciona sem backend próprio e armazena metadados em Room SQLite e mídias em diretório interno privado (`filesDir/libras_media/`).

## Stack Tecnológica

- **Plataforma:** Android nativo (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)
- **Linguagem:** Kotlin (`2.2.10` integrado ao AGP `9.1.1`) + KSP (`2.2.10-2.0.2`)
- **Interface:** Jetpack Compose (Material 3) fiel à referência visual do Stitch
- **Persistência e Mídia Local:** AndroidX Room (`2.7.2`, schema `v3`) + Jetpack Media3 ExoPlayer (`1.6.1`)
- **Comunicação e Voz:** Android BLE nativo, `TextToSpeech` (`pt-BR`), `VibratorManager`/`Vibrator` e `SpeechRecognizer` manual (`pt-BR`)

## Documentação Técnica

- [Planejamento Arquitetural Completo](planning_arquitetural.md)
- [Arquitetura do Projeto](docs/ARCHITECTURE.md)
- [Estrutura de Diretórios](docs/DIRECTORY_STRUCTURE.md)
- [Protocolo Bluetooth (BLE)](docs/BLUETOOTH_PROTOCOL.md)
- [Requisitos Funcionais e Não Funcionais](docs/REQUIREMENTS.md)
- [Registro de Decisões Arquiteturais (ADRs)](docs/DECISIONS.md)
- [Referência Visual (Stitch)](docs/design/README.md)

## Status Atual (Etapa 08)

- [x] Etapas 01 a 05 — Arquitetura, UI Stitch, BLE real com ESP32, TTS `pt-BR` ON/OFF e vibração sincronizada validados em celular físico
- [x] Etapas 06 e 07 — Planejamento da expansão bidirecional, Room Database, armazenamento privado seguro (`AndroidLibrasMediaStorage`) e normalização/correspondência determinística
- [x] Etapa 08 — Evolução Room `v1 → v2 → v3` (`LibrasSign`, `LibrasSignAlias`, `LibrasVideo` e histórico local de 24h), player Media3 local com loop/replay, reconhecimento de voz manual, navegação inferior (`Comunicação`, `Catálogo`, `Alfabeto`) e espaço reservado para futuro vídeo introdutório em Libras

## Como Abrir e Compilar

1. Abra a pasta raiz do repositório no **Android Studio** (AGP `9.1+`, Gradle `9.3.1`, Android SDK `35`).
2. Pela linha de comando:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleDebugAndroidTest
```
