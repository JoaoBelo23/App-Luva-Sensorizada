package com.librasconnect.domain.model

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object PermissionRequired : ConnectionState
    data object BluetoothDisabled : ConnectionState
    data object Scanning : ConnectionState
    data object Connecting : ConnectionState
    data class Connected(val deviceName: String) : ConnectionState
    data class Error(val message: String) : ConnectionState
}
