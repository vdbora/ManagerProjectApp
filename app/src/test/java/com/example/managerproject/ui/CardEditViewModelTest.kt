package com.example.managerproject.ui

import androidx.lifecycle.SavedStateHandle
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.Priority
import com.example.managerproject.fakes.FakeTaskRepository
import com.example.managerproject.fakes.MainDispatcherRule
import com.example.managerproject.ui.cardedit.CardEditEvent
import com.example.managerproject.ui.cardedit.CardEditViewModel
import com.example.managerproject.ui.navigation.AppDestinations.Args
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The Add / Edit card form: validation, CREATE and UPDATE. */
@OptIn(ExperimentalCoroutinesApi::class)
class CardEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeTaskRepository
    private var boardId = 0L
    private var todoId = 0L
    private var doneId = 0L

    @Before
    fun setUp() = runTest {
        repository = FakeTaskRepository()
        boardId = repository.createBoard("Board", "#F0904A")
        val columns = repository.getColumns(boardId)
        todoId = columns.first().id
        doneId = columns.last().id
    }

    private fun newCardViewModel() = CardEditViewModel(
        SavedStateHandle(mapOf(Args.BOARD_ID to boardId, Args.COLUMN_ID to todoId)),
        repository,
    )

    @Test
    fun newCard_startsInTheChosenColumn() {
        val state = newCardViewModel().uiState.value
        assertFalse(state.isEditMode)
        assertEquals(todoId, state.form.columnId)
        assertEquals(3, state.columns.size)
    }

    @Test
    fun save_withEmptyTitle_showsErrorAndSavesNothing() {
        val viewModel = newCardViewModel()
        assertNull(viewModel.uiState.value.titleError) // no error before the first Save

        viewModel.save()

        assertEquals("Title is required", viewModel.uiState.value.titleError)
        assertTrue(repository.cards.value.isEmpty())
    }

    @Test
    fun save_validForm_createsCardAndSendsSavedEvent() = runTest {
        val viewModel = newCardViewModel()
        viewModel.onTitleChange("  Write tests  ")
        viewModel.onPriorityChange(Priority.HIGH)
        assertTrue(viewModel.uiState.value.hasChanges)

        viewModel.save()

        assertEquals(CardEditEvent.Saved, viewModel.events.first())
        val card = repository.cards.value.single()
        assertEquals("Write tests", card.title) // trimmed
        assertEquals(Priority.HIGH, card.priority)
        assertEquals(todoId, card.columnId)
    }

    @Test
    fun editCard_loadsItAndSavesChangesIncludingTheColumn() = runTest {
        val id = repository.addCard(CardEntity(columnId = todoId, title = "Old"))
        val viewModel = CardEditViewModel(SavedStateHandle(mapOf(Args.CARD_ID to id)), repository)
        assertTrue(viewModel.uiState.value.isEditMode)
        assertEquals("Old", viewModel.uiState.value.form.title)

        viewModel.onTitleChange("New")
        viewModel.onColumnChange(doneId)
        viewModel.save()

        val card = repository.getCard(id)!!
        assertEquals("New", card.title)
        assertEquals(doneId, card.columnId)
    }
}
