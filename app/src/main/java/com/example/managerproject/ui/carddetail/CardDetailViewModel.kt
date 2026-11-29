package com.example.managerproject.ui.carddetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.ColumnEntity
import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.data.repository.TaskRepository
import com.example.managerproject.data.undo.UndoDeleteManager
import com.example.managerproject.ui.navigation.AppDestinations
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CardDetailUiState(
    val card: CardEntity? = null,
    /** The column the card is in (decides the status colour). */
    val column: ColumnEntity? = null,
    /** All columns of the board, for "Move to…". */
    val columns: List<ColumnEntity> = emptyList(),
    val isLoading: Boolean = true,
    val showDeleteDialog: Boolean = false,
    val showMoveSheet: Boolean = false,
    /** True once the card no longer exists (deleted here or elsewhere): the screen closes. */
    val closeScreen: Boolean = false,
) {
    val isDone: Boolean get() = column?.status == TaskStatus.DONE
}

/** Data loaded from Room, before the dialog flags are added. */
private data class Loaded(val card: CardEntity?, val columns: List<ColumnEntity>)

/** UI-only flags (which dialog / sheet is open). */
private data class Overlays(val delete: Boolean = false, val move: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: TaskRepository,
    private val undoDeleteManager: UndoDeleteManager,
) : ViewModel() {

    private val cardId: Long = checkNotNull(savedStateHandle[AppDestinations.Args.CARD_ID])

    private val overlays = MutableStateFlow(Overlays())

    /**
     * READ: the card, then the columns of its board. flatMapLatest switches to the new
     * column list if the card moves, so the chips update straight away.
     */
    private val loaded = repository.observeCard(cardId).flatMapLatest { card ->
        if (card == null) {
            flowOf(Loaded(null, emptyList()))
        } else {
            flow {
                val boardId = repository.getColumn(card.columnId)?.boardId ?: AppDestinations.NO_ID
                emitAll(repository.observeColumns(boardId).map { Loaded(card, it) })
            }
        }
    }

    val uiState: StateFlow<CardDetailUiState> = combine(loaded, overlays) { data, ov ->
        CardDetailUiState(
            card = data.card,
            column = data.columns.firstOrNull { it.id == data.card?.columnId },
            columns = data.columns,
            isLoading = false,
            showDeleteDialog = ov.delete,
            showMoveSheet = ov.move,
            closeScreen = data.card == null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardDetailUiState())

    // ---------- Events ----------

    fun showMoveSheet(show: Boolean) = overlays.value.let { overlays.value = it.copy(move = show) }
    fun showDeleteDialog(show: Boolean) = overlays.value.let { overlays.value = it.copy(delete = show) }

    /** UPDATE: move the card to another column of the same board. */
    fun moveTo(columnId: Long) {
        showMoveSheet(false)
        val card = uiState.value.card ?: return
        if (card.columnId == columnId) return
        viewModelScope.launch { repository.moveCard(card.id, columnId) }
    }

    /** UPDATE: move the card to the board's Done column. */
    fun markDone() {
        viewModelScope.launch { repository.markDone(cardId) }
    }

    /**
     * DELETE through the UndoDeleteManager, so the Board screen can offer Undo.
     * The card Flow then emits null and the screen closes.
     */
    fun deleteCard() {
        showDeleteDialog(false)
        val card = uiState.value.card ?: return
        undoDeleteManager.delete(card)
    }
}
