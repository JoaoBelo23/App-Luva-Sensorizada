package com.librasconnect.data

import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BleGloveRepositoryTest {

    @Test
    fun `cada nova mensagem substitui integralmente a anterior sem concatenar`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            parser = GloveMessageParser(clock = { 1000L }),
            scope = repoScope
        )
        advanceUntilIdle()

        repository.connect()
        assertTrue(repository.connectionState.value is ConnectionState.Connected)

        simulatedClient.emitSimulatedMessage("A")
        advanceUntilIdle()
        assertEquals("A", repository.currentMessage.value?.text)

        simulatedClient.emitSimulatedMessage("B")
        advanceUntilIdle()
        assertEquals("B", repository.currentMessage.value?.text)

        simulatedClient.emitSimulatedMessage("CASA")
        advanceUntilIdle()
        assertEquals("CASA", repository.currentMessage.value?.text)

        repository.close()
    }
}
