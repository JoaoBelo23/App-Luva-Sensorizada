package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.CommunicationHistoryEntry

@Entity(
    tableName = "communication_history",
    foreignKeys = [
        ForeignKey(
            entity = LibrasSignEntity::class,
            parentColumns = ["id"],
            childColumns = ["matched_sign_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["matched_sign_id"]),
        Index(value = ["expires_at"]),
        Index(value = ["created_at"])
    ]
)
data class CommunicationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "recognized_text")
    val recognizedText: String,
    @ColumnInfo(name = "matched_sign_id")
    val matchedSignId: Long?,
    @ColumnInfo(name = "matched_sign_title")
    val matchedSignTitle: String?,
    @ColumnInfo(name = "video_relative_path")
    val videoRelativePath: String?,
    @ColumnInfo(name = "video_id")
    val videoId: Long?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "expires_at")
    val expiresAt: Long
) {
    fun toDomain(): CommunicationHistoryEntry = CommunicationHistoryEntry(
        id = id,
        recognizedText = recognizedText,
        matchedSignId = matchedSignId,
        matchedSignTitle = matchedSignTitle,
        videoRelativePath = videoRelativePath,
        videoId = videoId,
        createdAt = createdAt,
        expiresAt = expiresAt
    )
}
