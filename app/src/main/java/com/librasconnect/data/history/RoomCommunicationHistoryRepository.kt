package com.librasconnect.data.history

import com.librasconnect.data.local.dao.CommunicationHistoryDao
import com.librasconnect.data.local.entity.CommunicationHistoryEntity
import com.librasconnect.domain.model.CommunicationHistoryEntry
import com.librasconnect.domain.repository.CommunicationHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Repositorio local do historico temporario de comunicacao da pessoa ouvinte.
 *
 * Privacidade e retencao:
 * - Expiracao automatica apos 24 horas baseada em timestamps persistidos no SQLite.
 * - Nao duplica arquivos MP4 (salva apenas o caminho relativo gerenciado).
 * - Nao armazena audio e nao emite logs do conteudo falado.
 */
class RoomCommunicationHistoryRepository(
    private val historyDao: CommunicationHistoryDao,
    private val clock: () -> Long = System::currentTimeMillis
) : CommunicationHistoryRepository {

    override fun observeRecentEntries(): Flow<List<CommunicationHistoryEntry>> =
        historyDao.observeAllNewestFirst()
            .onStart { purgeExpired() }
            .map { entities ->
                val now = clock()
                entities
                    .asSequence()
                    .filter { it.expiresAt > now }
                    .map { it.toDomain() }
                    .toList()
            }

    override suspend fun recordInteraction(
        recognizedText: String,
        matchedSignId: Long?,
        matchedSignTitle: String?,
        videoRelativePath: String?,
        videoId: Long?
    ): Long {
        val cleaned = recognizedText.trim()
        if (cleaned.isEmpty()) return -1L

        val now = clock()
        historyDao.deleteExpired(now)

        return historyDao.insert(
            CommunicationHistoryEntity(
                recognizedText = cleaned,
                matchedSignId = matchedSignId,
                matchedSignTitle = matchedSignTitle,
                videoRelativePath = videoRelativePath,
                videoId = videoId,
                createdAt = now,
                expiresAt = now + CommunicationHistoryEntry.RETENTION_MILLIS
            )
        )
    }

    override suspend fun purgeExpired(): Int =
        historyDao.deleteExpired(clock())

    override suspend fun deleteEntry(entryId: Long) {
        historyDao.deleteById(entryId)
    }

    override suspend fun clearAll() {
        historyDao.deleteAll()
    }
}
