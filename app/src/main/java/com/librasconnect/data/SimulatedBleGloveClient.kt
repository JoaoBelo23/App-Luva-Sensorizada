package com.librasconnect.data

import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fonte simulada desacoplada para testes automatizados e desenvolvimento sem hardware fisico.
 */
class SimulatedBleGloveClient(
    private val simulatedDevices: List<BleDeviceInfo> = DEFAULT_DEVICES,
    private val simulatedCharacteristics: List<BleCharacteristicInfo> = DEFAULT_CHARACTERISTICS,
    private val connectionDelayMillis: Long = 200L,
    private val clock: () -> Long = System::currentTimeMillis
) : BleGloveClient {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
    override val discoveredDevices: StateFlow<List<BleDeviceInfo>> = _discoveredDevices.asStateFlow()

    private val _discoveredCharacteristics =
        MutableStateFlow<List<BleCharacteristicInfo>>(emptyList())
    override val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>> =
        _discoveredCharacteristics.asStateFlow()

    private val _selectedCharacteristic = MutableStateFlow<BleCharacteristicInfo?>(null)
    override val selectedCharacteristic: StateFlow<BleCharacteristicInfo?> =
        _selectedCharacteristic.asStateFlow()

    private val _characteristicError = MutableStateFlow<String?>(null)
    override val characteristicError: StateFlow<String?> = _characteristicError.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<BleRawPacket>(extraBufferCapacity = 32)
    override val incomingPackets: Flow<BleRawPacket> = _incomingPackets.asSharedFlow()

    override suspend fun startScan() {
        _characteristicError.value = null
        _connectionState.value = ConnectionState.Scanning
        if (connectionDelayMillis > 0L) delay(connectionDelayMillis)
        _discoveredDevices.value = simulatedDevices
    }

    override suspend fun stopScan() {
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    override suspend fun connect(deviceAddress: String) {
        val device = simulatedDevices.firstOrNull { it.address == deviceAddress }
            ?: BleDeviceInfo(address = deviceAddress, name = "ESP32 Simulado")

        _characteristicError.value = null
        _connectionState.value = ConnectionState.Connecting
        if (connectionDelayMillis > 0L) delay(connectionDelayMillis)

        _discoveredCharacteristics.value = simulatedCharacteristics
        _selectedCharacteristic.value = null
        _connectionState.value = ConnectionState.Connected(device.displayName)
    }

    override suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String) {
        if (_connectionState.value !is ConnectionState.Connected) {
            _characteristicError.value = "Nenhum dispositivo BLE conectado."
            return
        }

        val characteristic = _discoveredCharacteristics.value.firstOrNull {
            it.serviceUuid.equals(serviceUuid, ignoreCase = true) &&
                it.characteristicUuid.equals(characteristicUuid, ignoreCase = true)
        }
        if (characteristic == null) {
            _characteristicError.value = "Característica BLE não encontrada."
            return
        }
        _characteristicError.value = null
        _selectedCharacteristic.value = characteristic
    }

    override suspend fun disconnect() {
        _discoveredCharacteristics.value = emptyList()
        _selectedCharacteristic.value = null
        _characteristicError.value = null
        _connectionState.value = ConnectionState.Disconnected
    }

    suspend fun emitSimulatedMessage(text: String) {
        emitSimulatedBytes(text.toByteArray(Charsets.UTF_8))
    }

    suspend fun emitSimulatedBytes(bytes: ByteArray) {
        if (_connectionState.value is ConnectionState.Connected) {
            val charUuid = _selectedCharacteristic.value?.characteristicUuid
                ?: DEFAULT_CHARACTERISTICS.first().characteristicUuid
            _incomingPackets.emit(
                BleRawPacket(
                    characteristicUuid = charUuid,
                    bytes = bytes,
                    receivedAtMillis = clock()
                )
            )
        }
    }

    override fun close() {
        _discoveredDevices.value = emptyList()
        _discoveredCharacteristics.value = emptyList()
        _selectedCharacteristic.value = null
        _characteristicError.value = null
        _connectionState.value = ConnectionState.Disconnected
    }

    companion object {
        val DEFAULT_DEVICES = listOf(
            BleDeviceInfo(address = "AA:BB:CC:DD:EE:01", name = "ESP32_Simulado", rssi = -48)
        )
        val DEFAULT_CHARACTERISTICS = listOf(
            BleCharacteristicInfo(
                serviceUuid = "0000ffe0-0000-1000-8000-00805f9b34fb",
                characteristicUuid = "0000ffe1-0000-1000-8000-00805f9b34fb",
                supportsNotify = true,
                supportsIndicate = false
            )
        )
    }
}
