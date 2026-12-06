package com.librasconnect.domain.model

data class LibrasVideo(
    val id: Long,
    val title: String,
    val description: String?,
    val categoryId: Long,
    val categoryName: String? = null,
    val videoPath: String,
    val thumbnailPath: String?,
    val isActive: Boolean,
    val aliases: List<LibrasVideoAlias> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long
)
