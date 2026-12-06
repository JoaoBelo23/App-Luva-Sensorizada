package com.librasconnect.data.catalog

import com.librasconnect.data.local.LibrasDatabaseSeeder
import com.librasconnect.data.local.dao.LibrasCategoryDao
import com.librasconnect.data.local.dao.LibrasVideoDao
import com.librasconnect.data.local.entity.LibrasCategoryEntity
import com.librasconnect.data.local.entity.LibrasVideoAliasEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.catalog.ExpressionMatcher
import com.librasconnect.domain.catalog.ExpressionNormalizer
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RoomLibrasCatalogRepository(
    private val categoryDao: LibrasCategoryDao,
    private val videoDao: LibrasVideoDao,
    private val mediaStorage: LibrasMediaStorage,
    private val normalizer: ExpressionNormalizer = ExpressionNormalizer,
    private val clock: () -> Long = System::currentTimeMillis
) : LibrasCatalogRepository {

    private val initMutex = Mutex()
    private var initialized: Boolean = false

    private val matcher = ExpressionMatcher(
        normalizer = normalizer,
        isVideoFileAvailable = mediaStorage::exists
    )

    override fun observeCategories(): Flow<List<LibrasCategory>> =
        categoryDao.observeAll()
            .onStart { ensureInitialized() }
            .map { entities ->
                entities.map { it.toDomain() }
            }

    override fun observeVideos(
        categoryId: Long?,
        includeInactive: Boolean
    ): Flow<List<LibrasVideo>> {
        val baseFlow = if (categoryId != null) {
            videoDao.observeByCategoryWithRelations(categoryId)
        } else {
            videoDao.observeAllWithRelations()
        }

        return baseFlow
            .onStart { ensureInitialized() }
            .map { relations ->
                relations
                    .asSequence()
                    .filter { includeInactive || it.video.isActive }
                    .map { it.toDomain() }
                    .toList()
            }
    }

    override suspend fun ensureInitialized() {
        initMutex.withLock {
            if (!initialized) {
                LibrasDatabaseSeeder.seedCategoriesIfNeeded(categoryDao)
                initialized = true
            }
        }
    }

    override suspend fun createCategory(name: String, description: String?): Result<Long> =
        runCatching {
            ensureInitialized()
            val cleanedName = name.trim()
            require(cleanedName.isNotEmpty()) { "O nome da categoria não pode ser vazio." }
            require(categoryDao.getByNameIgnoreCase(cleanedName) == null) {
                "Já existe uma categoria com o nome \"$cleanedName\"."
            }
            val nextOrder = (categoryDao.getMaxDisplayOrder() ?: 0) + 1
            categoryDao.insert(
                LibrasCategoryEntity(
                    name = cleanedName,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    displayOrder = nextOrder
                )
            )
        }

    override suspend fun updateCategory(
        id: Long,
        name: String,
        description: String?
    ): Result<Unit> = runCatching {
        val existing = categoryDao.getById(id)
            ?: throw IllegalArgumentException("Categoria não encontrada (id=$id).")
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "O nome da categoria não pode ser vazio." }

        val duplicate = categoryDao.getByNameIgnoreCase(cleanedName)
        require(duplicate == null || duplicate.id == id) {
            "Já existe outra categoria com o nome \"$cleanedName\"."
        }

        categoryDao.update(
            existing.copy(
                name = cleanedName,
                description = description?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    override suspend fun deleteCategory(id: Long): Result<Unit> = runCatching {
        val deleted = categoryDao.deleteById(id)
        require(deleted > 0) { "Categoria não encontrada (id=$id)." }
    }

    override suspend fun getVideoById(videoId: Long): LibrasVideo? =
        videoDao.getVideoWithRelationsById(videoId)?.toDomain()

    override suspend fun createVideo(
        title: String,
        description: String?,
        categoryId: Long,
        videoSource: MediaImportSource,
        thumbnailSource: MediaImportSource?,
        aliases: List<String>
    ): Result<Long> = runCatching {
        ensureInitialized()
        val cleanedTitle = title.trim()
        require(cleanedTitle.isNotEmpty()) { "O título do vídeo não pode ser vazio." }
        require(categoryDao.getById(categoryId) != null) {
            "Categoria inválida para o vídeo (id=$categoryId)."
        }

        val preparedAliases = prepareAndValidateAliases(
            expressions = aliases,
            excludeVideoId = -1L,
            checkActiveConflicts = true
        )

        val importedVideoPath = mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = videoSource,
            nameHint = cleanedTitle
        ).getOrThrow()

        var importedThumbnailPath: String? = null
        try {
            if (thumbnailSource != null) {
                importedThumbnailPath = mediaStorage.importMedia(
                    category = MediaCategory.CATALOG_THUMBNAIL,
                    source = thumbnailSource,
                    nameHint = cleanedTitle
                ).getOrThrow()
            }

            val now = clock()
            val videoEntity = LibrasVideoEntity(
                title = cleanedTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                videoPath = importedVideoPath,
                thumbnailPath = importedThumbnailPath,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )

            videoDao.insertVideoWithAliases(videoEntity, preparedAliases)
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(importedVideoPath)
            importedThumbnailPath?.let { mediaStorage.deleteManagedFile(it) }
            throw error
        }
    }

    override suspend fun updateVideoMetadata(
        videoId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean
    ): Result<Unit> = runCatching {
        val existing = videoDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")
        val cleanedTitle = title.trim()
        require(cleanedTitle.isNotEmpty()) { "O título do vídeo não pode ser vazio." }
        require(categoryDao.getById(categoryId) != null) {
            "Categoria inválida (id=$categoryId)."
        }

        if (isActive && !existing.isActive) {
            val currentAliases = videoDao.getAliasesForVideo(videoId)
            currentAliases.forEach { alias ->
                val conflicts = videoDao.findConflictingActiveVideoIds(
                    normalizedExpression = alias.normalizedExpression,
                    excludeVideoId = videoId
                )
                require(conflicts.isEmpty()) {
                    "A expressão \"${alias.expression}\" já está ativa em outro vídeo."
                }
            }
        }

        videoDao.updateVideo(
            existing.copy(
                title = cleanedTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                isActive = isActive,
                updatedAt = clock()
            )
        )
    }

    override suspend fun replaceVideoFile(
        videoId: Long,
        newVideoSource: MediaImportSource,
        newThumbnailSource: MediaImportSource?
    ): Result<Unit> = runCatching {
        val existing = videoDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")

        val newVideoPath = mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = newVideoSource,
            nameHint = existing.title
        ).getOrThrow()

        var newThumbPath: String? = null
        try {
            if (newThumbnailSource != null) {
                newThumbPath = mediaStorage.importMedia(
                    category = MediaCategory.CATALOG_THUMBNAIL,
                    source = newThumbnailSource,
                    nameHint = existing.title
                ).getOrThrow()
            }

            val updatedEntity = existing.copy(
                videoPath = newVideoPath,
                thumbnailPath = newThumbPath ?: existing.thumbnailPath,
                updatedAt = clock()
            )
            val rows = videoDao.updateVideo(updatedEntity)
            check(rows > 0) { "Falha ao atualizar o vídeo no banco de dados." }
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(newVideoPath)
            newThumbPath?.let { mediaStorage.deleteManagedFile(it) }
            throw error
        }

        // Somente apos o commit no Room removemos os arquivos antigos gerenciados
        if (existing.videoPath != newVideoPath) {
            mediaStorage.deleteManagedFile(existing.videoPath)
        }
        if (newThumbPath != null && existing.thumbnailPath != null && existing.thumbnailPath != newThumbPath) {
            mediaStorage.deleteManagedFile(existing.thumbnailPath)
        }
    }

    override suspend fun setVideoActive(videoId: Long, isActive: Boolean): Result<Unit> =
        runCatching {
            val existing = videoDao.getVideoEntityById(videoId)
                ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")

            if (isActive && !existing.isActive) {
                val aliases = videoDao.getAliasesForVideo(videoId)
                aliases.forEach { alias ->
                    val conflicts = videoDao.findConflictingActiveVideoIds(
                        normalizedExpression = alias.normalizedExpression,
                        excludeVideoId = videoId
                    )
                    require(conflicts.isEmpty()) {
                        "A expressão \"${alias.expression}\" já está ativa em outro vídeo."
                    }
                }
            }

            videoDao.updateVideoActive(
                videoId = videoId,
                isActive = isActive,
                updatedAt = clock()
            )
        }

    override suspend fun replaceVideoAliases(
        videoId: Long,
        expressions: List<String>
    ): Result<Unit> = runCatching {
        val existing = videoDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")

        val preparedAliases = prepareAndValidateAliases(
            expressions = expressions,
            excludeVideoId = videoId,
            checkActiveConflicts = existing.isActive
        )

        videoDao.replaceAliasesForVideo(videoId, preparedAliases)
        videoDao.updateVideo(existing.copy(updatedAt = clock()))
    }

    override suspend fun addVideoAlias(videoId: Long, expression: String): Result<Long> =
        runCatching {
            val existing = videoDao.getVideoEntityById(videoId)
                ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")

            val cleaned = expression.trim()
            val normalized = normalizer.normalize(cleaned)
            require(normalized.isNotEmpty()) { "A expressão informada é inválida." }

            if (existing.isActive) {
                val conflicts = videoDao.findConflictingActiveVideoIds(
                    normalizedExpression = normalized,
                    excludeVideoId = videoId
                )
                require(conflicts.isEmpty()) {
                    "A expressão \"$cleaned\" já está associada a outro vídeo ativo."
                }
            }

            val insertedId = videoDao.insertAlias(
                LibrasVideoAliasEntity(
                    videoId = videoId,
                    expression = cleaned,
                    normalizedExpression = normalized
                )
            )
            require(insertedId != -1L) {
                "Essa expressão já está cadastrada para este vídeo."
            }
            insertedId
        }

    override suspend fun removeVideoAlias(aliasId: Long): Result<Unit> = runCatching {
        val removed = videoDao.deleteAliasById(aliasId)
        require(removed > 0) { "Expressão não encontrada (id=$aliasId)." }
    }

    override suspend fun deleteVideo(videoId: Long): Result<Unit> = runCatching {
        val existing = videoDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Vídeo não encontrado (id=$videoId).")

        val deletedRows = videoDao.deleteVideoById(videoId)
        check(deletedRows > 0) { "Não foi possível excluir o vídeo (id=$videoId)." }

        mediaStorage.deleteManagedFile(existing.videoPath)
        existing.thumbnailPath?.let { mediaStorage.deleteManagedFile(it) }
    }

    override suspend fun findMatchingVideo(spokenCandidates: List<String>): ExpressionMatchResult? {
        ensureInitialized()
        val activeVideos = videoDao.getActiveVideosWithRelations().map { it.toDomain() }
        return matcher.matchCandidates(spokenCandidates, activeVideos)
    }

    private suspend fun prepareAndValidateAliases(
        expressions: List<String>,
        excludeVideoId: Long,
        checkActiveConflicts: Boolean
    ): List<LibrasVideoAliasEntity> {
        val uniqueByNormalized = LinkedHashMap<String, LibrasVideoAliasEntity>()

        for (raw in expressions) {
            val cleaned = raw.trim()
            val normalized = normalizer.normalize(cleaned)
            if (normalized.isEmpty()) continue

            if (checkActiveConflicts) {
                val conflicts = videoDao.findConflictingActiveVideoIds(
                    normalizedExpression = normalized,
                    excludeVideoId = excludeVideoId
                )
                require(conflicts.isEmpty()) {
                    "A expressão \"$cleaned\" já está associada a outro vídeo ativo."
                }
            }

            uniqueByNormalized.putIfAbsent(
                normalized,
                LibrasVideoAliasEntity(
                    videoId = 0L,
                    expression = cleaned,
                    normalizedExpression = normalized
                )
            )
        }

        return uniqueByNormalized.values.toList()
    }
}
