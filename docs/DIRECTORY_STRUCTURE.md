# Estrutura de Diretórios — Libras Connect

A organização reflete os pacotes implementados até a Etapa 08, sem pastas vazias nem diretórios genéricos.

```text
App-Luva-Sensorizada/
├── README.md
├── planning_arquitetural.md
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
│       ├── README.md
│       ├── app-icon.png.png
│       └── referencia-interface.png.png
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
        │       │   ├── bluetooth/          # Contratos e decodificadores BLE
        │       │   ├── catalog/            # ExpressionNormalizer e ExpressionMatcher
        │       │   ├── feedback/           # Contratos TTS/vibracao e coordenador
        │       │   ├── model/              # LibrasSign, LibrasSignAlias, LibrasVideo, Alfabeto, Historico, BLE
        │       │   ├── player/             # VideoPlaybackEngine e LibrasVideoPlaybackCoordinator
        │       │   ├── repository/         # Contratos de Luva, Catalogo, Alfabeto e Historico
        │       │   ├── storage/            # Contrato LibrasMediaStorage
        │       │   └── voice/              # Contrato VoiceRecognitionEngine
        │       ├── data/
        │       │   ├── BleGloveRepository.kt
        │       │   ├── SimulatedBleGloveClient.kt
        │       │   ├── alphabet/           # RoomLibrasAlphabetRepository
        │       │   ├── catalog/            # RoomLibrasCatalogRepository
        │       │   ├── history/            # RoomCommunicationHistoryRepository (24h)
        │       │   └── local/              # LibrasDatabase (Room v3), DAOs e Entities
        │       ├── platform/
        │       │   ├── audio/              # AndroidTtsEngine
        │       │   ├── bluetooth/          # AndroidBleGloveClient, permissoes e transporte
        │       │   ├── haptics/            # AndroidVibrationController
        │       │   ├── player/             # ExoPlayerVideoEngine (Media3)
        │       │   ├── storage/            # AndroidLibrasMediaStorage
        │       │   └── voice/              # AndroidVoiceRecognitionEngine e VoicePermissions
        │       └── presentation/
        │           ├── alphabet/           # LibrasAlphabetScreen e LibrasAlphabetViewModel
        │           ├── catalog/            # LibrasCatalogScreen e LibrasCatalogViewModel
        │           ├── components/         # LibrasVideoPlayerCard
        │           ├── home/               # Comunicacao (Luva + Video + Voz + Historico 24h + Intro reservada)
        │           ├── navigation/         # AppSection e LibrasAppShell (NavigationBar)
        │           └── theme/              # Paleta e tipografia do Stitch
        ├── test/java/com/librasconnect/    # Testes unitarios e de integracao Room SQLite (BundledSQLiteDriver)
        └── androidTest/java/com/librasconnect/
            └── presentation/home/LibrasConnectScreenTest.kt
```
