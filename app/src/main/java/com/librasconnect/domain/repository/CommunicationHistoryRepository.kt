package com.librasconnect.domain.repository

import com.librasconnect.domain.model.CommunicationHistoryEntry
import kotlinx.coroutines.flow.Flow

interface CommunicationHistoryRepository {
    fun observeRecentEntries(): Flow<List<CommunicationHistoryEntry>>

    suspend fun recordInteraction(
        recognizedText: String,
        matchedSignId: Long?,
        matchedSignTitle: String?,
        videoRelativePath: String?,
        videoId: Long?
    ): Long

    suspend fun purgeExpired(): Int
    suspend fun deleteEntry(entryId: Long)
    suspend fun clearAll()
}
