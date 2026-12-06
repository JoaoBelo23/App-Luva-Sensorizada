package com.librasconnect.presentation.catalog

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librasconnect.domain.model.LibrasCategory
import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.player.VideoPlaybackState
import com.librasconnect.platform.storage.AndroidLibrasMediaStorage
import com.librasconnect.presentation.components.LibrasInlineVideoSection
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun LibrasCatalogRoute(
    viewModel: LibrasCatalogViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingSign by remember { mutableStateOf<LibrasSign?>(null) }
    var addingVariantToSign by remember { mutableStateOf<LibrasSign?>(null) }
    var deletingSign by remember { mutableStateOf<LibrasSign?>(null) }

    LibrasCatalogScreen(
        uiState = uiState,
        platformPlayerInstance = viewModel.platformPlayerInstance,
        onSelectCategory = viewModel::onSelectCategory,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onOpenCreateSign = {
            viewModel.onClearMessages()
            showCreateDialog = true
        },
        onPlaySign = viewModel::onPlaySign,
        onSelectPlaybackVariant = viewModel::onSelectPlaybackVariant,
        onTogglePlayPause = viewModel::onTogglePlayPause,
        onReplayVideo = viewModel::onReplayVideo,
        onClosePlayer = viewModel::onClosePlayer,
        onEditSign = { sign ->
            viewModel.onClearMessages()
            editingSign = sign
        },
        onAddVariant = { sign ->
            viewModel.onClearMessages()
            addingVariantToSign = sign
        },
        onSetPrimaryVariant = viewModel::onSetPrimaryVariant,
        onToggleSignActive = viewModel::onToggleSignActive,
        onRequestDeleteSign = { sign -> deletingSign = sign },
        modifier = modifier
    )

    if (showCreateDialog) {
        CreateSignDialog(
            categories = uiState.categories,
            initialCategoryId = uiState.selectedCategoryId ?: uiState.categories.firstOrNull()?.id,
            isSaving = uiState.isSaving,
            errorMessage = uiState.errorMessage,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, desc, catId, expressions, variantLabel, uri ->
                val source = AndroidLibrasMediaStorage.sourceFromUri(context, uri)
                viewModel.onCreateSign(
                    title = title,
                    description = desc,
                    categoryId = catId,
                    rawExpressions = expressions,
                    variantLabel = variantLabel,
                    videoSource = source,
                    onSuccess = { showCreateDialog = false }
                )
            }
        )
    }

    editingSign?.let { sign ->
        EditSignDialog(
            sign = sign,
            categories = uiState.categories,
            isSaving = uiState.isSaving,
            errorMessage = uiState.errorMessage,
            onDismiss = { editingSign = null },
            onConfirm = { title, desc, catId, isActive, expressions ->
                viewModel.onUpdateSign(
                    signId = sign.id,
                    title = title,
                    description = desc,
                    categoryId = catId,
                    isActive = isActive,
                    rawExpressions = expressions,
                    onSuccess = { editingSign = null }
                )
            }
        )
    }

    addingVariantToSign?.let { sign ->
        AddVideoVariantDialog(
            signTitle = sign.title,
            isSaving = uiState.isSaving,
            errorMessage = uiState.errorMessage,
            onDismiss = { addingVariantToSign = null },
            onConfirm = { variantLabel, makePrimary, uri ->
                val source = AndroidLibrasMediaStorage.sourceFromUri(context, uri)
                viewModel.onAddVariantToSign(
                    signId = sign.id,
                    variantLabel = variantLabel,
                    makePrimary = makePrimary,
                    videoSource = source,
                    onSuccess = { addingVariantToSign = null }
                )
            }
        )
    }

    deletingSign?.let { sign ->
        AlertDialog(
            onDismissRequest = { deletingSign = null },
            title = { Text("Remover sinal") },
            text = {
                Text(
                    "Deseja excluir o sinal \"${sign.title}\" e suas gravações locais?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onDeleteSign(sign.id)
                        deletingSign = null
                    }
                ) {
                    Text("Excluir", color = LibrasColors.ErrorDot)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSign = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibrasCatalogScreen(
    uiState: LibrasCatalogUiState,
    platformPlayerInstance: Any?,
    onSelectCategory: (Long?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenCreateSign: () -> Unit,
    onPlaySign: (LibrasSign) -> Unit,
    onSelectPlaybackVariant: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onReplayVideo: () -> Unit,
    onClosePlayer: () -> Unit,
    onEditSign: (LibrasSign) -> Unit,
    onAddVariant: (LibrasSign) -> Unit,
    onSetPrimaryVariant: (Long, Long) -> Unit,
    onToggleSignActive: (LibrasSign) -> Unit,
    onRequestDeleteSign: (LibrasSign) -> Unit,
    listState: LazyListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() },
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = LibrasColors.ScreenBackground
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "catalog_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Catálogo em Libras",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = LibrasColors.PrimaryInk
                        )
                        Text(
                            text = "Sinais clínicos e expressões em português",
                            style = MaterialTheme.typography.bodySmall,
                            color = LibrasColors.SecondaryInk
                        )
                    }

                    Button(
                        onClick = onOpenCreateSign,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LibrasColors.AudioButtonContainer,
                            contentColor = LibrasColors.AudioButtonContent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Novo sinal")
                    }
                }
            }

            item(key = "catalog_search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Buscar por sinal ou expressão...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "catalog_categories") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Todas") }
                    )
                    uiState.categories.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategoryId == category.id,
                            onClick = { onSelectCategory(category.id) },
                            label = { Text(category.name) }
                        )
                    }
                }
            }

            uiState.feedbackMessage?.let { msg ->
                item(key = "catalog_feedback") {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.ConnectedDot
                    )
                }
            }

            val signs = uiState.filteredSigns
            if (signs.isEmpty()) {
                item(key = "catalog_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = LibrasColors.SoftSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Nenhum sinal cadastrado neste filtro.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = LibrasColors.PrimaryInk
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Toque em \"Novo sinal\" para importar um vídeo MP4 e associar expressões em português.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LibrasColors.SecondaryInk
                            )
                        }
                    }
                }
            } else {
                val activeSignId = uiState.selectedSignForPlayback?.id
                    ?.takeIf { uiState.playbackState.hasActiveSelection }

                items(
                    items = signs,
                    key = { sign -> "sign_${sign.id}" }
                ) { sign ->
                    val isVideoOpen = activeSignId == sign.id
                    CatalogSignItemCard(
                        sign = sign,
                        isVideoOpen = isVideoOpen,
                        playbackState = if (isVideoOpen) uiState.playbackState else null,
                        platformPlayerInstance = if (isVideoOpen) platformPlayerInstance else null,
                        onPlay = { onPlaySign(sign) },
                        onClosePlayer = onClosePlayer,
                        onSelectPlaybackVariant = onSelectPlaybackVariant,
                        onTogglePlayPause = onTogglePlayPause,
                        onReplayVideo = onReplayVideo,
                        onEdit = { onEditSign(sign) },
                        onAddVariant = { onAddVariant(sign) },
                        onSetPrimaryVariant = { videoId -> onSetPrimaryVariant(sign.id, videoId) },
                        onToggleActive = { onToggleSignActive(sign) },
                        onDelete = { onRequestDeleteSign(sign) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogSignItemCard(
    sign: LibrasSign,
    isVideoOpen: Boolean,
    playbackState: VideoPlaybackState?,
    platformPlayerInstance: Any?,
    onPlay: () -> Unit,
    onClosePlayer: () -> Unit,
    onSelectPlaybackVariant: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onReplayVideo: () -> Unit,
    onEdit: () -> Unit,
    onAddVariant: () -> Unit,
    onSetPrimaryVariant: (Long) -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_sign_card_${sign.id}"),
        shape = RoundedCornerShape(20.dp),
        color = LibrasColors.SoftSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sign.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LibrasColors.PrimaryInk
                    )
                    Text(
                        text = "${sign.categoryName ?: "Sem categoria"} • ${sign.videos.size} gravação(ões)",
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.SecondaryInk
                    )
                }

                Switch(
                    checked = sign.isActive,
                    onCheckedChange = { onToggleActive() }
                )
            }

            if (!sign.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = sign.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibrasColors.SecondaryInk
                )
            }

            if (sign.aliases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Expressões reconhecidas:",
                    style = MaterialTheme.typography.labelSmall,
                    color = LibrasColors.SecondaryInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sign.aliases.forEach { alias ->
                        AssistChip(
                            onClick = onPlay,
                            label = { Text(alias.expression) }
                        )
                    }
                }
            }

            if (sign.videos.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Gravações (toque para definir como principal):",
                    style = MaterialTheme.typography.labelSmall,
                    color = LibrasColors.SecondaryInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sign.videos.forEachIndexed { idx, variant ->
                        val label = variant.variantLabel ?: "Gravação ${idx + 1}"
                        FilterChip(
                            selected = variant.isPrimary,
                            onClick = { onSetPrimaryVariant(variant.id) },
                            label = {
                                Text(if (variant.isPrimary) "$label (Principal)" else label)
                            }
                        )
                    }
                }
            }

            if (isVideoOpen && playbackState != null) {
                Spacer(modifier = Modifier.height(12.dp))
                LibrasInlineVideoSection(
                    playbackState = playbackState,
                    platformPlayerInstance = platformPlayerInstance,
                    availableVariants = sign.videos,
                    onTogglePlayPause = onTogglePlayPause,
                    onReplay = onReplayVideo,
                    onSelectVariant = onSelectPlaybackVariant,
                    modifier = Modifier.testTag(LibrasTestTags.VIDEO_PLAYER_CARD)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isVideoOpen) {
                    FilledTonalButton(
                        onClick = onClosePlayer,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = LibrasColors.TranslationPanelBackground,
                            contentColor = LibrasColors.PrimaryInk
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fechar vídeo")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onPlay,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = LibrasColors.AudioButtonContainer,
                            contentColor = LibrasColors.AudioButtonContent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Assistir")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onAddVariant) {
                        Icon(
                            imageVector = Icons.Default.VideoCall,
                            contentDescription = "Adicionar gravação",
                            tint = LibrasColors.SecondaryInk
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar sinal",
                            tint = LibrasColors.SecondaryInk
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Excluir sinal",
                            tint = LibrasColors.ErrorDot
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateSignDialog(
    categories: List<LibrasCategory>,
    initialCategoryId: Long?,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        description: String?,
        categoryId: Long,
        rawExpressions: String,
        variantLabel: String?,
        videoUri: Uri
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategoryId by remember {
        mutableStateOf(initialCategoryId ?: categories.firstOrNull()?.id ?: 1L)
    }
    var expressions by remember { mutableStateOf("") }
    var variantLabel by remember { mutableStateOf("") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedUri = uri
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Novo sinal em Libras") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título do sinal (ex.: Dor)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Categoria:",
                    style = MaterialTheme.typography.labelMedium,
                    color = LibrasColors.SecondaryInk
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = expressions,
                    onValueChange = { expressions = it },
                    label = { Text("Expressões em português (uma por linha)") },
                    placeholder = { Text("Estou com dor\nEstá doendo\nSinto dor") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = variantLabel,
                    onValueChange = { variantLabel = it },
                    label = { Text("Articulador / Gravação (opcional)") },
                    placeholder = { Text("Articulador 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Observação clínica (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { videoPicker.launch(arrayOf("video/mp4")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (selectedUri != null) {
                            "Vídeo MP4 selecionado (toque para trocar)"
                        } else {
                            "Selecionar vídeo MP4"
                        }
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.ErrorDot
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && title.isNotBlank() && selectedUri != null,
                onClick = {
                    val uri = selectedUri ?: return@Button
                    onConfirm(
                        title,
                        description.ifBlank { null },
                        selectedCategoryId,
                        expressions,
                        variantLabel.ifBlank { null },
                        uri
                    )
                }
            ) {
                Text(if (isSaving) "Salvando..." else "Salvar")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun EditSignDialog(
    sign: LibrasSign,
    categories: List<LibrasCategory>,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        description: String?,
        categoryId: Long,
        isActive: Boolean,
        rawExpressions: String
    ) -> Unit
) {
    var title by remember(sign.id) { mutableStateOf(sign.title) }
    var description by remember(sign.id) { mutableStateOf(sign.description.orEmpty()) }
    var selectedCategoryId by remember(sign.id) { mutableStateOf(sign.categoryId) }
    var isActive by remember(sign.id) { mutableStateOf(sign.isActive) }
    var expressions by remember(sign.id) {
        mutableStateOf(sign.aliases.joinToString("\n") { it.expression })
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Editar sinal") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título do sinal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = expressions,
                    onValueChange = { expressions = it },
                    label = { Text("Expressões alternativas (uma por linha)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição opcional") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isActive, onCheckedChange = { isActive = it })
                    Text("Sinal ativo para busca por voz")
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.ErrorDot
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && title.isNotBlank(),
                onClick = {
                    onConfirm(
                        title,
                        description.ifBlank { null },
                        selectedCategoryId,
                        isActive,
                        expressions
                    )
                }
            ) {
                Text(if (isSaving) "Salvando..." else "Salvar")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun AddVideoVariantDialog(
    signTitle: String,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (variantLabel: String?, makePrimary: Boolean, uri: Uri) -> Unit
) {
    var variantLabel by remember { mutableStateOf("") }
    var makePrimary by remember { mutableStateOf(false) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Nova gravação — $signTitle") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = variantLabel,
                    onValueChange = { variantLabel = it },
                    label = { Text("Identificação da gravação (ex.: Articulador 2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = makePrimary, onCheckedChange = { makePrimary = it })
                    Text("Definir como gravação principal")
                }

                OutlinedButton(
                    onClick = { videoPicker.launch(arrayOf("video/mp4")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (selectedUri != null) {
                            "Vídeo MP4 selecionado"
                        } else {
                            "Escolher arquivo MP4"
                        }
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LibrasColors.ErrorDot
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && selectedUri != null,
                onClick = {
                    val uri = selectedUri ?: return@Button
                    onConfirm(variantLabel.ifBlank { null }, makePrimary, uri)
                }
            ) {
                Text(if (isSaving) "Importando..." else "Adicionar")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
