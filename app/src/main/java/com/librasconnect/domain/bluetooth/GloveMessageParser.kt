package com.librasconnect.domain.bluetooth

import com.librasconnect.domain.model.GloveMessage

/**
 * Decodifica o payload bruto UTF-8 recebido da luva em uma mensagem pronta.
 * Nao concatena caracteres nem tenta formar palavras: trata o payload como resultado final.
 */
class GloveMessageParser(
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun parse(payload: ByteArray): GloveMessage? {
        if (payload.isEmpty()) return null

        val cleanedText = payload
            .toString(Charsets.UTF_8)
            .replace("\u0000", "")
            .trim()

        if (cleanedText.isEmpty()) return null

        return GloveMessage(
            text = cleanedText,
            receivedAtMillis = clock()
        )
    }
}
