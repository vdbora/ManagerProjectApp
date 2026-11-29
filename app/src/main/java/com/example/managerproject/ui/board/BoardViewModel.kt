package com.example.managerproject.ui.board

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.ColumnEntity
import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.data.repository.TaskRepository
import com.example.managerproject.data.undo.UndoDeleteManager
import com.example.managerproject.ui.navigation.AppDestinations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A column together with the cards that are in it. */
data class ColumnWithCards(
    val column: ColumnEntity,
    val cards: List<CardEntity>,
)

/** Which dialog is open on the Board screen. */
sealed interface ColumnDialog {
    data object None : ColumnDialog
    data object Add : ColumnDialog
    data class Delete(val column: ColumnWithCards) : ColumnDialog
}

data class BoardUiState(
    val boardTitle: String = "",
    val columns: List<ColumnWithCards> = emptyList(),
    val dialog: ColumnDialog = ColumnDialog.None,
    val isLoading: Boolean = true,
    /** True if the board was deleted while this screen was open. */
    val boardMissing: Boolean = false,
    /** A card of this board that was just deleted and can still be restored (Undo snackbar). */
    val undoCard: CardEntity? = null,
)

/**
 * State holder for one board.
 * The board id comes from the navigation route through SavedStateHandle,
 * so it is still available after rotation or process death.
 */
class BoardViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: TaskRepository,
    private val undoDeleteManager: UndoDeleteManager,
) : ViewModel() {

    val boardId: Long = checkNotNull(savedStateHandle[AppDestinations.Args.BOARD_ID])

    private val dialog = MutableStateFlow<ColumnDialog>(ColumnDialog.None)

    /**
     * Three Room queries + the dialog + the Undo holder combined into one state. Whenever a row
     * changes in the database, a new BoardUiState is produced automatically.
     */
    val uiState: StateFlow<BoardUiState> = combine(
        repository.observeBoard(boardId),
        repository.observeColumns(boardId),
        repository.observeCardsForBoard(boardId),
        dialog,
        undoDeleteManager.lastDeleted,
    ) { board, columns, cards, dialog, deleted ->
        val cardsByColumn = cards.groupBy { it.columnId }
        BoardUiState(
            boardTitle = board?.title.orEmpty(),
            columns = columns.map { ColumnWithCards(it, cardsByColumn[it.id].orEmpty()) },
            dialog = dialog,
            isLoading = false,
            boardMissing = board == null,
            // Only offer Undo here if the deleted card belonged to one of this board's columns
            undoCard = deleted?.takeIf { card -> columns.any { it.id == card.columnId } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BoardUiState())

    // ---------- Events ----------

    fun showAddColumn() { dialog.value = ColumnDialog.Add }
    fun showDeleteColumn(column: ColumnWithCards) { dialog.value = ColumnDialog.Delete(column) }
    fun dismissDialog() { dialog.value = ColumnDialog.None }

    /** CREATE a column at the end of the board. */
    fun addColumn(title: String, status: TaskStatus) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addColumn(boardId, title, status)
            dismissDialog()
        }
    }

    /** DELETE a column and its cards. */
    fun deleteColumn(column: ColumnEntity) {
        viewModelScope.launch {
            repository.deleteColumn(column)
            dismissDialog()
        }
    }

    /** Snackbar "Undo" pressed: put the card back (same id, same column, same photo). */
    fun undoDelete() { undoDeleteManager.undo() }

    /** Snackbar closed without Undo: the delete becomes final. */
    fun dismissUndo() { undoDeleteManager.dismiss() }
}
