package com.librasconnect.domain.feedback

import com.librasconnect.domain.model.GloveMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordenador de dominio responsavel por:
 * - Manter o estado do controle toggle ON/OFF de audio (iniciando em OFF).
 * - Falar automaticamente apenas mensagens novas recebidas APOS o audio estar ON.
 * - Nao reproduzir mensagens antigas ao ativar o audio.
 * - Interromper imediatamente a fala anterior quando uma nova mensagem chegar (sem fila).
 * - Sincronizar o inicio e o termino da vibracao com o estado real da fala, ignorando callbacks antigos.
 * - Interromper fala e vibracao ao desativar o audio, perder foco da aplicacao ou encerrar recursos.
 */
class SpeechFeedbackCoordinator(
    private val speechEngine: SpeechEngine,
    private val vibrationController: VibrationController
) {

    private val lock = Any()
    private val utteranceCounter = AtomicLong(0L)

    private val _isAudioEnabled = MutableStateFlow(false)
    val isAudioEnabled: StateFlow<Boolean> = _isAudioEnabled.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    val errorMessage: StateFlow<String?> = speechEngine.errorMessage

    private var isForegroundActive: Boolean = true
    private var activeUtteranceId: String? = null
    private var lastSpokenMessageId: Long? = null

    private val engineListener = object : SpeechEngineListener {
        override fun onSpeechStarted(utteranceId: String) {
            val shouldVibrate = synchronized(lock) {
                if (_isAudioEnabled.value && isForegroundActive && activeUtteranceId == utteranceId) {
                    _isSpeaking.value = true
                    true
                } else {
                    false
                }
            }

            if (shouldVibrate) {
                vibrationController.startForSpeech()
            } else {
                // Protecao contra callback atrasado apos desativacao ou perda de contexto
                vibrationController.stop()
            }
        }

        override fun onSpeechCompleted(utteranceId: String) {
            finishUtteranceIfActive(utteranceId)
        }

        override fun onSpeechStopped(utteranceId: String) {
            finishUtteranceIfActive(utteranceId)
        }

        override fun onSpeechError(utteranceId: String) {
            finishUtteranceIfActive(utteranceId)
        }
    }

    init {
        speechEngine.setListener(engineListener)
    }

    fun toggleAudio() {
        val nextState = synchronized(lock) { !_isAudioEnabled.value }
        setAudioEnabled(nextState)
    }

    fun setAudioEnabled(enabled: Boolean) {
        val shouldStopPlayback = synchronized(lock) {
            _isAudioEnabled.value = enabled
            if (!enabled) {
                activeUtteranceId = null
                _isSpeaking.value = false
                true
            } else {
                false
            }
        }

        if (shouldStopPlayback) {
            speechEngine.stop()
            vibrationController.stop()
        }
    }

    fun onNewMessageReceived(message: GloveMessage) {
        val text = message.text
        if (text.isBlank()) return

        val utteranceId: String = synchronized(lock) {
            if (!_isAudioEnabled.value || !isForegroundActive) {
                return
            }
            if (lastSpokenMessageId == message.id) {
                return
            }
            lastSpokenMessageId = message.id

            val nextUtteranceId = "libras_utt_${utteranceCounter.incrementAndGet()}"
            activeUtteranceId = nextUtteranceId
            _isSpeaking.value = false
            nextUtteranceId
        }

        // Encerra qualquer vibracao da mensagem anterior antes da nova sintese iniciar
        vibrationController.stop()
        speechEngine.speak(text = text, utteranceId = utteranceId)
    }

    fun onForegroundChanged(inForeground: Boolean) {
        val shouldStop = synchronized(lock) {
            isForegroundActive = inForeground
            if (!inForeground) {
                activeUtteranceId = null
                _isSpeaking.value = false
                true
            } else {
                false
            }
        }

        if (shouldStop) {
            speechEngine.stop()
            vibrationController.stop()
        }
    }

    fun stopCurrentPlayback() {
        synchronized(lock) {
            activeUtteranceId = null
            _isSpeaking.value = false
        }
        speechEngine.stop()
        vibrationController.stop()
    }

    fun close() {
        synchronized(lock) {
            _isAudioEnabled.value = false
            activeUtteranceId = null
            _isSpeaking.value = false
        }
        speechEngine.setListener(null)
        vibrationController.shutdown()
        speechEngine.shutdown()
    }

    private fun finishUtteranceIfActive(utteranceId: String) {
        val wasActive = synchronized(lock) {
            if (activeUtteranceId == utteranceId) {
                activeUtteranceId = null
                _isSpeaking.value = false
                true
            } else {
                false
            }
        }

        if (wasActive) {
            vibrationController.stop()
        }
    }
}
