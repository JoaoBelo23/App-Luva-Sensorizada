package com.librasconnect.domain.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Utf8BleDataDecoderTest {

    @Test
    fun `modo pacote unico decodifica UTF-8 completo e descarta pacotes vazios`() {
        val decoder = Utf8BleDataDecoder(
            parser = GloveMessageParser(clock = { 1000L }),
            initialMode = BleFramingMode.SINGLE_PACKET_UTF8
        )

        val empty = decoder.onBytesReceived("  \u0000\r\n ".toByteArray(Charsets.UTF_8))
        assertTrue(empty.isEmpty())

        val result = decoder.onBytesReceived("OLÁ, TUDO BEM?".toByteArray(Charsets.UTF_8))
        assertEquals(1, result.size)
        assertEquals("OLÁ, TUDO BEM?", result.first().text)
    }

    @Test
    fun `modo delimitado por nova linha remonta fragmentos BLE de uma mensagem completa`() {
        val decoder = Utf8BleDataDecoder(
            parser = GloveMessageParser(clock = { 2000L }),
            initialMode = BleFramingMode.NEWLINE_DELIMITED_UTF8
        )

        val part1 = decoder.onBytesReceived("OLÁ, ".toByteArray(Charsets.UTF_8))
        val part2 = decoder.onBytesReceived("TUDO ".toByteArray(Charsets.UTF_8))
        assertTrue(part1.isEmpty())
        assertTrue(part2.isEmpty())

        val part3 = decoder.onBytesReceived("BEM?\r\n".toByteArray(Charsets.UTF_8))
        assertEquals(1, part3.size)
        assertEquals("OLÁ, TUDO BEM?", part3.first().text)
    }

    @Test
    fun `modo delimitado emite multiplas mensagens completas recebidas no mesmo buffer`() {
        val decoder = Utf8BleDataDecoder(
            parser = GloveMessageParser(clock = { 3000L }),
            initialMode = BleFramingMode.NEWLINE_DELIMITED_UTF8
        )

        val result = decoder.onBytesReceived("A\nB\nCASA\n".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("A", "B", "CASA"), result.map { it.text })
    }

    @Test
    fun `overflow do buffer descarta a mensagem inteira ate o proximo delimitador sem emitir cauda truncada`() {
        val decoder = Utf8BleDataDecoder(
            parser = GloveMessageParser(clock = { 3500L }),
            initialMode = BleFramingMode.NEWLINE_DELIMITED_UTF8,
            maxBufferSizeBytes = 16
        )

        // Excede o limite de 16 bytes sem '\n': deve entrar em modo de descarte
        val chunk1 = decoder.onBytesReceived("MENSAGEM_MUITO_LONGA_ACIMA_DO_LIMITE".toByteArray(Charsets.UTF_8))
        assertTrue(chunk1.isEmpty())

        // Cauda da mesma mensagem gigante terminada em '\n': deve ser descartada integralmente
        val chunk2 = decoder.onBytesReceived("_CAUDA_TRUNCADA\n".toByteArray(Charsets.UTF_8))
        assertTrue(chunk2.isEmpty())

        // Proxima mensagem valida apos o '\n' deve ser processada normalmente
        val chunk3 = decoder.onBytesReceived("CASA\n".toByteArray(Charsets.UTF_8))
        assertEquals(1, chunk3.size)
        assertEquals("CASA", chunk3.first().text)
    }

    @Test
    fun `reset limpa fragmentos incompletos pendentes no buffer`() {
        val decoder = Utf8BleDataDecoder(
            parser = GloveMessageParser(clock = { 4000L }),
            initialMode = BleFramingMode.NEWLINE_DELIMITED_UTF8
        )

        decoder.onBytesReceived("FRAG".toByteArray(Charsets.UTF_8))
        decoder.reset()

        val result = decoder.onBytesReceived("CASA\n".toByteArray(Charsets.UTF_8))
        assertEquals(1, result.size)
        assertEquals("CASA", result.first().text)
    }
}
