package com.librasconnect.presentation.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.presentation.components.LibrasVideoPlayerCard

@Composable
fun LibrasVideoPanel(
    playbackState: VideoPlaybackState,
    platformPlayerInstance: Any?,
    availableVariants: List<LibrasVideo>,
    spokenPortugueseCaption: String? = null,
    onTogglePlayPause: () -> Unit,
    onReplay: () -> Unit,
    onSelectVariant: (Long) -> Unit,
    onCloseVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (playbackState.hasActiveSelection) {
        LibrasVideoPlayerCard(
            playbackState = playbackState,
            platformPlayerInstance = platformPlayerInstance,
            availableVariants = availableVariants,
            spokenPortugueseCaption = spokenPortugueseCaption,
            onTogglePlayPause = onTogglePlayPause,
            onReplay = onReplay,
            onSelectVariant = onSelectVariant,
            onClose = onCloseVideo,
            modifier = modifier
        )
    } else {
        LibrasVideoPlaceholder(modifier = modifier)
    }
}
