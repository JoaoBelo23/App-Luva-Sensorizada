package com.librasconnect.presentation.home

import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.catalog.ExpressionMatcher
import com.librasconnect.domain.catalog.ExpressionNormalizer
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.model.LibrasSignAlias
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.FakeVideoPlaybackEngine
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.storage.MediaImportSource
import com.librasconnect.domain.voice.VoiceEngineEvent
import com.librasconnect.domain.voice.VoiceErrorReason
import com.librasconnect.domain.voice.VoiceRecognitionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceToLibrasViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var dorArt1File: File
    private lateinit var dorArt2File: File
    private lateinit var fakeVoiceEngine: FakeVoiceRecognitionEngine
    private lateinit var fakeVideoEngine: FakeVideoPlaybackEngine
    private lateinit var playerCoordinator: LibrasVideoPlaybackCoordinator
    private lateinit var fakeCatalogRepo: InMemorySignCatalogRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempDir = Files.createTempDirectory("libras_voice_vm_test").toFile()
        dorArt1File = File(tempDir, "dor_art1.mp4").apply { writeBytes("V1".toByteArray()) }
        dorArt2File = File(tempDir, "dor_art2.mp4").apply { writeBytes("V2".toByteArray()) }

        fakeVoiceEngine = FakeVoiceRecognitionEngine()
        fakeVideoEngine = FakeVideoPlaybackEngine()
        playerCoordinator = LibrasVideoPlaybackCoordinator(
            engine = fakeVideoEngine,
            resolveManagedVideoFile = { rel ->
                when (rel) {
                    "catalog/videos/dor_art1.mp4" -> dorArt1File
                    "catalog/videos/dor_art2.mp4" -> dorArt2File
                    else -> null
                }
            }
        )

        val dorSign = LibrasSign(
            id = 1L,
            title = "Dor",
            normalizedTitle = "dor",
            description = "Sinal de dor",
            categoryId = 1L,
            categoryName = "Sintomas",
            isActive = true,
            aliases = listOf(
                LibrasSignAlias(1L, 1L, "Estou com dor", "estou com dor"),
                LibrasSignAlias(2L, 1L, "Está doendo", "esta doendo")
            ),
            videos = listOf(
                LibrasVideo(10L, 1L, "Articulador 1", "catalog/videos/dor_art1.mp4", null, true, 1, true, 1L, 1L),
                LibrasVideo(11L, 1L, "Articulador 2", "catalog/videos/dor_art2.mp4", null, false, 2, true, 1L, 1L)
            ),
            createdAt = 1L,
            updatedAt = 1L
        )

        fakeCatalogRepo = InMemorySignCatalogRepository(listOf(dorSign))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    @Test
    fun `iniciar microfone interrompe TTS, exibe texto reconhecido, reproduz video exato e permite trocar gravacao`() =
        runTest {
            var ttsStopCount = 0
            val vm = VoiceToLibrasViewModel(
                catalogRepository = fakeCatalogRepo,
                voiceEngine = fakeVoiceEngine,
                playerCoordinator = playerCoordinator,
                stopTtsBeforeMic = { ttsStopCount++ }
            )
            val collectJob = backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            vm.onMicButtonClick(hasRecordAudioPermission = true)
            advanceUntilIdle()

            assertEquals(1, ttsStopCount)
            assertEquals(1, fakeVoiceEngine.startCalls)
            assertEquals(VoiceUiStatus.LISTENING, vm.uiState.value.status)

            fakeVoiceEngine.emit(VoiceEngineEvent.FinalResults(listOf("Está doendo!")))
            advanceUntilIdle()

            val matchedState = vm.uiState.value
            assertEquals("Está doendo!", matchedState.recognizedText)
            assertEquals("Dor", matchedState.matchedSignTitle)
            assertNull(matchedState.noMatchNotice)
            assertTrue(matchedState.playbackState.isPlaying)
            assertEquals(10L, matchedState.playbackState.activeVideoId)
            assertEquals(2, matchedState.availableVariants.size)

            // Alterna para a segunda gravacao do mesmo sinal
            vm.onSelectVariant(11L)
            advanceUntilIdle()
            assertEquals(11L, vm.uiState.value.playbackState.activeVideoId)
            assertEquals(dorArt2File.absolutePath, fakeVideoEngine.currentLoadedPath)

            collectJob.cancel()
        }

    @Test
    fun `fala sem correspondencia mantem texto visivel, encerra video anterior e orienta expressao objetiva`() =
        runTest {
            val vm = VoiceToLibrasViewModel(
                catalogRepository = fakeCatalogRepo,
                voiceEngine = fakeVoiceEngine,
                playerCoordinator = playerCoordinator
            )
            val collectJob = backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            // Primeiro abre um sinal valido
            vm.onMicButtonClick(hasRecordAudioPermission = true)
            fakeVoiceEngine.emit(VoiceEngineEvent.FinalResults(listOf("Estou com dor")))
            advanceUntilIdle()
            assertTrue(vm.uiState.value.playbackState.isPlaying)

            // Em seguida fala frase longa sem correspondencia: deve parar video anterior e manter o novo texto
            vm.onMicButtonClick(hasRecordAudioPermission = true)
            fakeVoiceEngine.emit(
                VoiceEngineEvent.FinalResults(
                    listOf("Não estou sentindo dor nenhuma desde ontem de manhã")
                )
            )
            advanceUntilIdle()

            val noMatchState = vm.uiState.value
            assertEquals(
                "Não estou sentindo dor nenhuma desde ontem de manhã",
                noMatchState.recognizedText
            )
            assertNull(noMatchState.matchedSignId)
            assertFalse(noMatchState.playbackState.hasActiveSelection)
            assertNotNull(noMatchState.noMatchNotice)
            assertTrue(noMatchState.noMatchNotice!!.contains("mais curta e objetiva"))

            collectJob.cancel()
        }

    @Test
    fun `trata permissao negada, servico indisponivel, erro de rede e encerramento ao sair da tela`() =
        runTest {
            val vm = VoiceToLibrasViewModel(
                catalogRepository = fakeCatalogRepo,
                voiceEngine = fakeVoiceEngine,
                playerCoordinator = playerCoordinator
            )
            val collectJob = backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            // Sem permissao
            vm.onMicButtonClick(hasRecordAudioPermission = false)
            advanceUntilIdle()
            assertEquals(VoiceUiStatus.PERMISSION_REQUIRED, vm.uiState.value.status)
            assertEquals(0, fakeVoiceEngine.startCalls)

            // Erro de rede / offline
            vm.onRecordAudioPermissionResult(granted = true)
            fakeVoiceEngine.emit(
                VoiceEngineEvent.Error(
                    VoiceErrorReason.NETWORK_OR_OFFLINE,
                    "Sem rede para reconhecimento de voz."
                )
            )
            advanceUntilIdle()
            assertEquals(VoiceUiStatus.ERROR, vm.uiState.value.status)
            assertEquals("Sem rede para reconhecimento de voz.", vm.uiState.value.errorMessage)

            // Inicia escuta e sai da tela (onScreenStopped): cancela escuta imediatamente
            vm.onMicButtonClick(hasRecordAudioPermission = true)
            advanceUntilIdle()
            assertEquals(VoiceUiStatus.LISTENING, vm.uiState.value.status)

            vm.onScreenStopped()
            advanceUntilIdle()
            assertEquals(VoiceUiStatus.IDLE, vm.uiState.value.status)
            assertEquals(1, fakeVoiceEngine.cancelCalls)

            // Servico indisponivel no aparelho
            fakeVoiceEngine.isAvailable = false
            vm.onMicButtonClick(hasRecordAudioPermission = true)
            advanceUntilIdle()
            assertEquals(VoiceUiStatus.ERROR, vm.uiState.value.status)

            collectJob.cancel()
        }
}

private class FakeVoiceRecognitionEngine(
    override var isAvailable: Boolean = true
) : VoiceRecognitionEngine {
    private var listener: ((VoiceEngineEvent) -> Unit)? = null
    var startCalls = 0
        private set
    var cancelCalls = 0
        private set

    override fun setListener(listener: ((VoiceEngineEvent) -> Unit)?) {
        this.listener = listener
    }

    override fun startSingleUtterance(languageTag: String) {
        startCalls++
        listener?.invoke(VoiceEngineEvent.ListeningStarted)
    }

    override fun stopListening() = Unit

    override fun cancel() {
        cancelCalls++
        listener?.invoke(VoiceEngineEvent.Cancelled)
    }

    override fun release() {
        listener = null
    }

    fun emit(event: VoiceEngineEvent) {
        listener?.invoke(event)
    }
}

private class InMemorySignCatalogRepository(
    private val signs: List<LibrasSign>
) : LibrasCatalogRepository {
    private val matcher = ExpressionMatcher(normalizer = ExpressionNormalizer)

    override fun observeCategories(): Flow<List<LibrasCategory>> = MutableStateFlow(emptyList())
    override fun observeSigns(categoryId: Long?, includeInactive: Boolean): Flow<List<LibrasSign>> =
        MutableStateFlow(signs)

    override suspend fun ensureInitialized() = Unit
    override suspend fun createCategory(name: String, description: String?) = Result.success(1L)
    override suspend fun updateCategory(id: Long, name: String, description: String?) = Result.success(Unit)
    override suspend fun deleteCategory(id: Long) = Result.success(Unit)
    override suspend fun getSignById(signId: Long): LibrasSign? = signs.firstOrNull { it.id == signId }
    override suspend fun createSign(
        title: String,
        description: String?,
        categoryId: Long,
        primaryVideoSource: MediaImportSource,
        thumbnailSource: MediaImportSource?,
        variantLabel: String?,
        aliases: List<String>
    ) = Result.success(1L)

    override suspend fun updateSignMetadata(
        signId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean
    ) = Result.success(Unit)

    override suspend fun setSignActive(signId: Long, isActive: Boolean) = Result.success(Unit)
    override suspend fun replaceSignAliases(signId: Long, expressions: List<String>) = Result.success(Unit)
    override suspend fun addSignAlias(signId: Long, expression: String) = Result.success(1L)
    override suspend fun removeSignAlias(aliasId: Long) = Result.success(Unit)
    override suspend fun addSignVideoVariant(
        signId: Long,
        videoSource: MediaImportSource,
        thumbnailSource: MediaImportSource?,
        variantLabel: String?,
        makePrimary: Boolean
    ) = Result.success(1L)

    override suspend fun replaceSignVideoFile(
        videoId: Long,
        newVideoSource: MediaImportSource,
        newThumbnailSource: MediaImportSource?,
        variantLabel: String?
    ) = Result.success(Unit)

    override suspend fun setPrimaryVideoVariant(signId: Long, videoId: Long) = Result.success(Unit)
    override suspend fun setVideoVariantActive(videoId: Long, isActive: Boolean) = Result.success(Unit)
    override suspend fun deleteVideoVariant(videoId: Long) = Result.success(Unit)
    override suspend fun deleteSign(signId: Long) = Result.success(Unit)
    override suspend fun findMatchingSign(spokenCandidates: List<String>): ExpressionMatchResult? =
        matcher.matchCandidates(spokenCandidates, signs)
}
