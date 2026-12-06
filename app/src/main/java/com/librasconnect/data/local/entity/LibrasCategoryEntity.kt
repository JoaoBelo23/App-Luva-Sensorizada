package com.librasconnect.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librasconnect.domain.model.LibrasCategory

@Entity(
    tableName = "libras_categories",
    indices = [
        Index(value = ["name"], unique = true)
    ]
)
data class LibrasCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String?,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int
) {
    fun toDomain(): LibrasCategory = LibrasCategory(
        id = id,
        name = name,
        description = description,
        displayOrder = displayOrder
    )
}
