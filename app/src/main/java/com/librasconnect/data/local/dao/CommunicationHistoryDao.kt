package com.librasconnect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.librasconnect.data.local.entity.CommunicationHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommunicationHistoryDao {

    @Query("SELECT * FROM communication_history ORDER BY created_at DESC, id DESC")
    fun observeAllNewestFirst(): Flow<List<CommunicationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: CommunicationHistoryEntity): Long

    @Query("DELETE FROM communication_history WHERE expires_at <= :nowMillis")
    suspend fun deleteExpired(nowMillis: Long): Int

    @Query("DELETE FROM communication_history WHERE id = :entryId")
    suspend fun deleteById(entryId: Long): Int

    @Query("DELETE FROM communication_history")
    suspend fun deleteAll(): Int
}
