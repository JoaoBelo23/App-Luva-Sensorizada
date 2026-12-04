package com.librasconnect.domain.model

/**
 * Representa uma palavra ou frase ja reconhecida pelo firmware do ESP32.
 * Cada nova instancia recebida substitui integralmente a mensagem exibida na interface.
 */
data class GloveMessage(
    val text: String,
    val receivedAtMillis: Long
)
