package com.librasconnect.platform.storage

import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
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
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

class AndroidLibrasMediaStorageTest {

    private lateinit var tempWorkspace: File
    private lateinit var managedRoot: File
    private lateinit var externalFile: File
    private lateinit var storage: AndroidLibrasMediaStorage

    @Before
    fun setUp() {
        tempWorkspace = Files.createTempDirectory("libras_storage_test").toFile()
        managedRoot = File(tempWorkspace, "libras_media")
        externalFile = File(tempWorkspace, "arquivo_externo_do_usuario.mp4").apply {
            writeBytes("CONTEUDO_EXTERNO".toByteArray())
        }
        var seq = 0
        storage = AndroidLibrasMediaStorage(
            managedRootDirectory = managedRoot,
            idProvider = { "id${++seq}" }
        )
    }

    @After
    fun tearDown() {
        tempWorkspace.deleteRecursively()
    }

    @Test
    fun `importa midia retornando caminho relativo POSIX e exclui com seguranca`() = runTest {
        val source = MediaImportSource(
            mimeType = "video/mp4",
            fileNameHint = "Dor de Cabeça.mp4",
            openStream = { ByteArrayInputStream("FAKE_MP4_DATA".toByteArray()) }
        )

        val imported = storage.importMedia(MediaCategory.CATALOG_VIDEO, source, "Dor").getOrThrow()

        assertFalse(File(imported).isAbsolute)
        assertFalse(imported.contains('\\'))
        assertTrue(imported.startsWith("catalog/videos/"))
        assertTrue(storage.exists(imported))
        assertNotNull(storage.resolveManagedFile(imported))

        val deleted = storage.deleteManagedFile(imported).getOrThrow()
        assertTrue(deleted)
        assertFalse(storage.exists(imported))
    }

    @Test
    fun `bloqueia exclusao e resolucao de caminhos absolutos ou fora do diretorio gerenciado`() = runTest {
        assertTrue(externalFile.exists())

        val traversalAttempt = "../arquivo_externo_do_usuario.mp4"
        assertNull(storage.resolveManagedFile(traversalAttempt))
        assertTrue(storage.deleteManagedFile(traversalAttempt).isFailure)
        assertTrue(externalFile.exists())

        val absoluteAttempt = externalFile.absolutePath
        assertNull(storage.resolveManagedFile(absoluteAttempt))
        assertTrue(storage.deleteManagedFile(absoluteAttempt).isFailure)
        assertTrue(externalFile.exists())
    }

    @Test
    fun `rejeita formatos invalidos arquivos vazios e falhas de IO sem deixar arquivos temporarios`() = runTest {
        // 1. Formato invalido
        val wrongMime = MediaImportSource(
            mimeType = "text/plain",
            fileNameHint = "notas.txt",
            openStream = { ByteArrayInputStream("abc".toByteArray()) }
        )
        assertTrue(storage.importMedia(MediaCategory.CATALOG_VIDEO, wrongMime, "Notas").isFailure)

        // 2. Arquivo vazio (0 bytes)
        val emptySource = MediaImportSource(
            mimeType = "video/mp4",
            fileNameHint = "vazio.mp4",
            openStream = { ByteArrayInputStream(ByteArray(0)) }
        )
        assertTrue(storage.importMedia(MediaCategory.CATALOG_VIDEO, emptySource, "Vazio").isFailure)

        // 3. Falha de IO no meio da leitura do stream
        val failingSource = MediaImportSource(
            mimeType = "image/png",
            fileNameHint = "letra_a.png",
            openStream = {
                object : InputStream() {
                    private var readBytes = 0
                    override fun read(): Int {
                        if (readBytes++ < 4) return 'X'.code
                        throw IOException("Falha simulada de leitura")
                    }
                }
            }
        )
        assertTrue(storage.importMedia(MediaCategory.ALPHABET_IMAGE, failingSource, "A").isFailure)

        // Nenhum arquivo parcial (.part) ou corrompido deve restar no diretorio gerenciado
        val remainingFiles = if (managedRoot.exists()) {
            managedRoot.walkTopDown().filter { it.isFile }.toList()
        } else {
            emptyList()
        }
        assertEquals(0, remainingFiles.size)
    }

    @Test
    fun `cleanupOrphanFiles remove apenas arquivos nao referenciados`() = runTest {
        val kept = storage.importMedia(
            MediaCategory.CATALOG_VIDEO,
            MediaImportSource("video/mp4", "a.mp4") { ByteArrayInputStream("MP4_1".toByteArray()) },
            "A"
        ).getOrThrow()

        val orphan = storage.importMedia(
            MediaCategory.ALPHABET_IMAGE,
            MediaImportSource("image/png", "b.png") { ByteArrayInputStream("PNG_2".toByteArray()) },
            "B"
        ).getOrThrow()

        val removedCount = storage.cleanupOrphanFiles(setOf(kept))
        assertEquals(1, removedCount)
        assertTrue(storage.exists(kept))
        assertFalse(storage.exists(orphan))
    }
}
