package com.example.managerproject.data.undo

import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.repository.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import java.io.File

/**
 * Remembers the last deleted card so it can be restored ("Undo").
 *
 * It lives in the AppContainer (one instance for the whole app), because the card is
 * deleted on the Card Detail screen but the Undo snackbar is shown on the Board screen.
 * The shake gesture (accelerometer, see ShakeEffect in MainActivity) calls the same [undo].
 *
 * Work runs in the application scope, so it finishes even if the screen that
 * started it is already closed.
 */
class UndoDeleteManager(
    private val repository: TaskRepository,
    private val scope: CoroutineScope,
) {
    private val _lastDeleted = MutableStateFlow<CardEntity?>(null)

    /** The card that can still be restored, or null. */
    val lastDeleted: StateFlow<CardEntity?> = _lastDeleted.asStateFlow()

    /** DELETE the card, but keep a copy (and its photo file) for Undo. */
    fun delete(card: CardEntity) {
        // Only one Undo step: a previous pending card is now deleted for good
        val previous = _lastDeleted.getAndUpdate { card }
        if (previous != null && previous.id != card.id) deletePhoto(previous)
        scope.launch { repository.deleteCard(card) }
    }

    /** Puts the last deleted card back with the same id. Returns the card, or null if nothing to undo. */
    fun undo(): CardEntity? {
        val card = _lastDeleted.getAndUpdate { null } ?: return null
        scope.launch {
            // Fails only if its column was deleted meanwhile (foreign key): then drop the photo too
            runCatching { repository.restoreCard(card) }.onFailure { deletePhoto(card) }
        }
        return card
    }

    /** The Undo chance has passed (snackbar timed out): the photo file is not needed any more. */
    fun dismiss() {
        val card = _lastDeleted.getAndUpdate { null } ?: return
        deletePhoto(card)
    }

    private fun deletePhoto(card: CardEntity) {
        val path = card.photoPath ?: return
        scope.launch(Dispatchers.IO) { runCatching { File(path).delete() } }
    }
}
