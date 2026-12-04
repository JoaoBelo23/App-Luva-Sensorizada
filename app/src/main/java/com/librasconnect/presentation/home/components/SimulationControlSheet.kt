package com.librasconnect.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.presentation.home.LibrasConnectViewModel
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

/**
 * Painel separado de demonstracao/teste para enviar mensagens via SimulatedBleGloveClient
 * sem adicionar nenhum controle de depuracao a interface oficial.
 * Acessado via toque longo no indicador de status Bluetooth.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SimulationControlSheet(
    connectionState: ConnectionState,
    onToggleConnection: () -> Unit,
    onSimulateMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isConnected = connectionState is ConnectionState.Connected

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LibrasColors.ScreenBackground,
        modifier = Modifier.testTag(LibrasTestTags.SIMULATOR_SHEET)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Simulador da Luva (Desenvolvimento)",
                style = MaterialTheme.typography.titleMedium,
                color = LibrasColors.PrimaryInk
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Cada mensagem enviada percorre SimulatedBleGloveClient -> BleGloveRepository e substitui integralmente o texto atual.",
                style = MaterialTheme.typography.bodySmall,
                color = LibrasColors.SecondaryInk
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isConnected) {
                OutlinedButton(
                    onClick = onToggleConnection,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Desconectar luva simulada")
                }
            } else {
                Button(
                    onClick = onToggleConnection,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Conectar luva simulada")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isConnected) {
                    "Simular recebimento de sinal pronto:"
                } else {
                    "Conecte a luva simulada para enviar mensagens:"
                },
                style = MaterialTheme.typography.labelLarge,
                color = LibrasColors.PrimaryInk
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibrasConnectViewModel.SAMPLE_SIMULATED_MESSAGES.forEach { sample ->
                    FilledTonalButton(
                        onClick = { onSimulateMessage(sample) },
                        enabled = isConnected
                    ) {
                        Text(text = sample)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
