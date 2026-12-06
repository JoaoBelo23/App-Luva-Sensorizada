package com.librasconnect.domain.model

data class LibrasSignAlias(
    val id: Long,
    val signId: Long,
    val expression: String,
    val normalizedExpression: String
)
