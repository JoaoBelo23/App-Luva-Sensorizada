package com.librasconnect.data

import com.librasconnect.domain.bluetooth.BleDataDecoder
import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.Utf8BleDataDecoder
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.model.GloveMessage
import com.librasconnect.domain.repository.GloveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Repositorio em memoria que conecta o transporte BLE ([BleGloveClient]) a camada independente
 * de decodificacao ([BleDataDecoder]).
 *
 * Regra inviolavel: toda nova mensagem completa substitui integralmente [currentMessage].
 */
class BleGloveRepository(
    private val bleClient: BleGloveClient,
    private val dataDecoder: BleDataDecoder = Utf8BleDataDecoder(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : GloveRepository {

    override val connectionState: StateFlow<ConnectionState> = bleClient.connectionState
    override val discoveredDevices: StateFlow<List<BleDeviceInfo>> = bleClient.discoveredDevices
    override val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>> =
        bleClient.discoveredCharacteristics
    override val selectedCharacteristic: StateFlow<BleCharacteristicInfo?> =
        bleClient.selectedCharacteristic
    override val characteristicError: StateFlow<String?> =
        bleClient.characteristicError

    private val _currentMessage = MutableStateFlow<GloveMessage?>(null)
    override val currentMessage: StateFlow<GloveMessage?> = _currentMessage.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<GloveMessage>(extraBufferCapacity = 32)
    override val incomingMessages: Flow<GloveMessage> = _incomingMessages.asSharedFlow()

    private val _lastRawPacket = MutableStateFlow<BleRawPacket?>(null)
    override val lastRawPacket: StateFlow<BleRawPacket?> = _lastRawPacket.asStateFlow()

    private val _framingMode = MutableStateFlow(dataDecoder.framingMode)
    override val framingMode: StateFlow<BleFramingMode> = _framingMode.asStateFlow()

    init {
        scope.launch {
            bleClient.incomingPackets.collect { packet ->
                _lastRawPacket.value = packet
                val decodedMessages = dataDecoder.onBytesReceived(packet.bytes)
                decodedMessages.forEach { message ->
                    _currentMessage.value = message
                    _incomingMessages.tryEmit(message)
                }
            }
        }

        scope.launch {
            bleClient.connectionState.collect { state ->
                if (state !is ConnectionState.Connected) {
                    dataDecoder.reset()
                }
            }
        }
    }

    override suspend fun startScan() {
        bleClient.startScan()
    }

    override suspend fun stopScan() {
        bleClient.stopScan()
    }

    override suspend fun connect(deviceAddress: String) {
        dataDecoder.reset()
        _lastRawPacket.value = null
        bleClient.connect(deviceAddress)
    }

    override suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String) {
        dataDecoder.reset()
        bleClient.selectCharacteristic(serviceUuid, characteristicUuid)
    }

    override fun setFramingMode(mode: BleFramingMode) {
        dataDecoder.setFramingMode(mode)
        _framingMode.value = mode
    }

    override suspend fun disconnect() {
        dataDecoder.reset()
        _lastRawPacket.value = null
        bleClient.disconnect()
    }

    override fun close() {
        dataDecoder.reset()
        _lastRawPacket.value = null
        scope.cancel()
        bleClient.close()
    }
}
