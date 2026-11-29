package com.example.managerproject.ui.carddetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.ColumnEntity
import com.example.managerproject.ui.AppViewModelProvider
import com.example.managerproject.ui.components.Formatters
import com.example.managerproject.ui.components.PriorityLabel
import com.example.managerproject.ui.theme.statusColors
import java.io.File

/** Details of one card, with Move / Mark done / Edit / Delete. */
@Composable
fun CardDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: CardDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The card was deleted: go back to the board
    LaunchedEffect(uiState.closeScreen) {
        if (uiState.closeScreen) onBack()
    }

    CardDetailContent(
        uiState = uiState,
        onBack = onBack,
        onEdit = { uiState.card?.let { onEdit(it.id) } },
        onDelete = { viewModel.showDeleteDialog(true) },
        onMove = { viewModel.showMoveSheet(true) },
        onMarkDone = viewModel::markDone,
    )

    if (uiState.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showDeleteDialog(false) },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete this card?") },
            text = { Text("\"${uiState.card?.title}\" will be removed from the board.") },
            confirmButton = {
                TextButton(onClick = viewModel::deleteCard, modifier = Modifier.testTag("confirm_delete_card")) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.showDeleteDialog(false) }) { Text("Cancel") } },
        )
    }

    if (uiState.showMoveSheet) {
        MoveToSheet(
            columns = uiState.columns,
            currentColumnId = uiState.card?.columnId,
            onSelect = viewModel::moveTo,
            onDismiss = { viewModel.showMoveSheet(false) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailContent(
    uiState: CardDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onMarkDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Card") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit card") }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_card")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete card")
                    }
                },
            )
        },
    ) { innerPadding ->
        val card = uiState.card ?: return@Scaffold
        var photoFullScreen by rememberSaveable { mutableStateOf(false) }

        BoxWithConstraints(Modifier.padding(innerPadding).fillMaxSize()) {
            if (maxWidth >= 600.dp) {
                // Landscape / wide: photo on the left, details on the right (two panes)
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    PhotoPane(card, onEdit, { photoFullScreen = true }, Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState())) {
                        Details(uiState, card, onMove, onMarkDone)
                    }
                }
            } else {
                // Portrait: everything stacked in one scrolling column
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    PhotoPane(card, onEdit, { photoFullScreen = true }, Modifier.fillMaxWidth().aspectRatio(16f / 10f))
                    Spacer(Modifier.height(16.dp))
                    Details(uiState, card, onMove, onMarkDone)
                }
            }
        }

        if (photoFullScreen && card.photoPath != null) {
            FullScreenPhoto(card.photoPath, onDismiss = { photoFullScreen = false })
        }
    }
}

/** The card's photo, or a placeholder that leads to the edit form to add one. */
@Composable
private fun PhotoPane(card: CardEntity, onAddPhoto: () -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = modifier) {
        if (card.photoPath != null) {
            AsyncImage(
                model = File(card.photoPath),
                contentDescription = "Photo attached to ${card.title}. Tap to open full screen.",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).clickable(onClick = onOpen),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().clickable(onClick = onAddPhoto),
            ) {
                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text("No photo — tap to add one", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Title, status / priority / due chips, description, dates and the action buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(uiState: CardDetailUiState, card: CardEntity, onMove: () -> Unit, onMarkDone: () -> Unit) {
    val column = uiState.column
    Text(card.title, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(12.dp))

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (column != null) {
            val colors = MaterialTheme.statusColors.of(column.status)
            AssistChip(
                onClick = onMove,
                label = { Text(column.title) },
                leadingIcon = { Box(Modifier.size(10.dp).background(colors.main, CircleShape)) },
                colors = AssistChipDefaults.assistChipColors(containerColor = colors.container, labelColor = colors.onContainer),
                border = null,
            )
        }
        AssistChip(onClick = {}, label = { PriorityLabel(card.priority) })
        card.dueDate?.let { due ->
            val overdue = !uiState.isDone && Formatters.isOverdue(due)
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        (if (overdue) "Overdue " else "Due ") + Formatters.longDate(due),
                        color = if (overdue) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                },
            )
        }
    }

    Spacer(Modifier.height(16.dp))
    Text("Description", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    Text(card.description.ifBlank { "No description" }, style = MaterialTheme.typography.bodyLarge)

    Spacer(Modifier.height(16.dp))
    Text(
        "Created ${Formatters.shortDate(card.createdAt)} · Updated ${Formatters.shortDate(card.updatedAt)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(Modifier.height(24.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onMove, modifier = Modifier.weight(1f)) {
            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Move to…")
        }
        FilledTonalButton(
            onClick = onMarkDone,
            enabled = !uiState.isDone,
            modifier = Modifier.weight(1f).testTag("mark_done"),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (uiState.isDone) "Done" else "Mark done")
        }
    }
}

/** Bottom sheet listing the board's columns; the current one has a tick. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveToSheet(
    columns: List<ColumnEntity>,
    currentColumnId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            "Move to column",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        columns.forEach { column ->
            val colors = MaterialTheme.statusColors.of(column.status)
            ListItem(
                headlineContent = { Text(column.title) },
                leadingContent = { Box(Modifier.size(12.dp).background(colors.main, CircleShape)) },
                trailingContent = {
                    if (column.id == currentColumnId) Icon(Icons.Filled.Check, contentDescription = "Current column")
                },
                modifier = Modifier.clickable { onSelect(column.id) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Shows the photo over the whole screen; tap ✕ or Back to close. */
@Composable
private fun FullScreenPhoto(path: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = File(path),
                contentDescription = "Card photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close photo", tint = Color.White)
            }
        }
    }
}
