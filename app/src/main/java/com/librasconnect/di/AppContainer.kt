package com.librasconnect.di

import android.content.Context
import com.librasconnect.data.BleGloveRepository
import com.librasconnect.data.alphabet.RoomLibrasAlphabetRepository
import com.librasconnect.data.catalog.RoomLibrasCatalogRepository
import com.librasconnect.data.history.RoomCommunicationHistoryRepository
import com.librasconnect.data.local.LibrasDatabase
import com.librasconnect.domain.bluetooth.BleDataDecoder
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.bluetooth.Utf8BleDataDecoder
import com.librasconnect.domain.feedback.SpeechEngine
import com.librasconnect.domain.feedback.SpeechFeedbackCoordinator
import com.librasconnect.domain.feedback.VibrationController
import com.librasconnect.domain.repository.CommunicationHistoryRepository
import com.librasconnect.domain.repository.GloveRepository
import com.librasconnect.domain.repository.LibrasAlphabetRepository
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.player.VideoPlaybackEngine
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.voice.VoiceRecognitionEngine
import com.librasconnect.platform.audio.AndroidTtsEngine
import com.librasconnect.platform.bluetooth.AndroidBleGloveClient
import com.librasconnect.platform.haptics.AndroidVibrationController
import com.librasconnect.platform.player.ExoPlayerVideoEngine
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import com.librasconnect.platform.voice.AndroidVoiceRecognitionEngine

/**
 * Conteiner manual de dependencias do Libras Connect.
 * Mantem o grafo simples e testavel sem introduzir frameworks pesados.
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val bleGloveClient: BleGloveClient = AndroidBleGloveClient(appContext)
    val gloveMessageParser: GloveMessageParser = GloveMessageParser()
    val bleDataDecoder: BleDataDecoder = Utf8BleDataDecoder(parser = gloveMessageParser)
    val gloveRepository: GloveRepository = BleGloveRepository(
        bleClient = bleGloveClient,
        dataDecoder = bleDataDecoder
    )

    val speechEngine: SpeechEngine = AndroidTtsEngine(appContext)
    val vibrationController: VibrationController = AndroidVibrationController(appContext)
    val speechFeedbackCoordinator: SpeechFeedbackCoordinator = SpeechFeedbackCoordinator(
        speechEngine = speechEngine,
        vibrationController = vibrationController
    )

    val librasDatabase: LibrasDatabase by lazy {
        LibrasDatabase.create(appContext)
    }

    val librasMediaStorage: LibrasMediaStorage by lazy {
        AndroidLibrasMediaStorage(appContext)
    }

    val librasCatalogRepository: LibrasCatalogRepository by lazy {
        RoomLibrasCatalogRepository(
            categoryDao = librasDatabase.categoryDao(),
            signDao = librasDatabase.signDao(),
            mediaStorage = librasMediaStorage,
            bundledAssetOpener = { assetPath ->
                runCatching { appContext.assets.open(assetPath) }.getOrNull()
            }
        )
    }

    val librasAlphabetRepository: LibrasAlphabetRepository by lazy {
        RoomLibrasAlphabetRepository(
            alphabetDao = librasDatabase.alphabetDao(),
            mediaStorage = librasMediaStorage
        )
    }

    val communicationHistoryRepository: CommunicationHistoryRepository by lazy {
        RoomCommunicationHistoryRepository(
            historyDao = librasDatabase.historyDao()
        )
    }

    fun createVideoPlaybackEngine(): VideoPlaybackEngine =
        ExoPlayerVideoEngine(appContext)

    fun createVideoPlaybackCoordinator(): LibrasVideoPlaybackCoordinator =
        LibrasVideoPlaybackCoordinator(
            engine = createVideoPlaybackEngine(),
            resolveManagedVideoFile = librasMediaStorage::resolveManagedFile
        )

    fun createVoiceRecognitionEngine(): VoiceRecognitionEngine =
        AndroidVoiceRecognitionEngine(appContext)

    /**
     * Acao opcional de simulacao de mensagens para desenvolvimento.
     * Em modo BLE real permanece nula para manter o simulador isolado da producao.
     */
    val simulateMessageAction: (suspend (String) -> Unit)? = null

    fun close() {
        speechFeedbackCoordinator.close()
        gloveRepository.close()
        runCatching {
            if (librasDatabase.isOpen) {
                librasDatabase.close()
            }
        }
    }
}
