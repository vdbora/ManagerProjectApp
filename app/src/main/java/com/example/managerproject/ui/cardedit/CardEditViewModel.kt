package com.example.managerproject.ui.cardedit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.ColumnEntity
import com.example.managerproject.data.local.entity.Priority
import com.example.managerproject.data.photos.PhotoStorage
import com.example.managerproject.data.repository.TaskRepository
import com.example.managerproject.ui.navigation.AppDestinations
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The values typed into the form. */
data class CardForm(
    val title: String = "",
    val description: String = "",
    val columnId: Long = AppDestinations.NO_ID,
    val priority: Int = Priority.MEDIUM,
    val dueDate: Long? = null,
    val photoPath: String? = null,
)

data class CardEditUiState(
    val form: CardForm = CardForm(),
    /** Columns of the board, for the "Column" dropdown. */
    val columns: List<ColumnEntity> = emptyList(),
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    /** Errors are only shown after the user has pressed Save once. */
    val showErrors: Boolean = false,
    /** True when the form differs from what was loaded (used for "Discard changes?"). */
    val hasChanges: Boolean = false,
) {
    val titleError: String? get() = if (showErrors) validateCardTitle(form.title) else null
}

/** One-off events: they must happen once, not again after rotation. */
sealed interface CardEditEvent {
    data object Saved : CardEditEvent
}

const val MAX_CARD_TITLE = 60

/** Returns an error message for a card title, or null when it is valid. */
fun validateCardTitle(title: String): String? = when {
    title.isBlank() -> "Title is required"
    title.trim().length > MAX_CARD_TITLE -> "Title must be $MAX_CARD_TITLE characters or less"
    else -> null
}

/**
 * State holder for the Add / Edit card form.
 * New card: the route gives boardId + columnId. Edit: the route gives cardId.
 * The form lives here, so it survives rotation.
 */
class CardEditViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: TaskRepository,
) : ViewModel() {

    private val cardId: Long = savedStateHandle[AppDestinations.Args.CARD_ID] ?: AppDestinations.NO_ID
    private val boardIdArg: Long = savedStateHandle[AppDestinations.Args.BOARD_ID] ?: AppDestinations.NO_ID
    private val columnIdArg: Long = savedStateHandle[AppDestinations.Args.COLUMN_ID] ?: AppDestinations.NO_ID

    private val _uiState = MutableStateFlow(CardEditUiState(isEditMode = cardId != AppDestinations.NO_ID))
    val uiState: StateFlow<CardEditUiState> = _uiState.asStateFlow()

    // Channel = each event is delivered once to the screen
    private val _events = Channel<CardEditEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** The card as it was in the database (edit mode), kept so unchanged fields are not lost. */
    private var original: CardEntity? = null
    private var initialForm = CardForm()

    /** Photo files taken while this form was open (several if the user pressed Retake). */
    private val newPhotos = mutableSetOf<String>()
    private var saved = false

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val existing = if (cardId != AppDestinations.NO_ID) repository.getCard(cardId) else null
        original = existing
        val columnId = existing?.columnId ?: columnIdArg
        val boardId = repository.getColumn(columnId)?.boardId ?: boardIdArg
        val form = existing?.let {
            CardForm(it.title, it.description, it.columnId, it.priority, it.dueDate, it.photoPath)
        } ?: CardForm(columnId = columnId)
        initialForm = form
        _uiState.update {
            it.copy(form = form, columns = repository.getColumns(boardId), isLoading = false)
        }
    }

    // ---------- Events from the form ----------

    fun onTitleChange(value: String) = updateForm { it.copy(title = value) }
    fun onDescriptionChange(value: String) = updateForm { it.copy(description = value) }
    fun onColumnChange(columnId: Long) = updateForm { it.copy(columnId = columnId) }
    fun onPriorityChange(priority: Int) = updateForm { it.copy(priority = priority) }
    fun onDueDateChange(dueDate: Long?) = updateForm { it.copy(dueDate = dueDate) }

    /** Called with the path of a photo taken on the Camera screen, or null to remove it. */
    fun onPhotoChange(path: String?) {
        if (path != null) newPhotos += path
        updateForm { it.copy(photoPath = path) }
    }

    private fun updateForm(change: (CardForm) -> CardForm) {
        _uiState.update { state ->
            val newForm = change(state.form)
            state.copy(form = newForm, hasChanges = newForm != initialForm)
        }
    }

    /** CREATE (new card) or UPDATE (existing card), then tell the screen to close. */
    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        if (validateCardTitle(state.form.title) != null) {
            _uiState.update { it.copy(showErrors = true) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val f = state.form
            val base = original
            if (base == null) {
                repository.addCard(
                    CardEntity(
                        columnId = f.columnId,
                        title = f.title.trim(),
                        description = f.description.trim(),
                        priority = f.priority,
                        dueDate = f.dueDate,
                        photoPath = f.photoPath,
                    )
                )
            } else {
                // A card that changes column goes to the bottom of the new column
                if (f.columnId != base.columnId) repository.moveCard(base.id, f.columnId)
                val moved = repository.getCard(base.id) ?: base
                repository.updateCard(
                    moved.copy(
                        title = f.title.trim(),
                        description = f.description.trim(),
                        priority = f.priority,
                        dueDate = f.dueDate,
                        photoPath = f.photoPath,
                    )
                )
            }
            // Delete photo files that are no longer used: the old photo if it was replaced
            // or removed, and extra photos from "Retake"
            saved = true
            (newPhotos + listOfNotNull(base?.photoPath))
                .filter { it != f.photoPath }
                .forEach(PhotoStorage::delete)
            _events.send(CardEditEvent.Saved)
        }
    }

    /**
     * Called when the ViewModel is destroyed (the form closed, NOT on rotation).
     * If the form was cancelled, the photos taken here belong to no card: delete them.
     */
    override fun onCleared() {
        if (!saved) newPhotos.forEach(PhotoStorage::delete)
    }
}
