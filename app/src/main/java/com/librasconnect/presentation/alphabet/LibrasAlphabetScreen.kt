package com.librasconnect.presentation.alphabet

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import com.librasconnect.presentation.components.LibrasVideoPlayerCard
import com.librasconnect.presentation.theme.LibrasColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LibrasAlphabetRoute(
    viewModel: LibrasAlphabetViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDescriptionDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val source = AndroidLibrasMediaStorage.sourceFromUri(context, uri)
            viewModel.onImportImage(uiState.selectedLetter, source)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val source = AndroidLibrasMediaStorage.sourceFromUri(context, uri)
            viewModel.onImportVideo(uiState.selectedLetter, source)
        }
    }

    LibrasAlphabetScreen(
        uiState = uiState,
        platformPlayerInstance = viewModel.platformPlayerInstance,
        onSelectLetter = viewModel::onSelectLetter,
        onPlayVideo = viewModel::onPlaySelectedLetterVideo,
        onTogglePlayPause = viewModel::onTogglePlayPause,
        onReplayVideo = viewModel::onReplayVideo,
        onImportImageClick = {
            imagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
        },
        onImportVideoClick = {
            videoPicker.launch(arrayOf("video/mp4"))
        },
        onRemoveImageClick = { viewModel.onRemoveImage(uiState.selectedLetter) },
        onRemoveVideoClick = { viewModel.onRemoveVideo(uiState.selectedLetter) },
        onEditDescriptionClick = { showDescriptionDialog = true },
        modifier = modifier
    )

    if (showDescriptionDialog) {
        val currentDesc = uiState.selectedEntry?.description.orEmpty()
        var draft by remember(uiState.selectedLetter) { mutableStateOf(currentDesc) }

        AlertDialog(
            onDismissRequest = { showDescriptionDialog = false },
            title = { Text("Descrição — Letra ${uiState.selectedLetter}") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Orientação visual opcional") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onUpdateDescription(
                            uiState.selectedLetter,
                            draft.ifBlank { null }
                        )
                        showDescriptionDialog = false
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDescriptionDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibrasAlphabetScreen(
    uiState: LibrasAlphabetUiState,
    platformPlayerInstance: Any?,
    onSelectLetter: (String) -> Unit,
    onPlayVideo: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onReplayVideo: () -> Unit,
    onImportImageClick: () -> Unit,
    onImportVideoClick: () -> Unit,
    onRemoveImageClick: () -> Unit,
    onRemoveVideoClick: () -> Unit,
    onEditDescriptionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = rememberLocalImageBitmap(uiState.selectedImageFile)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = LibrasColors.ScreenBackground
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Alfabeto Manual em Libras",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LibrasColors.PrimaryInk
                    )
                    Text(
                        text = "Consulta de A a Z independente do catálogo médico",
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                }
            }

            item {
                AlphabetSelectedLetterCard(
                    letter = uiState.selectedLetter,
                    entry = uiState.selectedEntry,
                    imageBitmap = imageBitmap,
                    uiState = uiState,
                    platformPlayerInstance = platformPlayerInstance,
                    onPlayVideo = onPlayVideo,
                    onTogglePlayPause = onTogglePlayPause,
                    onReplayVideo = onReplayVideo,
                    onImportImageClick = onImportImageClick,
                    onImportVideoClick = onImportVideoClick,
                    onRemoveImageClick = onRemoveImageClick,
                    onRemoveVideoClick = onRemoveVideoClick,
                    onEditDescriptionClick = onEditDescriptionClick
                )
            }

            item {
                Text(
                    text = "Selecione uma letra:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LibrasColors.PrimaryInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val entriesByLetter = uiState.entries.associateBy { it.letter }
                    LibrasAlphabetEntry.ALPHABET_LETTERS.forEach { letter ->
                        val entry = entriesByLetter[letter]
                        val hasMedia = !entry?.imagePath.isNullOrBlank() ||
                            !entry?.videoPath.isNullOrBlank()
                        val isSelected = letter == uiState.selectedLetter

                        AlphabetLetterTile(
                            letter = letter,
                            hasMedia = hasMedia,
                            isSelected = isSelected,
                            onClick = { onSelectLetter(letter) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlphabetSelectedLetterCard(
    letter: String,
    entry: LibrasAlphabetEntry?,
    imageBitmap: ImageBitmap?,
    uiState: LibrasAlphabetUiState,
    platformPlayerInstance: Any?,
    onPlayVideo: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onReplayVideo: () -> Unit,
    onImportImageClick: () -> Unit,
    onImportVideoClick: () -> Unit,
    onRemoveImageClick: () -> Unit,
    onRemoveVideoClick: () -> Unit,
    onEditDescriptionClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = LibrasColors.SoftSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Letra $letter",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = LibrasColors.PrimaryInk
                )

                TextButton(onClick = onEditDescriptionClick) {
                    Text(
                        text = if (entry?.description.isNullOrBlank()) {
                            "Adicionar descrição"
                        } else {
                            "Editar descrição"
                        }
                    )
                }
            }

            if (!entry?.description.isNullOrBlank()) {
                Text(
                    text = entry?.description.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LibrasColors.SecondaryInk
                )
            }

            val hasVideo = !entry?.videoPath.isNullOrBlank()
            val hasImage = imageBitmap != null

            if (hasVideo && uiState.playbackState.hasActiveSelection) {
                LibrasVideoPlayerCard(
                    playbackState = uiState.playbackState,
                    platformPlayerInstance = platformPlayerInstance,
                    onTogglePlayPause = onTogglePlayPause,
                    onReplay = onReplayVideo
                )
            } else if (hasVideo) {
                FilledTonalButton(
                    onClick = onPlayVideo,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = LibrasColors.AudioButtonContainer,
                        contentColor = LibrasColors.AudioButtonContent
                    )
                ) {
                    Text("Reproduzir vídeo da letra $letter")
                }
            }

            if (imageBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LibrasColors.TranslationPanelBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Representação em Libras da letra $letter",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }

            if (!hasVideo && !hasImage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LibrasColors.TranslationPanelBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sem imagem ou vídeo cadastrado para a letra $letter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onImportImageClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (hasImage) "Trocar imagem" else "Importar imagem")
                }

                OutlinedButton(
                    onClick = onImportVideoClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (hasVideo) "Trocar vídeo" else "Importar vídeo")
                }
            }

            if (hasImage || hasVideo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasImage) {
                        TextButton(onClick = onRemoveImageClick) {
                            Text("Remover imagem", color = LibrasColors.ErrorDot)
                        }
                    }
                    if (hasVideo) {
                        TextButton(onClick = onRemoveVideoClick) {
                            Text("Remover vídeo", color = LibrasColors.ErrorDot)
                        }
                    }
                }
            }

            uiState.feedbackMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.ConnectedDot
                )
            }
            uiState.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.ErrorDot
                )
            }
        }
    }
}

@Composable
private fun AlphabetLetterTile(
    letter: String,
    hasMedia: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) {
        LibrasColors.AudioButtonContainer
    } else {
        LibrasColors.SoftSurface
    }
    val textColor = if (isSelected) {
        LibrasColors.AudioButtonContent
    } else {
        LibrasColors.PrimaryInk
    }

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .then(
                if (hasMedia && !isSelected) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = LibrasColors.ConnectedDot,
                        shape = RoundedCornerShape(16.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        if (hasMedia) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) LibrasColors.AudioButtonContent else LibrasColors.ConnectedDot
                    )
            )
        }
    }
}

@Composable
private fun rememberLocalImageBitmap(file: File?): ImageBitmap? {
    var bitmap by remember(file?.absolutePath, file?.lastModified()) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(file?.absolutePath, file?.lastModified()) {
        bitmap = if (file == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    return bitmap
}
