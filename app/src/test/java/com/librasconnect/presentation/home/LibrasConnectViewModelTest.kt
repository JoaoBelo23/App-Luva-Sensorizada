package com.librasconnect.presentation.home

import com.librasconnect.data.BleGloveRepository
import com.librasconnect.data.SimulatedBleGloveClient
import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.bluetooth.GloveMessageParser
import com.librasconnect.domain.bluetooth.Utf8BleDataDecoder
import com.librasconnect.domain.feedback.SpeechEngine
import com.librasconnect.domain.feedback.SpeechEngineListener
import com.librasconnect.domain.feedback.SpeechFeedbackCoordinator
import com.librasconnect.domain.feedback.VibrationController
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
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
import org.junit.Assert.assertNotNull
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
    fun `estado inicial de audio e OFF e mensagem recebida com audio OFF nao fala`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L, clock = { 1000L })
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                dataDecoder = Utf8BleDataDecoder(parser = GloveMessageParser(clock = { 1000L })),
                scope = repoScope
            )
            val speechEngine = RecordingSpeechEngine()
            val vibration = RecordingVibrationController()
            val coordinator = SpeechFeedbackCoordinator(speechEngine, vibration)

            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                speechCoordinator = coordinator,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isAudioEnabled)
            assertFalse(viewModel.uiState.value.isSpeaking)

            viewModel.onSelectDevice("AA:BB:CC:DD:EE:01")
            advanceUntilIdle()

            viewModel.onSimulateMessage("OLÁ, TUDO BEM?")
            advanceUntilIdle()
            assertEquals("OLÁ, TUDO BEM?", viewModel.uiState.value.currentMessage)
            assertTrue(speechEngine.spokenTexts.isEmpty())
            assertFalse(vibration.isVibrating)

            collectJob.cancel()
            repository.close()
        }

    @Test
    fun `toggle ON nao repete mensagem antiga mas fala automaticamente novas mensagens e sincroniza vibracao`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                scope = repoScope
            )
            val speechEngine = RecordingSpeechEngine()
            val vibration = RecordingVibrationController()
            val coordinator = SpeechFeedbackCoordinator(speechEngine, vibration)

            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                speechCoordinator = coordinator,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.onSelectDevice("AA:BB:CC:DD:EE:01")
            advanceUntilIdle()

            // Mensagem chega com audio OFF
            viewModel.onSimulateMessage("MENSAGEM ANTIGA")
            advanceUntilIdle()
            assertEquals("MENSAGEM ANTIGA", viewModel.uiState.value.currentMessage)
            assertTrue(speechEngine.spokenTexts.isEmpty())

            // Liga o audio (OFF -> ON): NAO deve reproduzir "MENSAGEM ANTIGA"
            viewModel.onAudioButtonClick()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isAudioEnabled)
            assertTrue(speechEngine.spokenTexts.isEmpty())

            // Nova mensagem chega com audio ON: deve falar automaticamente e vibrar durante a fala
            viewModel.onSimulateMessage("CASA")
            advanceUntilIdle()
            assertEquals("CASA", viewModel.uiState.value.currentMessage)
            assertEquals(listOf("CASA"), speechEngine.spokenTexts)

            speechEngine.startLatest()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isSpeaking)
            assertTrue(vibration.isVibrating)

            // Desativar o audio (ON -> OFF) no meio da fala interrompe TTS e vibracao na hora
            viewModel.onAudioButtonClick()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isAudioEnabled)
            assertFalse(viewModel.uiState.value.isSpeaking)
            assertFalse(vibration.isVibrating)
            assertTrue(speechEngine.stopCount >= 1)

            collectJob.cancel()
            repository.close()
        }

    @Test
    fun `mensagens A, B, CASA e OLA TUDO BEM substituem integralmente a anterior`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                dataDecoder = Utf8BleDataDecoder(parser = GloveMessageParser(clock = { 2000L })),
                scope = repoScope
            )
            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.onSelectDevice("AA:BB:CC:DD:EE:01")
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
    fun `entrar e sair da tela cheia preserva mensagem e nao duplica reproducao de audio`() =
        runTest(mainDispatcher) {
            val repoScope = TestScope(mainDispatcher)
            val simulatedClient = SimulatedBleGloveClient(connectionDelayMillis = 0L)
            val repository = BleGloveRepository(
                bleClient = simulatedClient,
                scope = repoScope
            )
            val speechEngine = RecordingSpeechEngine()
            val coordinator = SpeechFeedbackCoordinator(speechEngine, RecordingVibrationController())
            val viewModel = LibrasConnectViewModel(
                gloveRepository = repository,
                speechCoordinator = coordinator,
                simulateMessageAction = simulatedClient::emitSimulatedMessage
            )

            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.onAudioButtonClick()
            viewModel.onSelectDevice("AA:BB:CC:DD:EE:01")
            advanceUntilIdle()
            viewModel.onSimulateMessage("CASA")
            advanceUntilIdle()
            assertEquals(1, speechEngine.spokenTexts.size)

            viewModel.onEnterFullscreen()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isFullscreen)
            assertEquals("CASA", viewModel.uiState.value.currentMessage)

            viewModel.onExitFullscreen()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isFullscreen)
            assertEquals("CASA", viewModel.uiState.value.currentMessage)
            assertEquals(1, speechEngine.spokenTexts.size)

            collectJob.cancel()
            repository.close()
        }

    @Test
    fun `estados de conexao Bluetooth permissoes e modo de recepcao funcionam preservados`() =
        runTest(mainDispatcher) {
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
            advanceUntilIdle()

            val states = listOf(
                ConnectionState.Disconnected,
                ConnectionState.PermissionRequired,
                ConnectionState.BluetoothDisabled,
                ConnectionState.Scanning,
                ConnectionState.Connecting,
                ConnectionState.Connected("ESP32_Teste"),
                ConnectionState.Error("Conexão perdida")
            )

            for (state in states) {
                fakeClient.setState(state)
                advanceUntilIdle()
                assertEquals(state, viewModel.uiState.value.connectionState)
            }

            viewModel.onPermissionsResult(allGranted = false)
            advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.permissionNotice)

            viewModel.onPermissionsResult(allGranted = true)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.permissionNotice)
            assertEquals(ConnectionState.Scanning, viewModel.uiState.value.connectionState)

            viewModel.onFramingModeChange(BleFramingMode.NEWLINE_DELIMITED_UTF8)
            advanceUntilIdle()
            assertEquals(BleFramingMode.NEWLINE_DELIMITED_UTF8, viewModel.uiState.value.framingMode)

            viewModel.onOpenSimulator()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSimulatorVisible)

            collectJob.cancel()
            repository.close()
        }

    private class RecordingSpeechEngine : SpeechEngine {
        override val errorMessage: StateFlow<String?> = MutableStateFlow(null)
        private var listener: SpeechEngineListener? = null
        val spokenTexts = mutableListOf<String>()
        private var latestUtteranceId: String? = null
        var stopCount: Int = 0

        override fun setListener(listener: SpeechEngineListener?) {
            this.listener = listener
        }

        override fun speak(text: String, utteranceId: String) {
            spokenTexts.add(text)
            latestUtteranceId = utteranceId
        }

        override fun stop() {
            stopCount++
        }

        override fun shutdown() = Unit

        fun startLatest() {
            latestUtteranceId?.let { listener?.onSpeechStarted(it) }
        }
    }

    private class RecordingVibrationController : VibrationController {
        var isVibrating: Boolean = false
        override fun startForSpeech() {
            isVibrating = true
        }

        override fun stop() {
            isVibrating = false
        }
    }

    private class FakeControllableBleClient : BleGloveClient {
        private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

        private val _discoveredDevices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
        override val discoveredDevices: StateFlow<List<BleDeviceInfo>> = _discoveredDevices.asStateFlow()

        private val _discoveredCharacteristics =
            MutableStateFlow<List<BleCharacteristicInfo>>(emptyList())
        override val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>> =
            _discoveredCharacteristics.asStateFlow()

        private val _selectedCharacteristic = MutableStateFlow<BleCharacteristicInfo?>(null)
        override val selectedCharacteristic: StateFlow<BleCharacteristicInfo?> =
            _selectedCharacteristic.asStateFlow()

        private val _characteristicError = MutableStateFlow<String?>(null)
        override val characteristicError: StateFlow<String?> =
            _characteristicError.asStateFlow()

        private val _incomingPackets = MutableSharedFlow<BleRawPacket>(extraBufferCapacity = 8)
        override val incomingPackets: Flow<BleRawPacket> = _incomingPackets.asSharedFlow()

        fun setState(state: ConnectionState) {
            _connectionState.value = state
        }

        override suspend fun startScan() {
            _connectionState.value = ConnectionState.Scanning
        }

        override suspend fun stopScan() {
            _connectionState.value = ConnectionState.Disconnected
        }

        override suspend fun connect(deviceAddress: String) {
            _connectionState.value = ConnectionState.Connected(deviceAddress)
        }

        override suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String) = Unit

        override suspend fun disconnect() {
            _connectionState.value = ConnectionState.Disconnected
        }

        override fun close() = Unit
    }
}
