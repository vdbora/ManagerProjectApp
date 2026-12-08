package com.example.managerproject

import android.graphics.Color
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.managerproject.data.preferences.ThemeMode
import com.example.managerproject.data.preferences.UserPreferences
import com.example.managerproject.sensors.LightThemeDecider
import com.example.managerproject.sensors.ShakeEffect
import com.example.managerproject.sensors.rememberAmbientLux
import com.example.managerproject.ui.adaptive.LocalWindowSizeClass
import com.example.managerproject.ui.navigation.AppDestinations
import com.example.managerproject.ui.navigation.AppNavHost
import com.example.managerproject.ui.theme.ManagerProjectTheme

/**
 * Single activity of the app. Every screen is a composable destination inside AppNavHost.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ManagerApplication).container
        val preferencesRepository = container.userPreferencesRepository
        val undoDeleteManager = container.undoDeleteManager

        setContent {
            // The theme setting from DataStore. When it changes in Settings, this Flow
            // emits again and the whole app recomposes with the new colours.
            // null until DataStore has been read (a few milliseconds after start)
            val preferences by preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)
            val loaded: UserPreferences? = preferences

            val systemDark = isSystemInDarkTheme()
            val themeMode = loaded?.themeMode ?: ThemeMode.SYSTEM

            // Light sensor: only listened to in AUTO mode. autoDark starts from the system theme
            // and is then updated from the lux value with hysteresis (see LightThemeDecider).
            val lux = rememberAmbientLux(enabled = themeMode == ThemeMode.AUTO)
            var autoDark by rememberSaveable { mutableStateOf(systemDark) }
            LaunchedEffect(lux) {
                if (lux != null) autoDark = LightThemeDecider.isDark(autoDark, lux)
            }

            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
                // No reading yet (or no light sensor on the device): follow the system
                ThemeMode.AUTO -> if (lux != null) autoDark else systemDark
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
                    // Window size class (Compact / Medium / Expanded), recalculated on rotation and resize,
                    // and given to every screen through LocalWindowSizeClass
                    val windowSizeClass = calculateWindowSizeClass(this@MainActivity)
                    CompositionLocalProvider(LocalWindowSizeClass provides windowSizeClass) {
                        AppNavHost(startDestination = startDestination)
                    }

                    // Accelerometer: shake the phone to undo the last card delete (on every screen)
                    val view = LocalView.current
                    ShakeEffect(
                        enabled = loaded.shakeToUndo,
                        sensitivity = loaded.shakeSensitivity,
                        onShake = {
                            val restored = undoDeleteManager.undo()
                            val message = if (restored != null) {
                                // Short vibration so the user feels that the shake worked
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                "Restored \"${restored.title}\""
                            } else {
                                "Nothing to undo"
                            }
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        }
    }
}

// Same scrims that enableEdgeToEdge() uses by default for 3-button navigation
private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
