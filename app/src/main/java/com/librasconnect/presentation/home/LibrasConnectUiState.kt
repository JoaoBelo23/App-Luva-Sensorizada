package com.librasconnect.presentation.home

import com.librasconnect.domain.model.ConnectionState

data class LibrasConnectUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val currentMessage: String? = null,
    val isFullscreen: Boolean = false,
    val isAudioPlaying: Boolean = false,
    val isSimulatorVisible: Boolean = false
) {
    val hasMessage: Boolean
        get() = !currentMessage.isNullOrBlank()
}
