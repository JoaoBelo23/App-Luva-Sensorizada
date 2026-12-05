package com.librasconnect.domain.feedback

import kotlinx.coroutines.flow.StateFlow

interface SpeechEngineListener {
    fun onSpeechStarted(utteranceId: String)
    fun onSpeechCompleted(utteranceId: String)
    fun onSpeechStopped(utteranceId: String)
    fun onSpeechError(utteranceId: String)
}

/**
 * Contrato desacoplado para sintese de voz (Text-to-Speech).
 */
interface SpeechEngine {
    val errorMessage: StateFlow<String?>

    fun setListener(listener: SpeechEngineListener?)
    fun speak(text: String, utteranceId: String)
    fun stop()
    fun shutdown()
}
