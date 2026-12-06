package com.librasconnect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.librasconnect.data.local.entity.LibrasVideoAliasEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.data.local.entity.LibrasVideoWithRelations
import kotlinx.coroutines.flow.Flow

@Dao
interface LibrasVideoDao {

    @Transaction
    @Query("SELECT * FROM libras_videos ORDER BY title COLLATE NOCASE ASC")
    fun observeAllWithRelations(): Flow<List<LibrasVideoWithRelations>>

    @Transaction
    @Query("SELECT * FROM libras_videos WHERE category_id = :categoryId ORDER BY title COLLATE NOCASE ASC")
    fun observeByCategoryWithRelations(categoryId: Long): Flow<List<LibrasVideoWithRelations>>

    @Transaction
    @Query("SELECT * FROM libras_videos WHERE is_active = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getActiveVideosWithRelations(): List<LibrasVideoWithRelations>

    @Transaction
    @Query("SELECT * FROM libras_videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoWithRelationsById(videoId: Long): LibrasVideoWithRelations?

    @Query("SELECT * FROM libras_videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoEntityById(videoId: Long): LibrasVideoEntity?

    @Query("SELECT video_path FROM libras_videos")
    suspend fun getAllVideoPaths(): List<String>

    @Query("SELECT thumbnail_path FROM libras_videos WHERE thumbnail_path IS NOT NULL")
    suspend fun getAllThumbnailPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVideo(video: LibrasVideoEntity): Long

    @Update
    suspend fun updateVideo(video: LibrasVideoEntity): Int

    @Query("UPDATE libras_videos SET is_active = :isActive, updated_at = :updatedAt WHERE id = :videoId")
    suspend fun updateVideoActive(videoId: Long, isActive: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM libras_videos WHERE id = :videoId")
    suspend fun deleteVideoById(videoId: Long): Int

    @Query("SELECT * FROM libras_video_aliases WHERE video_id = :videoId ORDER BY expression COLLATE NOCASE ASC")
    suspend fun getAliasesForVideo(videoId: Long): List<LibrasVideoAliasEntity>

    @Query(
        """
        SELECT v.id FROM libras_video_aliases a
        INNER JOIN libras_videos v ON v.id = a.video_id
        WHERE a.normalized_expression = :normalizedExpression
          AND v.is_active = 1
          AND v.id != :excludeVideoId
        """
    )
    suspend fun findConflictingActiveVideoIds(
        normalizedExpression: String,
        excludeVideoId: Long = -1L
    ): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlias(alias: LibrasVideoAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAliases(aliases: List<LibrasVideoAliasEntity>): List<Long>

    @Query("DELETE FROM libras_video_aliases WHERE video_id = :videoId")
    suspend fun deleteAliasesForVideo(videoId: Long)

    @Query("DELETE FROM libras_video_aliases WHERE id = :aliasId")
    suspend fun deleteAliasById(aliasId: Long): Int

    @Transaction
    suspend fun insertVideoWithAliases(
        video: LibrasVideoEntity,
        aliases: List<LibrasVideoAliasEntity>
    ): Long {
        val newVideoId = insertVideo(video)
        if (aliases.isNotEmpty()) {
            val boundAliases = aliases.map { it.copy(videoId = newVideoId) }
            insertAliases(boundAliases)
        }
        return newVideoId
    }

    @Transaction
    suspend fun replaceAliasesForVideo(
        videoId: Long,
        aliases: List<LibrasVideoAliasEntity>
    ) {
        deleteAliasesForVideo(videoId)
        if (aliases.isNotEmpty()) {
            insertAliases(aliases.map { it.copy(videoId = videoId) })
        }
    }
}
