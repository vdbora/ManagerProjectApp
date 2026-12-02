package com.example.managerproject.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Reads and writes the user settings with Preferences DataStore.
 *
 * DataStore is the modern replacement for SharedPreferences: it is asynchronous
 * (never blocks the main thread) and exposes the values as a Flow, so the UI and
 * the theme update by themselves when a setting changes.
 */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHAKE_TO_UNDO = booleanPreferencesKey("shake_to_undo")
        val SHAKE_SENSITIVITY = floatPreferencesKey("shake_sensitivity")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferences: Flow<UserPreferences> = dataStore.data
        // If the file cannot be read, use the default values instead of crashing
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            val defaults = UserPreferences()
            UserPreferences(
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: defaults.themeMode,
                shakeToUndo = prefs[Keys.SHAKE_TO_UNDO] ?: defaults.shakeToUndo,
                shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY] ?: defaults.shakeSensitivity,
                remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: defaults.remindersEnabled,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShakeToUndo(enabled: Boolean) {
        dataStore.edit { it[Keys.SHAKE_TO_UNDO] = enabled }
    }

    suspend fun setShakeSensitivity(value: Float) {
        dataStore.edit { it[Keys.SHAKE_SENSITIVITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
