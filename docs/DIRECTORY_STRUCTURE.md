# Estrutura de Diretórios — Libras Connect

A organização evita diretórios genéricos (`utils`, `helpers`, `managers`) e não cria pastas vazias para antecipar funcionalidades futuras.

```text
App-Luva-Sensorizada/
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── docs/
│   ├── ARCHITECTURE.md
│   ├── DIRECTORY_STRUCTURE.md
│   ├── BLUETOOTH_PROTOCOL.md
│   ├── REQUIREMENTS.md
│   ├── DECISIONS.md
│   └── design/
│       └── README.md             # Coloque aqui a imagem de referencia do Stitch
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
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
        │       │   │   └── GloveMessage.kt
        │       │   ├── bluetooth/
        │       │   │   ├── BleGloveClient.kt
        │       │   │   └── GloveMessageParser.kt
        │       │   └── repository/
        │       │       └── GloveRepository.kt
        │       ├── data/
        │       │   ├── BleGloveRepository.kt
        │       │   └── SimulatedBleGloveClient.kt
        │       └── presentation/
        │           ├── theme/
        │           │   ├── Color.kt
        │           │   ├── Theme.kt
        │           │   └── Type.kt
        │           └── home/
        │               ├── LibrasConnectScreen.kt
        │               ├── LibrasConnectUiState.kt
        │               ├── LibrasConnectViewModel.kt
        │               ├── LibrasTestTags.kt
        │               └── components/
        │                   ├── ConnectionHeader.kt
        │                   ├── FullscreenTranslationOverlay.kt
        │                   ├── LibrasVideoPlaceholder.kt
        │                   ├── SimulationControlSheet.kt
        │                   └── TranslationPanel.kt
        ├── test/java/com/librasconnect/
        │   ├── data/BleGloveRepositoryTest.kt
        │   ├── domain/bluetooth/GloveMessageParserTest.kt
        │   └── presentation/home/LibrasConnectViewModelTest.kt
        └── androidTest/java/com/librasconnect/
            └── presentation/home/LibrasConnectScreenTest.kt
```

## Evolução Prevista nas Próximas Etapas

- **Etapa 04 (`platform/bluetooth/`):** `BleConfig.kt` e `AndroidBleGloveClient.kt` implementando `BleGloveClient`.
- **Etapa 05 (`domain/feedback/`, `platform/audio/`, `platform/haptics/`):** `SpeechState.kt`, `SpeechEngine.kt`, `VibrationController.kt`, `SpeechFeedbackCoordinator.kt`, `AndroidTtsEngine.kt` e `AndroidVibrationController.kt`.
- **Etapa 06:** ampliação de testes de áudio/vibração/BLE e validação ponta a ponta com a luva física.
