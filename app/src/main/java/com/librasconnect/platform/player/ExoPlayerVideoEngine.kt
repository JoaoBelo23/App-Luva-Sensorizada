package com.librasconnect.platform.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.librasconnect.domain.player.VideoPlaybackEngine
import com.librasconnect.domain.player.VideoPlaybackEngineListener
import java.io.File

/**
 * Implementacao Android de [VideoPlaybackEngine] sobre uma unica instancia gerenciada do Media3 [ExoPlayer].
 *
 * - Ao selecionar outro video, substitui o MediaItem na mesma instancia (zero players simultaneos).
 * - Mantem volume 0f para nao competir por foco de audio com TTS nem microfone.
 * - Suporta repeticao continua (REPEAT_MODE_ONE), pausa, retomada, replay imediato e release seguro.
 */
class ExoPlayerVideoEngine(
    context: Context
) : VideoPlaybackEngine {

    private val appContext: Context = context.applicationContext
    private var exoPlayer: ExoPlayer? = null
    private var listener: VideoPlaybackEngineListener? = null

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                listener?.onReady()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            listener?.onIsPlayingChanged(isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            listener?.onError("Não foi possível reproduzir este vídeo no dispositivo.")
        }
    }

    override val platformPlayerInstance: ExoPlayer
        get() = getOrCreatePlayer()

    override fun setListener(listener: VideoPlaybackEngineListener?) {
        this.listener = listener
    }

    override fun loadAndPlay(absolutePath: String, loop: Boolean) {
        val player = getOrCreatePlayer()
        player.stop()
        player.clearMediaItems()
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        val uri = Uri.fromFile(File(absolutePath))
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
    }

    override fun play() {
        val player = exoPlayer ?: return
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        player.playWhenReady = true
    }

    override fun pause() {
        exoPlayer?.playWhenReady = false
    }

    override fun replayFromStart() {
        val player = exoPlayer ?: return
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        player.seekTo(0L)
        player.playWhenReady = true
    }

    override fun stop() {
        val player = exoPlayer ?: return
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
    }

    override fun release() {
        val player = exoPlayer ?: return
        exoPlayer = null
        runCatching {
            player.removeListener(playerListener)
            player.stop()
            player.clearMediaItems()
            player.release()
        }
    }

    private fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        return ExoPlayer.Builder(appContext)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                addListener(playerListener)
                exoPlayer = this
            }
    }
}
