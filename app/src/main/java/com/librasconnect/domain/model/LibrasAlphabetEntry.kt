package com.librasconnect.domain.model

data class LibrasAlphabetEntry(
    val id: Long,
    val letter: String,
    val imagePath: String?,
    val videoPath: String?,
    val description: String?,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long
) {
    val hasMedia: Boolean
        get() = !imagePath.isNullOrBlank() || !videoPath.isNullOrBlank()

    companion object {
        val ALPHABET_LETTERS: List<String> = ('A'..'Z').map { it.toString() }
    }
}
