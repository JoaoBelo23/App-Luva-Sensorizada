package com.librasconnect.domain.bluetooth

import com.librasconnect.domain.model.GloveMessage

/**
 * Camada independente de recepcao e interpretacao de bytes vindos de notificacoes BLE.
 * Desacopla o transporte GATT do formato definitivo das mensagens do firmware.
 */
interface BleDataDecoder {
    val framingMode: BleFramingMode

    fun setFramingMode(mode: BleFramingMode)
    fun onBytesReceived(bytes: ByteArray): List<GloveMessage>
    fun reset()
}
