package com.librasconnect.data

import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.model.GloveMessage
import com.librasconnect.domain.repository.GloveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Repositorio em memoria responsavel por transformar payloads da luva em mensagens prontas.
 * Regra inviolavel: toda nova mensagem valida substitui integralmente [currentMessage].
 */
class BleGloveRepository(
    private val bleClient: BleGloveClient,
    private val parser: GloveMessageParser = GloveMessageParser(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : GloveRepository {

    override val connectionState: StateFlow<ConnectionState> = bleClient.connectionState

    private val _currentMessage = MutableStateFlow<GloveMessage?>(null)
    override val currentMessage: StateFlow<GloveMessage?> = _currentMessage.asStateFlow()

    init {
        scope.launch {
            bleClient.incomingPayloads.collect { rawBytes ->
                val parsed = parser.parse(rawBytes)
                if (parsed != null) {
                    _currentMessage.value = parsed
                }
            }
        }
    }

    override suspend fun connect() {
        bleClient.connect()
    }

    override suspend fun disconnect() {
        bleClient.disconnect()
    }

    override fun close() {
        scope.cancel()
        bleClient.close()
    }
}
