package com.librasconnect.di

import com.librasconnect.data.BleGloveRepository
import com.librasconnect.data.SimulatedBleGloveClient
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.repository.GloveRepository

/**
 * Conteiner manual de dependencias do Libras Connect.
 * Mantem o grafo simples e testavel sem introduzir frameworks pesados no MVP.
 */
class AppContainer {
    private val simulatedBleClient: SimulatedBleGloveClient = SimulatedBleGloveClient()
    val bleGloveClient: BleGloveClient = simulatedBleClient
    val gloveMessageParser: GloveMessageParser = GloveMessageParser()
    val gloveRepository: GloveRepository = BleGloveRepository(
        bleClient = bleGloveClient,
        parser = gloveMessageParser
    )

    /**
     * Acao opcional de simulacao de mensagens para desenvolvimento.
     * Sera nula quando a implementacao BLE real estiver ativa.
     */
    val simulateMessageAction: (suspend (String) -> Unit)? = simulatedBleClient::emitSimulatedMessage

    fun close() {
        gloveRepository.close()
    }
}
