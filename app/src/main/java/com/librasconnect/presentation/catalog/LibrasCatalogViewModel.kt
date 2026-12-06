package com.librasconnect.presentation.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.librasconnect.di.AppContainer
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibrasCatalogUiState(
    val categories: List<LibrasCategory> = emptyList(),
    val selectedCategoryId: Long? = null,
    val searchQuery: String = "",
    val signs: List<LibrasSign> = emptyList(),
    val selectedSignForPlayback: LibrasSign? = null,
    val playbackState: VideoPlaybackState = VideoPlaybackState(),
    val isSaving: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredSigns: List<LibrasSign>
        get() {
            val byCategory = if (selectedCategoryId == null) {
                signs
            } else {
                signs.filter { it.categoryId == selectedCategoryId }
            }
            val query = searchQuery.trim()
            if (query.isEmpty()) return byCategory
            return byCategory.filter { sign ->
                sign.title.contains(query, ignoreCase = true) ||
                    sign.aliases.any { it.expression.contains(query, ignoreCase = true) }
            }
        }
}

class LibrasCatalogViewModel(
    private val catalogRepository: LibrasCatalogRepository,
    private val playerCoordinator: LibrasVideoPlaybackCoordinator
) : ViewModel() {

    private data class FilterAndUiState(
        val selectedCategoryId: Long? = null,
        val searchQuery: String = "",
        val selectedSignId: Long? = null,
        val isSaving: Boolean = false,
        val feedbackMessage: String? = null,
        val errorMessage: String? = null
    )

    private val localState = MutableStateFlow(FilterAndUiState())

    val platformPlayerInstance: Any?
        get() = playerCoordinator.platformPlayerInstance

    val uiState: StateFlow<LibrasCatalogUiState> = combine(
        catalogRepository.observeCategories(),
        catalogRepository.observeSigns(includeInactive = true),
        playerCoordinator.state,
        localState
    ) { categories, signs, playback, local ->
        val selectedSign = local.selectedSignId?.let { id ->
            signs.firstOrNull { it.id == id }
        }
        LibrasCatalogUiState(
            categories = categories,
            selectedCategoryId = local.selectedCategoryId,
            searchQuery = local.searchQuery,
            signs = signs,
            selectedSignForPlayback = selectedSign,
            playbackState = playback,
            isSaving = local.isSaving,
            feedbackMessage = local.feedbackMessage,
            errorMessage = local.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibrasCatalogUiState()
    )

    fun onSelectCategory(categoryId: Long?) {
        if (localState.value.selectedCategoryId == categoryId) return
        val activeSign = uiState.value.selectedSignForPlayback
        if (categoryId != null && activeSign != null && activeSign.categoryId != categoryId) {
            playerCoordinator.stopAndClear()
            localState.update {
                it.copy(selectedCategoryId = categoryId, selectedSignId = null)
            }
        } else {
            localState.update { it.copy(selectedCategoryId = categoryId) }
        }
    }

    fun onSearchQueryChange(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun onClearMessages() {
        localState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun onPlaySign(sign: LibrasSign) {
        val targetVideo: LibrasVideo? = sign.videos
            .sortedWith(
                compareByDescending<LibrasVideo> { it.isPrimary }
                    .thenByDescending { it.isActive }
                    .thenBy { it.displayOrder }
                    .thenBy { it.id }
            )
            .firstOrNull()

        if (targetVideo == null) {
            localState.update { it.copy(errorMessage = "Este sinal não possui gravações cadastradas.") }
            return
        }

        localState.update {
            it.copy(
                selectedSignId = sign.id,
                errorMessage = null
            )
        }
        playerCoordinator.playVideo(targetVideo, signTitle = sign.title)
    }

    fun onSelectPlaybackVariant(videoId: Long) {
        val sign = uiState.value.selectedSignForPlayback ?: return
        val variant = sign.videos.firstOrNull { it.id == videoId } ?: return
        playerCoordinator.playVideo(variant, signTitle = sign.title)
    }

    fun onTogglePlayPause() {
        playerCoordinator.togglePlayPause()
    }

    fun onReplayVideo() {
        playerCoordinator.replay()
    }

    fun onClosePlayer() {
        playerCoordinator.stopAndClear()
        localState.update { it.copy(selectedSignId = null) }
    }

    fun onCreateSign(
        title: String,
        description: String?,
        categoryId: Long,
        rawExpressions: String,
        variantLabel: String?,
        videoSource: MediaImportSource,
        onSuccess: () -> Unit = {}
    ) {
        val aliases = splitExpressionsInput(rawExpressions)
        localState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }

        viewModelScope.launch {
            val result = catalogRepository.createSign(
                title = title,
                description = description,
                categoryId = categoryId,
                primaryVideoSource = videoSource,
                variantLabel = variantLabel,
                aliases = aliases
            )
            result.fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Sinal cadastrado com sucesso."
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    localState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = error.message ?: "Não foi possível cadastrar o sinal."
                        )
                    }
                }
            )
        }
    }

    fun onUpdateSign(
        signId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean,
        rawExpressions: String,
        onSuccess: () -> Unit = {}
    ) {
        val aliases = splitExpressionsInput(rawExpressions)
        localState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }

        viewModelScope.launch {
            val metaResult = catalogRepository.updateSignMetadata(
                signId = signId,
                title = title,
                description = description,
                categoryId = categoryId,
                isActive = isActive
            )
            if (metaResult.isFailure) {
                localState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = metaResult.exceptionOrNull()?.message
                            ?: "Erro ao atualizar dados do sinal."
                    )
                }
                return@launch
            }

            val aliasResult = catalogRepository.replaceSignAliases(signId, aliases)
            aliasResult.fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Sinal atualizado."
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    localState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = error.message ?: "Erro ao atualizar expressões do sinal."
                        )
                    }
                }
            )
        }
    }

    fun onAddVariantToSign(
        signId: Long,
        variantLabel: String?,
        makePrimary: Boolean,
        videoSource: MediaImportSource,
        onSuccess: () -> Unit = {}
    ) {
        localState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }
        viewModelScope.launch {
            val result = catalogRepository.addSignVideoVariant(
                signId = signId,
                videoSource = videoSource,
                variantLabel = variantLabel,
                makePrimary = makePrimary
            )
            result.fold(
                onSuccess = {
                    localState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Nova gravação adicionada ao sinal."
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    localState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = error.message ?: "Falha ao importar gravação."
                        )
                    }
                }
            )
        }
    }

    fun onSetPrimaryVariant(signId: Long, videoId: Long) {
        viewModelScope.launch {
            catalogRepository.setPrimaryVideoVariant(signId, videoId)
                .onFailure { err ->
                    localState.update { it.copy(errorMessage = err.message) }
                }
        }
    }

    fun onToggleSignActive(sign: LibrasSign) {
        viewModelScope.launch {
            catalogRepository.setSignActive(sign.id, !sign.isActive)
                .onFailure { err ->
                    localState.update { it.copy(errorMessage = err.message) }
                }
        }
    }

    fun onDeleteSign(signId: Long) {
        if (localState.value.selectedSignId == signId) {
            playerCoordinator.stopAndClear()
            localState.update { it.copy(selectedSignId = null) }
        }
        viewModelScope.launch {
            catalogRepository.deleteSign(signId).fold(
                onSuccess = {
                    localState.update { it.copy(feedbackMessage = "Sinal removido do catálogo.") }
                },
                onFailure = { err ->
                    localState.update {
                        it.copy(errorMessage = err.message ?: "Erro ao remover sinal.")
                    }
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
        fun splitExpressionsInput(raw: String): List<String> =
            raw.split('\n', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LibrasCatalogViewModel::class.java)) {
                        "ViewModel desconhecido: ${modelClass.name}"
                    }
                    return LibrasCatalogViewModel(
                        catalogRepository = container.librasCatalogRepository,
                        playerCoordinator = container.createVideoPlaybackCoordinator()
                    ) as T
                }
            }
    }
}
