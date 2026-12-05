package com.librasconnect.presentation.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

/**
 * Painel secundario para descoberta, selecao manual de dispositivo BLE,
 * selecao de caracteristica NOTIFY/INDICATE, configuracao de enquadramento
 * e diagnostico bruto de pacotes, preservando integralmente a tela principal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleConnectionSheet(
    connectionState: ConnectionState,
    discoveredDevices: List<BleDeviceInfo>,
    discoveredCharacteristics: List<BleCharacteristicInfo>,
    selectedCharacteristic: BleCharacteristicInfo?,
    characteristicError: String?,
    framingMode: BleFramingMode,
    lastRawPacket: BleRawPacket?,
    permissionNotice: String?,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onSelectCharacteristic: (serviceUuid: String, characteristicUuid: String) -> Unit,
    onFramingModeChange: (BleFramingMode) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val isScanning = connectionState is ConnectionState.Scanning
    val isConnecting = connectionState is ConnectionState.Connecting
    val connectedState = connectionState as? ConnectionState.Connected

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LibrasColors.ScreenBackground,
        modifier = Modifier.testTag(LibrasTestTags.BLE_SHEET)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Conexão Bluetooth (BLE)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LibrasColors.PrimaryInk
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = connectionState.toDetailedStatusText(),
                style = MaterialTheme.typography.bodySmall,
                color = if (connectionState is ConnectionState.Error ||
                    connectionState is ConnectionState.BluetoothDisabled
                ) {
                    LibrasColors.ErrorDot
                } else {
                    LibrasColors.SecondaryInk
                }
            )

            if (!permissionNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = permissionNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.ErrorDot
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (connectedState != null) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(LibrasTestTags.BLE_DISCONNECT_BUTTON)
                ) {
                    Text(text = "Desconectar")
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Características de recebimento (NOTIFY / INDICATE)",
                    style = MaterialTheme.typography.labelLarge,
                    color = LibrasColors.PrimaryInk
                )

                if (!characteristicError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = characteristicError,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.ErrorDot,
                        modifier = Modifier.testTag(LibrasTestTags.BLE_CHARACTERISTIC_ERROR)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (discoveredCharacteristics.isEmpty()) {
                    Text(
                        text = "Nenhuma característica com NOTIFY ou INDICATE foi encontrada neste dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredCharacteristics.forEach { characteristic ->
                            val isSelected = selectedCharacteristic?.let {
                                it.serviceUuid.equals(characteristic.serviceUuid, ignoreCase = true) &&
                                    it.characteristicUuid.equals(
                                        characteristic.characteristicUuid,
                                        ignoreCase = true
                                    )
                            } == true

                            CharacteristicItemCard(
                                characteristic = characteristic,
                                isSelected = isSelected,
                                onClick = {
                                    onSelectCharacteristic(
                                        characteristic.serviceUuid,
                                        characteristic.characteristicUuid
                                    )
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Modo de recepção (configurável)",
                    style = MaterialTheme.typography.labelLarge,
                    color = LibrasColors.PrimaryInk
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = framingMode == BleFramingMode.SINGLE_PACKET_UTF8,
                        onClick = { onFramingModeChange(BleFramingMode.SINGLE_PACKET_UTF8) },
                        label = { Text(text = "Pacote único UTF-8") }
                    )
                    FilterChip(
                        selected = framingMode == BleFramingMode.NEWLINE_DELIMITED_UTF8,
                        onClick = { onFramingModeChange(BleFramingMode.NEWLINE_DELIMITED_UTF8) },
                        label = { Text(text = "Delimitado por \\n") }
                    )
                }

                if (lastRawPacket != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    RawPacketDiagnosticCard(packet = lastRawPacket)
                }
            } else {
                when {
                    isConnecting -> {
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(LibrasTestTags.BLE_CANCEL_CONNECT_BUTTON)
                        ) {
                            Text(text = "Cancelar conexão")
                        }
                    }

                    isScanning -> {
                        OutlinedButton(
                            onClick = onStopScan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(LibrasTestTags.BLE_SCAN_BUTTON)
                        ) {
                            Text(text = "Parar busca")
                        }
                    }

                    else -> {
                        Button(
                            onClick = onStartScan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(LibrasTestTags.BLE_SCAN_BUTTON)
                        ) {
                            Text(text = "Procurar dispositivos")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Dispositivos BLE encontrados",
                    style = MaterialTheme.typography.labelLarge,
                    color = LibrasColors.PrimaryInk
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (discoveredDevices.isEmpty()) {
                    Text(
                        text = if (isScanning) {
                            "Procurando dispositivos BLE próximos..."
                        } else {
                            "Toque em \"Procurar dispositivos\" e selecione o ESP32 manualmente."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredDevices.forEach { device ->
                            DeviceItemCard(
                                device = device,
                                enabled = !isConnecting,
                                onClick = { onSelectDevice(device.address) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun DeviceItemCard(
    device: BleDeviceInfo,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = LibrasColors.SoftSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LibrasColors.PrimaryInk
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = LibrasColors.SecondaryInk
                )
            }

            if (device.rssi != null) {
                Text(
                    text = "${device.rssi} dBm",
                    style = MaterialTheme.typography.labelMedium,
                    color = LibrasColors.SecondaryInk
                )
            }
        }
    }
}

@Composable
private fun CharacteristicItemCard(
    characteristic: BleCharacteristicInfo,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val badges = buildList {
        if (characteristic.supportsNotify) add("NOTIFY")
        if (characteristic.supportsIndicate) add("INDICATE")
    }.joinToString(" • ")

    val systemLabel = characteristic.standardLabel

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) LibrasColors.TranslationPanelBackground else LibrasColors.SoftSurface,
        border = if (isSelected) BorderStroke(1.5.dp, LibrasColors.AudioButtonContainer) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (systemLabel == null) {
                        "$badges • Customizada"
                    } else {
                        badges
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (systemLabel == null) {
                        LibrasColors.AudioButtonContainer
                    } else {
                        LibrasColors.SecondaryInk
                    }
                )
                if (isSelected) {
                    Text(
                        text = "Ativa",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = LibrasColors.ConnectedDot
                    )
                }
            }
            if (systemLabel != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = systemLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = LibrasColors.PendingDot
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Char: ${characteristic.characteristicUuid}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = LibrasColors.PrimaryInk
            )
            Text(
                text = "Serv: ${characteristic.serviceUuid}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = LibrasColors.SecondaryInk
            )
        }
    }
}

@Composable
private fun RawPacketDiagnosticCard(packet: BleRawPacket) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LibrasTestTags.BLE_RAW_DIAGNOSTIC),
        shape = RoundedCornerShape(14.dp),
        color = LibrasColors.SoftSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = "Último pacote bruto (${packet.bytes.size} bytes)",
                style = MaterialTheme.typography.labelLarge,
                color = LibrasColors.PrimaryInk
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "HEX: ${packet.toHexString()}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = LibrasColors.SecondaryInk
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "UTF-8: ${packet.toUtf8Preview()}",
                style = MaterialTheme.typography.labelSmall,
                color = LibrasColors.PrimaryInk
            )
        }
    }
}

private fun ConnectionState.toDetailedStatusText(): String = when (this) {
    is ConnectionState.Disconnected -> "Estado: Desconectado"
    is ConnectionState.PermissionRequired -> "Estado: Permissão Bluetooth necessária"
    is ConnectionState.BluetoothDisabled -> "Estado: Ligue o Bluetooth do aparelho para procurar dispositivos"
    is ConnectionState.Scanning -> "Estado: Procurando dispositivos BLE..."
    is ConnectionState.Connecting -> "Estado: Conectando e descobrindo serviços GATT..."
    is ConnectionState.Connected -> "Estado: Conectado a $deviceName"
    is ConnectionState.Error -> "Erro: $message"
}
