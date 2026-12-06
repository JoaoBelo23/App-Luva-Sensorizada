package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.LibrasAlphabetEntry

@Entity(
    tableName = "libras_alphabet_entries",
    indices = [
        Index(value = ["letter"], unique = true),
        Index(value = ["is_active"])
    ]
)
data class LibrasAlphabetEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val letter: String,
    @ColumnInfo(name = "image_path")
    val imagePath: String?,
    @ColumnInfo(name = "video_path")
    val videoPath: String?,
    val description: String?,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
) {
    fun toDomain(): LibrasAlphabetEntry = LibrasAlphabetEntry(
        id = id,
        letter = letter,
        imagePath = imagePath,
        videoPath = videoPath,
        description = description,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
