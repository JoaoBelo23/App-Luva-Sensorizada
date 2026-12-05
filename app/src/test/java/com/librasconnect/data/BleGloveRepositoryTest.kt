package com.librasconnect.data

import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.bluetooth.Utf8BleDataDecoder
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BleGloveRepositoryTest {

    @Test
    fun `descoberta, conexao manual, selecao de caracteristica e substituicao integral de mensagens`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val repoScope = TestScope(dispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L, clock = { 1000L })
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                dataDecoder = Utf8BleDataDecoder(parser = GloveMessageParser(clock = { 1000L })),
                scope = repoScope
            )
            advanceUntilIdle()

            repository.startScan()
            advanceUntilIdle()
            assertEquals(ConnectionState.Scanning, repository.connectionState.value)
            assertEquals(1, repository.discoveredDevices.value.size)

            val device = repository.discoveredDevices.value.first()
            repository.connect(device.address)
            advanceUntilIdle()
            assertTrue(repository.connectionState.value is ConnectionState.Connected)
            assertEquals(1, repository.discoveredCharacteristics.value.size)
            assertNull(repository.selectedCharacteristic.value)

            val characteristic = repository.discoveredCharacteristics.value.first()
            repository.selectCharacteristic(characteristic.serviceUuid, characteristic.characteristicUuid)
            advanceUntilIdle()
            assertEquals(characteristic, repository.selectedCharacteristic.value)

            simulatedClient.emitSimulatedMessage("A")
            advanceUntilIdle()
            assertEquals("A", repository.currentMessage.value?.text)
            assertNotNull(repository.lastRawPacket.value)
            assertEquals("41", repository.lastRawPacket.value?.toHexString())

            simulatedClient.emitSimulatedMessage("B")
            advanceUntilIdle()
            assertEquals("B", repository.currentMessage.value?.text)

            simulatedClient.emitSimulatedMessage("CASA")
            advanceUntilIdle()
            assertEquals("CASA", repository.currentMessage.value?.text)

            repository.close()
        }

    @Test
    fun `limpa ultimo pacote bruto ao desconectar e ao iniciar nova conexao`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L, clock = { 1500L })
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            dataDecoder = Utf8BleDataDecoder(parser = GloveMessageParser(clock = { 1500L })),
            scope = repoScope
        )
        advanceUntilIdle()

        repository.connect("AA:BB:CC:DD:EE:01")
        advanceUntilIdle()

        simulatedClient.emitSimulatedMessage("A")
        advanceUntilIdle()
        assertNotNull(repository.lastRawPacket.value)

        repository.disconnect()
        advanceUntilIdle()
        assertNull(repository.lastRawPacket.value)

        repository.connect("AA:BB:CC:DD:EE:01")
        advanceUntilIdle()
        assertNull(repository.lastRawPacket.value)

        simulatedClient.emitSimulatedMessage("B")
        advanceUntilIdle()
        assertNotNull(repository.lastRawPacket.value)

        // Reconectar diretamente tambem limpa o pacote bruto anterior
        repository.connect("AA:BB:CC:DD:EE:02")
        advanceUntilIdle()
        assertNull(repository.lastRawPacket.value)

        repository.close()
    }

    @Test
    fun `modo delimitado remonta pacotes fragmentados e substitui a mensagem anterior`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L, clock = { 2000L })
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            dataDecoder = Utf8BleDataDecoder(
                parser = GloveMessageParser(clock = { 2000L }),
                initialMode = BleFramingMode.NEWLINE_DELIMITED_UTF8
            ),
            scope = repoScope
        )
        advanceUntilIdle()

        repository.connect("AA:BB:CC:DD:EE:01")
        advanceUntilIdle()

        simulatedClient.emitSimulatedMessage("CASA\n")
        advanceUntilIdle()
        assertEquals("CASA", repository.currentMessage.value?.text)

        simulatedClient.emitSimulatedMessage("OLÁ, ")
        advanceUntilIdle()
        assertEquals("CASA", repository.currentMessage.value?.text)

        simulatedClient.emitSimulatedMessage("MUNDO\n")
        advanceUntilIdle()
        assertEquals("OLÁ, MUNDO", repository.currentMessage.value?.text)

        repository.close()
    }

    @Test
    fun `selecionar caracteristica inexistente preserva estado Connected e define characteristicError`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val repoScope = TestScope(dispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                scope = repoScope
            )
            advanceUntilIdle()

            repository.connect("AA:BB:CC:DD:EE:01")
            advanceUntilIdle()
            assertTrue(repository.connectionState.value is ConnectionState.Connected)

            repository.selectCharacteristic(
                "00000000-0000-0000-0000-000000000000",
                "00000000-0000-0000-0000-000000000001"
            )
            advanceUntilIdle()

            assertTrue(repository.connectionState.value is ConnectionState.Connected)
            assertNotNull(repository.characteristicError.value)

            repository.close()
        }
}
