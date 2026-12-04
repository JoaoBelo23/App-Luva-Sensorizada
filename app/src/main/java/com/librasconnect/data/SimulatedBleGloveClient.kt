package com.librasconnect.data

import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fonte simulada desacoplada para desenvolvimento e testes da interface e funcionalidades
 * sem depender da luva fisica com ESP32.
 */
class SimulatedBleGloveClient(
    private val simulatedDeviceName: String = "Luva_Libras (Simulada)",
    private val connectionDelayMillis: Long = 350L
) : BleGloveClient {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<ByteArray>(extraBufferCapacity = 16)
    override val incomingPayloads: Flow<ByteArray> = _incomingPayloads.asSharedFlow()

    override suspend fun connect() {
        if (_connectionState.value is ConnectionState.Connected) return
        _connectionState.value = ConnectionState.Scanning
        if (connectionDelayMillis > 0L) delay(connectionDelayMillis)
        _connectionState.value = ConnectionState.Connecting
        if (connectionDelayMillis > 0L) delay(connectionDelayMillis)
        _connectionState.value = ConnectionState.Connected(simulatedDeviceName)
    }

    override suspend fun disconnect() {
        _connectionState.value = ConnectionState.Disconnected
    }

    suspend fun emitSimulatedMessage(text: String) {
        if (_connectionState.value is ConnectionState.Connected) {
            _incomingPayloads.emit(text.toByteArray(Charsets.UTF_8))
        }
    }

    override fun close() {
        _connectionState.value = ConnectionState.Disconnected
    }
}
