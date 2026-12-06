package com.librasconnect.domain.repository

import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow

interface LibrasCatalogRepository {
    fun observeCategories(): Flow<List<LibrasCategory>>
    fun observeVideos(
        categoryId: Long? = null,
        includeInactive: Boolean = true
    ): Flow<List<LibrasVideo>>

    suspend fun ensureInitialized()

    suspend fun createCategory(name: String, description: String? = null): Result<Long>
    suspend fun updateCategory(id: Long, name: String, description: String?): Result<Unit>
    suspend fun deleteCategory(id: Long): Result<Unit>

    suspend fun getVideoById(videoId: Long): LibrasVideo?
    suspend fun createVideo(
        title: String,
        description: String?,
        categoryId: Long,
        videoSource: MediaImportSource,
        thumbnailSource: MediaImportSource? = null,
        aliases: List<String> = emptyList()
    ): Result<Long>

    suspend fun updateVideoMetadata(
        videoId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean
    ): Result<Unit>

    suspend fun replaceVideoFile(
        videoId: Long,
        newVideoSource: MediaImportSource,
        newThumbnailSource: MediaImportSource? = null
    ): Result<Unit>

    suspend fun setVideoActive(videoId: Long, isActive: Boolean): Result<Unit>
    suspend fun replaceVideoAliases(videoId: Long, expressions: List<String>): Result<Unit>
    suspend fun addVideoAlias(videoId: Long, expression: String): Result<Long>
    suspend fun removeVideoAlias(aliasId: Long): Result<Unit>
    suspend fun deleteVideo(videoId: Long): Result<Unit>

    suspend fun findMatchingVideo(spokenCandidates: List<String>): ExpressionMatchResult?
}
