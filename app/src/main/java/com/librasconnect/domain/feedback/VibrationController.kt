package com.librasconnect.domain.feedback

/**
 * Contrato desacoplado para feedback vibratorio no smartphone sincronizado a fala.
 */
interface VibrationController {
    fun startForSpeech()
    fun stop()
    fun shutdown() {
        stop()
    }
}
