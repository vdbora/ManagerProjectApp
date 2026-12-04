package com.example.managerproject.sensors

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Detects a shake from accelerometer readings.
 *
 * The accelerometer gives the acceleration on the x, y and z axes in m/s², gravity included.
 * Lying still on a table the total is about 1 g (9.81 m/s²). A shake briefly makes
 * the total much larger, so: g-force = |a| / 9.81, and a shake = g-force above [threshold].
 *
 * The maths is in [onAcceleration] (no Android objects), so it can be unit-tested.
 */
class ShakeDetector(
    /** Read on every event, so a new sensitivity from Settings is used at once. */
    private val threshold: () -> Float,
    private val onShake: () -> Unit,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) : SensorEventListener {

    private var lastShakeAt = -COOLDOWN_MS

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        onAcceleration(event.values[0], event.values[1], event.values[2])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Returns true if this reading counted as a shake. */
    fun onAcceleration(x: Float, y: Float, z: Float): Boolean {
        val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (gForce < threshold()) return false

        // One shake = many readings above the threshold: react only once per COOLDOWN_MS
        val now = clock()
        if (now - lastShakeAt < COOLDOWN_MS) return false
        lastShakeAt = now
        onShake()
        return true
    }

    companion object {
        const val COOLDOWN_MS = 1_500L

        /** Needed g-force for a strong shake (sensitivity 0) ... */
        const val STRONG_THRESHOLD = 2.7f

        /** ... and for a light shake (sensitivity 1). */
        const val LIGHT_THRESHOLD = 1.3f

        /** Maps the Settings slider (0..1) to a g-force threshold. */
        fun thresholdFor(sensitivity: Float): Float =
            STRONG_THRESHOLD - (STRONG_THRESHOLD - LIGHT_THRESHOLD) * sensitivity.coerceIn(0f, 1f)
    }
}
