package com.librasconnect.presentation.components

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun LibrasVideoPlayerCard(
    playbackState: VideoPlaybackState,
    platformPlayerInstance: Any?,
    availableVariants: List<LibrasVideo> = emptyList(),
    spokenPortugueseCaption: String? = null,
    onTogglePlayPause: () -> Unit,
    onReplay: () -> Unit,
    onSelectVariant: (Long) -> Unit = {},
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(LibrasTestTags.VIDEO_PLAYER_CARD),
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
                        text = playbackState.signTitle ?: "Sinal em Libras",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LibrasColors.PrimaryInk
                    )
                    playbackState.variantLabel?.let { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = LibrasColors.SecondaryInk
                        )
                    }
                }

                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar vídeo",
                            tint = LibrasColors.SecondaryInk
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!spokenPortugueseCaption.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = LibrasColors.TranslationPanelBackground
                ) {
                    Text(
                        text = "Fala em português: $spokenPortugueseCaption",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = LibrasColors.PrimaryInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            LibrasInlineVideoSection(
                playbackState = playbackState,
                platformPlayerInstance = platformPlayerInstance,
                availableVariants = availableVariants,
                onTogglePlayPause = onTogglePlayPause,
                onReplay = onReplay,
                onSelectVariant = onSelectVariant
            )
        }
    }
}

/**
 * Bloco reutilizavel de exibicao e controle de video local em Libras.
 * Bloqueia foco de Android View no [PlayerView] para nunca deslocar nem reiniciar a rolagem
 * quando embutido dentro de itens de [androidx.compose.foundation.lazy.LazyColumn].
 */
@OptIn(UnstableApi::class)
@Composable
fun LibrasInlineVideoSection(
    playbackState: VideoPlaybackState,
    platformPlayerInstance: Any?,
    availableVariants: List<LibrasVideo> = emptyList(),
    onTogglePlayPause: () -> Unit,
    onReplay: () -> Unit,
    onSelectVariant: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LibrasColors.TranslationPanelBackground),
            contentAlignment = Alignment.Center
        ) {
            when {
                playbackState.errorMessage != null -> {
                    Text(
                        text = playbackState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LibrasColors.ErrorDot,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                platformPlayerInstance is ExoPlayer -> {
                    val context = LocalContext.current
                    val playerView = remember(context) {
                        PlayerView(context).apply {
                            useController = false
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setKeepContentOnPlayerReset(true)
                            setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                        }
                    }

                    DisposableEffect(playerView, platformPlayerInstance) {
                        playerView.player = platformPlayerInstance
                        onDispose {
                            playerView.player = null
                        }
                    }

                    AndroidView(
                        factory = { playerView },
                        update = { view ->
                            if (view.player !== platformPlayerInstance) {
                                view.player = platformPlayerInstance
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    Text(
                        text = if (playbackState.isPlaying) {
                            "Reproduzindo sinal em Libras (repetição contínua)"
                        } else {
                            "Vídeo pausado"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LibrasColors.SecondaryInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        if (availableVariants.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableVariants.forEachIndexed { index, variant ->
                    val label = variant.variantLabel ?: "Gravação ${index + 1}"
                    FilterChip(
                        selected = variant.id == playbackState.activeVideoId,
                        onClick = { onSelectVariant(variant.id) },
                        label = { Text(label) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = onTogglePlayPause,
                enabled = playbackState.errorMessage == null,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = LibrasColors.TranslationPanelBackground,
                    contentColor = LibrasColors.PrimaryInk
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(LibrasTestTags.VIDEO_PLAY_PAUSE_BUTTON)
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) {
                        Icons.Default.Pause
                    } else {
                        Icons.Default.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = if (playbackState.isPlaying) "Pausar" else "Continuar")
            }

            FilledTonalButton(
                onClick = onReplay,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = LibrasColors.AudioButtonContainer,
                    contentColor = LibrasColors.AudioButtonContent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(LibrasTestTags.VIDEO_REPLAY_BUTTON)
            ) {
                Icon(
                    imageVector = Icons.Default.Replay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Repetir")
            }
        }
    }
}
