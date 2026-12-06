package com.librasconnect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.librasconnect.data.local.entity.LibrasSignAliasEntity
import com.librasconnect.data.local.entity.LibrasSignEntity
import com.librasconnect.data.local.entity.LibrasSignWithRelations
import com.librasconnect.data.local.entity.LibrasVideoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibrasSignDao {

    @Transaction
    @Query("SELECT * FROM libras_signs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllWithRelations(): Flow<List<LibrasSignWithRelations>>

    @Transaction
    @Query("SELECT * FROM libras_signs WHERE category_id = :categoryId ORDER BY title COLLATE NOCASE ASC")
    fun observeByCategoryWithRelations(categoryId: Long): Flow<List<LibrasSignWithRelations>>

    @Transaction
    @Query("SELECT * FROM libras_signs WHERE is_active = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getActiveSignsWithRelations(): List<LibrasSignWithRelations>

    @Transaction
    @Query("SELECT * FROM libras_signs WHERE id = :signId LIMIT 1")
    suspend fun getSignWithRelationsById(signId: Long): LibrasSignWithRelations?

    @Query("SELECT * FROM libras_signs WHERE id = :signId LIMIT 1")
    suspend fun getSignEntityById(signId: Long): LibrasSignEntity?

    @Query("SELECT id FROM libras_signs WHERE normalized_title = :normalizedTitle AND id != :excludeSignId LIMIT 1")
    suspend fun findSignIdByNormalizedTitle(
        normalizedTitle: String,
        excludeSignId: Long = -1L
    ): Long?

    @Query(
        """
        SELECT sign_id FROM libras_sign_aliases
        WHERE normalized_expression = :normalizedExpression
          AND sign_id != :excludeSignId
        LIMIT 1
        """
    )
    suspend fun findSignIdByAliasNormalized(
        normalizedExpression: String,
        excludeSignId: Long = -1L
    ): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSign(sign: LibrasSignEntity): Long

    @Update
    suspend fun updateSign(sign: LibrasSignEntity): Int

    @Query("UPDATE libras_signs SET is_active = :isActive, updated_at = :updatedAt WHERE id = :signId")
    suspend fun updateSignActive(signId: Long, isActive: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM libras_signs WHERE id = :signId")
    suspend fun deleteSignById(signId: Long): Int

    // --- Aliases do sinal ---

    @Query("SELECT * FROM libras_sign_aliases WHERE sign_id = :signId ORDER BY expression COLLATE NOCASE ASC")
    suspend fun getAliasesForSign(signId: Long): List<LibrasSignAliasEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlias(alias: LibrasSignAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAliases(aliases: List<LibrasSignAliasEntity>): List<Long>

    @Query("DELETE FROM libras_sign_aliases WHERE sign_id = :signId")
    suspend fun deleteAliasesForSign(signId: Long)

    @Query("DELETE FROM libras_sign_aliases WHERE id = :aliasId")
    suspend fun deleteAliasById(aliasId: Long): Int

    // --- Gravacoes / variantes de video do sinal ---

    @Query("SELECT * FROM libras_videos WHERE sign_id = :signId ORDER BY is_primary DESC, display_order ASC, id ASC")
    suspend fun getVideosForSign(signId: Long): List<LibrasVideoEntity>

    @Query("SELECT * FROM libras_videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoEntityById(videoId: Long): LibrasVideoEntity?

    @Query("SELECT MAX(display_order) FROM libras_videos WHERE sign_id = :signId")
    suspend fun getMaxVideoDisplayOrder(signId: Long): Int?

    @Query("SELECT video_path FROM libras_videos")
    suspend fun getAllVideoPaths(): List<String>

    @Query("SELECT thumbnail_path FROM libras_videos WHERE thumbnail_path IS NOT NULL")
    suspend fun getAllThumbnailPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVideo(video: LibrasVideoEntity): Long

    @Update
    suspend fun updateVideo(video: LibrasVideoEntity): Int

    @Query("UPDATE libras_videos SET is_primary = 0, updated_at = :updatedAt WHERE sign_id = :signId")
    suspend fun clearPrimaryVideosForSign(signId: Long, updatedAt: Long)

    @Query("UPDATE libras_videos SET is_primary = 1, updated_at = :updatedAt WHERE id = :videoId AND sign_id = :signId")
    suspend fun markPrimaryVideo(signId: Long, videoId: Long, updatedAt: Long): Int

    @Query("UPDATE libras_videos SET is_active = :isActive, updated_at = :updatedAt WHERE id = :videoId")
    suspend fun updateVideoActive(videoId: Long, isActive: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM libras_videos WHERE id = :videoId")
    suspend fun deleteVideoById(videoId: Long): Int

    @Transaction
    suspend fun insertSignWithPrimaryVideoAndAliases(
        sign: LibrasSignEntity,
        primaryVideo: LibrasVideoEntity,
        aliases: List<LibrasSignAliasEntity>
    ): Long {
        val signId = insertSign(sign)
        insertVideo(primaryVideo.copy(signId = signId, isPrimary = true, displayOrder = 1))
        if (aliases.isNotEmpty()) {
            insertAliases(aliases.map { it.copy(signId = signId) })
        }
        return signId
    }

    @Transaction
    suspend fun insertVideoVariant(
        video: LibrasVideoEntity,
        makePrimary: Boolean,
        updatedAt: Long
    ): Long {
        if (makePrimary) {
            clearPrimaryVideosForSign(video.signId, updatedAt)
        }
        return insertVideo(video.copy(isPrimary = makePrimary))
    }

    @Transaction
    suspend fun setPrimaryVideoForSign(
        signId: Long,
        videoId: Long,
        updatedAt: Long
    ): Boolean {
        clearPrimaryVideosForSign(signId, updatedAt)
        val rows = markPrimaryVideo(signId, videoId, updatedAt)
        return rows > 0
    }

    @Transaction
    suspend fun replaceAliasesForSign(
        signId: Long,
        aliases: List<LibrasSignAliasEntity>
    ) {
        deleteAliasesForSign(signId)
        if (aliases.isNotEmpty()) {
            insertAliases(aliases.map { it.copy(signId = signId) })
        }
    }
}
