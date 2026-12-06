package com.librasconnect.presentation.catalog

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasConnectTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibrasCatalogScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun abrirReproduzirEFecharVideoRenderizaDentroDoCardEPreservaPosicaoDeRolagem() {
        val categories = listOf(LibrasCategory(1L, "Sintomas", null, 1))
        val signs = (1L..15L).map { id ->
            LibrasSign(
                id = id,
                title = "Sinal $id",
                normalizedTitle = "sinal $id",
                description = "Descrição $id",
                categoryId = 1L,
                categoryName = "Sintomas",
                isActive = true,
                videos = listOf(
                    LibrasVideo(
                        id = id * 100L,
                        signId = id,
                        variantLabel = "Articulador 1",
                        videoPath = "catalog/videos/sinal_$id.mp4",
                        thumbnailPath = null,
                        isPrimary = true,
                        displayOrder = 1,
                        isActive = true,
                        createdAt = 1L,
                        updatedAt = 1L
                    )
                ),
                createdAt = 1L,
                updatedAt = 1L
            )
        }

        val listState = LazyListState()
        var uiState by mutableStateOf(
            LibrasCatalogUiState(
                categories = categories,
                signs = signs
            )
        )

        composeRule.setContent {
            LibrasConnectTheme {
                LibrasCatalogScreen(
                    uiState = uiState,
                    platformPlayerInstance = null,
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onOpenCreateSign = {},
                    onPlaySign = { selected ->
                        uiState = uiState.copy(
                            selectedSignForPlayback = selected,
                            playbackState = VideoPlaybackState(
                                activeVideoId = selected.videos.first().id,
                                activeRelativePath = selected.videos.first().videoPath,
                                signTitle = selected.title,
                                isPlaying = true
                            )
                        )
                    },
                    onSelectPlaybackVariant = {},
                    onTogglePlayPause = {},
                    onReplayVideo = {},
                    onClosePlayer = {
                        uiState = uiState.copy(
                            selectedSignForPlayback = null,
                            playbackState = VideoPlaybackState()
                        )
                    },
                    onEditSign = {},
                    onAddVariant = {},
                    onSetPrimaryVariant = { _, _ -> },
                    onToggleSignActive = {},
                    onRequestDeleteSign = {},
                    listState = listState
                )
            }
        }

        composeRule.runOnIdle {
            runBlocking {
                // Posiciona a lista mais abaixo (item de indice 10)
                listState.scrollToItem(index = 10, scrollOffset = 24)
            }
        }

        val expectedIndex = listState.firstVisibleItemIndex
        val expectedOffset = listState.firstVisibleItemScrollOffset

        val targetSign = signs[8] // "Sinal 9", visivel na janela rolada
        composeRule.runOnIdle {
            uiState = uiState.copy(
                selectedSignForPlayback = targetSign,
                playbackState = VideoPlaybackState(
                    activeVideoId = targetSign.videos.first().id,
                    activeRelativePath = targetSign.videos.first().videoPath,
                    signTitle = targetSign.title,
                    isPlaying = true
                )
            )
        }

        // O video deve estar DENTRO do proprio card do sinal selecionado
        composeRule.onNode(
            hasTestTag(LibrasTestTags.VIDEO_PLAYER_CARD) and
                hasAnyAncestor(hasTestTag("catalog_sign_card_${targetSign.id}"))
        ).assertIsDisplayed()

        // A posicao de rolagem nao volta ao topo nem se desloca
        assertEquals(expectedIndex, listState.firstVisibleItemIndex)
        assertEquals(expectedOffset, listState.firstVisibleItemScrollOffset)

        // Fecha o video pelo botao do proprio card e preserva a rolagem
        composeRule.onNodeWithText("Fechar vídeo").performClick()
        composeRule.waitForIdle()

        assertEquals(expectedIndex, listState.firstVisibleItemIndex)
        assertEquals(expectedOffset, listState.firstVisibleItemScrollOffset)
    }
}
