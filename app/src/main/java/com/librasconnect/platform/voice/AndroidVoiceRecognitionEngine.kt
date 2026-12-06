package com.librasconnect.platform.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.librasconnect.domain.voice.VoiceEngineEvent
import com.librasconnect.domain.voice.VoiceErrorReason
import com.librasconnect.domain.voice.VoiceRecognitionEngine

object VoicePermissions {
    const val RECORD_AUDIO_PERMISSION: String = Manifest.permission.RECORD_AUDIO

    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            RECORD_AUDIO_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
}

/**
 * Implementacao Android de [VoiceRecognitionEngine] sobre [SpeechRecognizer].
 *
 * Garantias:
 * - Captura manual unica (nunca reinicia escuta automaticamente).
 * - Nao armazena audio e nunca registra o texto reconhecido em logs.
 * - Executa todas as chamadas do SpeechRecognizer na Main thread.
 * - Encerra recursos com seguranca em cancelamento, erro ou saida da tela.
 */
class AndroidVoiceRecognitionEngine(
    context: Context
) : VoiceRecognitionEngine {

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var listener: ((VoiceEngineEvent) -> Unit)? = null
    private var activeSessionId: Long = 0L

    override val isAvailable: Boolean
        get() = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }
            .getOrDefault(false)

    override fun setListener(listener: ((VoiceEngineEvent) -> Unit)?) {
        this.listener = listener
    }

    override fun startSingleUtterance(languageTag: String) {
        runOnMain {
            if (!VoicePermissions.hasRecordAudioPermission(appContext)) {
                listener?.invoke(
                    VoiceEngineEvent.Error(
                        reason = VoiceErrorReason.PERMISSION_REQUIRED,
                        message = "A permissão de microfone é necessária para reconhecer a fala."
                    )
                )
                return@runOnMain
            }

            if (!isAvailable) {
                listener?.invoke(
                    VoiceEngineEvent.Error(
                        reason = VoiceErrorReason.UNAVAILABLE,
                        message = "Serviço de reconhecimento de voz não disponível neste dispositivo."
                    )
                )
                return@runOnMain
            }

            destroyCurrentRecognizer()

            val sessionId = ++activeSessionId
            val speechRecognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }.getOrNull()

            if (speechRecognizer == null) {
                listener?.invoke(
                    VoiceEngineEvent.Error(
                        reason = VoiceErrorReason.UNAVAILABLE,
                        message = "Não foi possível inicializar o reconhecimento de voz."
                    )
                )
                return@runOnMain
            }

            recognizer = speechRecognizer
            speechRecognizer.setRecognitionListener(createRecognitionListener(sessionId))

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            }

            runCatching {
                speechRecognizer.startListening(intent)
            }.onFailure {
                destroyCurrentRecognizer()
                listener?.invoke(
                    VoiceEngineEvent.Error(
                        reason = VoiceErrorReason.UNKNOWN,
                        message = "Falha ao iniciar o microfone para reconhecimento de voz."
                    )
                )
            }
        }
    }

    override fun stopListening() {
        runOnMain {
            runCatching { recognizer?.stopListening() }
        }
    }

    override fun cancel() {
        runOnMain {
            activeSessionId++
            destroyCurrentRecognizer()
            listener?.invoke(VoiceEngineEvent.Cancelled)
        }
    }

    override fun release() {
        runOnMain {
            activeSessionId++
            listener = null
            destroyCurrentRecognizer()
        }
    }

    private fun createRecognitionListener(sessionId: Long): RecognitionListener =
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (sessionId != activeSessionId) return
                listener?.invoke(VoiceEngineEvent.ListeningStarted)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                if (sessionId != activeSessionId) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                if (!partial.isNullOrEmpty()) {
                    listener?.invoke(VoiceEngineEvent.PartialTranscript(partial))
                }
            }

            override fun onResults(results: Bundle?) {
                if (sessionId != activeSessionId) return
                activeSessionId++
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.mapNotNull { raw -> raw.trim().takeIf { it.isNotEmpty() } }
                    .orEmpty()
                destroyCurrentRecognizer()

                if (candidates.isEmpty()) {
                    listener?.invoke(
                        VoiceEngineEvent.Error(
                            reason = VoiceErrorReason.NO_SPEECH,
                            message = "Nenhuma fala foi reconhecida. Toque no microfone para tentar novamente."
                        )
                    )
                } else {
                    listener?.invoke(VoiceEngineEvent.FinalResults(candidates))
                }
            }

            override fun onError(error: Int) {
                if (sessionId != activeSessionId) return
                activeSessionId++
                destroyCurrentRecognizer()
                val (reason, message) = mapSpeechError(error)
                listener?.invoke(VoiceEngineEvent.Error(reason = reason, message = message))
            }
        }

    private fun mapSpeechError(error: Int): Pair<VoiceErrorReason, String> = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            VoiceErrorReason.PERMISSION_REQUIRED to
                "A permissão de microfone é necessária para reconhecer a fala."

        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            VoiceErrorReason.NO_SPEECH to
                "Nenhuma fala foi detectada. Toque no microfone e fale de forma clara."

        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER ->
            VoiceErrorReason.NETWORK_OR_OFFLINE to
                "Reconhecimento de voz indisponível sem rede ou pacote de voz offline em português."

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            VoiceErrorReason.BUSY to
                "O reconhecedor de voz está ocupado. Aguarde um instante e tente novamente."

        SpeechRecognizer.ERROR_AUDIO ->
            VoiceErrorReason.UNKNOWN to
                "Não foi possível acessar o áudio do microfone."

        else ->
            VoiceErrorReason.UNKNOWN to
                "Não foi possível concluir o reconhecimento de voz. Tente novamente."
    }

    private fun destroyCurrentRecognizer() {
        val current = recognizer ?: return
        recognizer = null
        runCatching {
            current.cancel()
            current.destroy()
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
