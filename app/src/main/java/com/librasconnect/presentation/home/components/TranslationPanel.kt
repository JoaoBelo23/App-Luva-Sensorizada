package com.librasconnect.presentation.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun TranslationPanel(
    message: String?,
    isAudioEnabled: Boolean,
    onExpandClick: () -> Unit,
    onAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMessage = !message.isNullOrBlank()

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 36.dp),
            shape = RoundedCornerShape(24.dp),
            color = LibrasColors.TranslationPanelBackground
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 16.dp, end = 16.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LibrasColors.ExpandButtonContainer)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Expandir tradução para tela cheia",
                            onClick = onExpandClick
                        )
                        .testTag(LibrasTestTags.EXPAND_BUTTON),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expandir para tela cheia",
                        tint = LibrasColors.ExpandButtonContent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = 64.dp,
                            bottom = 52.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasMessage) {
                        Text(
                            text = message.orEmpty(),
                            style = MaterialTheme.typography.headlineLarge,
                            color = LibrasColors.PrimaryInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag(LibrasTestTags.TRANSLATION_TEXT)
                        )
                    } else {
                        Text(
                            text = "Aguardando sinal...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LibrasColors.MutedIcon,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag(LibrasTestTags.TRANSLATION_TEXT)
                        )
                    }
                }
            }
        }

        AudioActionButton(
            isAudioEnabled = isAudioEnabled,
            onClick = onAudioClick,
            testTag = LibrasTestTags.AUDIO_BUTTON,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun AudioActionButton(
    isAudioEnabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isAudioEnabled) {
        LibrasColors.AudioButtonContainer
    } else {
        LibrasColors.AudioButtonOffContainer
    }

    val stateDescriptionText = if (isAudioEnabled) {
        "Áudio ativado"
    } else {
        "Áudio desativado"
    }

    val actionLabel = if (isAudioEnabled) {
        "Desativar áudio"
    } else {
        "Ativar áudio"
    }

    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(LibrasColors.AudioButtonRing),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(containerColor)
                .semantics {
                    selected = isAudioEnabled
                }
                .clickable(
                    role = Role.Switch,
                    onClickLabel = actionLabel,
                    onClick = onClick
                )
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isAudioEnabled) {
                    Icons.AutoMirrored.Outlined.VolumeUp
                } else {
                    Icons.AutoMirrored.Outlined.VolumeOff
                },
                contentDescription = stateDescriptionText,
                tint = LibrasColors.AudioButtonContent,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
