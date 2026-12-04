package com.librasconnect.presentation.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.presentation.home.components.ConnectionHeader
import com.librasconnect.presentation.home.components.FullscreenTranslationOverlay
import com.librasconnect.presentation.home.components.LibrasVideoPlaceholder
import com.librasconnect.presentation.home.components.SimulationControlSheet
import com.librasconnect.presentation.home.components.TranslationPanel
import com.librasconnect.presentation.theme.LibrasColors
import com.librasconnect.presentation.theme.LibrasConnectTheme

@Composable
fun LibrasConnectRoute(
    viewModel: LibrasConnectViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LibrasConnectScreen(
        uiState = uiState,
        onToggleConnection = viewModel::onToggleConnection,
        onEnterFullscreen = viewModel::onEnterFullscreen,
        onExitFullscreen = viewModel::onExitFullscreen,
        onAudioClick = viewModel::onAudioButtonClick,
        onOpenSimulator = viewModel::onOpenSimulator,
        onDismissSimulator = viewModel::onDismissSimulator,
        onSimulateMessage = viewModel::onSimulateMessage,
        modifier = modifier
    )
}

@Composable
fun LibrasConnectScreen(
    uiState: LibrasConnectUiState,
    onToggleConnection: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onAudioClick: () -> Unit,
    onOpenSimulator: () -> Unit,
    onDismissSimulator: () -> Unit,
    onSimulateMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = uiState.isFullscreen) {
        onExitFullscreen()
    }

    if (uiState.isFullscreen) {
        FullscreenTranslationOverlay(
            message = uiState.currentMessage,
            isAudioPlaying = uiState.isAudioPlaying,
            onExitFullscreen = onExitFullscreen,
            onAudioClick = onAudioClick,
            modifier = modifier
        )
    } else {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = LibrasColors.ScreenBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                ConnectionHeader(
                    connectionState = uiState.connectionState,
                    onToggleConnection = onToggleConnection,
                    onOpenSimulator = onOpenSimulator
                )

                Spacer(modifier = Modifier.height(28.dp))

                TranslationPanel(
                    message = uiState.currentMessage,
                    isAudioPlaying = uiState.isAudioPlaying,
                    onExpandClick = onEnterFullscreen,
                    onAudioClick = onAudioClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Spacer(modifier = Modifier.height(20.dp))

                LibrasVideoPlaceholder(
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (uiState.isSimulatorVisible) {
        SimulationControlSheet(
            connectionState = uiState.connectionState,
            onToggleConnection = onToggleConnection,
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
                connectionState = ConnectionState.Connected("Luva_Libras"),
                currentMessage = "Olá, tudo bem?"
            ),
            onToggleConnection = {},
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
                connectionState = ConnectionState.Connected("Luva_Libras"),
                currentMessage = "CASA",
                isFullscreen = true
            ),
            onToggleConnection = {},
            onEnterFullscreen = {},
            onExitFullscreen = {},
            onAudioClick = {},
            onOpenSimulator = {},
            onDismissSimulator = {},
            onSimulateMessage = {}
        )
    }
}
