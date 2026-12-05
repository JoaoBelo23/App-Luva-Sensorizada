package com.librasconnect.domain.model

/**
 * Representa um pacote bruto recebido de uma notificacao ou indicacao BLE.
 * Mantido disponivel para diagnostico enquanto o protocolo definitivo do ESP32 e definido.
 */
data class BleRawPacket(
    val characteristicUuid: String,
    val bytes: ByteArray,
    val receivedAtMillis: Long
) {
    fun toHexString(): String = bytes.joinToString(separator = " ") { byte ->
        "%02X".format(byte.toInt() and 0xFF)
    }

    fun toUtf8Preview(): String = bytes
        .toString(Charsets.UTF_8)
        .replace("\u0000", "")
        .replace("\r", "\\r")
        .replace("\n", "\\n")

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BleRawPacket) return false
        return characteristicUuid == other.characteristicUuid &&
            receivedAtMillis == other.receivedAtMillis &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = characteristicUuid.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + receivedAtMillis.hashCode()
        return result
    }
}
