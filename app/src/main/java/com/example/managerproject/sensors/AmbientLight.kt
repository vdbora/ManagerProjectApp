package com.example.managerproject.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Decides the theme from the ambient light level (lux).
 *
 * Hysteresis: dark below 20 lx, light above 50 lx, and between them the theme stays
 * as it is. With a single limit (say 35 lx) the theme would flicker light/dark/light
 * when the room light is right at the limit or a hand moves over the sensor.
 *
 * Typical values: dark room < 10 lx, living room ~50-150 lx, office ~300-500 lx, daylight 10 000+ lx.
 */
object LightThemeDecider {
    const val DARK_BELOW_LUX = 20f
    const val LIGHT_ABOVE_LUX = 50f

    fun isDark(currentlyDark: Boolean, lux: Float): Boolean = when {
        lux < DARK_BELOW_LUX -> true
        lux > LIGHT_ABOVE_LUX -> false
        else -> currentlyDark // between the limits: keep the current theme
    }
}

/** True if the device has an ambient light sensor (most phones; the emulator has a virtual one). */
fun Context.hasLightSensor(): Boolean =
    (getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(Sensor.TYPE_LIGHT) != null

/**
 * The current ambient light in lux, read from TYPE_LIGHT while the app is on screen.
 * Returns null when [enabled] is false, there is no light sensor, or no reading has arrived yet.
 * Like the accelerometer, the listener only runs between ON_RESUME and ON_PAUSE (battery).
 */
@Composable
fun rememberAmbientLux(enabled: Boolean): Float? {
    var lux by remember { mutableStateOf<Float?>(null) }
    if (!enabled) return null

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                lux = event.values[0] // TYPE_LIGHT has a single value: illuminance in lux
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // The light sensor only reports when the value changes, so NORMAL rate is enough
                Lifecycle.Event.ON_RESUME -> lightSensor?.let {
                    sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
                }
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }
    return lux
}
