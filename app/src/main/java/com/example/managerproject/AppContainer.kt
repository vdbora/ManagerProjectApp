package com.example.managerproject

import android.content.Context
import com.example.managerproject.data.local.AppDatabase
import com.example.managerproject.data.repository.OfflineTaskRepository
import com.example.managerproject.data.repository.TaskRepository
import com.example.managerproject.data.undo.UndoDeleteManager
import kotlinx.coroutines.CoroutineScope

/**
 * Simple manual dependency injection: one place that creates the app's shared objects.
 * ViewModels get their dependencies from here (see AppViewModelProvider),
 * and tests can provide a different container with fake objects.
 */
interface AppContainer {
    val taskRepository: TaskRepository
    val undoDeleteManager: UndoDeleteManager
}

/** Real container used by the running app. */
class DefaultAppContainer(
    context: Context,
    private val applicationScope: CoroutineScope,
) : AppContainer {

    private val database: AppDatabase by lazy { AppDatabase.getDatabase(context) }

    // lazy: the database is only opened the first time the repository is used
    override val taskRepository: TaskRepository by lazy { OfflineTaskRepository(database) }

    // One shared instance: the Card Detail screen deletes, the Board screen offers Undo
    override val undoDeleteManager: UndoDeleteManager by lazy {
        UndoDeleteManager(taskRepository, applicationScope)
    }
}
