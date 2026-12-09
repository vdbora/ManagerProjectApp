package com.example.managerproject.ui

import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.fakes.FakeTaskRepository
import com.example.managerproject.fakes.MainDispatcherRule
import com.example.managerproject.ui.boards.BoardDialog
import com.example.managerproject.ui.boards.BoardsViewModel
import com.example.managerproject.ui.boards.isSearchEmpty
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** BoardsViewModel with a fake repository: CRUD events and search produce the right UI state. */
@OptIn(ExperimentalCoroutinesApi::class)
class BoardsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeTaskRepository
    private lateinit var viewModel: BoardsViewModel

    @Before
    fun setUp() {
        repository = FakeTaskRepository()
        viewModel = BoardsViewModel(repository)
    }

    /** uiState uses WhileSubscribed, so a test has to collect it, like the screen does. */
    private fun kotlinx.coroutines.test.TestScope.collectState() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    @Test
    fun createBoard_addsBoardWithThreeDefaultColumns() = runTest {
        collectState()
        viewModel.showCreateDialog()
        viewModel.createBoard("Exam prep", "#7E57C2")

        val state = viewModel.uiState.value
        assertEquals(listOf("Exam prep"), state.boards.map { it.title })
        assertEquals(BoardDialog.None, state.dialog) // dialog closed after saving
        val statuses = repository.getColumns(state.boards.single().id).map { it.status }
        assertEquals(listOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE), statuses)
    }

    @Test
    fun createBoard_withBlankTitle_doesNothing() = runTest {
        collectState()
        viewModel.createBoard("   ", "#F0904A")
        assertTrue(viewModel.uiState.value.boards.isEmpty())
    }

    @Test
    fun search_filtersBoardsByTitle() = runTest {
        collectState()
        repository.createBoard("University project", "#F0904A")
        repository.createBoard("Home", "#F0904A")

        viewModel.onQueryChange("uni")
        assertEquals(listOf("University project"), viewModel.uiState.value.boards.map { it.title })

        viewModel.onQueryChange("nothing like this")
        assertTrue(viewModel.uiState.value.isSearchEmpty)
    }

    @Test
    fun renameAndDelete_updateTheList() = runTest {
        collectState()
        repository.createBoard("Old name", "#F0904A")
        val board = viewModel.uiState.value.boards.single()

        viewModel.renameBoard(board, "New name")
        assertEquals("New name", viewModel.uiState.value.boards.single().title)

        viewModel.deleteBoard(viewModel.uiState.value.boards.single())
        assertTrue(viewModel.uiState.value.boards.isEmpty())
        assertTrue(repository.columns.value.isEmpty()) // columns removed with the board
    }
}
