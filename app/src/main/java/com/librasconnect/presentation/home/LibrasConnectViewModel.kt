package com.librasconnect.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.librasconnect.di.AppContainer
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.repository.GloveRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Gerencia o estado de apresentacao do Libras Connect via Unidirectional Data Flow (UDF).
 *
 * Regras preservadas:
 * - Cada nova mensagem vinda do [GloveRepository] substitui integralmente [LibrasConnectUiState.currentMessage].
 * - O estado de audio e exclusivamente visual nesta etapa e nunca e acionado automaticamente ao receber mensagens.
 */
class LibrasConnectViewModel(
    private val gloveRepository: GloveRepository,
    private val simulateMessageAction: (suspend (String) -> Unit)? = null
) : ViewModel() {

    private data class LocalUiFlags(
        val isFullscreen: Boolean = false,
        val isAudioPlaying: Boolean = false,
        val isSimulatorVisible: Boolean = false
    )

    private val localFlags = MutableStateFlow(LocalUiFlags())

    val uiState: StateFlow<LibrasConnectUiState> = combine(
        gloveRepository.connectionState,
        gloveRepository.currentMessage,
        localFlags
    ) { connectionState, gloveMessage, flags ->
        val messageText = gloveMessage?.text
        LibrasConnectUiState(
            connectionState = connectionState,
            currentMessage = messageText,
            isFullscreen = flags.isFullscreen,
            isAudioPlaying = if (messageText.isNullOrBlank()) false else flags.isAudioPlaying,
            isSimulatorVisible = flags.isSimulatorVisible
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibrasConnectUiState(
            connectionState = gloveRepository.connectionState.value,
            currentMessage = gloveRepository.currentMessage.value?.text
        )
    )

    fun onToggleConnection() {
        viewModelScope.launch {
            when (gloveRepository.connectionState.value) {
                is ConnectionState.Connected,
                is ConnectionState.Scanning,
                is ConnectionState.Connecting -> gloveRepository.disconnect()

                is ConnectionState.Disconnected,
                is ConnectionState.BluetoothDisabled,
                is ConnectionState.PermissionRequired,
                is ConnectionState.Error -> gloveRepository.connect()
            }
        }
    }

    fun onEnterFullscreen() {
        localFlags.update { it.copy(isFullscreen = true) }
    }

    fun onExitFullscreen() {
        localFlags.update { it.copy(isFullscreen = false) }
    }

    fun onAudioButtonClick() {
        if (gloveRepository.currentMessage.value?.text.isNullOrBlank()) return
        localFlags.update { it.copy(isAudioPlaying = !it.isAudioPlaying) }
    }

    fun onOpenSimulator() {
        if (simulateMessageAction == null) return
        localFlags.update { it.copy(isSimulatorVisible = true) }
    }

    fun onDismissSimulator() {
        localFlags.update { it.copy(isSimulatorVisible = false) }
    }

    fun onSimulateMessage(message: String) {
        val action = simulateMessageAction ?: return
        viewModelScope.launch {
            action(message)
        }
    }

    companion object {
        val SAMPLE_SIMULATED_MESSAGES: List<String> = listOf(
            "A",
            "B",
            "CASA",
            "OLÁ, TUDO BEM?"
        )

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LibrasConnectViewModel::class.java)) {
                        "ViewModel desconhecido: ${modelClass.name}"
                    }
                    return LibrasConnectViewModel(
                        gloveRepository = container.gloveRepository,
                        simulateMessageAction = container.simulateMessageAction
                    ) as T
                }
            }
    }
}
