package com.librasconnect.domain.player

import com.librasconnect.domain.model.LibrasVideo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LibrasVideoPlaybackCoordinatorTest {

    private lateinit var tempDir: File
    private lateinit var videoFile1: File
    private lateinit var videoFile2: File
    private lateinit var fakeEngine: FakeVideoPlaybackEngine
    private lateinit var coordinator: LibrasVideoPlaybackCoordinator

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("libras_player_test").toFile()
        videoFile1 = File(tempDir, "dor_1.mp4").apply { writeBytes("MP4_1".toByteArray()) }
        videoFile2 = File(tempDir, "febre_1.mp4").apply { writeBytes("MP4_2".toByteArray()) }

        fakeEngine = FakeVideoPlaybackEngine()
        coordinator = LibrasVideoPlaybackCoordinator(
            engine = fakeEngine,
            resolveManagedVideoFile = { rel ->
                when (rel) {
                    "catalog/videos/dor_1.mp4" -> videoFile1
                    "catalog/videos/febre_1.mp4" -> videoFile2
                    else -> null
                }
            }
        )
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `reproduz automaticamente em loop, pausa, retoma e repete do inicio`() {
        val dorVideo = sampleVideo(10L, 1L, "catalog/videos/dor_1.mp4", "Articulador 1")

        coordinator.playVideo(dorVideo, signTitle = "Dor")

        val initial = coordinator.state.value
        assertEquals(10L, initial.activeVideoId)
        assertEquals("Dor", initial.signTitle)
        assertEquals("Articulador 1", initial.variantLabel)
        assertTrue(initial.isPlaying)
        assertTrue(initial.isLooping)
        assertTrue(fakeEngine.lastLoopFlag)
        assertEquals(1, fakeEngine.currentlyActiveStreams)

        coordinator.pause()
        assertFalse(coordinator.state.value.isPlaying)
        assertEquals(1, fakeEngine.pauseCalls)

        coordinator.resume()
        assertTrue(coordinator.state.value.isPlaying)
        assertEquals(1, fakeEngine.playCalls)

        coordinator.replay()
        assertTrue(coordinator.state.value.isPlaying)
        assertEquals(1, coordinator.state.value.replayCount)
        assertEquals(1, fakeEngine.replayCalls)
    }

    @Test
    fun `troca rapida entre videos interrompe anterior e nunca mantem dois streams simultaneos`() {
        val v1 = sampleVideo(10L, 1L, "catalog/videos/dor_1.mp4")
        val v2 = sampleVideo(20L, 2L, "catalog/videos/febre_1.mp4")

        coordinator.playVideo(v1, "Dor")
        assertEquals(videoFile1.absolutePath, fakeEngine.currentLoadedPath)
        assertEquals(1, fakeEngine.maxSimultaneousStreamsObserved)

        // Troca imediata para outro sinal
        coordinator.playVideo(v2, "Febre")
        assertEquals(20L, coordinator.state.value.activeVideoId)
        assertEquals("Febre", coordinator.state.value.signTitle)
        assertEquals(videoFile2.absolutePath, fakeEngine.currentLoadedPath)
        assertEquals(1, fakeEngine.currentlyActiveStreams)
        assertEquals(1, fakeEngine.maxSimultaneousStreamsObserved)
    }

    @Test
    fun `trata arquivo ausente e erro do player interrompendo reproducao anterior`() {
        val valid = sampleVideo(10L, 1L, "catalog/videos/dor_1.mp4")
        val missing = sampleVideo(99L, 3L, "catalog/videos/inexistente.mp4")

        coordinator.playVideo(valid, "Dor")
        assertTrue(coordinator.state.value.isPlaying)

        coordinator.playVideo(missing, "Inexistente")
        assertFalse(coordinator.state.value.isPlaying)
        assertEquals(0, fakeEngine.currentlyActiveStreams)
        assertNotNull(coordinator.state.value.errorMessage)

        // Erro assincrono emitido pelo decodificador durante reproducao valida
        coordinator.playVideo(valid, "Dor")
        fakeEngine.emitError("Falha no codec")
        assertFalse(coordinator.state.value.isPlaying)
        assertEquals("Falha no codec", coordinator.state.value.errorMessage)
    }

    @Test
    fun `pausa ao ir para background e libera recursos de forma idempotente no release`() {
        val valid = sampleVideo(10L, 1L, "catalog/videos/dor_1.mp4")
        coordinator.playVideo(valid, "Dor")

        coordinator.onAppBackgrounded()
        assertFalse(coordinator.state.value.isPlaying)

        coordinator.release()
        coordinator.release()
        assertEquals(1, fakeEngine.releaseCalls)
        assertNull(coordinator.state.value.activeVideoId)
        assertEquals(0, fakeEngine.currentlyActiveStreams)
    }

    private fun sampleVideo(
        id: Long,
        signId: Long,
        path: String,
        variant: String? = null
    ) = LibrasVideo(
        id = id,
        signId = signId,
        variantLabel = variant,
        videoPath = path,
        thumbnailPath = null,
        isPrimary = true,
        displayOrder = 1,
        isActive = true,
        createdAt = 1000L,
        updatedAt = 1000L
    )
}

class FakeVideoPlaybackEngine : VideoPlaybackEngine {
    private var listener: VideoPlaybackEngineListener? = null

    var currentLoadedPath: String? = null
        private set
    var lastLoopFlag: Boolean = false
        private set
    var currentlyActiveStreams: Int = 0
        private set
    var maxSimultaneousStreamsObserved: Int = 0
        private set
    var playCalls: Int = 0
        private set
    var pauseCalls: Int = 0
        private set
    var replayCalls: Int = 0
        private set
    var stopCalls: Int = 0
        private set
    var releaseCalls: Int = 0
        private set

    override fun setListener(listener: VideoPlaybackEngineListener?) {
        this.listener = listener
    }

    override fun loadAndPlay(absolutePath: String, loop: Boolean) {
        // Na mesma engine, carregar novo item substitui imediatamente o anterior
        currentLoadedPath = absolutePath
        lastLoopFlag = loop
        currentlyActiveStreams = 1
        if (currentlyActiveStreams > maxSimultaneousStreamsObserved) {
            maxSimultaneousStreamsObserved = currentlyActiveStreams
        }
        listener?.onReady()
        listener?.onIsPlayingChanged(true)
    }

    override fun play() {
        playCalls++
        listener?.onIsPlayingChanged(true)
    }

    override fun pause() {
        pauseCalls++
        listener?.onIsPlayingChanged(false)
    }

    override fun replayFromStart() {
        replayCalls++
        listener?.onIsPlayingChanged(true)
    }

    override fun stop() {
        stopCalls++
        currentLoadedPath = null
        currentlyActiveStreams = 0
    }

    override fun release() {
        releaseCalls++
        currentLoadedPath = null
        currentlyActiveStreams = 0
    }

    fun emitError(message: String) {
        currentlyActiveStreams = 0
        listener?.onError(message)
    }
}
