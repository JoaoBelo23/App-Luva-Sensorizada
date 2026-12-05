package com.librasconnect.domain.model

import java.util.concurrent.atomic.AtomicLong

/**
 * Representa uma palavra ou frase ja reconhecida pelo firmware do ESP32.
 * Cada nova instancia recebida substitui integralmente a mensagem exibida na interface.
 */
data class GloveMessage(
    val text: String,
    val receivedAtMillis: Long,
    val id: Long = ID_GENERATOR.incrementAndGet()
) {
    companion object {
        private val ID_GENERATOR = AtomicLong(0L)
    }
}
