package com.example.managerproject.data

import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.undo.UndoDeleteManager
import com.example.managerproject.fakes.FakeTaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Undo for a deleted card (used by the snackbar and by the shake gesture). */
@OptIn(ExperimentalCoroutinesApi::class)
class UndoDeleteManagerTest {

    private val repository = FakeTaskRepository()

    /** Runs launched coroutines straight away, so each line of a test sees the finished work. */
    private fun TestScope.eagerScope() = CoroutineScope(UnconfinedTestDispatcher(testScheduler))

    @Test
    fun deleteThenUndo_restoresTheSameCard() = runTest {
        val manager = UndoDeleteManager(repository, eagerScope())
        val id = repository.addCard(CardEntity(columnId = 1, title = "Task"))
        val card = repository.getCard(id)!!

        manager.delete(card)
        advanceUntilIdle()
        assertNull(repository.getCard(id))
        assertEquals(card, manager.lastDeleted.value)

        assertEquals(card, manager.undo())
        advanceUntilIdle()
        assertEquals(card, repository.getCard(id)) // same id, same data
        assertNull(manager.lastDeleted.value)
    }

    @Test
    fun undoWithNothingDeleted_returnsNull() = runTest {
        val manager = UndoDeleteManager(repository, eagerScope())
        assertNull(manager.undo())
    }

    @Test
    fun dismiss_makesTheDeleteFinal() = runTest {
        val manager = UndoDeleteManager(repository, eagerScope())
        val id = repository.addCard(CardEntity(columnId = 1, title = "Task"))
        manager.delete(repository.getCard(id)!!)
        advanceUntilIdle()

        manager.dismiss()

        assertNull(manager.undo())
        assertNull(repository.getCard(id))
    }

    @Test
    fun onlyTheLastDeleteCanBeUndone() = runTest {
        val manager = UndoDeleteManager(repository, eagerScope())
        val first = repository.getCard(repository.addCard(CardEntity(columnId = 1, title = "First")))!!
        val second = repository.getCard(repository.addCard(CardEntity(columnId = 1, title = "Second")))!!

        manager.delete(first)
        manager.delete(second)
        advanceUntilIdle()

        assertEquals("Second", manager.undo()?.title)
        assertNull(manager.undo())
    }
}
