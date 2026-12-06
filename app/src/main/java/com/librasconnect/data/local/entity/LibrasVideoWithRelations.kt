package com.librasconnect.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation
import com.librasconnect.domain.model.LibrasVideo

data class LibrasVideoWithRelations(
    @Embedded
    val video: LibrasVideoEntity,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id"
    )
    val category: LibrasCategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "video_id"
    )
    val aliases: List<LibrasVideoAliasEntity>
) {
    fun toDomain(): LibrasVideo = LibrasVideo(
        id = video.id,
        title = video.title,
        description = video.description,
        categoryId = video.categoryId,
        categoryName = category?.name,
        videoPath = video.videoPath,
        thumbnailPath = video.thumbnailPath,
        isActive = video.isActive,
        aliases = aliases.map { it.toDomain() },
        createdAt = video.createdAt,
        updatedAt = video.updatedAt
    )
}
