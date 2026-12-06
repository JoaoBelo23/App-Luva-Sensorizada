package com.librasconnect.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.librasconnect.di.AppContainer
import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.voice.VoiceEngineEvent
import com.librasconnect.domain.voice.VoiceErrorReason
import com.librasconnect.domain.voice.VoiceRecognitionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VoiceToLibrasViewModel(
    private val catalogRepository: LibrasCatalogRepository,
    private val voiceEngine: VoiceRecognitionEngine,
    private val playerCoordinator: LibrasVideoPlaybackCoordinator,
    private val stopTtsBeforeMic: () -> Unit = {},
    private val onInteractionResolved: (suspend (recognizedText: String, match: ExpressionMatchResult?) -> Unit)? = null
) : ViewModel() {

    private data class InternalVoiceState(
        val status: VoiceUiStatus = VoiceUiStatus.IDLE,
        val partialTranscript: String? = null,
        val recognizedText: String? = null,
        val matchedSignId: Long? = null,
        val matchedSignTitle: String? = null,
        val availableVariants: List<LibrasVideo> = emptyList(),
        val noMatchNotice: String? = null,
        val errorMessage: String? = null
    )

    private val internalState = MutableStateFlow(InternalVoiceState())

    val platformPlayerInstance: Any?
        get() = playerCoordinator.platformPlayerInstance

    val uiState: StateFlow<VoiceToLibrasUiState> = combine(
        internalState,
        playerCoordinator.state
    ) { voice, playback ->
        VoiceToLibrasUiState(
            status = voice.status,
            partialTranscript = voice.partialTranscript,
            recognizedText = voice.recognizedText,
            matchedSignId = voice.matchedSignId,
            matchedSignTitle = voice.matchedSignTitle,
            availableVariants = voice.availableVariants,
            noMatchNotice = voice.noMatchNotice,
            errorMessage = voice.errorMessage,
            playbackState = playback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VoiceToLibrasUiState(
            playbackState = playerCoordinator.state.value
        )
    )

    init {
        voiceEngine.setListener(::handleVoiceEvent)
    }

    fun onMicButtonClick(hasRecordAudioPermission: Boolean) {
        if (internalState.value.status == VoiceUiStatus.LISTENING) {
            internalState.update { it.copy(status = VoiceUiStatus.PROCESSING) }
            voiceEngine.stopListening()
            return
        }

        if (!hasRecordAudioPermission) {
            internalState.update {
                it.copy(
                    status = VoiceUiStatus.PERMISSION_REQUIRED,
                    errorMessage = "Permita o acesso ao microfone para reconhecer a fala da pessoa ouvinte."
                )
            }
            return
        }

        startListeningInternal()
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        if (granted) {
            startListeningInternal()
        } else {
            internalState.update {
                it.copy(
                    status = VoiceUiStatus.PERMISSION_REQUIRED,
                    errorMessage = "Sem permissão de microfone não é possível capturar a fala."
                )
            }
        }
    }

    fun onCancelListening() {
        voiceEngine.cancel()
        internalState.update {
            it.copy(
                status = VoiceUiStatus.IDLE,
                partialTranscript = null
            )
        }
    }

    fun onSelectVariant(videoId: Long) {
        val current = internalState.value
        val target = current.availableVariants.firstOrNull { it.id == videoId } ?: return
        playerCoordinator.playVideo(
            video = target,
            signTitle = current.matchedSignTitle ?: "Sinal em Libras"
        )
    }

    fun onTogglePlayPause() {
        playerCoordinator.togglePlayPause()
    }

    fun onReplayVideo() {
        playerCoordinator.replay()
    }

    fun onCloseVideo() {
        playerCoordinator.stopAndClear()
        internalState.update {
            it.copy(
                matchedSignId = null,
                matchedSignTitle = null,
                availableVariants = emptyList()
            )
        }
    }

    /**
     * Permite reabrir diretamente um sinal/video (ex.: a partir do historico).
     */
    fun openSignVideo(
        recognizedText: String,
        signId: Long?,
        signTitle: String,
        relativeVideoPath: String,
        videoId: Long? = null
    ) {
        viewModelScope.launch {
            val sign = signId?.let { catalogRepository.getSignById(it) }
            val available = sign?.availableVideos() ?: emptyList()
            internalState.update {
                it.copy(
                    status = VoiceUiStatus.IDLE,
                    partialTranscript = null,
                    recognizedText = recognizedText,
                    matchedSignId = signId,
                    matchedSignTitle = signTitle,
                    availableVariants = available,
                    noMatchNotice = null,
                    errorMessage = null
                )
            }
            playerCoordinator.playRelativePath(
                videoId = videoId ?: available.firstOrNull()?.id,
                relativePath = relativeVideoPath,
                signTitle = signTitle,
                variantLabel = available.firstOrNull { it.videoPath == relativeVideoPath }?.variantLabel
            )
        }
    }

    fun onScreenStopped() {
        if (internalState.value.status == VoiceUiStatus.LISTENING ||
            internalState.value.status == VoiceUiStatus.PROCESSING
        ) {
            voiceEngine.cancel()
            internalState.update {
                it.copy(status = VoiceUiStatus.IDLE, partialTranscript = null)
            }
        }
        playerCoordinator.onAppBackgrounded()
    }

    private fun startListeningInternal() {
        // Interrompe imediatamente eventual fala TTS antes de abrir o microfone
        stopTtsBeforeMic()

        if (!voiceEngine.isAvailable) {
            internalState.update {
                it.copy(
                    status = VoiceUiStatus.ERROR,
                    partialTranscript = null,
                    errorMessage = "Reconhecimento de voz não disponível neste dispositivo."
                )
            }
            return
        }

        internalState.update {
            it.copy(
                status = VoiceUiStatus.LISTENING,
                partialTranscript = null,
                errorMessage = null
            )
        }
        voiceEngine.startSingleUtterance("pt-BR")
    }

    private fun handleVoiceEvent(event: VoiceEngineEvent) {
        when (event) {
            VoiceEngineEvent.ListeningStarted -> {
                internalState.update {
                    it.copy(
                        status = VoiceUiStatus.LISTENING,
                        errorMessage = null
                    )
                }
            }

            is VoiceEngineEvent.PartialTranscript -> {
                internalState.update {
                    it.copy(partialTranscript = event.text)
                }
            }

            is VoiceEngineEvent.FinalResults -> {
                resolveSpokenCandidates(event.candidates)
            }

            is VoiceEngineEvent.Error -> {
                val targetStatus = if (event.reason == VoiceErrorReason.PERMISSION_REQUIRED) {
                    VoiceUiStatus.PERMISSION_REQUIRED
                } else {
                    VoiceUiStatus.ERROR
                }
                internalState.update {
                    it.copy(
                        status = targetStatus,
                        partialTranscript = null,
                        errorMessage = event.message
                    )
                }
            }

            VoiceEngineEvent.Cancelled -> {
                internalState.update {
                    it.copy(
                        status = VoiceUiStatus.IDLE,
                        partialTranscript = null
                    )
                }
            }
        }
    }

    private fun resolveSpokenCandidates(candidates: List<String>) {
        val primaryText = candidates.firstOrNull { it.isNotBlank() }?.trim()
        if (primaryText.isNullOrEmpty()) {
            internalState.update {
                it.copy(
                    status = VoiceUiStatus.ERROR,
                    partialTranscript = null,
                    errorMessage = "Nenhuma fala foi reconhecida. Tente novamente."
                )
            }
            return
        }

        internalState.update {
            it.copy(
                status = VoiceUiStatus.PROCESSING,
                partialTranscript = null,
                recognizedText = primaryText,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val match = catalogRepository.findMatchingSign(candidates)
            if (match != null) {
                internalState.update {
                    it.copy(
                        status = VoiceUiStatus.IDLE,
                        recognizedText = primaryText,
                        matchedSignId = match.sign.id,
                        matchedSignTitle = match.sign.title,
                        availableVariants = match.availableVideos,
                        noMatchNotice = null,
                        errorMessage = null
                    )
                }
                playerCoordinator.playVideo(
                    video = match.primaryVideo,
                    signTitle = match.sign.title
                )
            } else {
                // Garante que nenhum video anterior continue aberto para uma nova fala sem match
                playerCoordinator.stopAndClear()
                val wordCount = primaryText.split(Regex("\\s+")).count { it.isNotBlank() }
                val notice = if (wordCount > 5) {
                    "Ainda não há vídeo cadastrado para esta frase. Tente falar uma expressão mais curta e objetiva."
                } else {
                    "Ainda não há vídeo em Libras cadastrado para esta expressão."
                }
                internalState.update {
                    it.copy(
                        status = VoiceUiStatus.IDLE,
                        recognizedText = primaryText,
                        matchedSignId = null,
                        matchedSignTitle = null,
                        availableVariants = emptyList(),
                        noMatchNotice = notice,
                        errorMessage = null
                    )
                }
            }

            onInteractionResolved?.invoke(primaryText, match)
        }
    }

    override fun onCleared() {
        voiceEngine.release()
        playerCoordinator.release()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(VoiceToLibrasViewModel::class.java)) {
                        "ViewModel desconhecido: ${modelClass.name}"
                    }
                    return VoiceToLibrasViewModel(
                        catalogRepository = container.librasCatalogRepository,
                        voiceEngine = container.createVoiceRecognitionEngine(),
                        playerCoordinator = container.createVideoPlaybackCoordinator(),
                        stopTtsBeforeMic = container.speechFeedbackCoordinator::stopCurrentPlayback
                    ) as T
                }
            }
    }
}
