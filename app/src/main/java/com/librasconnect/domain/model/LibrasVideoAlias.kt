package com.librasconnect.domain.model

data class LibrasVideoAlias(
    val id: Long,
    val videoId: Long,
    val expression: String,
    val normalizedExpression: String
)
