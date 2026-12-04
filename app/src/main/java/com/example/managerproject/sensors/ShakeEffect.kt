package com.example.managerproject.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** True if the device has an accelerometer (almost every phone; the emulator has a virtual one). */
fun Context.hasAccelerometer(): Boolean =
    (getSystemService(Context.SENSOR_SERVICE) as SensorManager)
        .getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null

/**
 * Listens to the accelerometer while the app is on screen and calls [onShake] on a shake.
 *
 * The listener is registered in ON_RESUME and removed in ON_PAUSE: a sensor that keeps
 * running in the background wastes battery, so we only listen while the user can see the app.
 */
@Composable
fun ShakeEffect(enabled: Boolean, sensitivity: Float, onShake: () -> Unit) {
    if (!enabled) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Always the newest values, without re-registering the sensor when they change
    val currentSensitivity by rememberUpdatedState(sensitivity)
    val currentOnShake by rememberUpdatedState(onShake)

    val detector = remember {
        ShakeDetector(
            threshold = { ShakeDetector.thresholdFor(currentSensitivity) },
            onShake = { currentOnShake() },
        )
    }

    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> accelerometer?.let {
                    // SENSOR_DELAY_UI (~60 ms) is fast enough for a shake and saves battery
                    sensorManager.registerListener(detector, it, SensorManager.SENSOR_DELAY_UI)
                }
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(detector)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(detector)
        }
    }
}
