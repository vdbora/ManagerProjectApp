package com.example.managerproject

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.managerproject.data.local.AppDatabase
import com.example.managerproject.data.preferences.UserPreferencesRepository
import com.example.managerproject.data.repository.OfflineTaskRepository
import com.example.managerproject.data.repository.TaskRepository
import com.example.managerproject.data.undo.UndoDeleteManager
import com.example.managerproject.work.WorkScheduler
import kotlinx.coroutines.CoroutineScope

/** One DataStore file (user_settings.preferences_pb) for the whole app. */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

/**
 * Simple manual dependency injection: one place that creates the app's shared objects.
 * ViewModels get their dependencies from here (see AppViewModelProvider),
 * and tests can provide a different container with fake objects.
 */
interface AppContainer {
    val taskRepository: TaskRepository
    val undoDeleteManager: UndoDeleteManager
    val userPreferencesRepository: UserPreferencesRepository
    val workScheduler: WorkScheduler
}

/** Real container used by the running app. */
class DefaultAppContainer(
    private val context: Context,
    private val applicationScope: CoroutineScope,
) : AppContainer {

    private val database: AppDatabase by lazy { AppDatabase.getDatabase(context) }

    // lazy: the database is only opened the first time the repository is used
    override val taskRepository: TaskRepository by lazy { OfflineTaskRepository(database) }

    // One shared instance: the Card Detail screen deletes, the Board screen offers Undo
    override val undoDeleteManager: UndoDeleteManager by lazy {
        UndoDeleteManager(taskRepository, applicationScope)
    }

    // Settings (theme, shake, reminders) stored with DataStore
    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context.dataStore)
    }

    // Background jobs (WorkManager): reminders and cleanup
    override val workScheduler: WorkScheduler by lazy { WorkScheduler(context) }
}
