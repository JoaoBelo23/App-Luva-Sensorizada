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
        │       │   │   ├── BleCharacteristicInfo.kt
        │       │   │   ├── BleDeviceInfo.kt
        │       │   │   ├── BleRawPacket.kt
        │       │   │   ├── ConnectionState.kt
        │       │   │   ├── GloveMessage.kt
        │       │   │   ├── LibrasAlphabetEntry.kt
        │       │   │   ├── LibrasCategory.kt
        │       │   │   ├── LibrasVideo.kt
        │       │   │   └── LibrasVideoAlias.kt
        │       │   ├── bluetooth/
        │       │   │   ├── BleDataDecoder.kt
        │       │   │   ├── BleFramingMode.kt
        │       │   │   ├── BleGloveClient.kt
        │       │   │   ├── GloveMessageParser.kt
        │       │   │   └── Utf8BleDataDecoder.kt
        │       │   ├── catalog/
        │       │   │   ├── ExpressionMatcher.kt
        │       │   │   └── ExpressionNormalizer.kt
        │       │   ├── feedback/
        │       │   │   ├── SpeechEngine.kt
        │       │   │   ├── SpeechFeedbackCoordinator.kt
        │       │   │   └── VibrationController.kt
        │       │   ├── storage/
        │       │   │   └── LibrasMediaStorage.kt
        │       │   └── repository/
        │       │       ├── GloveRepository.kt
        │       │       ├── LibrasAlphabetRepository.kt
        │       │       └── LibrasCatalogRepository.kt
        │       ├── data/
        │       │   ├── BleGloveRepository.kt
        │       │   ├── SimulatedBleGloveClient.kt
        │       │   ├── alphabet/
        │       │   │   └── RoomLibrasAlphabetRepository.kt
        │       │   ├── catalog/
        │       │   │   └── RoomLibrasCatalogRepository.kt
        │       │   └── local/
        │       │       ├── LibrasDatabase.kt
        │       │       ├── dao/
        │       │       │   ├── LibrasAlphabetDao.kt
        │       │       │   ├── LibrasCategoryDao.kt
        │       │       │   └── LibrasVideoDao.kt
        │       │       └── entity/
        │       │           ├── LibrasAlphabetEntryEntity.kt
        │       │           ├── LibrasCategoryEntity.kt
        │       │           ├── LibrasVideoAliasEntity.kt
        │       │           ├── LibrasVideoEntity.kt
        │       │           └── LibrasVideoWithRelations.kt
        │       ├── platform/
        │       │   ├── audio/
        │       │   │   └── AndroidTtsEngine.kt
        │       │   ├── bluetooth/
        │       │   │   ├── AndroidBleGloveClient.kt
        │       │   │   ├── BlePermissions.kt
        │       │   │   └── BleTransportAdapter.kt
        │       │   ├── haptics/
        │       │   │   └── AndroidVibrationController.kt
        │       │   └── storage/
        │       │       └── AndroidLibrasMediaStorage.kt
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
        │                   ├── BleConnectionSheet.kt
        │                   ├── ConnectionHeader.kt
        │                   ├── FullscreenTranslationOverlay.kt
        │                   ├── LibrasVideoPlaceholder.kt
        │                   ├── SimulationControlSheet.kt
        │                   └── TranslationPanel.kt
        ├── test/java/com/librasconnect/
        │   ├── data/BleGloveRepositoryTest.kt
        │   ├── domain/bluetooth/GloveMessageParserTest.kt
        │   ├── domain/bluetooth/Utf8BleDataDecoderTest.kt
        │   ├── domain/feedback/SpeechFeedbackCoordinatorTest.kt
        │   ├── platform/bluetooth/AndroidBleGloveClientTest.kt
        │   └── presentation/home/LibrasConnectViewModelTest.kt
        └── androidTest/java/com/librasconnect/
            └── presentation/home/LibrasConnectScreenTest.kt
```
