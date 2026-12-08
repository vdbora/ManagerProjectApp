package com.example.managerproject.ui.adaptive

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * The Material 3 window size class of the current window, provided once in MainActivity.
 *
 * Width:  Compact < 600dp (phone portrait) · Medium 600-840dp (phone landscape, small tablet) · Expanded > 840dp
 * Height: Compact < 480dp (phone landscape) · Medium 480-900dp · Expanded > 900dp
 *
 * Screens use these classes instead of "is it landscape?", so the same rules also work
 * on tablets, foldables and in split-screen mode.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
val LocalWindowSizeClass = staticCompositionLocalOf {
    // Default for previews and tests: a phone in portrait
    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp))
}

/** At least 600dp wide: room for two panes side by side. */
val WindowSizeClass.isWide: Boolean
    get() = widthSizeClass != WindowWidthSizeClass.Compact

/** Less than 480dp tall (a phone in landscape): save vertical space. */
val WindowSizeClass.isShort: Boolean
    get() = heightSizeClass == WindowHeightSizeClass.Compact

/** Shortcut for screens: LocalWindowSizeClass.current. */
@Composable
@ReadOnlyComposable
fun windowSizeClass(): WindowSizeClass = LocalWindowSizeClass.current
