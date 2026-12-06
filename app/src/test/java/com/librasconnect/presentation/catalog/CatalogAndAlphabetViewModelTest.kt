package com.librasconnect.presentation.catalog

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.librasconnect.data.alphabet.RoomLibrasAlphabetRepository
import com.librasconnect.data.catalog.RoomLibrasCatalogRepository
import com.librasconnect.data.local.LibrasDatabase
import com.librasconnect.domain.player.FakeVideoPlaybackEngine
import com.librasconnect.domain.player.LibrasVideoPlaybackCoordinator
import com.librasconnect.domain.storage.MediaImportSource
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import com.librasconnect.presentation.alphabet.LibrasAlphabetViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogAndAlphabetViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var database: LibrasDatabase
    private lateinit var mediaStorage: AndroidLibrasMediaStorage
    private lateinit var catalogRepo: RoomLibrasCatalogRepository
    private lateinit var alphabetRepo: RoomLibrasAlphabetRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempDir = Files.createTempDirectory("libras_cat_alpha_vm_test").toFile()
        val dbFile = File(tempDir, "test.db")
        val fakeContext: Context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String): File {
                val f = File(name)
                return if (f.isAbsolute) f else File(tempDir, name)
            }
        }

        database = Room.databaseBuilder<LibrasDatabase>(
            context = fakeContext,
            name = dbFile.absolutePath
        )
            .addMigrations(LibrasDatabase.MIGRATION_1_2, LibrasDatabase.MIGRATION_2_3)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

        var seq = 0
        mediaStorage = AndroidLibrasMediaStorage(
            managedRootDirectory = File(tempDir, "libras_media"),
            ioDispatcher = Dispatchers.IO,
            idProvider = { "id${++seq}" }
        )

        catalogRepo = RoomLibrasCatalogRepository(
            categoryDao = database.categoryDao(),
            signDao = database.signDao(),
            mediaStorage = mediaStorage
        )
        alphabetRepo = RoomLibrasAlphabetRepository(
            alphabetDao = database.alphabetDao(),
            mediaStorage = mediaStorage
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    @Test
    fun `catalogo cadastra sinal, filtra por categoria e busca, alterna gravacoes e pausa ao sair da aba`() =
        runTest {
            val playerEngine = FakeVideoPlaybackEngine()
            val coordinator = LibrasVideoPlaybackCoordinator(
                engine = playerEngine,
                resolveManagedVideoFile = mediaStorage::resolveManagedFile
            )
            val vm = LibrasCatalogViewModel(catalogRepo, coordinator)
            val collectJob = backgroundScope.launch { vm.uiState.collect {} }

            val initialState = vm.uiState.first { it.categories.size == 7 }
            val sintomas = initialState.categories.first { it.name == "Sintomas" }
            val medicamentos = initialState.categories.first { it.name == "Medicamentos" }

            vm.onCreateSign(
                title = "Dor",
                description = "Relato de dor",
                categoryId = sintomas.id,
                rawExpressions = "Estou com dor\nEstá doendo",
                variantLabel = "Articulador 1",
                videoSource = mp4Source("dor_1.mp4")
            )
            val afterCreate = vm.uiState.first { it.signs.size == 1 }
            val dorSign = afterCreate.signs.single()

            vm.onAddVariantToSign(
                signId = dorSign.id,
                variantLabel = "Articulador 2",
                makePrimary = false,
                videoSource = mp4Source("dor_2.mp4")
            )
            val afterVariant = vm.uiState.first {
                it.signs.singleOrNull()?.videos?.size == 2
            }
            val updatedDor = afterVariant.signs.single()

            // Filtro por categoria e por texto
            vm.onSelectCategory(medicamentos.id)
            assertTrue(vm.uiState.first { it.selectedCategoryId == medicamentos.id }.filteredSigns.isEmpty())

            vm.onSelectCategory(null)
            vm.onSearchQueryChange("doendo")
            val filtered = vm.uiState.first { it.searchQuery == "doendo" }
            assertEquals(1, filtered.filteredSigns.size)

            // Reproducao, troca de variante e pausa ao trocar de aba
            vm.onPlaySign(updatedDor)
            val playingState = vm.uiState.first { it.playbackState.isPlaying }
            assertEquals("Articulador 1", playingState.playbackState.variantLabel)

            val secondVariantId = updatedDor.videos.first { it.variantLabel == "Articulador 2" }.id
            vm.onSelectPlaybackVariant(secondVariantId)
            assertEquals(
                "Articulador 2",
                vm.uiState.first { it.playbackState.activeVideoId == secondVariantId }.playbackState.variantLabel
            )

            // Fechar o video encerra a selecao do card mantendo a lista intacta
            vm.onClosePlayer()
            val closed = vm.uiState.first { !it.playbackState.hasActiveSelection && it.selectedSignForPlayback == null }
            assertNull(closed.selectedSignForPlayback)
            assertEquals(1, closed.filteredSigns.size)

            // Reabrir e sair da aba pausa o video
            vm.onPlaySign(updatedDor)
            assertTrue(vm.uiState.first { it.playbackState.isPlaying }.playbackState.isPlaying)

            vm.onTabVisibilityChanged(false)
            assertFalse(vm.uiState.first { !it.playbackState.isPlaying }.playbackState.isPlaying)

            collectJob.cancel()
        }

    @Test
    fun `alfabeto opera de A a Z independente do catalogo medico e reproduz video opcional por letra`() =
        runTest {
            val playerEngine = FakeVideoPlaybackEngine()
            val coordinator = LibrasVideoPlaybackCoordinator(
                engine = playerEngine,
                resolveManagedVideoFile = mediaStorage::resolveManagedFile
            )
            val vm = LibrasAlphabetViewModel(alphabetRepo, mediaStorage, coordinator)
            val collectJob = backgroundScope.launch { vm.uiState.collect {} }

            val seeded = vm.uiState.first { it.entries.size == 26 }
            assertEquals(26, seeded.entries.size)

            vm.onSelectLetter("J")
            vm.onImportVideo("J", mp4Source("letra_j.mp4"))

            val playingJ = vm.uiState.first { it.playbackState.isPlaying }
            assertEquals("Letra J", playingJ.playbackState.signTitle)

            // Selecionar letra sem video encerra o video da letra anterior
            vm.onSelectLetter("A")
            val afterSelectA = vm.uiState.first { it.selectedLetter == "A" && !it.playbackState.isPlaying }
            assertNull(afterSelectA.playbackState.activeVideoId)
            assertFalse(afterSelectA.playbackState.isPlaying)

            collectJob.cancel()
        }

    private fun mp4Source(name: String): MediaImportSource =
        MediaImportSource(
            mimeType = "video/mp4",
            fileNameHint = name,
            openStream = { ByteArrayInputStream("FAKE_MP4".toByteArray(Charsets.UTF_8)) }
        )
}
