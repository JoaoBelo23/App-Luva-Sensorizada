package com.librasconnect.domain.bluetooth

import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Contrato desacoplado de comunicacao com a luva inteligente.
 * Permite alternar entre BLE real (AndroidBleGloveClient) e fonte simulada (SimulatedBleGloveClient).
 */
interface BleGloveClient {
    val connectionState: StateFlow<ConnectionState>
    val incomingPayloads: Flow<ByteArray>

    suspend fun connect()
    suspend fun disconnect()
    fun close()
}
