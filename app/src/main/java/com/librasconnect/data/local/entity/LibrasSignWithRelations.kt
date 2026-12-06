package com.librasconnect.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation
import com.librasconnect.domain.model.LibrasSign

data class LibrasSignWithRelations(
    @Embedded
    val sign: LibrasSignEntity,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id"
    )
    val category: LibrasCategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "sign_id"
    )
    val aliases: List<LibrasSignAliasEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "sign_id"
    )
    val videos: List<LibrasVideoEntity>
) {
    fun toDomain(): LibrasSign = LibrasSign(
        id = sign.id,
        title = sign.title,
        normalizedTitle = sign.normalizedTitle,
        description = sign.description,
        categoryId = sign.categoryId,
        categoryName = category?.name,
        isActive = sign.isActive,
        aliases = aliases
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.expression })
            .map { it.toDomain() },
        videos = videos
            .sortedWith(
                compareByDescending<LibrasVideoEntity> { it.isPrimary }
                    .thenBy { it.displayOrder }
                    .thenBy { it.id }
            )
            .map { it.toDomain() },
        createdAt = sign.createdAt,
        updatedAt = sign.updatedAt
    )
}
