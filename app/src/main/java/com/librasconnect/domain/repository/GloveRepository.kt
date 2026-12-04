package com.librasconnect.domain.repository

import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.model.GloveMessage
import kotlinx.coroutines.flow.StateFlow

interface GloveRepository {
    val connectionState: StateFlow<ConnectionState>
    val currentMessage: StateFlow<GloveMessage?>

    suspend fun connect()
    suspend fun disconnect()
    fun close()
}
