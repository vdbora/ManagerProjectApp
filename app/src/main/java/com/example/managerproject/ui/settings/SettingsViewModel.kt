package com.example.managerproject.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.managerproject.data.preferences.ThemeMode
import com.example.managerproject.data.preferences.UserPreferences
import com.example.managerproject.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val isLoading: Boolean = true,
)

/** Settings screen: shows the stored values and saves every change to DataStore. */
class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = preferencesRepository.preferences
        .map { SettingsUiState(preferences = it, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) = save { setThemeMode(mode) }
    fun setShakeToUndo(enabled: Boolean) = save { setShakeToUndo(enabled) }
    fun setShakeSensitivity(value: Float) = save { setShakeSensitivity(value) }
    fun setRemindersEnabled(enabled: Boolean) = save { setRemindersEnabled(enabled) }

    private fun save(block: suspend UserPreferencesRepository.() -> Unit) {
        viewModelScope.launch { preferencesRepository.block() }
    }
}
