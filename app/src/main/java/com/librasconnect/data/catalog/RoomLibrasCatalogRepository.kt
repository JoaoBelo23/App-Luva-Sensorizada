package com.librasconnect.data.catalog

import com.librasconnect.data.local.LibrasDatabaseSeeder
import com.librasconnect.data.local.dao.LibrasCategoryDao
import com.librasconnect.data.local.dao.LibrasSignDao
import com.librasconnect.data.local.entity.LibrasCategoryEntity
import com.librasconnect.data.local.entity.LibrasSignAliasEntity
import com.librasconnect.data.local.entity.LibrasSignEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.domain.catalog.ExpressionMatchResult
import com.librasconnect.domain.catalog.ExpressionMatcher
import com.librasconnect.domain.catalog.ExpressionNormalizer
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.repository.LibrasCatalogRepository
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.InputStream

class RoomLibrasCatalogRepository(
    private val categoryDao: LibrasCategoryDao,
    private val signDao: LibrasSignDao,
    private val mediaStorage: LibrasMediaStorage,
    private val normalizer: ExpressionNormalizer = ExpressionNormalizer,
    private val clock: () -> Long = System::currentTimeMillis,
    private val bundledAssetOpener: ((String) -> InputStream?)? = null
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
            .map { entities -> entities.map { it.toDomain() } }

    override fun observeSigns(
        categoryId: Long?,
        includeInactive: Boolean
    ): Flow<List<LibrasSign>> {
        val baseFlow = if (categoryId != null) {
            signDao.observeByCategoryWithRelations(categoryId)
        } else {
            signDao.observeAllWithRelations()
        }

        return baseFlow
            .onStart { ensureInitialized() }
            .map { relations ->
                relations
                    .asSequence()
                    .filter { includeInactive || it.sign.isActive }
                    .map { it.toDomain() }
                    .toList()
            }
    }

    override suspend fun ensureInitialized() {
        initMutex.withLock {
            if (!initialized) {
                LibrasDatabaseSeeder.seedCategoriesIfNeeded(categoryDao)
                if (bundledAssetOpener != null) {
                    DemoMedicalSignsCatalogSeeder.seedApprovedSignsIfNeeded(
                        categoryDao = categoryDao,
                        signDao = signDao,
                        mediaStorage = mediaStorage,
                        openAssetStream = bundledAssetOpener,
                        normalizer = normalizer,
                        clock = clock
                    )
                }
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

    override suspend fun getSignById(signId: Long): LibrasSign? =
        signDao.getSignWithRelationsById(signId)?.toDomain()

    override suspend fun createSign(
        title: String,
        description: String?,
        categoryId: Long,
        primaryVideoSource: MediaImportSource,
        thumbnailSource: MediaImportSource?,
        variantLabel: String?,
        aliases: List<String>
    ): Result<Long> = runCatching {
        ensureInitialized()
        val cleanedTitle = title.trim()
        val normalizedTitle = normalizer.normalize(cleanedTitle)
        require(normalizedTitle.isNotEmpty()) { "O título do sinal não pode ser vazio." }
        require(categoryDao.getById(categoryId) != null) {
            "Categoria inválida para o sinal (id=$categoryId)."
        }

        ensureNoExpressionConflictWithOtherSigns(
            normalized = normalizedTitle,
            excludeSignId = -1L,
            rawDisplay = cleanedTitle
        )

        val preparedAliases = prepareAndValidateAliases(
            expressions = aliases,
            excludeSignId = -1L
        )

        val importedVideoPath = mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = primaryVideoSource,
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
            val signEntity = LibrasSignEntity(
                title = cleanedTitle,
                normalizedTitle = normalizedTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
            val videoEntity = LibrasVideoEntity(
                signId = 0L,
                variantLabel = variantLabel?.trim()?.takeIf { it.isNotEmpty() },
                videoPath = importedVideoPath,
                thumbnailPath = importedThumbnailPath,
                isPrimary = true,
                displayOrder = 1,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )

            signDao.insertSignWithPrimaryVideoAndAliases(
                sign = signEntity,
                primaryVideo = videoEntity,
                aliases = preparedAliases
            )
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(importedVideoPath)
            importedThumbnailPath?.let { mediaStorage.deleteManagedFile(it) }
            throw error
        }
    }

    override suspend fun updateSignMetadata(
        signId: Long,
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean
    ): Result<Unit> = runCatching {
        val existing = signDao.getSignEntityById(signId)
            ?: throw IllegalArgumentException("Sinal não encontrado (id=$signId).")
        val cleanedTitle = title.trim()
        val normalizedTitle = normalizer.normalize(cleanedTitle)
        require(normalizedTitle.isNotEmpty()) { "O título do sinal não pode ser vazio." }
        require(categoryDao.getById(categoryId) != null) {
            "Categoria inválida (id=$categoryId)."
        }

        ensureNoExpressionConflictWithOtherSigns(
            normalized = normalizedTitle,
            excludeSignId = signId,
            rawDisplay = cleanedTitle
        )

        signDao.updateSign(
            existing.copy(
                title = cleanedTitle,
                normalizedTitle = normalizedTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                isActive = isActive,
                updatedAt = clock()
            )
        )
    }

    override suspend fun setSignActive(signId: Long, isActive: Boolean): Result<Unit> =
        runCatching {
            require(signDao.getSignEntityById(signId) != null) {
                "Sinal não encontrado (id=$signId)."
            }
            signDao.updateSignActive(
                signId = signId,
                isActive = isActive,
                updatedAt = clock()
            )
        }

    override suspend fun replaceSignAliases(
        signId: Long,
        expressions: List<String>
    ): Result<Unit> = runCatching {
        val existing = signDao.getSignEntityById(signId)
            ?: throw IllegalArgumentException("Sinal não encontrado (id=$signId).")

        val preparedAliases = prepareAndValidateAliases(
            expressions = expressions,
            excludeSignId = signId
        )

        signDao.replaceAliasesForSign(signId, preparedAliases)
        signDao.updateSign(existing.copy(updatedAt = clock()))
    }

    override suspend fun addSignAlias(signId: Long, expression: String): Result<Long> =
        runCatching {
            val existing = signDao.getSignEntityById(signId)
                ?: throw IllegalArgumentException("Sinal não encontrado (id=$signId).")

            val cleaned = expression.trim()
            val normalized = normalizer.normalize(cleaned)
            require(normalized.isNotEmpty()) { "A expressão informada é inválida." }

            ensureNoExpressionConflictWithOtherSigns(
                normalized = normalized,
                excludeSignId = signId,
                rawDisplay = cleaned
            )

            val currentAliases = signDao.getAliasesForSign(signId)
            require(currentAliases.none { it.normalizedExpression == normalized }) {
                "Essa expressão já está cadastrada para este sinal."
            }

            val insertedId = signDao.insertAlias(
                LibrasSignAliasEntity(
                    signId = signId,
                    expression = cleaned,
                    normalizedExpression = normalized
                )
            )
            signDao.updateSign(existing.copy(updatedAt = clock()))
            insertedId
        }

    override suspend fun removeSignAlias(aliasId: Long): Result<Unit> = runCatching {
        val removed = signDao.deleteAliasById(aliasId)
        require(removed > 0) { "Expressão não encontrada (id=$aliasId)." }
    }

    override suspend fun addSignVideoVariant(
        signId: Long,
        videoSource: MediaImportSource,
        thumbnailSource: MediaImportSource?,
        variantLabel: String?,
        makePrimary: Boolean
    ): Result<Long> = runCatching {
        val existingSign = signDao.getSignEntityById(signId)
            ?: throw IllegalArgumentException("Sinal não encontrado (id=$signId).")

        val existingVideos = signDao.getVideosForSign(signId)
        val shouldBePrimary = makePrimary || existingVideos.none { it.isPrimary && it.isActive }
        val nextOrder = (signDao.getMaxVideoDisplayOrder(signId) ?: 0) + 1

        val importedVideoPath = mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = videoSource,
            nameHint = existingSign.title
        ).getOrThrow()

        var importedThumbPath: String? = null
        try {
            if (thumbnailSource != null) {
                importedThumbPath = mediaStorage.importMedia(
                    category = MediaCategory.CATALOG_THUMBNAIL,
                    source = thumbnailSource,
                    nameHint = existingSign.title
                ).getOrThrow()
            }

            val now = clock()
            val newVideo = LibrasVideoEntity(
                signId = signId,
                variantLabel = variantLabel?.trim()?.takeIf { it.isNotEmpty() },
                videoPath = importedVideoPath,
                thumbnailPath = importedThumbPath,
                isPrimary = shouldBePrimary,
                displayOrder = nextOrder,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )

            val newVideoId = signDao.insertVideoVariant(
                video = newVideo,
                makePrimary = shouldBePrimary,
                updatedAt = now
            )
            signDao.updateSign(existingSign.copy(updatedAt = now))
            newVideoId
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(importedVideoPath)
            importedThumbPath?.let { mediaStorage.deleteManagedFile(it) }
            throw error
        }
    }

    override suspend fun replaceSignVideoFile(
        videoId: Long,
        newVideoSource: MediaImportSource,
        newThumbnailSource: MediaImportSource?,
        variantLabel: String?
    ): Result<Unit> = runCatching {
        val existingVideo = signDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Gravação não encontrada (id=$videoId).")
        val parentSign = signDao.getSignEntityById(existingVideo.signId)
            ?: throw IllegalArgumentException("Sinal associado não encontrado.")

        val newVideoPath = mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = newVideoSource,
            nameHint = parentSign.title
        ).getOrThrow()

        var newThumbPath: String? = null
        try {
            if (newThumbnailSource != null) {
                newThumbPath = mediaStorage.importMedia(
                    category = MediaCategory.CATALOG_THUMBNAIL,
                    source = newThumbnailSource,
                    nameHint = parentSign.title
                ).getOrThrow()
            }

            val now = clock()
            val updatedEntity = existingVideo.copy(
                variantLabel = variantLabel?.trim()?.takeIf { it.isNotEmpty() } ?: existingVideo.variantLabel,
                videoPath = newVideoPath,
                thumbnailPath = newThumbPath ?: existingVideo.thumbnailPath,
                updatedAt = now
            )
            val rows = signDao.updateVideo(updatedEntity)
            check(rows > 0) { "Falha ao atualizar a gravação no banco de dados." }
            signDao.updateSign(parentSign.copy(updatedAt = now))
        } catch (error: Throwable) {
            mediaStorage.deleteManagedFile(newVideoPath)
            newThumbPath?.let { mediaStorage.deleteManagedFile(it) }
            throw error
        }

        if (existingVideo.videoPath != newVideoPath) {
            mediaStorage.deleteManagedFile(existingVideo.videoPath)
        }
        if (newThumbPath != null &&
            existingVideo.thumbnailPath != null &&
            existingVideo.thumbnailPath != newThumbPath
        ) {
            mediaStorage.deleteManagedFile(existingVideo.thumbnailPath)
        }
    }

    override suspend fun setPrimaryVideoVariant(signId: Long, videoId: Long): Result<Unit> =
        runCatching {
            val target = signDao.getVideoEntityById(videoId)
                ?: throw IllegalArgumentException("Gravação não encontrada (id=$videoId).")
            require(target.signId == signId) {
                "A gravação informada não pertence ao sinal selecionado."
            }
            val now = clock()
            val updated = signDao.setPrimaryVideoForSign(signId, videoId, now)
            check(updated) { "Não foi possível definir a gravação principal." }
        }

    override suspend fun setVideoVariantActive(videoId: Long, isActive: Boolean): Result<Unit> =
        runCatching {
            require(signDao.getVideoEntityById(videoId) != null) {
                "Gravação não encontrada (id=$videoId)."
            }
            signDao.updateVideoActive(
                videoId = videoId,
                isActive = isActive,
                updatedAt = clock()
            )
        }

    override suspend fun deleteVideoVariant(videoId: Long): Result<Unit> = runCatching {
        val existingVideo = signDao.getVideoEntityById(videoId)
            ?: throw IllegalArgumentException("Gravação não encontrada (id=$videoId).")
        val allVideosForSign = signDao.getVideosForSign(existingVideo.signId)
        require(allVideosForSign.size > 1) {
            "Um sinal precisa manter ao menos uma gravação. Para apagar tudo, remova o sinal."
        }

        val deleted = signDao.deleteVideoById(videoId)
        check(deleted > 0) { "Não foi possível remover a gravação (id=$videoId)." }

        if (existingVideo.isPrimary) {
            val remaining = signDao.getVideosForSign(existingVideo.signId)
                .sortedWith(
                    compareByDescending<LibrasVideoEntity> { it.isActive }
                        .thenBy { it.displayOrder }
                        .thenBy { it.id }
                )
            remaining.firstOrNull()?.let { nextPrimary ->
                signDao.setPrimaryVideoForSign(
                    signId = existingVideo.signId,
                    videoId = nextPrimary.id,
                    updatedAt = clock()
                )
            }
        }

        mediaStorage.deleteManagedFile(existingVideo.videoPath)
        existingVideo.thumbnailPath?.let { mediaStorage.deleteManagedFile(it) }
    }

    override suspend fun deleteSign(signId: Long): Result<Unit> = runCatching {
        require(signDao.getSignEntityById(signId) != null) {
            "Sinal não encontrado (id=$signId)."
        }
        val videosToClean = signDao.getVideosForSign(signId)

        val deletedRows = signDao.deleteSignById(signId)
        check(deletedRows > 0) { "Não foi possível excluir o sinal (id=$signId)." }

        for (video in videosToClean) {
            mediaStorage.deleteManagedFile(video.videoPath)
            video.thumbnailPath?.let { mediaStorage.deleteManagedFile(it) }
        }
    }

    override suspend fun findMatchingSign(spokenCandidates: List<String>): ExpressionMatchResult? {
        ensureInitialized()
        val activeSigns = signDao.getActiveSignsWithRelations().map { it.toDomain() }
        return matcher.matchCandidates(spokenCandidates, activeSigns)
    }

    private suspend fun ensureNoExpressionConflictWithOtherSigns(
        normalized: String,
        excludeSignId: Long,
        rawDisplay: String
    ) {
        val conflictingTitleSignId = signDao.findSignIdByNormalizedTitle(
            normalizedTitle = normalized,
            excludeSignId = excludeSignId
        )
        require(conflictingTitleSignId == null) {
            "A expressão \"$rawDisplay\" já pertence ao título de outro sinal cadastrado."
        }

        val conflictingAliasSignId = signDao.findSignIdByAliasNormalized(
            normalizedExpression = normalized,
            excludeSignId = excludeSignId
        )
        require(conflictingAliasSignId == null) {
            "A expressão \"$rawDisplay\" já está associada a outro sinal cadastrado."
        }
    }

    private suspend fun prepareAndValidateAliases(
        expressions: List<String>,
        excludeSignId: Long
    ): List<LibrasSignAliasEntity> {
        val uniqueByNormalized = LinkedHashMap<String, LibrasSignAliasEntity>()

        for (raw in expressions) {
            val cleaned = raw.trim()
            val normalized = normalizer.normalize(cleaned)
            if (normalized.isEmpty()) continue

            ensureNoExpressionConflictWithOtherSigns(
                normalized = normalized,
                excludeSignId = excludeSignId,
                rawDisplay = cleaned
            )

            uniqueByNormalized.putIfAbsent(
                normalized,
                LibrasSignAliasEntity(
                    signId = 0L,
                    expression = cleaned,
                    normalizedExpression = normalized
                )
            )
        }

        return uniqueByNormalized.values.toList()
    }
}
