package com.librasconnect.data.local

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.librasconnect.data.alphabet.RoomLibrasAlphabetRepository
import com.librasconnect.data.catalog.RoomLibrasCatalogRepository
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.storage.MediaImportSource
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class LibrasPersistenceIntegrationTest {

    private lateinit var tempDir: File
    private lateinit var database: LibrasDatabase
    private lateinit var mediaStorage: AndroidLibrasMediaStorage
    private lateinit var catalogRepository: RoomLibrasCatalogRepository
    private lateinit var alphabetRepository: RoomLibrasAlphabetRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("libras_room_test").toFile()
        val dbFile = File(tempDir, "test_libras.db")
        val fakeContext: Context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String): File {
                val candidate = File(name)
                return if (candidate.isAbsolute) candidate else File(tempDir, name)
            }
        }

        database = Room.databaseBuilder<LibrasDatabase>(
            context = fakeContext,
            name = dbFile.absolutePath
        )
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

        var seq = 0
        mediaStorage = AndroidLibrasMediaStorage(
            managedRootDirectory = File(tempDir, "libras_media"),
            idProvider = { "f${++seq}" }
        )

        catalogRepository = RoomLibrasCatalogRepository(
            categoryDao = database.categoryDao(),
            videoDao = database.videoDao(),
            mediaStorage = mediaStorage,
            clock = { 10_000L }
        )

        alphabetRepository = RoomLibrasAlphabetRepository(
            alphabetDao = database.alphabetDao(),
            mediaStorage = mediaStorage,
            clock = { 10_000L }
        )
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `inicializacao das 7 categorias medicas e das 26 letras A-Z e idempotente e independente`() =
        runTest {
            catalogRepository.ensureInitialized()
            catalogRepository.ensureInitialized()
            val categories = catalogRepository.observeCategories().first()
            assertEquals(7, categories.size)
            assertEquals(
                LibrasCategory.INITIAL_MEDICAL_CATEGORIES.map { it.first },
                categories.map { it.name }
            )

            alphabetRepository.ensureInitialized()
            alphabetRepository.setLetterImage(
                letter = "A",
                imageSource = pngSource("letra_a.png", "PNG_A")
            ).getOrThrow()

            // Simula reabertura do app / nova execucao do seeder sobre o mesmo banco SQLite:
            // NAO pode duplicar registros nem sobrescrever a imagem ja associada a letra 'A'.
            LibrasDatabaseSeeder.seedCategoriesIfNeeded(database.categoryDao())
            LibrasDatabaseSeeder.seedAlphabetIfNeeded(database.alphabetDao())

            val reopenedAlphabetRepo = RoomLibrasAlphabetRepository(
                alphabetDao = database.alphabetDao(),
                mediaStorage = mediaStorage,
                clock = { 20_000L }
            )
            reopenedAlphabetRepo.ensureInitialized()

            val letters = reopenedAlphabetRepo.observeAlphabetEntries().first()
            assertEquals(26, letters.size)
            assertEquals(LibrasAlphabetEntry.ALPHABET_LETTERS, letters.map { it.letter })

            val entryA = reopenedAlphabetRepo.getEntryByLetter("A")
            assertNotNull(entryA?.imagePath)
            assertNull(entryA?.videoPath)
        }

    @Test
    fun `CRUD completo de categorias videos e aliases com cascade delete e restricao de categoria em uso`() =
        runTest {
            val categories = catalogRepository.observeCategories().first()
            val sintomasId = categories.first { it.name == "Sintomas" }.id

            // Cria video com 3 expressoes em portugues
            val videoId = catalogRepository.createVideo(
                title = "Dor",
                description = "Sinal clínico de dor",
                categoryId = sintomasId,
                videoSource = mp4Source("dor.mp4", "MP4_DOR_V1"),
                thumbnailSource = pngSource("dor_thumb.png", "PNG_THUMB_V1"),
                aliases = listOf("Estou com dor.", "Está doendo", "Sinto dor")
            ).getOrThrow()

            val savedVideo = catalogRepository.getVideoById(videoId)
            assertNotNull(savedVideo)
            assertEquals("Dor", savedVideo?.title)
            assertEquals("Sintomas", savedVideo?.categoryName)
            assertEquals(3, savedVideo?.aliases?.size)
            assertFalse(File(savedVideo!!.videoPath).isAbsolute)
            assertTrue(mediaStorage.exists(savedVideo.videoPath))
            assertTrue(mediaStorage.exists(savedVideo.thumbnailPath!!))

            // Correspondencia deterministica funciona via repositorio
            val matched = catalogRepository.findMatchingVideo(listOf("está doendo!"))
            assertNotNull(matched)
            assertEquals(videoId, matched?.video?.id)
            assertNull(catalogRepository.findMatchingVideo(listOf("não estou com dor")))

            // Impede cadastrar outro video ativo com a mesma expressao normalizada
            val duplicateActiveVideo = catalogRepository.createVideo(
                title = "Dor Duplicada",
                description = null,
                categoryId = sintomasId,
                videoSource = mp4Source("dor_dup.mp4", "MP4_DUP"),
                aliases = listOf("ESTÁ DOENDO!!!")
            )
            assertTrue(duplicateActiveVideo.isFailure)

            // ForeignKey.RESTRICT impede excluir categoria que possui video vinculado
            assertTrue(catalogRepository.deleteCategory(sintomasId).isFailure)

            // Edicao de metadados e desativacao
            catalogRepository.updateVideoMetadata(
                videoId = videoId,
                title = "Dor intensa",
                description = "Atualizado",
                categoryId = sintomasId,
                isActive = false
            ).getOrThrow()
            assertNull(catalogRepository.findMatchingVideo(listOf("sinto dor")))

            // Exclusao do video remove aliases em cascata e apaga os arquivos gerenciados
            catalogRepository.deleteVideo(videoId).getOrThrow()
            assertNull(catalogRepository.getVideoById(videoId))
            assertTrue(database.videoDao().getAliasesForVideo(videoId).isEmpty())
            assertFalse(mediaStorage.exists(savedVideo.videoPath))
            assertFalse(mediaStorage.exists(savedVideo.thumbnailPath!!))
        }

    @Test
    fun `substituicao de arquivo de video e falha de midia preservam consistencia entre banco e disco`() =
        runTest {
            val sintomasId = catalogRepository.observeCategories().first().first().id
            val videoId = catalogRepository.createVideo(
                title = "Febre",
                description = null,
                categoryId = sintomasId,
                videoSource = mp4Source("febre_v1.mp4", "CONTEUDO_V1"),
                aliases = listOf("Estou com febre")
            ).getOrThrow()

            val originalPath = catalogRepository.getVideoById(videoId)!!.videoPath
            assertTrue(mediaStorage.exists(originalPath))

            // 1. Tentativa de substituicao com arquivo invalido/vazio: banco continua apontando para originalPath intacto
            val failedReplace = catalogRepository.replaceVideoFile(
                videoId = videoId,
                newVideoSource = mp4Source("corrompido.mp4", "")
            )
            assertTrue(failedReplace.isFailure)
            assertEquals(originalPath, catalogRepository.getVideoById(videoId)?.videoPath)
            assertTrue(mediaStorage.exists(originalPath))

            // 2. Substituicao valida: grava novo arquivo, atualiza banco e remove o arquivo antigo
            catalogRepository.replaceVideoFile(
                videoId = videoId,
                newVideoSource = mp4Source("febre_v2.mp4", "CONTEUDO_V2")
            ).getOrThrow()

            val updatedPath = catalogRepository.getVideoById(videoId)!!.videoPath
            assertTrue(updatedPath != originalPath)
            assertTrue(mediaStorage.exists(updatedPath))
            assertFalse(mediaStorage.exists(originalPath))
        }

    @Test
    fun `alfabeto gerencia imagem e video opcionais de forma independente sem afetar catalogo medico`() =
        runTest {
            // Letra estatica 'B' com imagem
            alphabetRepository.setLetterImage("B", pngSource("b_v1.png", "IMG_B1")).getOrThrow()
            val b1 = alphabetRepository.getEntryByLetter("B")!!
            assertNotNull(b1.imagePath)
            assertNull(b1.videoPath)
            assertTrue(mediaStorage.exists(b1.imagePath!!))

            // Substitui imagem de 'B'
            alphabetRepository.setLetterImage("B", pngSource("b_v2.png", "IMG_B2")).getOrThrow()
            val b2 = alphabetRepository.getEntryByLetter("B")!!
            assertFalse(mediaStorage.exists(b1.imagePath!!))
            assertTrue(mediaStorage.exists(b2.imagePath!!))

            // Letra dinamica 'J' apenas com video
            alphabetRepository.setLetterVideo("J", mp4Source("j.mp4", "MP4_J")).getOrThrow()
            val j = alphabetRepository.getEntryByLetter("J")!!
            assertNull(j.imagePath)
            assertNotNull(j.videoPath)
            assertTrue(mediaStorage.exists(j.videoPath!!))

            // Remove imagem de 'B'
            alphabetRepository.removeLetterImage("B").getOrThrow()
            val bRemoved = alphabetRepository.getEntryByLetter("B")!!
            assertNull(bRemoved.imagePath)
            assertFalse(mediaStorage.exists(b2.imagePath!!))

            // Catalogo medico permanece vazio de videos
            val catalogVideos = catalogRepository.observeVideos().first()
            assertTrue(catalogVideos.isEmpty())
        }

    private fun mp4Source(name: String, content: String): MediaImportSource =
        MediaImportSource(
            mimeType = "video/mp4",
            fileNameHint = name,
            openStream = { ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)) }
        )

    private fun pngSource(name: String, content: String): MediaImportSource =
        MediaImportSource(
            mimeType = "image/png",
            fileNameHint = name,
            openStream = { ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)) }
        )
}
