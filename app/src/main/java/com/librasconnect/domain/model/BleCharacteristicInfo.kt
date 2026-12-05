package com.librasconnect.domain.model

data class BleCharacteristicInfo(
    val serviceUuid: String,
    val characteristicUuid: String,
    val supportsNotify: Boolean,
    val supportsIndicate: Boolean
) {
    val isSubscribable: Boolean
        get() = supportsNotify || supportsIndicate

    val isServiceChangedCharacteristic: Boolean
        get() = characteristicUuid.startsWith(SERVICE_CHANGED_PREFIX, ignoreCase = true)

    val isStandardGattService: Boolean
        get() = isServiceChangedCharacteristic ||
            serviceUuid.startsWith(GENERIC_ACCESS_PREFIX, ignoreCase = true) ||
            serviceUuid.startsWith(GENERIC_ATTRIBUTE_PREFIX, ignoreCase = true)

    val standardLabel: String?
        get() = when {
            isServiceChangedCharacteristic ->
                "Sistema GATT (0x2A05 Service Changed — não usar para mensagens)"
            serviceUuid.startsWith(GENERIC_ACCESS_PREFIX, ignoreCase = true) ->
                "Serviço padrão GATT (0x1800 Generic Access)"
            serviceUuid.startsWith(GENERIC_ATTRIBUTE_PREFIX, ignoreCase = true) ->
                "Serviço padrão GATT (0x1801 Generic Attribute)"
            else -> null
        }

    companion object {
        private const val GENERIC_ACCESS_PREFIX = "00001800-"
        private const val GENERIC_ATTRIBUTE_PREFIX = "00001801-"
        private const val SERVICE_CHANGED_PREFIX = "00002a05-"
    }
}
