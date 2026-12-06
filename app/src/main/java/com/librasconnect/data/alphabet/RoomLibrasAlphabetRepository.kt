package com.librasconnect.data.alphabet

import com.librasconnect.data.local.LibrasDatabaseSeeder
import com.librasconnect.data.local.dao.LibrasAlphabetDao
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.repository.LibrasAlphabetRepository
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class RoomLibrasAlphabetRepository(
    private val alphabetDao: LibrasAlphabetDao,
    private val mediaStorage: LibrasMediaStorage,
    private val clock: () -> Long = System::currentTimeMillis
) : LibrasAlphabetRepository {

    private val initMutex = Mutex()
    private var initialized: Boolean = false

    override fun observeAlphabetEntries(includeInactive: Boolean): Flow<List<LibrasAlphabetEntry>> {
        val flow = if (includeInactive) {
            alphabetDao.observeAll()
        } else {
            alphabetDao.observeActive()
        }
        return flow
            .onStart { ensureInitialized() }
            .map { list -> list.map { it.toDomain() } }
    }

    override suspend fun ensureInitialized() {
        initMutex.withLock {
            if (!initialized) {
                LibrasDatabaseSeeder.seedAlphabetIfNeeded(alphabetDao, clock)
                initialized = true
            }
        }
    }

    override suspend fun getEntryByLetter(letter: String): LibrasAlphabetEntry? {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        return alphabetDao.getByLetter(normalizedLetter)?.toDomain()
    }

    override suspend fun updateEntryMetadata(
        letter: String,
        description: String?,
        isActive: Boolean
    ): Result<Unit> = runCatching {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        val existing = alphabetDao.getByLetter(normalizedLetter)
            ?: throw IllegalArgumentException("Letra não encontrada: $normalizedLetter")

        alphabetDao.update(
            existing.copy(
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                isActive = isActive,
                updatedAt = clock()
            )
        )
    }

    override suspend fun setLetterImage(
        letter: String,
        imageSource: MediaImportSource
    ): Result<Unit> = runCatching {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        val existing = alphabetDao.getByLetter(normalizedLetter)
            ?: throw IllegalArgumentException("Letra não encontrada: $normalizedLetter")

        val newImagePath = mediaStorage.importMedia(
            category = MediaCategory.ALPHABET_IMAGE,
            source = imageSource,
            nameHint = "letter_$normalizedLetter"
        ).getOrThrow()

        try {
            val updated = alphabetDao.update(
                existing.copy(
                    imagePath = newImagePath,
                    updatedAt = clock()
                )
            )
            check(updated > 0) { "Falha ao atualizar imagem da letra $normalizedLetter." }
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(newImagePath)
            throw error
        }

        if (existing.imagePath != null && existing.imagePath != newImagePath) {
            mediaStorage.deleteManagedFile(existing.imagePath)
        }
    }

    override suspend fun removeLetterImage(letter: String): Result<Unit> = runCatching {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        val existing = alphabetDao.getByLetter(normalizedLetter)
            ?: throw IllegalArgumentException("Letra não encontrada: $normalizedLetter")

        val oldPath = existing.imagePath ?: return@runCatching
        alphabetDao.update(
            existing.copy(
                imagePath = null,
                updatedAt = clock()
            )
        )
        mediaStorage.deleteManagedFile(oldPath)
    }

    override suspend fun setLetterVideo(
        letter: String,
        videoSource: MediaImportSource
    ): Result<Unit> = runCatching {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        val existing = alphabetDao.getByLetter(normalizedLetter)
            ?: throw IllegalArgumentException("Letra não encontrada: $normalizedLetter")

        val newVideoPath = mediaStorage.importMedia(
            category = MediaCategory.ALPHABET_VIDEO,
            source = videoSource,
            nameHint = "letter_$normalizedLetter"
        ).getOrThrow()

        try {
            val updated = alphabetDao.update(
                existing.copy(
                    videoPath = newVideoPath,
                    updatedAt = clock()
                )
            )
            check(updated > 0) { "Falha ao atualizar vídeo da letra $normalizedLetter." }
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(newVideoPath)
            throw error
        }

        if (existing.videoPath != null && existing.videoPath != newVideoPath) {
            mediaStorage.deleteManagedFile(existing.videoPath)
        }
    }

    override suspend fun removeLetterVideo(letter: String): Result<Unit> = runCatching {
        ensureInitialized()
        val normalizedLetter = normalizeLetter(letter)
        val existing = alphabetDao.getByLetter(normalizedLetter)
            ?: throw IllegalArgumentException("Letra não encontrada: $normalizedLetter")

        val oldPath = existing.videoPath ?: return@runCatching
        alphabetDao.update(
            existing.copy(
                videoPath = null,
                updatedAt = clock()
            )
        )
        mediaStorage.deleteManagedFile(oldPath)
    }

    private fun normalizeLetter(raw: String): String {
        val cleaned = raw.trim().uppercase(Locale.ROOT)
        require(cleaned in LibrasAlphabetEntry.ALPHABET_LETTERS) {
            "Letra inválida: \"$raw\". Informe uma letra de A a Z."
        }
        return cleaned
    }
}
