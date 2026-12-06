# Arquitetura — Libras Connect

O **Libras Connect** adota **Clean Architecture Simplificada + MVVM com Unidirectional Data Flow (UDF)** em módulo único (`:app`), operando de forma **local-first** (sem backend remoto) e com injeção manual de dependências via `AppContainer`.

## Separação de Camadas

1. **Apresentação (`presentation/`):**
   - `navigation/`: `LibrasAppShell` com barra inferior entre **Comunicação**, **Catálogo** e **Alfabeto**.
   - `home/`: `LibrasConnectViewModel` (luva BLE + TTS/vibração) e `VoiceToLibrasViewModel` (reconhecimento manual de voz + correspondência exata + player de vídeo + histórico de 24h + espaço reservado para vídeo introdutório).
   - `catalog/`: `LibrasCatalogViewModel` e `LibrasCatalogScreen` para categorias clínicas, sinais, expressões alternativas e múltiplas gravações.
   - `alphabet/`: `LibrasAlphabetViewModel` e `LibrasAlphabetScreen` (`A–Z`), 100% independente do catálogo médico.
   - `components/`: `LibrasVideoPlayerCard` reutilizável sobre Media3.
2. **Domínio (`domain/`):**
   - Modelos e contratos puros em Kotlin (`LibrasSign`, `LibrasSignAlias`, `LibrasVideo`, `LibrasAlphabetEntry`, `CommunicationHistoryEntry`), `ExpressionNormalizer` + `ExpressionMatcher` determinístico exato, `SpeechFeedbackCoordinator` e `LibrasVideoPlaybackCoordinator`.
3. **Dados (`data/`):**
   - `BleGloveRepository` (fluxo BLE da luva).
   - `LibrasDatabase` (Room `v3` com migrações `MIGRATION_1_2` e `MIGRATION_2_3`), `RoomLibrasCatalogRepository`, `RoomLibrasAlphabetRepository` e `RoomCommunicationHistoryRepository`.
4. **Plataforma (`platform/`):**
   - `AndroidBleGloveClient`, `AndroidTtsEngine`, `AndroidVibrationController`, `AndroidVoiceRecognitionEngine`, `ExoPlayerVideoEngine` e `AndroidLibrasMediaStorage` (`<filesDir>/libras_media/`).

## Regras Arquiteturais Essenciais

- **Isolamento da Luva BLE:** o recebimento de mensagens do ESP32 substitui integralmente o texto exibido e aciona TTS/vibração apenas quando o controle de áudio está `ON`.
- **Segurança Clínica na Correspondência:** `ExpressionMatcher` utiliza apenas igualdade exata normalizada (`pt-BR`), exigindo sinal ativo com arquivo físico válido e rejeitando substrings parciais ou negações.
- **Sem Ambiguidade entre Sinais:** um mesmo `LibrasSign` pode ter múltiplas gravações (`LibrasVideo`) e múltiplos aliases (`LibrasSignAlias`), mas uma expressão normalizada nunca pode pertencer a dois sinais distintos.
- **Reprodução Única e Ciclo de Vida:** apenas um vídeo pode tocar por vez; trocas de vídeo substituem imediatamente o item na mesma engine e eventos `ON_STOP`/troca de aba pausam vídeos e encerram escuta de microfone.
- **Privacidade no Histórico:** registros expiram automaticamente após 24h com base em timestamps persistidos no SQLite, sem gravar áudio, sem duplicar `.mp4` e sem registrar falas em logs.
