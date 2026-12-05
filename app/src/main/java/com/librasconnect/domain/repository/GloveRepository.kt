package com.librasconnect.domain.repository

import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.model.GloveMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface GloveRepository {
    val connectionState: StateFlow<ConnectionState>
    val discoveredDevices: StateFlow<List<BleDeviceInfo>>
    val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>>
    val selectedCharacteristic: StateFlow<BleCharacteristicInfo?>
    val characteristicError: StateFlow<String?>
    val currentMessage: StateFlow<GloveMessage?>
    val incomingMessages: Flow<GloveMessage>
    val lastRawPacket: StateFlow<BleRawPacket?>
    val framingMode: StateFlow<BleFramingMode>

    suspend fun startScan()
    suspend fun stopScan()
    suspend fun connect(deviceAddress: String)
    suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String)
    fun setFramingMode(mode: BleFramingMode)
    suspend fun disconnect()
    fun close()
}
