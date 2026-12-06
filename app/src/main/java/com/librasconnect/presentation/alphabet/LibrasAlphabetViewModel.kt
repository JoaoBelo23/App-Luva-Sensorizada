package com.librasconnect.presentation.alphabet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.librasconnect.di.AppContainer
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.domain.repository.LibrasAlphabetRepository
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class LibrasAlphabetUiState(
    val entries: List<LibrasAlphabetEntry> = emptyList(),
    val selectedLetter: String = "A",
    val selectedEntry: LibrasAlphabetEntry? = null,
    val selectedImageFile: File? = null,
    val playbackState: VideoPlaybackState = VideoPlaybackState(),
    val isSaving: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

class LibrasAlphabetViewModel(
    private val alphabetRepository: LibrasAlphabetRepository,
    private val mediaStorage: LibrasMediaStorage,
    private val playerCoordinator: LibrasVideoPlaybackCoordinator
) : ViewModel() {

    private data class LocalAlphabetState(
        val selectedLetter: String = "A",
        val isSaving: Boolean = false,
        val feedbackMessage: String? = null,
        val errorMessage: String? = null
    )

    private val localState = MutableStateFlow(LocalAlphabetState())

    val platformPlayerInstance: Any?
        get() = playerCoordinator.platformPlayerInstance

    val uiState: StateFlow<LibrasAlphabetUiState> = combine(
        alphabetRepository.observeAlphabetEntries(includeInactive = false),
        playerCoordinator.state,
        localState
    ) { entries, playback, local ->
        val selected = entries.firstOrNull { it.letter == local.selectedLetter }
        val resolvedImage = selected?.imagePath?.let { mediaStorage.resolveManagedFile(it) }
            ?.takeIf { it.isFile && it.length() > 0L }

        LibrasAlphabetUiState(
            entries = entries,
            selectedLetter = local.selectedLetter,
            selectedEntry = selected,
            selectedImageFile = resolvedImage,
            playbackState = playback,
            isSaving = local.isSaving,
            feedbackMessage = local.feedbackMessage,
            errorMessage = local.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibrasAlphabetUiState()
    )

    fun onSelectLetter(letter: String) {
        localState.update {
            it.copy(
                selectedLetter = letter,
                feedbackMessage = null,
                errorMessage = null
            )
        }
        val entry = uiState.value.entries.firstOrNull { it.letter == letter }
        val videoPath = entry?.videoPath
        if (!videoPath.isNullOrBlank()) {
            playerCoordinator.playRelativePath(
                videoId = entry.id,
                relativePath = videoPath,
                signTitle = "Letra $letter"
            )
        } else {
            playerCoordinator.stopAndClear()
        }
    }

    fun onPlaySelectedLetterVideo() {
        val entry = uiState.value.selectedEntry ?: return
        val videoPath = entry.videoPath ?: return
        playerCoordinator.playRelativePath(
            videoId = entry.id,
            relativePath = videoPath,
            signTitle = "Letra ${entry.letter}"
        )
    }

    fun onTogglePlayPause() {
        playerCoordinator.togglePlayPause()
    }

    fun onReplayVideo() {
        playerCoordinator.replay()
    }

    fun onImportImage(letter: String, source: MediaImportSource) {
        localState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }
        viewModelScope.launch {
            alphabetRepository.setLetterImage(letter, source).fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Imagem associada à letra $letter."
                        )
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Erro ao importar imagem."
                        )
                    }
                }
            )
        }
    }

    fun onRemoveImage(letter: String) {
        viewModelScope.launch {
            alphabetRepository.removeLetterImage(letter).fold(
                onSuccess = {
                    localState.update { it.copy(feedbackMessage = "Imagem removida da letra $letter.") }
                },
                onFailure = { err ->
                    localState.update { it.copy(errorMessage = err.message) }
                }
            )
        }
    }

    fun onImportVideo(letter: String, source: MediaImportSource) {
        localState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }
        viewModelScope.launch {
            alphabetRepository.setLetterVideo(letter, source).fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Vídeo associado à letra $letter."
                        )
                    }
                    val updated = alphabetRepository.getEntryByLetter(letter)
                    val videoPath = updated?.videoPath
                    if (!videoPath.isNullOrBlank()) {
                        playerCoordinator.playRelativePath(
                            videoId = updated.id,
                            relativePath = videoPath,
                            signTitle = "Letra $letter"
                        )
                    }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Erro ao importar vídeo."
                        )
                    }
                }
            )
        }
    }

    fun onRemoveVideo(letter: String) {
        playerCoordinator.stopAndClear()
        viewModelScope.launch {
            alphabetRepository.removeLetterVideo(letter).fold(
                onSuccess = {
                    localState.update { it.copy(feedbackMessage = "Vídeo removido da letra $letter.") }
                },
                onFailure = { err ->
                    localState.update { it.copy(errorMessage = err.message) }
                }
            )
        }
    }

    fun onUpdateDescription(letter: String, description: String?) {
        viewModelScope.launch {
            alphabetRepository.updateEntryMetadata(
                letter = letter,
                description = description,
                isActive = true
            ).fold(
                onSuccess = {
                    localState.update { it.copy(feedbackMessage = "Descrição atualizada.") }
                },
                onFailure = { err ->
                    localState.update { it.copy(errorMessage = err.message) }
                }
            )
        }
    }

    fun onTabVisibilityChanged(isVisible: Boolean) {
        if (!isVisible) {
            playerCoordinator.onAppBackgrounded()
        }
    }

    override fun onCleared() {
        playerCoordinator.release()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LibrasAlphabetViewModel::class.java)) {
                        "ViewModel desconhecido: ${modelClass.name}"
                    }
                    return LibrasAlphabetViewModel(
                        alphabetRepository = container.librasAlphabetRepository,
                        mediaStorage = container.librasMediaStorage,
                        playerCoordinator = container.createVideoPlaybackCoordinator()
                    ) as T
                }
            }
    }
}
