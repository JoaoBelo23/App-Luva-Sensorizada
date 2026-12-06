package com.librasconnect.presentation.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.SignLanguage
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.home.VoiceToLibrasUiState
import com.librasconnect.presentation.home.VoiceUiStatus
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun VoiceToLibrasPanel(
    uiState: VoiceToLibrasUiState,
    onMicClick: () -> Unit,
    onCancelListening: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenIntroPlaceholder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isListening = uiState.status == VoiceUiStatus.LISTENING
    val statusLabel = when (uiState.status) {
        VoiceUiStatus.IDLE -> "Toque no microfone para falar em português"
        VoiceUiStatus.LISTENING -> "Ouvindo... fale de forma clara e objetiva"
        VoiceUiStatus.PROCESSING -> "Processando fala..."
        VoiceUiStatus.PERMISSION_REQUIRED -> "Permissão de microfone necessária"
        VoiceUiStatus.ERROR -> "Não foi possível reconhecer a fala"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(LibrasTestTags.VOICE_PANEL),
        shape = RoundedCornerShape(24.dp),
        color = LibrasColors.SoftSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Resposta por voz (Ouvinte)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LibrasColors.PrimaryInk
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isListening) {
                        TextButton(
                            onClick = onCancelListening,
                            modifier = Modifier.testTag(LibrasTestTags.VOICE_CANCEL_BUTTON)
                        ) {
                            Text(
                                text = "Cancelar",
                                color = LibrasColors.SecondaryInk
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) LibrasColors.PendingDot else LibrasColors.AudioButtonContainer
                            )
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (isListening) {
                                    "Concluir fala"
                                } else {
                                    "Iniciar reconhecimento de voz"
                                },
                                onClick = onMicClick
                            )
                            .testTag(LibrasTestTags.VOICE_MIC_BUTTON),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isListening) {
                                "Parar escuta"
                            } else {
                                "Falar por microfone"
                            },
                            tint = LibrasColors.AudioButtonContent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            val displayTranscript = uiState.partialTranscript ?: uiState.recognizedText
            if (!displayTranscript.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = LibrasColors.TranslationPanelBackground
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Texto reconhecido:",
                            style = MaterialTheme.typography.labelSmall,
                            color = LibrasColors.SecondaryInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = displayTranscript,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = LibrasColors.PrimaryInk,
                            modifier = Modifier.testTag(LibrasTestTags.VOICE_RECOGNIZED_TEXT)
                        )

                        if (uiState.matchedSignTitle != null && uiState.partialTranscript == null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sinal correspondente: ${uiState.matchedSignTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LibrasColors.ConnectedDot
                            )
                        }
                    }
                }
            }

            if (!uiState.noMatchNotice.isNullOrBlank() && uiState.partialTranscript == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.noMatchNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.SecondaryInk,
                    modifier = Modifier.testTag(LibrasTestTags.VOICE_NO_MATCH_NOTICE)
                )
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.ErrorDot,
                    modifier = Modifier.testTag(LibrasTestTags.VOICE_ERROR_NOTICE)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onOpenHistory,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        val count = uiState.historyEntries.size
                        Text(if (count > 0) "Histórico 24h ($count)" else "Histórico 24h")
                    }
                )

                AssistChip(
                    onClick = onOpenIntroPlaceholder,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.SignLanguage,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Apresentação em Libras") }
                )
            }
        }
    }
}
