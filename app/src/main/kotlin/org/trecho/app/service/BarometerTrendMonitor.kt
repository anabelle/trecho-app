package org.trecho.app.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

enum class BarometerWeatherHint {
    NONE,
    STEADY_CLEAR,
    LOW_MISTY,
    FALLING_DRIZZLE
}

/**
 * 100% offline hardware barometer observer.
 * If the phone includes a pressure sensor ([Sensor.TYPE_PRESSURE]), samples ambient pressure
 * and compares it against the last stored reading to detect falling pressure trends (clouds/drizzle)
 * without touching the network.
 */
@Composable
fun rememberBarometerWeatherHint(): State<BarometerWeatherHint> {
    val context = LocalContext.current
    val hintState = remember { mutableStateOf(BarometerWeatherHint.NONE) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val pressureSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)

        if (pressureSensor == null) {
            onDispose { }
        } else {
            val prefs = context.getSharedPreferences("trecho_barometer", Context.MODE_PRIVATE)
            var sampled = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (sampled) return
                    val hpa = event?.values?.firstOrNull() ?: return
                    if (hpa <= 500f || hpa >= 1100f) return
                    sampled = true

                    val now = System.currentTimeMillis()
                    val prevHpa = prefs.getFloat("last_hpa", -1f)
                    val prevTs = prefs.getLong("last_ts", 0L)
                    val deltaHpa = if (prevHpa > 0f && now - prevTs in 600_000L..21_600_000L) {
                        hpa - prevHpa
                    } else {
                        0f
                    }

                    // Store updated baseline at most once per 30 minutes
                    if (prevHpa <= 0f || now - prevTs > 1_800_000L) {
                        prefs.edit().putFloat("last_hpa", hpa).putLong("last_ts", now).apply()
                    }

                    // Altitude-safe trend detection: rapid pressure drop (> 2.2 hPa) signals incoming clouds/drizzle
                    hintState.value = when {
                        deltaHpa <= -2.2f -> BarometerWeatherHint.FALLING_DRIZZLE
                        deltaHpa <= -1.0f -> BarometerWeatherHint.LOW_MISTY
                        else -> BarometerWeatherHint.STEADY_CLEAR
                    }
                    sensorManager.unregisterListener(this)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            sensorManager.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_NORMAL)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }
    return hintState
}
