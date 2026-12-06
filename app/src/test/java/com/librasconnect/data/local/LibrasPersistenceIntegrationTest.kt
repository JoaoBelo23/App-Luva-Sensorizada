package com.librasconnect.data.local

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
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
    private lateinit var fakeContext: Context
    private lateinit var database: LibrasDatabase
    private lateinit var mediaStorage: AndroidLibrasMediaStorage
    private lateinit var catalogRepository: RoomLibrasCatalogRepository
    private lateinit var alphabetRepository: RoomLibrasAlphabetRepository

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("libras_room_test").toFile()
        val dbFile = File(tempDir, "test_libras.db")
        fakeContext = object : ContextWrapper(null) {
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
            .addMigrations(LibrasDatabase.MIGRATION_1_2, LibrasDatabase.MIGRATION_2_3)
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
            signDao = database.signDao(),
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
    fun `migracao Room v1 para v2 preserva categorias sinais multiplas gravacoes aliases e alfabeto`() =
        runTest {
            val legacyDbFile = File(tempDir, "legacy_v1.db")
            val driver = BundledSQLiteDriver()

            // 1. Constroi banco real no schema exato da v1 (Etapa 07) com dados populados
            driver.open(legacyDbFile.absolutePath).use { conn ->
                conn.execSQL("PRAGMA foreign_keys = ON")
                conn.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `libras_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT,
                        `display_order` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                conn.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_libras_categories_name` ON `libras_categories` (`name`)"
                )
                conn.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `libras_videos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `category_id` INTEGER NOT NULL,
                        `video_path` TEXT NOT NULL,
                        `thumbnail_path` TEXT,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        FOREIGN KEY(`category_id`) REFERENCES `libras_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                conn.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_libras_videos_category_id` ON `libras_videos` (`category_id`)"
                )
                conn.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_libras_videos_is_active` ON `libras_videos` (`is_active`)"
                )
                conn.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `libras_video_aliases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `video_id` INTEGER NOT NULL,
                        `expression` TEXT NOT NULL,
                        `normalized_expression` TEXT NOT NULL,
                        FOREIGN KEY(`video_id`) REFERENCES `libras_videos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                conn.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_libras_video_aliases_video_id` ON `libras_video_aliases` (`video_id`)"
                )
                conn.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_libras_video_aliases_normalized_expression` ON `libras_video_aliases` (`normalized_expression`)"
                )
                conn.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_libras_video_aliases_video_id_normalized_expression` ON `libras_video_aliases` (`video_id`, `normalized_expression`)"
                )
                conn.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `libras_alphabet_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `letter` TEXT NOT NULL,
                        `image_path` TEXT,
                        `video_path` TEXT,
                        `description` TEXT,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                conn.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_libras_alphabet_entries_letter` ON `libras_alphabet_entries` (`letter`)"
                )
                conn.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_libras_alphabet_entries_is_active` ON `libras_alphabet_entries` (`is_active`)"
                )

                // Dados legados v1
                conn.execSQL(
                    "INSERT INTO `libras_categories` (`id`, `name`, `description`, `display_order`) VALUES (1, 'Sintomas', 'Relatos clínicos', 1)"
                )
                conn.execSQL(
                    "INSERT INTO `libras_videos` (`id`, `title`, `description`, `category_id`, `video_path`, `thumbnail_path`, `is_active`, `created_at`, `updated_at`) VALUES (10, 'Dor', 'Sinal de dor', 1, 'catalog/videos/dor_v1.mp4', NULL, 1, 5000, 5000)"
                )
                conn.execSQL(
                    "INSERT INTO `libras_videos` (`id`, `title`, `description`, `category_id`, `video_path`, `thumbnail_path`, `is_active`, `created_at`, `updated_at`) VALUES (11, 'DOR', 'Segundo articulador', 1, 'catalog/videos/dor_v2.mp4', NULL, 1, 5100, 5100)"
                )
                conn.execSQL(
                    "INSERT INTO `libras_videos` (`id`, `title`, `description`, `category_id`, `video_path`, `thumbnail_path`, `is_active`, `created_at`, `updated_at`) VALUES (20, 'Febre', NULL, 1, 'catalog/videos/febre_v1.mp4', NULL, 1, 5200, 5200)"
                )
                conn.execSQL(
                    "INSERT INTO `libras_video_aliases` (`video_id`, `expression`, `normalized_expression`) VALUES (10, 'Estou com dor.', 'estou com dor')"
                )
                conn.execSQL(
                    "INSERT INTO `libras_video_aliases` (`video_id`, `expression`, `normalized_expression`) VALUES (11, 'Sinto dor', 'sinto dor')"
                )
                conn.execSQL(
                    "INSERT INTO `libras_video_aliases` (`video_id`, `expression`, `normalized_expression`) VALUES (20, 'Estou com febre', 'estou com febre')"
                )
                conn.execSQL(
                    "INSERT INTO `libras_alphabet_entries` (`letter`, `image_path`, `video_path`, `description`, `is_active`, `created_at`, `updated_at`) VALUES ('A', 'alphabet/images/a.png', NULL, 'Letra A', 1, 5000, 5000)"
                )
                conn.execSQL("PRAGMA user_version = 1")
            }

            // 2. Abre o banco v1 com Room v3 + MIGRATION_1_2 + MIGRATION_2_3 (dispara migracoes + validacao estrita de schema do Room)
            val migratedDb = Room.databaseBuilder<LibrasDatabase>(
                context = fakeContext,
                name = legacyDbFile.absolutePath
            )
                .addMigrations(LibrasDatabase.MIGRATION_1_2, LibrasDatabase.MIGRATION_2_3)
                .setDriver(driver)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()

            try {
                val migratedSigns = migratedDb.signDao().observeAllWithRelations().first()
                    .map { it.toDomain() }
                assertEquals(2, migratedSigns.size)

                val dor = migratedSigns.first { it.normalizedTitle == "dor" }
                assertEquals("Sintomas", dor.categoryName)
                assertEquals(2, dor.videos.size)
                assertEquals("catalog/videos/dor_v1.mp4", dor.videos[0].videoPath)
                assertTrue(dor.videos[0].isPrimary)
                assertEquals("catalog/videos/dor_v2.mp4", dor.videos[1].videoPath)
                assertFalse(dor.videos[1].isPrimary)
                assertEquals(
                    setOf("estou com dor", "sinto dor"),
                    dor.aliases.map { it.normalizedExpression }.toSet()
                )

                val febre = migratedSigns.first { it.normalizedTitle == "febre" }
                assertEquals(1, febre.videos.size)
                assertEquals("catalog/videos/febre_v1.mp4", febre.videos.first().videoPath)
                assertEquals(listOf("estou com febre"), febre.aliases.map { it.normalizedExpression })

                val migratedLetterA = migratedDb.alphabetDao().getByLetter("A")
                assertNotNull(migratedLetterA)
                assertEquals("alphabet/images/a.png", migratedLetterA?.imagePath)
            } finally {
                migratedDb.close()
            }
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

            // Simula reabertura do app / nova execucao do seeder sobre o mesmo banco SQLite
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
    fun `sinal suporta multiplas gravacoes de articuladores diferentes selecao deterministica e bloqueia ambiguidade entre sinais distintos`() =
        runTest {
            val categories = catalogRepository.observeCategories().first()
            val sintomasId = categories.first { it.name == "Sintomas" }.id

            // 1. Cria sinal "Dor" com primeira gravacao (Articulador 1) e 3 aliases
            val dorSignId = catalogRepository.createSign(
                title = "Dor",
                description = "Sinal clínico de dor",
                categoryId = sintomasId,
                primaryVideoSource = mp4Source("dor_art1.mp4", "MP4_DOR_ART1"),
                thumbnailSource = pngSource("dor_thumb.png", "PNG_THUMB_1"),
                variantLabel = "Articulador 1",
                aliases = listOf("Estou com dor.", "Está doendo", "Sinto dor")
            ).getOrThrow()

            // 2. Adiciona segunda gravacao valida do MESMO sinal (Articulador 2) sem conflito de aliases
            val art2VideoId = catalogRepository.addSignVideoVariant(
                signId = dorSignId,
                videoSource = mp4Source("dor_art2.mp4", "MP4_DOR_ART2"),
                variantLabel = "Articulador 2",
                makePrimary = false
            ).getOrThrow()

            val savedSign = catalogRepository.getSignById(dorSignId)!!
            assertEquals("Dor", savedSign.title)
            assertEquals("Sintomas", savedSign.categoryName)
            assertEquals(3, savedSign.aliases.size)
            assertEquals(2, savedSign.videos.size)
            assertTrue(savedSign.videos.all { !File(it.videoPath).isAbsolute })
            assertTrue(savedSign.videos.all { mediaStorage.exists(it.videoPath) })

            // 3. Selecao inicial deterministica retorna Articulador 1 como primaria e disponibiliza as 2 gravacoes
            val initialMatch = catalogRepository.findMatchingSign(listOf("está doendo!"))
            assertNotNull(initialMatch)
            assertEquals(dorSignId, initialMatch?.sign?.id)
            assertEquals("Articulador 1", initialMatch?.primaryVideo?.variantLabel)
            assertEquals(2, initialMatch?.availableVideos?.size)
            assertNull(catalogRepository.findMatchingSign(listOf("não estou com dor")))

            // 4. Troca deterministica da gravacao principal para Articulador 2
            catalogRepository.setPrimaryVideoVariant(dorSignId, art2VideoId).getOrThrow()
            val updatedMatch = catalogRepository.findMatchingSign(listOf("sinto dor"))
            assertEquals(art2VideoId, updatedMatch?.primaryVideo?.id)
            assertEquals("Articulador 2", updatedMatch?.primaryVideo?.variantLabel)

            // 5. Bloqueia expressao normalizada ou titulo duplicado em OUTRO sinal (zero ambiguidade)
            val conflictingAliasSign = catalogRepository.createSign(
                title = "Cefaleia",
                description = null,
                categoryId = sintomasId,
                primaryVideoSource = mp4Source("cefaleia.mp4", "MP4_CEFALEIA"),
                aliases = listOf("ESTÁ DOENDO!!!")
            )
            assertTrue(conflictingAliasSign.isFailure)

            val conflictingTitleSign = catalogRepository.createSign(
                title = "Estou com dor",
                description = null,
                categoryId = sintomasId,
                primaryVideoSource = mp4Source("outro.mp4", "MP4_OUTRO")
            )
            assertTrue(conflictingTitleSign.isFailure)

            // 6. ForeignKey.RESTRICT impede excluir categoria em uso
            assertTrue(catalogRepository.deleteCategory(sintomasId).isFailure)

            // 7. Remover uma variante (Articulador 2, atual primaria) promove automaticamente a variante restante
            val art2Path = savedSign.videos.first { it.id == art2VideoId }.videoPath
            val art1Path = savedSign.videos.first { it.id != art2VideoId }.videoPath
            catalogRepository.deleteVideoVariant(art2VideoId).getOrThrow()
            assertFalse(mediaStorage.exists(art2Path))
            assertTrue(mediaStorage.exists(art1Path))

            val afterVariantDelete = catalogRepository.getSignById(dorSignId)!!
            assertEquals(1, afterVariantDelete.videos.size)
            assertTrue(afterVariantDelete.videos.first().isPrimary)

            // Impede deixar um sinal sem nenhuma gravacao
            assertTrue(catalogRepository.deleteVideoVariant(afterVariantDelete.videos.first().id).isFailure)

            // 8. Desativar o sinal impede correspondencia
            catalogRepository.setSignActive(dorSignId, false).getOrThrow()
            assertNull(catalogRepository.findMatchingSign(listOf("sinto dor")))

            // 9. Excluir o sinal remove aliases e gravacoes em cascata e apaga arquivos gerenciados
            catalogRepository.deleteSign(dorSignId).getOrThrow()
            assertNull(catalogRepository.getSignById(dorSignId))
            assertTrue(database.signDao().getAliasesForSign(dorSignId).isEmpty())
            assertTrue(database.signDao().getVideosForSign(dorSignId).isEmpty())
            assertFalse(mediaStorage.exists(art1Path))
            assertFalse(mediaStorage.exists(savedSign.videos.first { it.thumbnailPath != null }.thumbnailPath!!))
        }

    @Test
    fun `substituicao de arquivo de gravacao e falha de midia preservam consistencia entre banco e disco`() =
        runTest {
            val sintomasId = catalogRepository.observeCategories().first().first().id
            val signId = catalogRepository.createSign(
                title = "Febre",
                description = null,
                categoryId = sintomasId,
                primaryVideoSource = mp4Source("febre_v1.mp4", "CONTEUDO_V1"),
                aliases = listOf("Estou com febre")
            ).getOrThrow()

            val video = catalogRepository.getSignById(signId)!!.videos.single()
            val originalPath = video.videoPath
            assertTrue(mediaStorage.exists(originalPath))

            // 1. Tentativa de substituicao com arquivo vazio: preserva arquivo e referencia originais
            val failedReplace = catalogRepository.replaceSignVideoFile(
                videoId = video.id,
                newVideoSource = mp4Source("corrompido.mp4", "")
            )
            assertTrue(failedReplace.isFailure)
            assertEquals(
                originalPath,
                catalogRepository.getSignById(signId)?.videos?.single()?.videoPath
            )
            assertTrue(mediaStorage.exists(originalPath))

            // 2. Substituicao valida: grava novo arquivo, atualiza banco e remove o arquivo antigo
            catalogRepository.replaceSignVideoFile(
                videoId = video.id,
                newVideoSource = mp4Source("febre_v2.mp4", "CONTEUDO_V2"),
                variantLabel = "Articulador Revisado"
            ).getOrThrow()

            val updatedVideo = catalogRepository.getSignById(signId)!!.videos.single()
            assertTrue(updatedVideo.videoPath != originalPath)
            assertEquals("Articulador Revisado", updatedVideo.variantLabel)
            assertTrue(mediaStorage.exists(updatedVideo.videoPath))
            assertFalse(mediaStorage.exists(originalPath))
        }

    @Test
    fun `alfabeto gerencia imagem e video opcionais de forma independente sem afetar catalogo medico`() =
        runTest {
            alphabetRepository.setLetterImage("B", pngSource("b_v1.png", "IMG_B1")).getOrThrow()
            val b1 = alphabetRepository.getEntryByLetter("B")!!
            assertNotNull(b1.imagePath)
            assertNull(b1.videoPath)
            assertTrue(mediaStorage.exists(b1.imagePath!!))

            alphabetRepository.setLetterImage("B", pngSource("b_v2.png", "IMG_B2")).getOrThrow()
            val b2 = alphabetRepository.getEntryByLetter("B")!!
            assertFalse(mediaStorage.exists(b1.imagePath!!))
            assertTrue(mediaStorage.exists(b2.imagePath!!))

            alphabetRepository.setLetterVideo("J", mp4Source("j.mp4", "MP4_J")).getOrThrow()
            val j = alphabetRepository.getEntryByLetter("J")!!
            assertNull(j.imagePath)
            assertNotNull(j.videoPath)
            assertTrue(mediaStorage.exists(j.videoPath!!))

            alphabetRepository.removeLetterImage("B").getOrThrow()
            val bRemoved = alphabetRepository.getEntryByLetter("B")!!
            assertNull(bRemoved.imagePath)
            assertFalse(mediaStorage.exists(b2.imagePath!!))

            val catalogSigns = catalogRepository.observeSigns().first()
            assertTrue(catalogSigns.isEmpty())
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
