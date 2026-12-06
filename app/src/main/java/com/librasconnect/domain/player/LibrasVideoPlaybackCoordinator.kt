package com.librasconnect.domain.player

import com.librasconnect.domain.model.LibrasVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * Coordena a reproducao local de videos em Libras garantindo:
 * - Reproducao automatica e repeticao continua (loop) ao selecionar um sinal.
 * - Instancia ativa unica: trocar de video interrompe imediatamente o anterior na mesma engine.
 * - Controles deterministas de pausa, retomada, replay e liberacao de recursos no ciclo de vida.
 */
class LibrasVideoPlaybackCoordinator(
    private val engine: VideoPlaybackEngine,
    private val resolveManagedVideoFile: (String) -> File?
) {

    private val _state = MutableStateFlow(VideoPlaybackState())
    val state: StateFlow<VideoPlaybackState> = _state.asStateFlow()

    private var released: Boolean = false

    val platformPlayerInstance: Any?
        get() = if (released) null else engine.platformPlayerInstance

    private val engineListener = object : VideoPlaybackEngineListener {
        override fun onReady() {
            if (released || !_state.value.hasActiveSelection) return
            _state.update { it.copy(isReady = true, errorMessage = null) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (released || !_state.value.hasActiveSelection) return
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onError(message: String) {
            if (released) return
            _state.update {
                it.copy(
                    isPlaying = false,
                    isReady = false,
                    errorMessage = message
                )
            }
        }
    }

    init {
        engine.setListener(engineListener)
    }

    fun playVideo(video: LibrasVideo, signTitle: String) {
        playRelativePath(
            videoId = video.id,
            relativePath = video.videoPath,
            signTitle = signTitle,
            variantLabel = video.variantLabel
        )
    }

    fun playRelativePath(
        videoId: Long?,
        relativePath: String,
        signTitle: String,
        variantLabel: String? = null
    ) {
        if (released) {
            released = false
            engine.setListener(engineListener)
        }

        val resolvedFile = resolveManagedVideoFile(relativePath)
        if (resolvedFile == null || !resolvedFile.isFile || resolvedFile.length() <= 0L) {
            engine.stop()
            _state.value = VideoPlaybackState(
                activeVideoId = videoId,
                activeRelativePath = relativePath,
                activeAbsolutePath = null,
                signTitle = signTitle,
                variantLabel = variantLabel,
                isPlaying = false,
                isLooping = true,
                isReady = false,
                errorMessage = "O arquivo deste vídeo em Libras não foi encontrado no dispositivo."
            )
            return
        }

        _state.value = VideoPlaybackState(
            activeVideoId = videoId,
            activeRelativePath = relativePath,
            activeAbsolutePath = resolvedFile.absolutePath,
            signTitle = signTitle,
            variantLabel = variantLabel,
            isPlaying = true,
            isLooping = true,
            isReady = false,
            replayCount = 0,
            errorMessage = null
        )

        engine.loadAndPlay(
            absolutePath = resolvedFile.absolutePath,
            loop = true
        )
    }

    fun pause() {
        val current = _state.value
        if (released || current.activeAbsolutePath == null || current.errorMessage != null) return
        engine.pause()
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        val current = _state.value
        if (released || current.activeAbsolutePath == null || current.errorMessage != null) return
        engine.play()
        _state.update { it.copy(isPlaying = true) }
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) {
            pause()
        } else {
            resume()
        }
    }

    fun replay() {
        val current = _state.value
        if (released || current.activeAbsolutePath == null) return
        if (current.errorMessage != null) {
            val rel = current.activeRelativePath ?: return
            playRelativePath(
                videoId = current.activeVideoId,
                relativePath = rel,
                signTitle = current.signTitle ?: "",
                variantLabel = current.variantLabel
            )
            return
        }
        _state.update {
            it.copy(
                isPlaying = true,
                replayCount = it.replayCount + 1,
                errorMessage = null
            )
        }
        engine.replayFromStart()
    }

    fun stopAndClear() {
        if (!released) {
            engine.stop()
        }
        _state.value = VideoPlaybackState()
    }

    fun onAppBackgrounded() {
        if (_state.value.isPlaying) {
            pause()
        }
    }

    fun release() {
        if (released) return
        released = true
        engine.setListener(null)
        engine.release()
        _state.value = VideoPlaybackState()
    }
}
