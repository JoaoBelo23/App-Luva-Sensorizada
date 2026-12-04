package com.librasconnect.domain.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GloveMessageParserTest {

    private val parser = GloveMessageParser(clock = { 123456L })

    @Test
    fun `parse decodifica UTF-8 com acentos e remove quebras de linha e nulos`() {
        val payload = "  Olá, tudo bem?\r\n\u0000".toByteArray(Charsets.UTF_8)

        val message = parser.parse(payload)

        assertEquals("Olá, tudo bem?", message?.text)
        assertEquals(123456L, message?.receivedAtMillis)
    }

    @Test
    fun `parse retorna null para payload vazio ou apenas espacos`() {
        assertNull(parser.parse(ByteArray(0)))
        assertNull(parser.parse("   \r\n\u0000 ".toByteArray(Charsets.UTF_8)))
    }
}
