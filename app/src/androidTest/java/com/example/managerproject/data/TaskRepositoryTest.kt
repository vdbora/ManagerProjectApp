package com.example.managerproject.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.managerproject.data.local.AppDatabase
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.data.repository.OfflineTaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test: runs on the device / emulator against a real Room (SQLite) database.
 * The database is in memory, so it starts empty and is gone after each test
 * (the user's own boards are not touched).
 */
@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: OfflineTaskRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OfflineTaskRepository(db)
    }

    @After
    fun closeDb() = db.close()

    @Test
    fun createBoard_insertsBoardAndDefaultColumns() = runTest {
        val boardId = repository.createBoard("Thesis", "#F0904A")

        assertEquals("Thesis", repository.observeBoard(boardId).first()?.title)
        val columns = repository.getColumns(boardId)
        assertEquals(listOf("To Do", "In Progress", "Done"), columns.map { it.title })
        assertEquals(listOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE), columns.map { it.status })
    }

    @Test
    fun addUpdateCard_isReadBack() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val todo = repository.getColumns(boardId).first()

        val id = repository.addCard(CardEntity(columnId = todo.id, title = "Draft"))
        repository.updateCard(repository.getCard(id)!!.copy(title = "Final", description = "v2"))

        val card = repository.getCard(id)!!
        assertEquals("Final", card.title)
        assertEquals("v2", card.description)
    }

    @Test
    fun boardSummary_countsCardsAndDoneCards() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val (todo, _, done) = repository.getColumns(boardId)
        repository.addCard(CardEntity(columnId = todo.id, title = "A"))
        repository.addCard(CardEntity(columnId = todo.id, title = "B"))
        repository.addCard(CardEntity(columnId = done.id, title = "C"))

        val summary = repository.observeBoards().first().single()
        assertEquals(3, summary.cardCount)
        assertEquals(1, summary.doneCount)
    }

    @Test
    fun markDone_movesCardToTheDoneColumn() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val columns = repository.getColumns(boardId)
        val id = repository.addCard(CardEntity(columnId = columns.first().id, title = "Task"))

        assertTrue(repository.markDone(id))
        assertEquals(columns.last().id, repository.getCard(id)?.columnId)
    }

    @Test
    fun deleteBoard_cascadesToColumnsAndCards() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val todo = repository.getColumns(boardId).first()
        val cardId = repository.addCard(CardEntity(columnId = todo.id, title = "Task"))

        repository.deleteBoard(repository.observeBoard(boardId).first()!!)

        assertTrue(repository.getColumns(boardId).isEmpty()) // ForeignKey.CASCADE
        assertNull(repository.getCard(cardId))
    }

    @Test
    fun deleteAndRestoreCard_keepsTheSameId() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val todo = repository.getColumns(boardId).first()
        val card = repository.getCard(repository.addCard(CardEntity(columnId = todo.id, title = "Task")))!!

        repository.deleteCard(card)
        assertNull(repository.getCard(card.id))

        repository.restoreCard(card)
        assertEquals(card, repository.getCard(card.id))
    }

    @Test
    fun search_usesLikeOnTheTitle() = runTest {
        repository.createBoard("University project", "#F0904A")
        repository.createBoard("Groceries", "#F0904A")

        assertEquals(listOf("University project"), repository.observeBoards("versity").first().map { it.title })
        assertTrue(repository.observeBoards("zzz").first().isEmpty())
    }

    @Test
    fun dueQuery_skipsDoneAndArchivedCards() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val (todo, _, done) = repository.getColumns(boardId)
        val now = System.currentTimeMillis()
        val hour = 60 * 60 * 1000L
        repository.addCard(CardEntity(columnId = todo.id, title = "Due soon", dueDate = now + hour))
        repository.addCard(CardEntity(columnId = todo.id, title = "Due later", dueDate = now + 72 * hour))
        repository.addCard(CardEntity(columnId = done.id, title = "Already done", dueDate = now + hour))
        repository.addCard(CardEntity(columnId = todo.id, title = "Archived", dueDate = now + hour, isArchived = true))

        val due = repository.getCardsDueBetween(now, now + 24 * hour)
        assertEquals(listOf("Due soon"), due.map { it.title })
    }

    @Test
    fun deleteArchivedBefore_removesOnlyOldArchivedCards() = runTest {
        val boardId = repository.createBoard("Board", "#F0904A")
        val todo = repository.getColumns(boardId).first()
        val now = System.currentTimeMillis()
        val day = 24 * 60 * 60 * 1000L
        // Through the DAO: repository.addCard() would set updatedAt to "now"
        db.cardDao().insert(CardEntity(columnId = todo.id, title = "Old", isArchived = true, updatedAt = now - 40 * day))
        db.cardDao().insert(CardEntity(columnId = todo.id, title = "Recent", isArchived = true, updatedAt = now - day))
        db.cardDao().insert(CardEntity(columnId = todo.id, title = "Active", updatedAt = now - 40 * day))

        assertEquals(1, repository.deleteArchivedBefore(now - 30 * day))
        val left = db.cardDao().getCardsInColumn(todo.id).map { it.title }.sorted()
        assertEquals(listOf("Active", "Recent"), left)
    }
}
