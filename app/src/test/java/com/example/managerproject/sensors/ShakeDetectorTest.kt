package com.example.managerproject.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Accelerometer logic: g-force threshold, cooldown and the sensitivity slider mapping. */
class ShakeDetectorTest {

    private var now = 10_000L
    private var shakes = 0
    private var threshold = 2.0f
    private lateinit var detector: ShakeDetector

    @Before
    fun setUp() {
        shakes = 0
        detector = ShakeDetector(threshold = { threshold }, onShake = { shakes++ }, clock = { now })
    }

    @Test
    fun phoneLyingStill_isNotAShake() {
        // Only gravity on the z axis = 1 g
        assertFalse(detector.onAcceleration(0f, 0f, 9.81f))
        assertEquals(0, shakes)
    }

    @Test
    fun strongAcceleration_isAShake() {
        // |a| = 30 m/s² ≈ 3 g > 2 g
        assertTrue(detector.onAcceleration(30f, 0f, 0f))
        assertEquals(1, shakes)
    }

    @Test
    fun secondPeakDuringCooldown_isIgnored() {
        detector.onAcceleration(30f, 0f, 0f)
        now += 500 // 0.5 s later: still the same shake
        assertFalse(detector.onAcceleration(30f, 0f, 0f))
        assertEquals(1, shakes)
    }

    @Test
    fun peakAfterCooldown_countsAgain() {
        detector.onAcceleration(30f, 0f, 0f)
        now += ShakeDetector.COOLDOWN_MS + 1
        assertTrue(detector.onAcceleration(30f, 0f, 0f))
        assertEquals(2, shakes)
    }

    @Test
    fun newThreshold_isUsedImmediately() {
        // ≈ 1.9 g: not enough for a strong-shake setting ...
        threshold = ShakeDetector.thresholdFor(0f)
        assertFalse(detector.onAcceleration(15f, 5f, 9.8f))
        // ... but enough once the slider is moved to "light shake"
        threshold = ShakeDetector.thresholdFor(1f)
        assertTrue(detector.onAcceleration(15f, 5f, 9.8f))
    }

    @Test
    fun thresholdFor_mapsSliderToGForce() {
        assertEquals(ShakeDetector.STRONG_THRESHOLD, ShakeDetector.thresholdFor(0f), 0.001f)
        assertEquals(ShakeDetector.LIGHT_THRESHOLD, ShakeDetector.thresholdFor(1f), 0.001f)
        assertEquals(2.0f, ShakeDetector.thresholdFor(0.5f), 0.001f)
        // Values outside 0..1 are clamped
        assertEquals(ShakeDetector.LIGHT_THRESHOLD, ShakeDetector.thresholdFor(5f), 0.001f)
    }
}
