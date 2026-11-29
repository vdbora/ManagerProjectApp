package com.example.managerproject.ui.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.managerproject.ui.AppViewModelProvider
import com.example.managerproject.ui.components.TaskCard
import com.example.managerproject.ui.theme.statusColors

/**
 * One board: its columns side by side, each with its own list of cards.
 */
@Composable
fun BoardScreen(
    onBack: () -> Unit,
    onOpenCard: (Long) -> Unit,
    onAddCard: (columnId: Long) -> Unit,
    viewModel: BoardViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // A card of this board was deleted: offer Undo. Keyed by the card id, so it shows once per delete.
    val undoCard = uiState.undoCard
    LaunchedEffect(undoCard?.id) {
        if (undoCard == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Card \"${undoCard.title}\" deleted",
            actionLabel = "Undo",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> viewModel.undoDelete()
            SnackbarResult.Dismissed -> viewModel.dismissUndo()
        }
    }

    // If the board no longer exists (deleted elsewhere), leave the screen
    LaunchedEffect(uiState.boardMissing) {
        if (uiState.boardMissing) onBack()
    }

    BoardContent(
        uiState = uiState,
        onBack = onBack,
        onOpenCard = onOpenCard,
        onAddCard = onAddCard,
        onAddColumn = viewModel::showAddColumn,
        onDeleteColumn = viewModel::showDeleteColumn,
        snackbarHostState = snackbarHostState,
    )

    when (val dialog = uiState.dialog) {
        ColumnDialog.None -> Unit
        ColumnDialog.Add -> AddColumnDialog(onConfirm = viewModel::addColumn, onDismiss = viewModel::dismissDialog)
        is ColumnDialog.Delete -> DeleteColumnDialog(
            column = dialog.column,
            onConfirm = { viewModel.deleteColumn(dialog.column.column) },
            onDismiss = viewModel::dismissDialog,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardContent(
    uiState: BoardUiState,
    onBack: () -> Unit,
    onOpenCard: (Long) -> Unit,
    onAddCard: (Long) -> Unit,
    onAddColumn: () -> Unit,
    onDeleteColumn: (ColumnWithCards) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var menuOpen by remember { mutableStateOf(false) }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(uiState.boardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Board options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Add column") },
                                leadingIcon = { Icon(Icons.Filled.ViewColumn, contentDescription = null) },
                                onClick = { menuOpen = false; onAddColumn() },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        // BoxWithConstraints tells us how wide the screen is, so the column width can adapt
        BoxWithConstraints(Modifier.padding(innerPadding).fillMaxSize()) {
            val columnWidth = columnWidthFor(maxWidth)
            LazyRow(
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("board_columns"),
            ) {
                items(uiState.columns, key = { it.column.id }) { column ->
                    BoardColumn(
                        column = column,
                        onOpenCard = onOpenCard,
                        onAddCard = { onAddCard(column.column.id) },
                        onDelete = { onDeleteColumn(column) },
                        modifier = Modifier.width(columnWidth).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/**
 * Narrow screen (phone portrait): one column fills most of the width and the edge
 * of the next one shows, hinting that the row can be swiped.
 * Wide screen (landscape / tablet): three columns fit side by side.
 */
private fun columnWidthFor(screenWidth: Dp): Dp =
    if (screenWidth < 600.dp) screenWidth - 56.dp
    else ((screenWidth - 16.dp * 2 - 12.dp * 2) / 3).coerceAtLeast(260.dp)

/** One column: coloured header, scrollable list of cards and an "Add card" button. */
@Composable
private fun BoardColumn(
    column: ColumnWithCards,
    onOpenCard: (Long) -> Unit,
    onAddCard: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.statusColors.of(column.column.status)
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        Column {
            // Coloured strip on top shows the status of the column
            Box(Modifier.fillMaxWidth().height(6.dp).background(colors.main))

            // Header: dot, name, card count, add and menu buttons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            ) {
                Box(Modifier.size(10.dp).background(colors.main, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(
                    column.column.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Surface(color = colors.container, contentColor = colors.onContainer, shape = CircleShape) {
                    Text(
                        "${column.cards.size}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onAddCard) {
                    Icon(Icons.Filled.Add, contentDescription = "Add card to ${column.column.title}")
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${column.column.title}")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Delete column") },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }

            // Each column scrolls on its own, so no card is ever cut off
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (column.cards.isEmpty()) {
                    item {
                        Text(
                            "No cards yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        )
                    }
                }
                items(column.cards, key = { it.id }) { card ->
                    TaskCard(card = card, status = column.column.status, onClick = { onOpenCard(card.id) })
                }
                item {
                    TextButton(onClick = onAddCard, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add card")
                    }
                }
            }
        }
    }
}
