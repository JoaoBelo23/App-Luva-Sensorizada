package com.librasconnect.domain.bluetooth

import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Contrato desacoplado de comunicacao BLE com a luva inteligente.
 * Nao fixa nome de dispositivo, Service UUID ou Characteristic UUID.
 */
interface BleGloveClient {
    val connectionState: StateFlow<ConnectionState>
    val discoveredDevices: StateFlow<List<BleDeviceInfo>>
    val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>>
    val selectedCharacteristic: StateFlow<BleCharacteristicInfo?>
    val characteristicError: StateFlow<String?>
    val incomingPackets: Flow<BleRawPacket>

    suspend fun startScan()
    suspend fun stopScan()
    suspend fun connect(deviceAddress: String)
    suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String)
    suspend fun disconnect()
    fun close()
}
