package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.LibrasVideo

@Entity(
    tableName = "libras_videos",
    foreignKeys = [
        ForeignKey(
            entity = LibrasSignEntity::class,
            parentColumns = ["id"],
            childColumns = ["sign_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sign_id"]),
        Index(value = ["is_active"])
    ]
)
data class LibrasVideoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "sign_id")
    val signId: Long,
    @ColumnInfo(name = "variant_label")
    val variantLabel: String?,
    @ColumnInfo(name = "video_path")
    val videoPath: String,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String?,
    @ColumnInfo(name = "is_primary")
    val isPrimary: Boolean = true,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int = 1,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
) {
    fun toDomain(): LibrasVideo = LibrasVideo(
        id = id,
        signId = signId,
        variantLabel = variantLabel,
        videoPath = videoPath,
        thumbnailPath = thumbnailPath,
        isPrimary = isPrimary,
        displayOrder = displayOrder,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
