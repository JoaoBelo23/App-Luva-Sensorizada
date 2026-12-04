package com.librasconnect.presentation.home

import com.librasconnect.data.BleGloveRepository
import com.librasconnect.data.SimulatedBleGloveClient
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibrasConnectViewModelTest {

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `receber mensagem atualiza uiState e nao aciona audio automaticamente`() = runTest(mainDispatcher) {
        val repoScope = TestScope(mainDispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            parser = GloveMessageParser(clock = { 1000L }),
            scope = repoScope
        )
        val viewModel = LibrasConnectViewModel(
            gloveRepository = repository,
            simulateMessageAction = simulatedClient::emitSimulatedMessage
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onToggleConnection()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.connectionState is ConnectionState.Connected)

        viewModel.onSimulateMessage("OLÁ, TUDO BEM?")
        advanceUntilIdle()

        assertEquals("OLÁ, TUDO BEM?", viewModel.uiState.value.currentMessage)
        assertTrue(viewModel.uiState.value.hasMessage)
        assertFalse(viewModel.uiState.value.isAudioPlaying)

        collectJob.cancel()
        repository.close()
    }

    @Test
    fun `mensagens simuladas A, B, CASA e OLA TUDO BEM substituem integralmente a anterior`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                parser = GloveMessageParser(clock = { 2000L }),
                scope = repoScope
            )
            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            viewModel.onToggleConnection()
            advanceUntilIdle()

            val expectedSequence = listOf("A", "B", "CASA", "OLÁ, TUDO BEM?")
            for (expected in expectedSequence) {
                viewModel.onSimulateMessage(expected)
                advanceUntilIdle()
                assertEquals(expected, viewModel.uiState.value.currentMessage)
            }

            collectJob.cancel()
            repository.close()
        }

    @Test
    fun `entrar e sair da tela cheia preserva integralmente a mensagem atual`() = runTest(mainDispatcher) {
        val repoScope = TestScope(mainDispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            parser = GloveMessageParser(clock = { 3000L }),
            scope = repoScope
        )
        val viewModel = LibrasConnectViewModel(
            gloveRepository = repository,
            simulateMessageAction = simulatedClient::emitSimulatedMessage
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onToggleConnection()
        advanceUntilIdle()
        viewModel.onSimulateMessage("CASA")
        advanceUntilIdle()

        assertEquals("CASA", viewModel.uiState.value.currentMessage)
        assertFalse(viewModel.uiState.value.isFullscreen)

        viewModel.onEnterFullscreen()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isFullscreen)
        assertEquals("CASA", viewModel.uiState.value.currentMessage)

        viewModel.onExitFullscreen()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isFullscreen)
        assertEquals("CASA", viewModel.uiState.value.currentMessage)

        collectJob.cancel()
        repository.close()
    }

    @Test
    fun `estados de conexao Bluetooth refletem corretamente no uiState`() = runTest(mainDispatcher) {
        val repoScope = TestScope(mainDispatcher)
        val fakeClient = FakeControllableBleClient()
        val repository = BleGloveRepository(
            bleClient = fakeClient,
            parser = GloveMessageParser(clock = { 4000L }),
            scope = repoScope
        )
        val viewModel = LibrasConnectViewModel(gloveRepository = repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val states = listOf(
            ConnectionState.Disconnected,
            ConnectionState.PermissionRequired,
            ConnectionState.BluetoothDisabled,
            ConnectionState.Scanning,
            ConnectionState.Connecting,
            ConnectionState.Connected("Luva_Libras"),
            ConnectionState.Error("Falha de link")
        )

        for (state in states) {
            fakeClient.setState(state)
            advanceUntilIdle()
            assertEquals(state, viewModel.uiState.value.connectionState)
        }

        collectJob.cancel()
        repository.close()
    }

    @Test
    fun `alternar conexao conecta quando desconectado e desconecta quando conectado`() = runTest(mainDispatcher) {
        val repoScope = TestScope(mainDispatcher)
        val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
        val repository = BleGloveRepository(
            bleClient = simulatedClient,
            scope = repoScope
        )
        val viewModel = LibrasConnectViewModel(gloveRepository = repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(ConnectionState.Disconnected, viewModel.uiState.value.connectionState)

        viewModel.onToggleConnection()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.connectionState is ConnectionState.Connected)

        viewModel.onToggleConnection()
        advanceUntilIdle()
        assertEquals(ConnectionState.Disconnected, viewModel.uiState.value.connectionState)

        collectJob.cancel()
        repository.close()
    }

    @Test
    fun `botao de audio so alterna estado visual quando existe mensagem e simulador abre e fecha sem alterar texto`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                scope = repoScope
            )
            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            assertNull(viewModel.uiState.value.currentMessage)
            viewModel.onAudioButtonClick()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isAudioPlaying)

            viewModel.onToggleConnection()
            advanceUntilIdle()
            viewModel.onSimulateMessage("B")
            advanceUntilIdle()

            viewModel.onAudioButtonClick()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isAudioPlaying)

            viewModel.onAudioButtonClick()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isAudioPlaying)

            viewModel.onOpenSimulator()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isSimulatorVisible)
            assertEquals("B", viewModel.uiState.value.currentMessage)

            viewModel.onDismissSimulator()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSimulatorVisible)
            assertEquals("B", viewModel.uiState.value.currentMessage)

            collectJob.cancel()
            repository.close()
        }

    @Test
    fun `simulador nao abre quando simulateMessageAction e nulo`() = runTest(mainDispatcher) {
        val repoScope = TestScope(mainDispatcher)
        val fakeClient = FakeControllableBleClient()
        val repository = BleGloveRepository(
            bleClient = fakeClient,
            scope = repoScope
        )
        val viewModel = LibrasConnectViewModel(
            gloveRepository = repository,
            simulateMessageAction = null
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onOpenSimulator()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSimulatorVisible)

        collectJob.cancel()
        repository.close()
    }

    private class FakeControllableBleClient : BleGloveClient {
        private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

        private val _incomingPayloads = MutableSharedFlow<ByteArray>(extraBufferCapacity = 8)
        override val incomingPayloads: Flow<ByteArray> = _incomingPayloads.asSharedFlow()

        fun setState(state: ConnectionState) {
            _connectionState.value = state
        }

        override suspend fun connect() {
            _connectionState.value = ConnectionState.Connected("Luva_Libras")
        }

        override suspend fun disconnect() {
            _connectionState.value = ConnectionState.Disconnected
        }

        override fun close() = Unit
    }
}
