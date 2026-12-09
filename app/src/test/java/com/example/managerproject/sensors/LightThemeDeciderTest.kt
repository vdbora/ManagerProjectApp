package com.example.managerproject.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Light sensor logic: dark below 20 lx, light above 50 lx, unchanged in between (hysteresis). */
class LightThemeDeciderTest {

    @Test
    fun darkRoom_givesDarkTheme() {
        assertTrue(LightThemeDecider.isDark(currentlyDark = false, lux = 5f))
    }

    @Test
    fun brightRoom_givesLightTheme() {
        assertFalse(LightThemeDecider.isDark(currentlyDark = true, lux = 300f))
    }

    @Test
    fun betweenLimits_keepsCurrentTheme() {
        assertTrue(LightThemeDecider.isDark(currentlyDark = true, lux = 35f))
        assertFalse(LightThemeDecider.isDark(currentlyDark = false, lux = 35f))
    }

    @Test
    fun hysteresis_preventsFlickerAroundOneValue() {
        // Light goes 5 -> 30 -> 18 -> 40 -> 60: only the first and last readings change the theme
        var dark = false
        val readings = listOf(5f, 30f, 18f, 40f, 60f)
        val themes = readings.map { lux -> LightThemeDecider.isDark(dark, lux).also { dark = it } }
        assertEquals(listOf(true, true, true, true, false), themes)
    }
}
