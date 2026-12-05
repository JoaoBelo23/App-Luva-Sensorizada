package com.librasconnect.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.librasconnect.di.AppContainer
import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.feedback.SpeechEngine
import com.librasconnect.domain.feedback.SpeechEngineListener
import com.librasconnect.domain.feedback.SpeechFeedbackCoordinator
import com.librasconnect.domain.feedback.VibrationController
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.domain.model.GloveMessage
import com.librasconnect.domain.repository.GloveRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Gerencia o estado de apresentacao do Libras Connect via Unidirectional Data Flow (UDF).
 *
 * Regras preservadas:
 * - Cada nova mensagem completa vinda do [GloveRepository] substitui integralmente [LibrasConnectUiState.currentMessage].
 * - O botao de alto-falante opera como toggle ON/OFF (iniciando em OFF).
 * - Apenas mensagens novas recebidas APOS o audio estar ON sao reproduzidas pelo [SpeechFeedbackCoordinator].
 */
class LibrasConnectViewModel(
    private val gloveRepository: GloveRepository,
    private val speechCoordinator: SpeechFeedbackCoordinator = createNoOpSpeechCoordinator(),
    private val simulateMessageAction: (suspend (String) -> Unit)? = null
) : ViewModel() {

    private data class BleSnapshot(
        val connectionState: ConnectionState,
        val discoveredDevices: List<BleDeviceInfo>,
        val discoveredCharacteristics: List<BleCharacteristicInfo>,
        val selectedCharacteristic: BleCharacteristicInfo?,
        val characteristicError: String?
    )

    private data class DataSnapshot(
        val currentMessage: GloveMessage?,
        val lastRawPacket: BleRawPacket?,
        val framingMode: BleFramingMode
    )

    private data class AudioSnapshot(
        val isAudioEnabled: Boolean,
        val isSpeaking: Boolean,
        val audioError: String?
    )

    private data class LocalUiFlags(
        val isFullscreen: Boolean = false,
        val isBleSheetVisible: Boolean = false,
        val isSimulatorVisible: Boolean = false,
        val permissionNotice: String? = null
    )

    private val localFlags = MutableStateFlow(LocalUiFlags())

    private val bleSnapshot = combine(
        gloveRepository.connectionState,
        gloveRepository.discoveredDevices,
        gloveRepository.discoveredCharacteristics,
        gloveRepository.selectedCharacteristic,
        gloveRepository.characteristicError,
        ::BleSnapshot
    )

    private val dataSnapshot = combine(
        gloveRepository.currentMessage,
        gloveRepository.lastRawPacket,
        gloveRepository.framingMode,
        ::DataSnapshot
    )

    private val audioSnapshot = combine(
        speechCoordinator.isAudioEnabled,
        speechCoordinator.isSpeaking,
        speechCoordinator.errorMessage,
        ::AudioSnapshot
    )

    init {
        viewModelScope.launch {
            gloveRepository.incomingMessages.collect { message ->
                speechCoordinator.onNewMessageReceived(message)
            }
        }
    }

    val uiState: StateFlow<LibrasConnectUiState> = combine(
        bleSnapshot,
        dataSnapshot,
        audioSnapshot,
        localFlags
    ) { ble, data, audio, flags ->
        LibrasConnectUiState(
            connectionState = ble.connectionState,
            currentMessage = data.currentMessage?.text,
            isFullscreen = flags.isFullscreen,
            isAudioEnabled = audio.isAudioEnabled,
            isSpeaking = audio.isSpeaking,
            audioError = audio.audioError,
            isBleSheetVisible = flags.isBleSheetVisible,
            discoveredDevices = ble.discoveredDevices,
            discoveredCharacteristics = ble.discoveredCharacteristics,
            selectedCharacteristic = ble.selectedCharacteristic,
            characteristicError = ble.characteristicError,
            framingMode = data.framingMode,
            lastRawPacket = data.lastRawPacket,
            permissionNotice = flags.permissionNotice,
            isSimulatorVisible = flags.isSimulatorVisible
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibrasConnectUiState(
            connectionState = gloveRepository.connectionState.value,
            currentMessage = gloveRepository.currentMessage.value?.text,
            isAudioEnabled = speechCoordinator.isAudioEnabled.value,
            isSpeaking = speechCoordinator.isSpeaking.value,
            audioError = speechCoordinator.errorMessage.value,
            discoveredDevices = gloveRepository.discoveredDevices.value,
            discoveredCharacteristics = gloveRepository.discoveredCharacteristics.value,
            selectedCharacteristic = gloveRepository.selectedCharacteristic.value,
            characteristicError = gloveRepository.characteristicError.value,
            framingMode = gloveRepository.framingMode.value,
            lastRawPacket = gloveRepository.lastRawPacket.value
        )
    )

    fun onOpenBleSheet() {
        localFlags.update { it.copy(isBleSheetVisible = true, permissionNotice = null) }
    }

    fun onDismissBleSheet() {
        localFlags.update { it.copy(isBleSheetVisible = false) }
        if (gloveRepository.connectionState.value is ConnectionState.Scanning) {
            viewModelScope.launch {
                gloveRepository.stopScan()
            }
        }
    }

    fun onStartScan() {
        localFlags.update { it.copy(permissionNotice = null) }
        viewModelScope.launch {
            gloveRepository.startScan()
        }
    }

    fun onStopScan() {
        viewModelScope.launch {
            gloveRepository.stopScan()
        }
    }

    fun onPermissionsResult(allGranted: Boolean) {
        if (allGranted) {
            localFlags.update { it.copy(permissionNotice = null) }
            viewModelScope.launch {
                gloveRepository.startScan()
            }
        } else {
            localFlags.update {
                it.copy(
                    permissionNotice = "Permissões Bluetooth são necessárias para procurar e conectar ao ESP32."
                )
            }
        }
    }

    fun onSelectDevice(deviceAddress: String) {
        localFlags.update { it.copy(permissionNotice = null) }
        viewModelScope.launch {
            gloveRepository.connect(deviceAddress)
        }
    }

    fun onSelectCharacteristic(serviceUuid: String, characteristicUuid: String) {
        viewModelScope.launch {
            gloveRepository.selectCharacteristic(serviceUuid, characteristicUuid)
        }
    }

    fun onFramingModeChange(mode: BleFramingMode) {
        gloveRepository.setFramingMode(mode)
    }

    fun onDisconnect() {
        viewModelScope.launch {
            gloveRepository.disconnect()
        }
    }

    fun onEnterFullscreen() {
        localFlags.update { it.copy(isFullscreen = true) }
    }

    fun onExitFullscreen() {
        localFlags.update { it.copy(isFullscreen = false) }
    }

    fun onAudioButtonClick() {
        speechCoordinator.toggleAudio()
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        speechCoordinator.onForegroundChanged(inForeground)
    }

    fun onOpenSimulator() {
        if (simulateMessageAction == null) return
        localFlags.update { it.copy(isSimulatorVisible = true) }
    }

    fun onDismissSimulator() {
        localFlags.update { it.copy(isSimulatorVisible = false) }
    }

    fun onSimulateMessage(message: String) {
        val action = simulateMessageAction ?: return
        viewModelScope.launch {
            action(message)
        }
    }

    override fun onCleared() {
        speechCoordinator.stopCurrentPlayback()
        super.onCleared()
    }

    companion object {
        val SAMPLE_SIMULATED_MESSAGES: List<String> = listOf(
            "A",
            "B",
            "CASA",
            "OLÁ, TUDO BEM?"
        )

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LibrasConnectViewModel::class.java)) {
                        "ViewModel desconhecido: ${modelClass.name}"
                    }
                    return LibrasConnectViewModel(
                        gloveRepository = container.gloveRepository,
                        speechCoordinator = container.speechFeedbackCoordinator,
                        simulateMessageAction = container.simulateMessageAction
                    ) as T
                }
            }

        private fun createNoOpSpeechCoordinator(): SpeechFeedbackCoordinator {
            val noOpEngine = object : SpeechEngine {
                override val errorMessage: StateFlow<String?> = MutableStateFlow(null)
                override fun setListener(listener: SpeechEngineListener?) = Unit
                override fun speak(text: String, utteranceId: String) = Unit
                override fun stop() = Unit
                override fun shutdown() = Unit
            }
            val noOpVibration = object : VibrationController {
                override fun startForSpeech() = Unit
                override fun stop() = Unit
            }
            return SpeechFeedbackCoordinator(noOpEngine, noOpVibration)
        }
    }
}
