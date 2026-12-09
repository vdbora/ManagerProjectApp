package com.example.managerproject.fakes

import com.example.managerproject.data.local.entity.BoardEntity
import com.example.managerproject.data.local.entity.BoardSummary
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.ColumnEntity
import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.data.repository.OfflineTaskRepository
import com.example.managerproject.data.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory TaskRepository for unit tests: no Room, no Android, very fast.
 * ViewModels only know the TaskRepository interface, so they cannot tell the difference.
 */
class FakeTaskRepository : TaskRepository {

    val boards = MutableStateFlow<List<BoardEntity>>(emptyList())
    val columns = MutableStateFlow<List<ColumnEntity>>(emptyList())
    val cards = MutableStateFlow<List<CardEntity>>(emptyList())
    private var nextId = 1L

    // ---------- Boards ----------

    override fun observeBoards(query: String): Flow<List<BoardSummary>> =
        combine(boards, columns, cards) { boards, columns, cards ->
            boards.filter { it.title.contains(query, ignoreCase = true) }.map { board ->
                val boardColumns = columns.filter { it.boardId == board.id }
                val boardCards = cards.filter { card -> boardColumns.any { it.id == card.columnId } }
                val doneIds = boardColumns.filter { it.status == TaskStatus.DONE }.map { it.id }
                BoardSummary(
                    board.id, board.title, board.colorHex, board.createdAt,
                    cardCount = boardCards.size,
                    doneCount = boardCards.count { it.columnId in doneIds },
                )
            }
        }

    override fun observeBoard(boardId: Long): Flow<BoardEntity?> = boards.map { list -> list.find { it.id == boardId } }

    override suspend fun createBoard(title: String, colorHex: String): Long {
        val id = nextId++
        boards.update { it + BoardEntity(id = id, title = title, colorHex = colorHex) }
        OfflineTaskRepository.defaultColumns(id).forEach { column ->
            columns.update { it + column.copy(id = nextId++) }
        }
        return id
    }

    override suspend fun renameBoard(board: BoardEntity, newTitle: String) {
        boards.update { list -> list.map { if (it.id == board.id) it.copy(title = newTitle.trim()) else it } }
    }

    override suspend fun deleteBoard(board: BoardEntity) {
        val columnIds = columns.value.filter { it.boardId == board.id }.map { it.id }
        cards.update { list -> list.filterNot { it.columnId in columnIds } }
        columns.update { list -> list.filterNot { it.boardId == board.id } }
        boards.update { list -> list.filterNot { it.id == board.id } }
    }

    // ---------- Columns ----------

    override fun observeColumns(boardId: Long): Flow<List<ColumnEntity>> =
        columns.map { list -> list.filter { it.boardId == boardId }.sortedBy { it.position } }

    override suspend fun getColumns(boardId: Long) = columns.value.filter { it.boardId == boardId }.sortedBy { it.position }

    override suspend fun getColumn(columnId: Long) = columns.value.find { it.id == columnId }

    override suspend fun addColumn(boardId: Long, title: String, status: TaskStatus): Long {
        val id = nextId++
        val position = columns.value.count { it.boardId == boardId }
        columns.update { it + ColumnEntity(id = id, boardId = boardId, title = title, status = status, position = position) }
        return id
    }

    override suspend fun deleteColumn(column: ColumnEntity) {
        cards.update { list -> list.filterNot { it.columnId == column.id } }
        columns.update { list -> list.filterNot { it.id == column.id } }
    }

    // ---------- Cards ----------

    override fun observeCardsForBoard(boardId: Long): Flow<List<CardEntity>> =
        combine(columns, cards) { columns, cards ->
            val ids = columns.filter { it.boardId == boardId }.map { it.id }
            cards.filter { it.columnId in ids }
        }

    override fun observeCard(cardId: Long): Flow<CardEntity?> = cards.map { list -> list.find { it.id == cardId } }

    override suspend fun getCard(cardId: Long) = cards.value.find { it.id == cardId }

    override suspend fun addCard(card: CardEntity): Long {
        val id = nextId++
        val position = cards.value.count { it.columnId == card.columnId }
        cards.update { it + card.copy(id = id, position = position) }
        return id
    }

    override suspend fun updateCard(card: CardEntity) {
        cards.update { list -> list.map { if (it.id == card.id) card else it } }
    }

    override suspend fun deleteCard(card: CardEntity) {
        cards.update { list -> list.filterNot { it.id == card.id } }
    }

    override suspend fun restoreCard(card: CardEntity) {
        cards.update { it + card }
    }

    override suspend fun moveCard(cardId: Long, toColumnId: Long) {
        cards.update { list -> list.map { if (it.id == cardId) it.copy(columnId = toColumnId) else it } }
    }

    override suspend fun markDone(cardId: Long): Boolean {
        val card = getCard(cardId) ?: return false
        val boardId = getColumn(card.columnId)?.boardId ?: return false
        val done = getColumns(boardId).firstOrNull { it.status == TaskStatus.DONE } ?: return false
        moveCard(cardId, done.id)
        return true
    }

    // ---------- Background work ----------

    override suspend fun getCardsDueBetween(from: Long, to: Long) =
        cards.value.filter { it.dueDate != null && it.dueDate in from..to }

    override suspend fun deleteArchivedBefore(time: Long): Int {
        val old = cards.value.filter { it.isArchived && it.updatedAt < time }
        cards.update { it - old.toSet() }
        return old.size
    }

    override suspend fun getAllPhotoPaths() = cards.value.mapNotNull { it.photoPath }
}
