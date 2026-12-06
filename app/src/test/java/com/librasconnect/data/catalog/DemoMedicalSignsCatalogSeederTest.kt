package com.librasconnect.data.catalog

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.librasconnect.data.local.LibrasDatabase
import com.librasconnect.domain.player.FakeVideoPlaybackEngine
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.voice.VoiceEngineEvent
import com.librasconnect.domain.voice.VoiceRecognitionEngine
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import com.librasconnect.presentation.home.VoiceToLibrasViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import java.io.InputStream
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class DemoMedicalSignsCatalogSeederTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var dbFile: File
    private lateinit var mediaRoot: File
    private lateinit var fakeContext: Context
    private lateinit var assetsRoot: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempDir = Files.createTempDirectory("libras_demo25_test").toFile()
        dbFile = File(tempDir, "demo25.db")
        mediaRoot = File(tempDir, "libras_media")
        fakeContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String): File {
                val candidate = File(name)
                return if (candidate.isAbsolute) candidate else File(tempDir, name)
            }
        }
        assetsRoot = resolveModuleAssetsDirectory()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    private fun resolveModuleAssetsDirectory(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Diretório de assets não encontrado em ${File(".").absolutePath}")
    }

    private fun openAssetFromDisk(assetPath: String): InputStream? {
        val file = File(assetsRoot, assetPath)
        return if (file.isFile && file.length() > 0L) file.inputStream() else null
    }

    private fun buildDatabase(): LibrasDatabase =
        Room.databaseBuilder<LibrasDatabase>(
            context = fakeContext,
            name = dbFile.absolutePath
        )
            .addMigrations(LibrasDatabase.MIGRATION_1_2, LibrasDatabase.MIGRATION_2_3)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    @Test
    fun `os 25 videos reais em assets sao importados de forma idempotente sem duplicar registros nem arquivos`() =
        runTest {
            assertEquals(25, DemoMedicalSignsCatalogSeeder.APPROVED_DEMO_SIGNS.size)

            // Confere presenca fisica de todos os 25 assets no projeto
            DemoMedicalSignsCatalogSeeder.APPROVED_DEMO_SIGNS.forEach { spec ->
                val assetFile = File(assetsRoot, spec.assetPath)
                assertTrue("Asset ausente: ${spec.assetPath}", assetFile.isFile && assetFile.length() > 0L)
            }

            val mediaStorage = AndroidLibrasMediaStorage(
                managedRootDirectory = mediaRoot,
                ioDispatcher = Dispatchers.IO
            )

            // 1a abertura do aplicativo
            val db1 = buildDatabase()
            val repo1 = RoomLibrasCatalogRepository(
                categoryDao = db1.categoryDao(),
                signDao = db1.signDao(),
                mediaStorage = mediaStorage,
                bundledAssetOpener = ::openAssetFromDisk
            )

            val seededSigns = repo1.observeSigns().first { it.size == 25 }
            assertEquals(25, seededSigns.size)

            val filesAfterFirstRun = mediaRoot.walkTopDown().filter { it.isFile }.toList()
            assertEquals(25, filesAfterFirstRun.size)

            // Nenhum caminho Windows absoluto pode ser salvo no Room
            seededSigns.forEach { sign ->
                val video = sign.videos.single()
                assertFalse(video.videoPath.contains('\\'))
                assertFalse(File(video.videoPath).isAbsolute)
                assertTrue(mediaStorage.exists(video.videoPath))
            }

            // Verifica todas as 25 correspondencias exatas e regras clinicas da curadoria
            for (spec in DemoMedicalSignsCatalogSeeder.APPROVED_DEMO_SIGNS) {
                for (expr in spec.expressions) {
                    val match = repo1.findMatchingSign(listOf(expr))
                    assertNotNull("Falha ao encontrar '${spec.title}' pela expressao '$expr'", match)
                    assertEquals(spec.title, match?.sign?.title)
                }
            }

            // Separacao estrita entre Cabeca vs Dor de cabeca e Garganta vs Dor de garganta
            assertEquals("Cabeça", repo1.findMatchingSign(listOf("na cabeça"))?.sign?.title)
            assertEquals("Dor de cabeça", repo1.findMatchingSign(listOf("está com dor de cabeça"))?.sign?.title)
            assertEquals("Garganta", repo1.findMatchingSign(listOf("examinar a garganta"))?.sign?.title)
            assertEquals("Dor de garganta", repo1.findMatchingSign(listOf("garganta doendo"))?.sign?.title)

            // Pressao arterial usa Articulador 3 e Termometro NAO responde por "febre"
            val pressaoMatch = repo1.findMatchingSign(listOf("medir a pressão"))
            assertEquals("Pressão arterial", pressaoMatch?.sign?.title)
            assertEquals("Articulador 3", pressaoMatch?.primaryVideo?.variantLabel)
            assertNull(repo1.findMatchingSign(listOf("febre")))
            assertNull(repo1.findMatchingSign(listOf("estou com febre")))

            db1.close()

            // 2a abertura do aplicativo sobre o mesmo banco e diretorio privado: ZERO duplicacao
            val db2 = buildDatabase()
            try {
                val repo2 = RoomLibrasCatalogRepository(
                    categoryDao = db2.categoryDao(),
                    signDao = db2.signDao(),
                    mediaStorage = mediaStorage,
                    bundledAssetOpener = ::openAssetFromDisk
                )
                repo2.ensureInitialized()
                val signsAfterRestart = repo2.observeSigns().first()
                val filesAfterRestart = mediaRoot.walkTopDown().filter { it.isFile }.toList()

                assertEquals(25, signsAfterRestart.size)
                assertEquals(25, filesAfterRestart.size)
            } finally {
                db2.close()
            }
        }

    @Test
    fun `fluxo de voz com os 25 sinais mantem texto em portugues visivel durante reproducao e replay`() =
        runTest {
            val mediaStorage = AndroidLibrasMediaStorage(
                managedRootDirectory = mediaRoot,
                ioDispatcher = Dispatchers.IO
            )
            val db = buildDatabase()
            try {
                val repo = RoomLibrasCatalogRepository(
                    categoryDao = db.categoryDao(),
                    signDao = db.signDao(),
                    mediaStorage = mediaStorage,
                    bundledAssetOpener = ::openAssetFromDisk
                )
                repo.ensureInitialized()

                var voiceListener: ((VoiceEngineEvent) -> Unit)? = null
                val fakeVoice = object : VoiceRecognitionEngine {
                    override val isAvailable: Boolean = true
                    override fun setListener(listener: ((VoiceEngineEvent) -> Unit)?) {
                        voiceListener = listener
                    }
                    override fun startSingleUtterance(languageTag: String) {
                        voiceListener?.invoke(VoiceEngineEvent.ListeningStarted)
                    }
                    override fun stopListening() = Unit
                    override fun cancel() = Unit
                    override fun release() = Unit
                }

                val fakeVideoEngine = FakeVideoPlaybackEngine()
                val playerCoordinator = LibrasVideoPlaybackCoordinator(
                    engine = fakeVideoEngine,
                    resolveManagedVideoFile = mediaStorage::resolveManagedFile
                )

                val vm = VoiceToLibrasViewModel(
                    catalogRepository = repo,
                    voiceEngine = fakeVoice,
                    playerCoordinator = playerCoordinator
                )
                val collectJob = backgroundScope.launch { vm.uiState.collect {} }

                vm.onMicButtonClick(hasRecordAudioPermission = true)
                voiceListener?.invoke(VoiceEngineEvent.FinalResults(listOf("Você toma remédio?")))

                val matched = vm.uiState.first { it.playbackState.isPlaying }
                assertEquals("Você toma remédio?", matched.recognizedText)
                assertEquals("Medicamento", matched.matchedSignTitle)
                assertTrue(matched.playbackState.isPlaying)
                assertNull(matched.noMatchNotice)

                // Repetir o video mantem o texto em portugues visivel
                vm.onReplayVideo()
                val afterReplay = vm.uiState.first { it.playbackState.replayCount == 1 }
                assertEquals("Você toma remédio?", afterReplay.recognizedText)
                assertTrue(afterReplay.playbackState.isPlaying)

                // Expressao sem correspondencia mantem texto e informa que nao foi encontrado sinal
                vm.onMicButtonClick(hasRecordAudioPermission = true)
                voiceListener?.invoke(VoiceEngineEvent.FinalResults(listOf("Estou com febre alta")))

                val unmatched = vm.uiState.first {
                    it.recognizedText == "Estou com febre alta" && !it.playbackState.hasActiveSelection
                }
                assertEquals("Estou com febre alta", unmatched.recognizedText)
                assertFalse(unmatched.playbackState.isPlaying)
                assertNotNull(unmatched.noMatchNotice)

                collectJob.cancel()
            } finally {
                db.close()
            }
        }
}
