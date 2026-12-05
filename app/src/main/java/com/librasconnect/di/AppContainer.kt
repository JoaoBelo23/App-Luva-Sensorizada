package com.librasconnect.di

import android.content.Context
import com.librasconnect.data.BleGloveRepository
import com.librasconnect.domain.bluetooth.BleDataDecoder
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.bluetooth.Utf8BleDataDecoder
import com.librasconnect.domain.feedback.SpeechEngine
import com.librasconnect.domain.feedback.SpeechFeedbackCoordinator
import com.librasconnect.domain.feedback.VibrationController
import com.librasconnect.domain.repository.GloveRepository
import com.librasconnect.platform.audio.AndroidTtsEngine
import com.librasconnect.platform.bluetooth.AndroidBleGloveClient
import com.librasconnect.platform.haptics.AndroidVibrationController

/**
 * Conteiner manual de dependencias do Libras Connect.
 * Mantem o grafo simples e testavel sem introduzir frameworks pesados no MVP.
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

    /**
     * Acao opcional de simulacao de mensagens para desenvolvimento.
     * Em modo BLE real permanece nula para manter o simulador isolado da producao.
     */
    val simulateMessageAction: (suspend (String) -> Unit)? = null

    fun close() {
        speechFeedbackCoordinator.close()
        gloveRepository.close()
    }
}
