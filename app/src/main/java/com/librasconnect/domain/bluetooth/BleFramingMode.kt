package com.librasconnect.domain.bluetooth

/**
 * Modo configuravel de enquadramento para interpretacao de bytes BLE enquanto
 * o protocolo definitivo do firmware do ESP32 nao e fechado.
 */
enum class BleFramingMode {
    /**
     * Cada notificacao BLE e interpretada como uma mensagem UTF-8 pronta.
     */
    SINGLE_PACKET_UTF8,

    /**
     * Reconstroi fragmentos de transporte BLE ate o delimitador '\n' (0x0A)
     * antes de emitir a mensagem completa em UTF-8.
     */
    NEWLINE_DELIMITED_UTF8
}
