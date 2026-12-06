package com.librasconnect.domain.player

data class VideoPlaybackState(
    val activeVideoId: Long? = null,
    val activeRelativePath: String? = null,
    val activeAbsolutePath: String? = null,
    val signTitle: String? = null,
    val variantLabel: String? = null,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = true,
    val isReady: Boolean = false,
    val replayCount: Int = 0,
    val errorMessage: String? = null
) {
    val hasActiveSelection: Boolean
        get() = activeVideoId != null || activeRelativePath != null
}

interface VideoPlaybackEngineListener {
    fun onReady()
    fun onIsPlayingChanged(isPlaying: Boolean)
    fun onError(message: String)
}

/**
 * Contrato da engine de reproducao de video local.
 * Mantem o dominio desacoplado de classes Android/Media3 para testes deterministas em JVM.
 */
interface VideoPlaybackEngine {
    val platformPlayerInstance: Any?
        get() = null

    fun setListener(listener: VideoPlaybackEngineListener?)
    fun loadAndPlay(absolutePath: String, loop: Boolean = true)
    fun play()
    fun pause()
    fun replayFromStart()
    fun stop()
    fun release()
}
