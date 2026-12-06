package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.LibrasVideoAlias

@Entity(
    tableName = "libras_video_aliases",
    foreignKeys = [
        ForeignKey(
            entity = LibrasVideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["video_id"]),
        Index(value = ["normalized_expression"]),
        Index(value = ["video_id", "normalized_expression"], unique = true)
    ]
)
data class LibrasVideoAliasEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "video_id")
    val videoId: Long,
    val expression: String,
    @ColumnInfo(name = "normalized_expression")
    val normalizedExpression: String
) {
    fun toDomain(): LibrasVideoAlias = LibrasVideoAlias(
        id = id,
        videoId = videoId,
        expression = expression,
        normalizedExpression = normalizedExpression
    )
}
