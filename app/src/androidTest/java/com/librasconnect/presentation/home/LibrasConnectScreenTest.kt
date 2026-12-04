package com.librasconnect.presentation.home

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.librasconnect.domain.model.ConnectionState
import com.librasconnect.presentation.theme.LibrasConnectTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibrasConnectScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exibeElementosPrincipaisFieisAReferencia() {
        composeRule.setContent {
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

        composeRule.onNodeWithTag(LibrasTestTags.BLUETOOTH_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithText("Conectado").assertIsDisplayed()
        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT)
            .assertIsDisplayed()
            .assertTextEquals("Olá, tudo bem?")
        composeRule.onNodeWithTag(LibrasTestTags.EXPAND_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(LibrasTestTags.AUDIO_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(LibrasTestTags.LIBRAS_VIDEO_PLACEHOLDER).assertIsDisplayed()
        composeRule.onNodeWithText("Vídeos em Libras").assertIsDisplayed()
    }

    @Test
    fun substituirMensagemAtualizaTextoIntegralmenteSemConcatenar() {
        var uiState by mutableStateOf(
            LibrasConnectUiState(
                connectionState = ConnectionState.Connected("Luva_Libras"),
                currentMessage = "A"
            )
        )

        composeRule.setContent {
            LibrasConnectTheme {
                LibrasConnectScreen(
                    uiState = uiState,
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

        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT).assertTextEquals("A")

        composeRule.runOnIdle { uiState = uiState.copy(currentMessage = "B") }
        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT).assertTextEquals("B")

        composeRule.runOnIdle { uiState = uiState.copy(currentMessage = "CASA") }
        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT).assertTextEquals("CASA")

        composeRule.runOnIdle { uiState = uiState.copy(currentMessage = "OLÁ, TUDO BEM?") }
        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT).assertTextEquals("OLÁ, TUDO BEM?")
    }

    @Test
    fun entrarESairDaTelaCheiaPreservaAMensagemAtual() {
        var uiState by mutableStateOf(
            LibrasConnectUiState(
                connectionState = ConnectionState.Connected("Luva_Libras"),
                currentMessage = "CASA",
                isFullscreen = false
            )
        )

        composeRule.setContent {
            LibrasConnectTheme {
                LibrasConnectScreen(
                    uiState = uiState,
                    onToggleConnection = {},
                    onEnterFullscreen = { uiState = uiState.copy(isFullscreen = true) },
                    onExitFullscreen = { uiState = uiState.copy(isFullscreen = false) },
                    onAudioClick = {},
                    onOpenSimulator = {},
                    onDismissSimulator = {},
                    onSimulateMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag(LibrasTestTags.EXPAND_BUTTON).performClick()
        composeRule.onNodeWithTag(LibrasTestTags.FULLSCREEN_OVERLAY).assertIsDisplayed()
        composeRule.onNodeWithTag(LibrasTestTags.FULLSCREEN_TRANSLATION_TEXT)
            .assertIsDisplayed()
            .assertTextEquals("CASA")

        composeRule.onNodeWithTag(LibrasTestTags.EXIT_FULLSCREEN_BUTTON).performClick()
        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT)
            .assertIsDisplayed()
            .assertTextEquals("CASA")
    }

    @Test
    fun sairDaTelaCheiaPeloBotaoVoltarPreservaAMensagemAtual() {
        var uiState by mutableStateOf(
            LibrasConnectUiState(
                connectionState = ConnectionState.Connected("Luva_Libras"),
                currentMessage = "OLÁ, TUDO BEM?",
                isFullscreen = true
            )
        )
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LibrasConnectTheme {
                LibrasConnectScreen(
                    uiState = uiState,
                    onToggleConnection = {},
                    onEnterFullscreen = { uiState = uiState.copy(isFullscreen = true) },
                    onExitFullscreen = { uiState = uiState.copy(isFullscreen = false) },
                    onAudioClick = {},
                    onOpenSimulator = {},
                    onDismissSimulator = {},
                    onSimulateMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag(LibrasTestTags.FULLSCREEN_OVERLAY).assertIsDisplayed()
        composeRule.onNodeWithTag(LibrasTestTags.FULLSCREEN_TRANSLATION_TEXT)
            .assertIsDisplayed()
            .assertTextEquals("OLÁ, TUDO BEM?")

        composeRule.runOnIdle {
            backDispatcher?.onBackPressed()
        }

        composeRule.onNodeWithTag(LibrasTestTags.TRANSLATION_TEXT)
            .assertIsDisplayed()
            .assertTextEquals("OLÁ, TUDO BEM?")
    }

    @Test
    fun exibeRotulosCorretosParaEstadosDeConexao() {
        var connectionState by mutableStateOf<ConnectionState>(ConnectionState.Disconnected)

        composeRule.setContent {
            LibrasConnectTheme {
                LibrasConnectScreen(
                    uiState = LibrasConnectUiState(connectionState = connectionState),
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

        composeRule.onNodeWithText("Desconectado").assertIsDisplayed()

        composeRule.runOnIdle { connectionState = ConnectionState.Scanning }
        composeRule.onNodeWithText("Buscando...").assertIsDisplayed()

        composeRule.runOnIdle { connectionState = ConnectionState.Connecting }
        composeRule.onNodeWithText("Conectando...").assertIsDisplayed()

        composeRule.runOnIdle { connectionState = ConnectionState.Connected("Luva_Libras") }
        composeRule.onNodeWithText("Conectado").assertIsDisplayed()

        composeRule.runOnIdle { connectionState = ConnectionState.Error("Falha") }
        composeRule.onNodeWithText("Erro na conexão").assertIsDisplayed()
    }

    @Test
    fun interacoesDosBotoesPrincipaisDisparamCallbacksEsperados() {
        var toggleCount = 0
        var audioCount = 0
        var simulatorOpened = false

        composeRule.setContent {
            LibrasConnectTheme {
                LibrasConnectScreen(
                    uiState = LibrasConnectUiState(
                        connectionState = ConnectionState.Connected("Luva_Libras"),
                        currentMessage = "A"
                    ),
                    onToggleConnection = { toggleCount++ },
                    onEnterFullscreen = {},
                    onExitFullscreen = {},
                    onAudioClick = { audioCount++ },
                    onOpenSimulator = { simulatorOpened = true },
                    onDismissSimulator = {},
                    onSimulateMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag(LibrasTestTags.BLUETOOTH_BUTTON).performClick()
        composeRule.onNodeWithTag(LibrasTestTags.AUDIO_BUTTON).performClick()
        composeRule.onNodeWithTag(LibrasTestTags.CONNECTION_STATUS_PILL).performTouchInput {
            longClick()
        }

        assertEquals(1, toggleCount)
        assertEquals(1, audioCount)
        assertTrue(simulatorOpened)
    }
}
