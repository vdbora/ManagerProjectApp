package com.example.managerproject.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.example.managerproject.data.preferences.ThemeMode
import com.example.managerproject.data.preferences.UserPreferences
import com.example.managerproject.data.preferences.UserPreferencesRepository
import com.example.managerproject.work.CleanupWorker
import com.example.managerproject.work.DueDateReminderWorker
import com.example.managerproject.work.WorkScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val isLoading: Boolean = true,
    /** Result of the last "Check now", e.g. "Done · 2 cards due" (null = never run). */
    val checkStatus: String? = null,
    val cleanupStatus: String? = null,
)

/** Settings screen: shows the stored values, saves every change to DataStore, starts background work. */
class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val workScheduler: WorkScheduler,
) : ViewModel() {

    /** DataStore + the live state of the two one-time WorkManager jobs. */
    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        workScheduler.observeCheckNow(),
        workScheduler.observeCleanupNow(),
    ) { prefs, check, cleanup ->
        SettingsUiState(
            preferences = prefs,
            isLoading = false,
            checkStatus = check?.let {
                statusText(it) {
                    val count = it.outputData.getInt(DueDateReminderWorker.KEY_DUE_COUNT, 0)
                    if (count == 1) "1 card due within 24 h" else "$count cards due within 24 h"
                }
            },
            cleanupStatus = cleanup?.let {
                statusText(it) {
                    val cards = it.outputData.getInt(CleanupWorker.KEY_DELETED_CARDS, 0)
                    val photos = it.outputData.getInt(CleanupWorker.KEY_DELETED_PHOTOS, 0)
                    "removed $cards old cards, $photos unused photos"
                }
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) = save { setThemeMode(mode) }
    fun setShakeToUndo(enabled: Boolean) = save { setShakeToUndo(enabled) }
    fun setShakeSensitivity(value: Float) = save { setShakeSensitivity(value) }

    /** Saves the switch and starts / stops the daily WorkManager job. */
    fun setRemindersEnabled(enabled: Boolean) {
        save { setRemindersEnabled(enabled) }
        if (enabled) workScheduler.scheduleDailyReminders() else workScheduler.cancelDailyReminders()
    }

    fun checkRemindersNow() = workScheduler.checkRemindersNow()
    fun cleanupNow() = workScheduler.cleanupNow()

    private fun save(block: suspend UserPreferencesRepository.() -> Unit) {
        viewModelScope.launch { preferencesRepository.block() }
    }

    /** WorkInfo.State -> short text for the screen. */
    private fun statusText(info: WorkInfo, done: () -> String): String = when (info.state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> "Waiting…"
        WorkInfo.State.RUNNING -> "Running…"
        WorkInfo.State.SUCCEEDED -> "Done · ${done()}"
        WorkInfo.State.FAILED -> "Failed"
        WorkInfo.State.CANCELLED -> "Cancelled"
    }
}
