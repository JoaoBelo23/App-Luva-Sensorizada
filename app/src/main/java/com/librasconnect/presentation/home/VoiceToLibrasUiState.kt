package com.librasconnect.presentation.home

import com.librasconnect.domain.model.CommunicationHistoryEntry
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.VideoPlaybackState

enum class VoiceUiStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    PERMISSION_REQUIRED,
    ERROR
}

data class VoiceToLibrasUiState(
    val status: VoiceUiStatus = VoiceUiStatus.IDLE,
    val partialTranscript: String? = null,
    val recognizedText: String? = null,
    val matchedSignId: Long? = null,
    val matchedSignTitle: String? = null,
    val availableVariants: List<LibrasVideo> = emptyList(),
    val noMatchNotice: String? = null,
    val errorMessage: String? = null,
    val playbackState: VideoPlaybackState = VideoPlaybackState(),
    val historyEntries: List<CommunicationHistoryEntry> = emptyList(),
    val isHistoryVisible: Boolean = false,
    val isIntroPlaceholderVisible: Boolean = false
)
