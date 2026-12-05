package com.librasconnect.platform.audio

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.librasconnect.domain.feedback.SpeechEngine
import com.librasconnect.domain.feedback.SpeechEngineListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Implementacao Android nativa de [SpeechEngine] utilizando [TextToSpeech] em pt-BR.
 *
 * - Usa applicationContext para evitar vazamento de Activity.
 * - Fala sempre com [TextToSpeech.QUEUE_FLUSH] para interromper falas anteriores sem formar fila.
 * - Trata falha de inicializacao e ausencia do idioma pt-BR sem travar o aplicativo.
 */
class AndroidTtsEngine(
    context: Context
) : SpeechEngine {

    private enum class InitState {
        INITIALIZING,
        READY,
        UNAVAILABLE
    }

    private data class PendingUtterance(
        val text: String,
        val utteranceId: String
    )

    private val appContext: Context = context.applicationContext
    private val lock = Any()
    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

    private val _errorMessage = MutableStateFlow<String?>(null)
    override val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @Volatile
    private var listenerRef: SpeechEngineListener? = null

    private var tts: TextToSpeech? = null
    private var initState: InitState = InitState.INITIALIZING
    private var pendingUtterance: PendingUtterance? = null
    private var isShutdown: Boolean = false

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            if (utteranceId != null) {
                listenerRef?.onSpeechStarted(utteranceId)
            }
        }

        override fun onDone(utteranceId: String?) {
            if (utteranceId != null) {
                listenerRef?.onSpeechCompleted(utteranceId)
            }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            if (utteranceId != null) {
                listenerRef?.onSpeechStopped(utteranceId)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            if (utteranceId != null) {
                listenerRef?.onSpeechError(utteranceId)
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            if (utteranceId != null) {
                listenerRef?.onSpeechError(utteranceId)
            }
        }
    }

    init {
        val createdEngine = runCatching {
            TextToSpeech(appContext) { status ->
                onTtsInitialized(status)
            }
        }.getOrElse {
            synchronized(lock) {
                initState = InitState.UNAVAILABLE
            }
            _errorMessage.value = "Não foi possível inicializar o motor TextToSpeech."
            null
        }

        synchronized(lock) {
            if (!isShutdown) {
                tts = createdEngine
            } else {
                runCatching { createdEngine?.shutdown() }
            }
        }
    }

    override fun setListener(listener: SpeechEngineListener?) {
        listenerRef = listener
    }

    override fun speak(text: String, utteranceId: String) {
        val engineToUse: TextToSpeech?
        val stateSnapshot: InitState

        synchronized(lock) {
            if (isShutdown) return
            stateSnapshot = initState
            if (stateSnapshot == InitState.INITIALIZING) {
                pendingUtterance = PendingUtterance(text = text, utteranceId = utteranceId)
                return
            }
            engineToUse = tts
        }

        if (stateSnapshot == InitState.UNAVAILABLE || engineToUse == null) {
            listenerRef?.onSpeechError(utteranceId)
            return
        }

        val result = runCatching {
            engineToUse.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result == TextToSpeech.ERROR) {
            listenerRef?.onSpeechError(utteranceId)
        }
    }

    override fun stop() {
        val engineToStop = synchronized(lock) {
            pendingUtterance = null
            tts
        }
        runCatching { engineToStop?.stop() }
    }

    override fun shutdown() {
        val engineToShutdown = synchronized(lock) {
            isShutdown = true
            pendingUtterance = null
            val current = tts
            tts = null
            current
        }
        listenerRef = null
        runCatching {
            engineToShutdown?.stop()
            engineToShutdown?.shutdown()
        }
    }

    private fun onTtsInitialized(status: Int) {
        val engine: TextToSpeech?
        val pending: PendingUtterance?

        synchronized(lock) {
            if (isShutdown) return
            engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                initState = InitState.UNAVAILABLE
                pending = pendingUtterance
                pendingUtterance = null
                _errorMessage.value = "Motor de síntese de voz (TTS) indisponível no dispositivo."
                if (pending != null) {
                    listenerRef?.onSpeechError(pending.utteranceId)
                }
                return
            }

            val langResult = runCatching { engine.setLanguage(ptBrLocale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)

            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                initState = InitState.UNAVAILABLE
                pending = pendingUtterance
                pendingUtterance = null
                _errorMessage.value =
                    "Idioma português brasileiro (pt-BR) indisponível no TextToSpeech do aparelho."
                if (pending != null) {
                    listenerRef?.onSpeechError(pending.utteranceId)
                }
                return
            }

            runCatching {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                engine.setAudioAttributes(audioAttributes)
                engine.setOnUtteranceProgressListener(progressListener)
            }

            initState = InitState.READY
            _errorMessage.value = null
            pending = pendingUtterance
            pendingUtterance = null
        }

        if (pending != null) {
            speak(pending.text, pending.utteranceId)
        }
    }
}
