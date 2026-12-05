package com.librasconnect.presentation.home

import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState

data class LibrasConnectUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val currentMessage: String? = null,
    val isFullscreen: Boolean = false,
    val isAudioEnabled: Boolean = false,
    val isSpeaking: Boolean = false,
    val audioError: String? = null,
    val isBleSheetVisible: Boolean = false,
    val discoveredDevices: List<BleDeviceInfo> = emptyList(),
    val discoveredCharacteristics: List<BleCharacteristicInfo> = emptyList(),
    val selectedCharacteristic: BleCharacteristicInfo? = null,
    val characteristicError: String? = null,
    val framingMode: BleFramingMode = BleFramingMode.SINGLE_PACKET_UTF8,
    val lastRawPacket: BleRawPacket? = null,
    val permissionNotice: String? = null,
    val isSimulatorVisible: Boolean = false
) {
    val hasMessage: Boolean
        get() = !currentMessage.isNullOrBlank()
}
