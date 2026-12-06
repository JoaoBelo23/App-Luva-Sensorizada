package com.librasconnect.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.librasconnect.domain.model.CommunicationHistoryEntry
import com.librasconnect.presentation.theme.LibrasColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunicationHistorySheet(
    entries: List<CommunicationHistoryEntry>,
    onReopenEntry: (CommunicationHistoryEntry) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val formatter = remember {
        SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LibrasColors.ScreenBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Histórico recente (24h)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = LibrasColors.PrimaryInk
                )

                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Limpar tudo", color = LibrasColors.ErrorDot)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = LibrasColors.SoftSurface
            ) {
                Text(
                    text = "Armazenado apenas neste dispositivo e apagado automaticamente após 24 horas. Não substitui prontuário médico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.SecondaryInk,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (entries.isEmpty()) {
                Text(
                    text = "Nenhuma fala registrada nas últimas 24 horas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LibrasColors.SecondaryInk,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = LibrasColors.SoftSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatter.format(Date(entry.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LibrasColors.SecondaryInk
                                    )
                                    IconButton(
                                        onClick = { onDeleteEntry(entry.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Apagar item do histórico",
                                            tint = LibrasColors.SecondaryInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = entry.recognizedText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = LibrasColors.PrimaryInk
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                if (entry.hasVideoReference) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Sinal: ${entry.matchedSignTitle ?: "Cadastrado"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LibrasColors.ConnectedDot
                                        )
                                        FilledTonalButton(
                                            onClick = { onReopenEntry(entry) },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = LibrasColors.AudioButtonContainer,
                                                contentColor = LibrasColors.AudioButtonContent
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Reabrir sinal")
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Sem vídeo correspondente no catálogo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LibrasColors.SecondaryInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dialogo informativo de instrucoes de uso do aplicativo.
 * Mantem identificacao e conteudo coerentes com o recurso realmente disponivel nesta versao
 * (instrucoes em texto, informando com transparencia que o video em Libras ainda nao esta disponivel).
 */
@Composable
fun IntroLibrasPlaceholderDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = LibrasColors.AudioButtonContainer
            )
        },
        title = {
            Text("Instruções de uso")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "• Luva sensorizada (BLE): toque no botão Bluetooth no topo para conectar ao ESP32 e receber mensagens. Use o botão de áudio para ativar ou desativar a leitura em voz (pt-BR) com vibração.\n" +
                        "• Resposta por voz: toque no microfone e fale uma expressão curta. Se houver sinal correspondente, o vídeo em Libras será reproduzido automaticamente com opção de pausar e repetir.\n" +
                        "• Catálogo, Alfabeto e Histórico: utilize a barra inferior para consultar os sinais médicos e o alfabeto (A–Z). As falas recentes ficam salvas apenas no aparelho por 24 horas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.PrimaryInk
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = LibrasColors.SoftSurface
                ) {
                    Text(
                        text = "Vídeo de apresentação em Libras: ainda não disponível nesta versão (previsto após produção e validação linguística).",
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendi")
            }
        }
    )
}
