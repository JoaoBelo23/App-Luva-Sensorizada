package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.LibrasSignAlias

@Entity(
    tableName = "libras_sign_aliases",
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
        Index(value = ["normalized_expression"], unique = true)
    ]
)
data class LibrasSignAliasEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "sign_id")
    val signId: Long,
    val expression: String,
    @ColumnInfo(name = "normalized_expression")
    val normalizedExpression: String
) {
    fun toDomain(): LibrasSignAlias = LibrasSignAlias(
        id = id,
        signId = signId,
        expression = expression,
        normalizedExpression = normalizedExpression
    )
}
