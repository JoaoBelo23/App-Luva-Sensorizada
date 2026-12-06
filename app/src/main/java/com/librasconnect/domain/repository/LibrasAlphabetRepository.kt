package com.librasconnect.domain.repository

import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow

/**
 * Contrato independente para o Alfabeto em Libras (A-Z), separado do catalogo medico.
 */
interface LibrasAlphabetRepository {
    fun observeAlphabetEntries(includeInactive: Boolean = true): Flow<List<LibrasAlphabetEntry>>
    suspend fun ensureInitialized()
    suspend fun getEntryByLetter(letter: String): LibrasAlphabetEntry?
    suspend fun updateEntryMetadata(
        letter: String,
        description: String?,
        isActive: Boolean
    ): Result<Unit>

    suspend fun setLetterImage(letter: String, imageSource: MediaImportSource): Result<Unit>
    suspend fun removeLetterImage(letter: String): Result<Unit>
    suspend fun setLetterVideo(letter: String, videoSource: MediaImportSource): Result<Unit>
    suspend fun removeLetterVideo(letter: String): Result<Unit>
}
