package com.librasconnect.data.history

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.librasconnect.data.catalog.RoomLibrasCatalogRepository
import com.librasconnect.data.local.LibrasDatabase
import com.librasconnect.domain.model.CommunicationHistoryEntry
import com.librasconnect.domain.storage.MediaImportSource
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class CommunicationHistoryRepositoryTest {

    private lateinit var tempDir: File
    private lateinit var dbFile: File
    private lateinit var fakeContext: Context
    private var currentTimeMillis: Long = 1_000_000L

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("libras_history_test").toFile()
        dbFile = File(tempDir, "history_test.db")
        fakeContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String): File {
                val f = File(name)
                return if (f.isAbsolute) f else File(tempDir, name)
            }
        }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun openDatabase(): LibrasDatabase =
        Room.databaseBuilder<LibrasDatabase>(
            context = fakeContext,
            name = dbFile.absolutePath
        )
            .addMigrations(LibrasDatabase.MIGRATION_1_2, LibrasDatabase.MIGRATION_2_3)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    @Test
    fun `persiste registros apos reiniciar banco, referencia video sem duplicar arquivo e expira apos 24 horas`() =
        runTest {
            val mediaRoot = File(tempDir, "libras_media")
            val mediaStorage = AndroidLibrasMediaStorage(
                managedRootDirectory = mediaRoot,
                idProvider = { "vid1" }
            )

            // Sessao 1: cadastra um sinal e registra duas interacoes de voz
            val dbSession1 = openDatabase()
            val catalogRepo1 = RoomLibrasCatalogRepository(
                categoryDao = dbSession1.categoryDao(),
                signDao = dbSession1.signDao(),
                mediaStorage = mediaStorage,
                clock = { currentTimeMillis }
            )
            val historyRepo1 = RoomCommunicationHistoryRepository(
                historyDao = dbSession1.historyDao(),
                clock = { currentTimeMillis }
            )

            val categoryId = catalogRepo1.observeCategories().first().first().id
            val dorId = catalogRepo1.createSign(
                title = "Dor",
                description = null,
                categoryId = categoryId,
                primaryVideoSource = MediaImportSource("video/mp4", "dor.mp4") {
                    ByteArrayInputStream("MP4_DOR".toByteArray())
                },
                aliases = listOf("Estou com dor")
            ).getOrThrow()
            val dorVideo = catalogRepo1.getSignById(dorId)!!.videos.single()

            // Interacao em T0
            historyRepo1.recordInteraction(
                recognizedText = "Estou com dor",
                matchedSignId = dorId,
                matchedSignTitle = "Dor",
                videoRelativePath = dorVideo.videoPath,
                videoId = dorVideo.id
            )

            // Interacao em T0 + 2 horas (sem sinal correspondente)
            currentTimeMillis += 2L * 60L * 60L * 1_000L
            historyRepo1.recordInteraction(
                recognizedText = "Preciso falar com a recepção",
                matchedSignId = null,
                matchedSignTitle = null,
                videoRelativePath = null,
                videoId = null
            )

            // Garante que apenas 1 arquivo MP4 existe em disco (sem duplicacao pelo historico)
            val managedFiles = mediaRoot.walkTopDown().filter { it.isFile }.toList()
            assertEquals(1, managedFiles.size)

            dbSession1.close()

            // Sessao 2: simula reinicio do aplicativo 12h apos T0 (ambos ainda validos < 24h)
            currentTimeMillis = 1_000_000L + 12L * 60L * 60L * 1_000L
            val dbSession2 = openDatabase()
            val historyRepo2 = RoomCommunicationHistoryRepository(
                historyDao = dbSession2.historyDao(),
                clock = { currentTimeMillis }
            )

            val entriesAt12h = historyRepo2.observeRecentEntries().first()
            assertEquals(2, entriesAt12h.size)
            assertEquals("Preciso falar com a recepção", entriesAt12h[0].recognizedText)
            assertNull(entriesAt12h[0].videoRelativePath)
            assertEquals("Estou com dor", entriesAt12h[1].recognizedText)
            assertEquals(dorVideo.videoPath, entriesAt12h[1].videoRelativePath)

            // Sessao 3: avanca para T0 + 24h + 1ms -> primeiro registro expira automaticamente, segundo permanece
            currentTimeMillis = 1_000_000L + CommunicationHistoryEntry.RETENTION_MILLIS + 1L
            val purged = historyRepo2.purgeExpired()
            assertEquals(1, purged)

            val entriesAfter24h = historyRepo2.observeRecentEntries().first()
            assertEquals(1, entriesAfter24h.size)
            assertEquals("Preciso falar com a recepção", entriesAfter24h.single().recognizedText)

            dbSession2.close()
        }

    @Test
    fun `permite exclusao individual e limpeza completa do historico`() = runTest {
        val db = openDatabase()
        try {
            val repo = RoomCommunicationHistoryRepository(
                historyDao = db.historyDao(),
                clock = { currentTimeMillis }
            )

            val id1 = repo.recordInteraction("Primeira fala", null, null, null, null)
            currentTimeMillis += 1_000L
            repo.recordInteraction("Segunda fala", null, null, null, null)
            currentTimeMillis += 1_000L
            repo.recordInteraction("Terceira fala", null, null, null, null)

            assertEquals(3, repo.observeRecentEntries().first().size)

            repo.deleteEntry(id1)
            val remaining = repo.observeRecentEntries().first()
            assertEquals(2, remaining.size)
            assertTrue(remaining.none { it.id == id1 })

            repo.clearAll()
            assertTrue(repo.observeRecentEntries().first().isEmpty())
        } finally {
            db.close()
        }
    }
}
