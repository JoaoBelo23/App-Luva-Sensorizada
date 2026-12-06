package com.librasconnect.presentation.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librasconnect.domain.bluetooth.BleFramingMode
import com.librasconnect.domain.model.CommunicationHistoryEntry
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.platform.bluetooth.BlePermissions
import com.librasconnect.platform.voice.VoicePermissions
import com.librasconnect.presentation.home.components.BleConnectionSheet
import com.librasconnect.presentation.home.components.CommunicationHistorySheet
import com.librasconnect.presentation.home.components.ConnectionHeader
import com.librasconnect.presentation.home.components.FullscreenTranslationOverlay
import com.librasconnect.presentation.home.components.IntroLibrasPlaceholderDialog
import com.librasconnect.presentation.home.components.LibrasVideoPanel
import com.librasconnect.presentation.home.components.SimulationControlSheet
import com.librasconnect.presentation.home.components.TranslationPanel
import com.librasconnect.presentation.home.components.VoiceToLibrasPanel
import com.librasconnect.presentation.theme.LibrasColors
import com.librasconnect.presentation.theme.LibrasConnectTheme

@Composable
fun LibrasConnectRoute(
    viewModel: LibrasConnectViewModel,
    voiceViewModel: VoiceToLibrasViewModel? = null,
    applyNavigationBarsPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceUiState = if (voiceViewModel != null) {
        val state by voiceViewModel.uiState.collectAsStateWithLifecycle()
        state
    } else {
        VoiceToLibrasUiState()
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val allGranted = BlePermissions.hasRequiredPermissions(context)
        viewModel.onPermissionsResult(allGranted)
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        voiceViewModel?.onRecordAudioPermissionResult(granted)
    }

    val startScanWithPermissions: () -> Unit = {
        if (BlePermissions.hasRequiredPermissions(context)) {
            viewModel.onStartScan()
        } else {
            blePermissionLauncher.launch(BlePermissions.requiredPermissions())
        }
    }

    val handleVoiceMicClick: () -> Unit = {
        if (voiceViewModel != null) {
            if (voiceUiState.status == VoiceUiStatus.LISTENING) {
                voiceViewModel.onMicButtonClick(hasRecordAudioPermission = true)
            } else if (VoicePermissions.hasRecordAudioPermission(context)) {
                voiceViewModel.onMicButtonClick(hasRecordAudioPermission = true)
            } else {
                recordAudioPermissionLauncher.launch(VoicePermissions.RECORD_AUDIO_PERMISSION)
            }
        }
    }

    LibrasConnectScreen(
        uiState = uiState,
        onOpenBleSheet = viewModel::onOpenBleSheet,
        onDismissBleSheet = viewModel::onDismissBleSheet,
        onStartScan = startScanWithPermissions,
        onStopScan = viewModel::onStopScan,
        onSelectDevice = viewModel::onSelectDevice,
        onSelectCharacteristic = viewModel::onSelectCharacteristic,
        onFramingModeChange = viewModel::onFramingModeChange,
        onDisconnect = viewModel::onDisconnect,
        onEnterFullscreen = viewModel::onEnterFullscreen,
        onExitFullscreen = viewModel::onExitFullscreen,
        onAudioClick = viewModel::onAudioButtonClick,
        onOpenSimulator = viewModel::onOpenSimulator,
        onDismissSimulator = viewModel::onDismissSimulator,
        onSimulateMessage = viewModel::onSimulateMessage,
        voiceUiState = voiceUiState,
        videoPlayerInstance = voiceViewModel?.platformPlayerInstance,
        onVoiceMicClick = handleVoiceMicClick,
        onCancelVoiceListening = { voiceViewModel?.onCancelListening() },
        onVideoTogglePlayPause = { voiceViewModel?.onTogglePlayPause() },
        onVideoReplay = { voiceViewModel?.onReplayVideo() },
        onSelectVideoVariant = { id -> voiceViewModel?.onSelectVariant(id) },
        onCloseVideo = { voiceViewModel?.onCloseVideo() },
        onOpenHistory = { voiceViewModel?.onOpenHistory() },
        onDismissHistory = { voiceViewModel?.onDismissHistory() },
        onReopenHistoryEntry = { entry -> voiceViewModel?.onReopenHistoryEntry(entry) },
        onDeleteHistoryEntry = { id -> voiceViewModel?.onDeleteHistoryEntry(id) },
        onClearHistory = { voiceViewModel?.onClearHistory() },
        onOpenIntroPlaceholder = { voiceViewModel?.onOpenIntroPlaceholder() },
        onDismissIntroPlaceholder = { voiceViewModel?.onDismissIntroPlaceholder() },
        applyNavigationBarsPadding = applyNavigationBarsPadding,
        modifier = modifier
    )
}

@Composable
fun LibrasConnectScreen(
    uiState: LibrasConnectUiState,
    onOpenBleSheet: () -> Unit,
    onDismissBleSheet: () -> Unit = {},
    onStartScan: () -> Unit = {},
    onStopScan: () -> Unit = {},
    onSelectDevice: (String) -> Unit = {},
    onSelectCharacteristic: (serviceUuid: String, characteristicUuid: String) -> Unit = { _, _ -> },
    onFramingModeChange: (BleFramingMode) -> Unit = {},
    onDisconnect: () -> Unit = {},
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onAudioClick: () -> Unit,
    onOpenSimulator: () -> Unit,
    onDismissSimulator: () -> Unit,
    onSimulateMessage: (String) -> Unit,
    voiceUiState: VoiceToLibrasUiState = VoiceToLibrasUiState(),
    videoPlayerInstance: Any? = null,
    onVoiceMicClick: () -> Unit = {},
    onCancelVoiceListening: () -> Unit = {},
    onVideoTogglePlayPause: () -> Unit = {},
    onVideoReplay: () -> Unit = {},
    onSelectVideoVariant: (Long) -> Unit = {},
    onCloseVideo: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onDismissHistory: () -> Unit = {},
    onReopenHistoryEntry: (CommunicationHistoryEntry) -> Unit = {},
    onDeleteHistoryEntry: (Long) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onOpenIntroPlaceholder: () -> Unit = {},
    onDismissIntroPlaceholder: () -> Unit = {},
    applyNavigationBarsPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = uiState.isFullscreen) {
        onExitFullscreen()
    }

    if (uiState.isFullscreen) {
        FullscreenTranslationOverlay(
            message = uiState.currentMessage,
            isAudioEnabled = uiState.isAudioEnabled,
            onExitFullscreen = onExitFullscreen,
            onAudioClick = onAudioClick,
            modifier = modifier
        )
    } else {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = LibrasColors.ScreenBackground
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .let { base ->
                        if (applyNavigationBarsPadding) base.navigationBarsPadding() else base
                    }
            ) {
                val translationHeight = if (voiceUiState.playbackState.hasActiveSelection) {
                    200.dp
                } else {
                    (maxHeight - 520.dp).coerceAtLeast(220.dp)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    ConnectionHeader(
                        connectionState = uiState.connectionState,
                        onConnectionClick = onOpenBleSheet,
                        onOpenSimulator = onOpenSimulator
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    TranslationPanel(
                        message = uiState.currentMessage,
                        isAudioEnabled = uiState.isAudioEnabled,
                        onExpandClick = onEnterFullscreen,
                        onAudioClick = onAudioClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(translationHeight)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    LibrasVideoPanel(
                        playbackState = voiceUiState.playbackState,
                        platformPlayerInstance = videoPlayerInstance,
                        availableVariants = voiceUiState.availableVariants,
                        spokenPortugueseCaption = voiceUiState.recognizedText,
                        onTogglePlayPause = onVideoTogglePlayPause,
                        onReplay = onVideoReplay,
                        onSelectVariant = onSelectVideoVariant,
                        onCloseVideo = onCloseVideo,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    VoiceToLibrasPanel(
                        uiState = voiceUiState,
                        onMicClick = onVoiceMicClick,
                        onCancelListening = onCancelVoiceListening,
                        onOpenHistory = onOpenHistory,
                        onOpenIntroPlaceholder = onOpenIntroPlaceholder,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (voiceUiState.isHistoryVisible) {
        CommunicationHistorySheet(
            entries = voiceUiState.historyEntries,
            onReopenEntry = onReopenHistoryEntry,
            onDeleteEntry = onDeleteHistoryEntry,
            onClearAll = onClearHistory,
            onDismiss = onDismissHistory
        )
    }

    if (voiceUiState.isIntroPlaceholderVisible) {
        IntroLibrasPlaceholderDialog(
            onDismiss = onDismissIntroPlaceholder
        )
    }

    if (uiState.isBleSheetVisible) {
        BleConnectionSheet(
            connectionState = uiState.connectionState,
            discoveredDevices = uiState.discoveredDevices,
            discoveredCharacteristics = uiState.discoveredCharacteristics,
            selectedCharacteristic = uiState.selectedCharacteristic,
            characteristicError = uiState.characteristicError,
            framingMode = uiState.framingMode,
            lastRawPacket = uiState.lastRawPacket,
            permissionNotice = uiState.permissionNotice,
            onStartScan = onStartScan,
            onStopScan = onStopScan,
            onSelectDevice = onSelectDevice,
            onSelectCharacteristic = onSelectCharacteristic,
            onFramingModeChange = onFramingModeChange,
            onDisconnect = onDisconnect,
            onDismiss = onDismissBleSheet
        )
    }

    if (uiState.isSimulatorVisible) {
        SimulationControlSheet(
            connectionState = uiState.connectionState,
            onToggleConnection = onOpenBleSheet,
            onSimulateMessage = onSimulateMessage,
            onDismiss = onDismissSimulator
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 884)
@Composable
private fun LibrasConnectScreenReferencePreview() {
    LibrasConnectTheme {
        LibrasConnectScreen(
            uiState = LibrasConnectUiState(
                connectionState = ConnectionState.Connected("ESP32_Libras"),
                currentMessage = "Olá, tudo bem?",
                isAudioEnabled = true
            ),
            onOpenBleSheet = {},
            onEnterFullscreen = {},
            onExitFullscreen = {},
            onAudioClick = {},
            onOpenSimulator = {},
            onDismissSimulator = {},
            onSimulateMessage = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 884)
@Composable
private fun LibrasConnectScreenFullscreenPreview() {
    LibrasConnectTheme {
        LibrasConnectScreen(
            uiState = LibrasConnectUiState(
                connectionState = ConnectionState.Connected("ESP32_Libras"),
                currentMessage = "CASA",
                isFullscreen = true
            ),
            onOpenBleSheet = {},
            onEnterFullscreen = {},
            onExitFullscreen = {},
            onAudioClick = {},
            onOpenSimulator = {},
            onDismissSimulator = {},
            onSimulateMessage = {}
        )
    }
}
