package com.example.managerproject.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.managerproject.data.local.AppDatabase
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.repository.OfflineTaskRepository
import com.example.managerproject.data.undo.UndoDeleteManager
import com.example.managerproject.ui.boards.BoardsScreen
import com.example.managerproject.ui.boards.BoardsViewModel
import com.example.managerproject.ui.carddetail.CardDetailScreen
import com.example.managerproject.ui.carddetail.CardDetailViewModel
import com.example.managerproject.ui.cardedit.CardEditScreen
import com.example.managerproject.ui.cardedit.CardEditViewModel
import com.example.managerproject.ui.navigation.AppDestinations.Args
import com.example.managerproject.ui.theme.ManagerProjectTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests: the real screens and ViewModels on top of an in-memory Room database.
 * They find elements by testTag / text, click and type like a user, then check the result.
 */
@RunWith(AndroidJUnit4::class)
class AppUiTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: OfflineTaskRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = OfflineTaskRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun boards_createBoardThroughTheDialog() {
        compose.setContent {
            ManagerProjectTheme {
                BoardsScreen(onOpenBoard = {}, onOpenSettings = {}, viewModel = BoardsViewModel(repository))
            }
        }
        compose.onNodeWithText("No boards yet", substring = true, ignoreCase = true).assertExists()

        compose.onNodeWithTag("new_board_fab").performClick()
        // Empty name: confirming shows the validation error and creates nothing
        compose.onNodeWithTag("board_dialog_confirm").performClick()
        compose.onNodeWithText("Name is required").assertIsDisplayed()

        compose.onNodeWithTag("board_name_field").performTextInput("Mobile apps")
        compose.onNodeWithTag("board_dialog_confirm").performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTagExists("board_Mobile apps") }
        compose.onNodeWithTag("board_Mobile apps").assertIsDisplayed()
    }

    @Test
    fun cardEdit_validatesTitleThenSaves() {
        val (boardId, todoId) = runBlocking {
            val boardId = repository.createBoard("Board", "#F0904A")
            boardId to repository.getColumns(boardId).first().id
        }
        var closed = false
        val viewModel = CardEditViewModel(
            SavedStateHandle(mapOf(Args.BOARD_ID to boardId, Args.COLUMN_ID to todoId)),
            repository,
        )
        compose.setContent {
            ManagerProjectTheme {
                CardEditScreen(
                    onClose = { closed = true },
                    onTakePhoto = {},
                    photoFromCamera = null,
                    onPhotoConsumed = {},
                    viewModel = viewModel,
                )
            }
        }

        compose.onNodeWithTag("card_save_button").performClick()
        compose.onNodeWithText("Title is required").assertIsDisplayed()

        compose.onNodeWithTag("card_title_field").performTextInput("Record the video")
        compose.onNodeWithTag("card_save_button").performClick()

        compose.waitUntil(5_000) { closed }
        val cards = runBlocking { repository.getColumns(boardId).flatMap { db.cardDao().getCardsInColumn(it.id) } }
        assertEquals(listOf("Record the video"), cards.map { it.title })
    }

    @Test
    fun cardDetail_markDoneThenDelete() {
        val cardId = runBlocking {
            val boardId = repository.createBoard("Board", "#F0904A")
            repository.addCard(CardEntity(columnId = repository.getColumns(boardId).first().id, title = "Write report"))
        }
        var wentBack = false
        val viewModel = CardDetailViewModel(
            SavedStateHandle(mapOf(Args.CARD_ID to cardId)),
            repository,
            UndoDeleteManager(repository, CoroutineScope(Dispatchers.IO)),
        )
        compose.setContent {
            ManagerProjectTheme {
                CardDetailScreen(onBack = { wentBack = true }, onEdit = {}, viewModel = viewModel)
            }
        }
        compose.onNodeWithText("Write report").assertIsDisplayed()

        // UPDATE: the button changes to "Done" and becomes disabled
        compose.onNodeWithTag("mark_done").performClick()
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithTag("mark_done").assertIsNotEnabled() }.isSuccess }

        // DELETE with confirmation: the screen closes by itself
        compose.onNodeWithTag("delete_card").performClick()
        compose.onNodeWithTag("confirm_delete_card").performClick()
        compose.waitUntil(5_000) { wentBack }
        assertTrue(runBlocking { repository.getCard(cardId) } == null)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagExists(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
}
