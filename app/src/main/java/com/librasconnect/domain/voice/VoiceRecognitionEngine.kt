package com.librasconnect.domain.voice

enum class VoiceErrorReason {
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    NO_SPEECH,
    NETWORK_OR_OFFLINE,
    BUSY,
    UNKNOWN
}

sealed interface VoiceEngineEvent {
    data object ListeningStarted : VoiceEngineEvent
    data class PartialTranscript(val text: String) : VoiceEngineEvent
    data class FinalResults(val candidates: List<String>) : VoiceEngineEvent
    data class Error(val reason: VoiceErrorReason, val message: String) : VoiceEngineEvent
    data object Cancelled : VoiceEngineEvent
}

/**
 * Contrato de reconhecimento de fala manual por captura unica (sem escuta continua).
 */
interface VoiceRecognitionEngine {
    val isAvailable: Boolean
    fun setListener(listener: ((VoiceEngineEvent) -> Unit)?)
    fun startSingleUtterance(languageTag: String = "pt-BR")
    fun stopListening()
    fun cancel()
    fun release()
}
