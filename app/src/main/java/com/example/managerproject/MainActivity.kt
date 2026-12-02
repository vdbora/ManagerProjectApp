package com.example.managerproject

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.managerproject.data.preferences.ThemeMode
import com.example.managerproject.data.preferences.UserPreferences
import com.example.managerproject.ui.navigation.AppDestinations
import com.example.managerproject.ui.navigation.AppNavHost
import com.example.managerproject.ui.theme.ManagerProjectTheme

/**
 * Single activity of the app. Every screen is a composable destination inside AppNavHost.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferencesRepository = (application as ManagerApplication).container.userPreferencesRepository

        setContent {
            // The theme setting from DataStore. When it changes in Settings, this Flow
            // emits again and the whole app recomposes with the new colours.
            // null until DataStore has been read (a few milliseconds after start)
            val preferences by preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)
            val loaded: UserPreferences? = preferences

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (loaded?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                // AUTO will use the ambient light sensor (later commit); until then it follows the system
                ThemeMode.SYSTEM, ThemeMode.AUTO -> systemDark
            }

            // Draw behind the status and navigation bars, and make their icons
            // dark or light to match the app theme (not only the system theme)
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme },
                )
                onDispose {}
            }

            ManagerProjectTheme(darkTheme = darkTheme) {
                // Wait for the settings, so we know whether to start with the onboarding
                if (loaded != null) {
                    // Decided ONCE (rememberSaveable, also kept on rotation). If it followed the flag,
                    // finishing the onboarding would change the start screen and reset the navigation.
                    val startDestination = rememberSaveable {
                        if (loaded.onboardingCompleted) AppDestinations.BOARDS else AppDestinations.ONBOARDING
                    }
                    AppNavHost(startDestination = startDestination)
                }
            }
        }
    }
}

// Same scrims that enableEdgeToEdge() uses by default for 3-button navigation
private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
