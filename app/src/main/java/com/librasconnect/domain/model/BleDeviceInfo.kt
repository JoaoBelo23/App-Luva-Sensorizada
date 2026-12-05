package com.librasconnect.domain.model

data class BleDeviceInfo(
    val address: String,
    val name: String?,
    val rssi: Int? = null
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: "Dispositivo sem nome"
}
