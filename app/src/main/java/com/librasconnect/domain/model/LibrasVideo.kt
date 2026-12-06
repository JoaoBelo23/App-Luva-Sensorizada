package com.librasconnect.domain.model

data class LibrasVideo(
    val id: Long,
    val signId: Long,
    val variantLabel: String?,
    val videoPath: String,
    val thumbnailPath: String?,
    val isPrimary: Boolean,
    val displayOrder: Int,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
