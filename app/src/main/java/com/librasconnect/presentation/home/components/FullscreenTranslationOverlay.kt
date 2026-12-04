package com.librasconnect.presentation.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun FullscreenTranslationOverlay(
    message: String?,
    isAudioPlaying: Boolean,
    onExitFullscreen: () -> Unit,
    onAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMessage = !message.isNullOrBlank()

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag(LibrasTestTags.FULLSCREEN_OVERLAY),
        color = LibrasColors.TranslationPanelBackground
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LibrasColors.ExpandButtonContainer)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Sair da tela cheia",
                        onClick = onExitFullscreen
                    )
                    .testTag(LibrasTestTags.EXIT_FULLSCREEN_BUTTON),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloseFullscreen,
                    contentDescription = "Sair da tela cheia",
                    tint = LibrasColors.ExpandButtonContent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 104.dp),
                contentAlignment = Alignment.Center
            ) {
                if (hasMessage) {
                    Text(
                        text = message.orEmpty(),
                        style = MaterialTheme.typography.displaySmall,
                        color = LibrasColors.PrimaryInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(LibrasTestTags.FULLSCREEN_TRANSLATION_TEXT)
                    )
                } else {
                    Text(
                        text = "Aguardando sinal...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LibrasColors.MutedIcon,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(LibrasTestTags.FULLSCREEN_TRANSLATION_TEXT)
                    )
                }
            }

            AudioActionButton(
                isAudioPlaying = isAudioPlaying,
                enabled = hasMessage,
                onClick = onAudioClick,
                testTag = LibrasTestTags.FULLSCREEN_AUDIO_BUTTON,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }
}
