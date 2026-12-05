package com.librasconnect.presentation.home.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConnectionHeader(
    connectionState: ConnectionState,
    onConnectionClick: () -> Unit,
    onOpenSimulator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visual = connectionState.toVisualSpec()

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(LibrasColors.SoftSurface)
                .clickable(
                    role = Role.Button,
                    onClickLabel = visual.actionDescription,
                    onClick = onConnectionClick
                )
                .testTag(LibrasTestTags.BLUETOOTH_BUTTON),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = visual.actionDescription,
                tint = LibrasColors.PrimaryInk,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .heightIn(min = 24.dp)
                .clip(CircleShape)
                .background(LibrasColors.SoftSurface)
                .combinedClickable(
                    onClick = onConnectionClick,
                    onLongClick = onOpenSimulator,
                    onLongClickLabel = "Abrir simulador de mensagens"
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag(LibrasTestTags.CONNECTION_STATUS_PILL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(visual.dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelMedium,
                color = LibrasColors.PrimaryInk
            )
        }
    }
}

private data class ConnectionVisualSpec(
    val label: String,
    val dotColor: Color,
    val icon: ImageVector,
    val actionDescription: String
)

private fun ConnectionState.toVisualSpec(): ConnectionVisualSpec = when (this) {
    is ConnectionState.Connected -> ConnectionVisualSpec(
        label = "Conectado",
        dotColor = LibrasColors.ConnectedDot,
        icon = Icons.Rounded.BluetoothConnected,
        actionDescription = "Gerenciar conexão Bluetooth"
    )

    is ConnectionState.Disconnected -> ConnectionVisualSpec(
        label = "Desconectado",
        dotColor = LibrasColors.DisconnectedDot,
        icon = Icons.Rounded.Bluetooth,
        actionDescription = "Abrir conexão Bluetooth"
    )

    is ConnectionState.Scanning -> ConnectionVisualSpec(
        label = "Procurando...",
        dotColor = LibrasColors.PendingDot,
        icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
        actionDescription = "Procurando dispositivos Bluetooth"
    )

    is ConnectionState.Connecting -> ConnectionVisualSpec(
        label = "Conectando...",
        dotColor = LibrasColors.PendingDot,
        icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
        actionDescription = "Conectando ao dispositivo Bluetooth"
    )

    is ConnectionState.BluetoothDisabled -> ConnectionVisualSpec(
        label = "Bluetooth desligado",
        dotColor = LibrasColors.ErrorDot,
        icon = Icons.Rounded.BluetoothDisabled,
        actionDescription = "Bluetooth desligado"
    )

    is ConnectionState.PermissionRequired -> ConnectionVisualSpec(
        label = "Permissão necessária",
        dotColor = LibrasColors.PendingDot,
        icon = Icons.Rounded.Bluetooth,
        actionDescription = "Solicitar permissão Bluetooth"
    )

    is ConnectionState.Error -> ConnectionVisualSpec(
        label = "Erro na conexão",
        dotColor = LibrasColors.ErrorDot,
        icon = Icons.Rounded.BluetoothDisabled,
        actionDescription = "Ver erro e tentar conectar novamente"
    )
}
