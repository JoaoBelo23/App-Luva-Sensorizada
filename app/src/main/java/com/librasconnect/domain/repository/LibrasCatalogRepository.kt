package com.librasconnect.domain.repository

import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow

interface LibrasCatalogRepository {
    fun observeCategories(): Flow<List<LibrasCategory>>
    fun observeSigns(
        categoryId: Long? = null,
        includeInactive: Boolean = true
    ): Flow<List<LibrasSign>>

    suspend fun ensureInitialized()

    suspend fun createCategory(name: String, description: String? = null): Result<Long>
    suspend fun updateCategory(id: Long, name: String, description: String?): Result<Unit>
    suspend fun deleteCategory(id: Long): Result<Unit>

    suspend fun getSignById(signId: Long): LibrasSign?

    suspend fun createSign(
        title: String,
        description: String?,
        categoryId: Long,
        primaryVideoSource: MediaImportSource,
        thumbnailSource: MediaImportSource? = null,
        variantLabel: String? = null,
        aliases: List<String> = emptyList()
    ): Result<Long>

    suspend fun updateSignMetadata(
        signId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean
    ): Result<Unit>

    suspend fun setSignActive(signId: Long, isActive: Boolean): Result<Unit>
    suspend fun replaceSignAliases(signId: Long, expressions: List<String>): Result<Unit>
    suspend fun addSignAlias(signId: Long, expression: String): Result<Long>
    suspend fun removeSignAlias(aliasId: Long): Result<Unit>

    suspend fun addSignVideoVariant(
        signId: Long,
        videoSource: MediaImportSource,
        thumbnailSource: MediaImportSource? = null,
        variantLabel: String? = null,
        makePrimary: Boolean = false
    ): Result<Long>

    suspend fun replaceSignVideoFile(
        videoId: Long,
        newVideoSource: MediaImportSource,
        newThumbnailSource: MediaImportSource? = null,
        variantLabel: String? = null
    ): Result<Unit>

    suspend fun setPrimaryVideoVariant(signId: Long, videoId: Long): Result<Unit>
    suspend fun setVideoVariantActive(videoId: Long, isActive: Boolean): Result<Unit>
    suspend fun deleteVideoVariant(videoId: Long): Result<Unit>
    suspend fun deleteSign(signId: Long): Result<Unit>

    suspend fun findMatchingSign(spokenCandidates: List<String>): ExpressionMatchResult?
}
