package com.librasconnect.domain.model

data class CommunicationHistoryEntry(
    val id: Long,
    val recognizedText: String,
    val matchedSignId: Long?,
    val matchedSignTitle: String?,
    val videoRelativePath: String?,
    val videoId: Long?,
    val createdAt: Long,
    val expiresAt: Long
) {
    val hasVideoReference: Boolean
        get() = !videoRelativePath.isNullOrBlank()

    companion object {
        const val RETENTION_MILLIS: Long = 24L * 60L * 60L * 1_000L
    }
}
