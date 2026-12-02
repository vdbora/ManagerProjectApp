package com.example.managerproject.data.preferences

/** How the app chooses between the light and the dark theme. */
enum class ThemeMode {
    /** Follow the phone's system setting. */
    SYSTEM,
    LIGHT,
    DARK,

    /** Switch by the ambient light sensor (dark room -> dark theme). */
    AUTO,
}

/**
 * All user settings, stored with DataStore (not in Room: they are small key-value
 * settings, not app data).
 */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Shake the phone to undo the last card delete (accelerometer). */
    val shakeToUndo: Boolean = true,
    /** 0 = needs a strong shake, 1 = reacts to a light shake. */
    val shakeSensitivity: Float = 0.5f,
    /** Daily notification about cards that are due soon (WorkManager). */
    val remindersEnabled: Boolean = true,
    /** False until the user has finished (or skipped) the onboarding pages once. */
    val onboardingCompleted: Boolean = false,
)
