package com.librasconnect.domain.bluetooth

import com.librasconnect.domain.model.GloveMessage
import java.io.ByteArrayOutputStream

/**
 * Implementacao configuravel de [BleDataDecoder] para testes com ESP32.
 *
 * - Em [BleFramingMode.SINGLE_PACKET_UTF8], cada notificacao gera no maximo 1 mensagem pronta.
 * - Em [BleFramingMode.NEWLINE_DELIMITED_UTF8], reune apenas bytes fragmentados de um mesmo
 *   frame de transporte ate '\n', emitindo mensagens completas independentes.
 * - Se um frame exceder [maxBufferSizeBytes], descarta integralmente o frame ate o proximo '\n',
 *   nunca emitindo conteudo truncado.
 */
class Utf8BleDataDecoder(
    private val parser: GloveMessageParser = GloveMessageParser(),
    initialMode: BleFramingMode = BleFramingMode.SINGLE_PACKET_UTF8,
    private val maxBufferSizeBytes: Int = DEFAULT_MAX_BUFFER_SIZE
) : BleDataDecoder {

    private var _framingMode: BleFramingMode = initialMode
    override val framingMode: BleFramingMode
        get() = _framingMode

    private val frameBuffer = ByteArrayOutputStream()
    private var discardingOversizedFrame: Boolean = false

    @Synchronized
    override fun setFramingMode(mode: BleFramingMode) {
        if (_framingMode != mode) {
            _framingMode = mode
            frameBuffer.reset()
            discardingOversizedFrame = false
        }
    }

    @Synchronized
    override fun onBytesReceived(bytes: ByteArray): List<GloveMessage> {
        if (bytes.isEmpty()) return emptyList()

        return when (_framingMode) {
            BleFramingMode.SINGLE_PACKET_UTF8 -> {
                listOfNotNull(parser.parse(bytes))
            }

            BleFramingMode.NEWLINE_DELIMITED_UTF8 -> {
                decodeNewlineDelimited(bytes)
            }
        }
    }

    @Synchronized
    override fun reset() {
        frameBuffer.reset()
        discardingOversizedFrame = false
    }

    private fun decodeNewlineDelimited(bytes: ByteArray): List<GloveMessage> {
        val completedMessages = mutableListOf<GloveMessage>()

        for (byte in bytes) {
            if (discardingOversizedFrame) {
                if (byte == NEWLINE_BYTE) {
                    discardingOversizedFrame = false
                    frameBuffer.reset()
                }
                continue
            }

            if (byte == NEWLINE_BYTE) {
                val frameBytes = frameBuffer.toByteArray()
                frameBuffer.reset()
                parser.parse(frameBytes)?.let { completedMessages.add(it) }
            } else if (frameBuffer.size() >= maxBufferSizeBytes) {
                frameBuffer.reset()
                discardingOversizedFrame = true
            } else {
                frameBuffer.write(byte.toInt() and 0xFF)
            }
        }

        return completedMessages
    }

    companion object {
        private const val NEWLINE_BYTE: Byte = '\n'.code.toByte()
        private const val DEFAULT_MAX_BUFFER_SIZE = 4096
    }
}
