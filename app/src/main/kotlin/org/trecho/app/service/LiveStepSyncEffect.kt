package org.trecho.app.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.trecho.app.data.TrechoRepository

/**
 * Foreground-only zero-latency step sensor booster.
 *
 * While an Activity (Home or Lock screen) is actively visible on screen:
 * 1. Registers [Sensor.TYPE_STEP_COUNTER] with `maxReportLatencyUs = 0` and flushes the
 *    hardware FIFO every ~1.2s so confirmed step counts update in near-real time.
 * 2. Registers [Sensor.TYPE_STEP_DETECTOR] (when available) with `maxReportLatencyUs = 0`
 *    so each individual footstep ticks the live counter & walker animation within ~100-300ms
 *    while triggering an immediate hardware counter flush to reconcile with the source of truth.
 *
 * Unregisters completely on `ON_STOP` so background battery usage remains untouched.
 */
@Composable
fun LiveStepSyncEffect(
    repository: TrechoRepository,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isStarted = true
                Lifecycle.Event.ON_STOP -> isStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val active = enabled && isStarted && TrechoStepService.hasActivityRecognition(context)

    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }

    val counterListener = remember(repository) {
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val value = event?.values?.firstOrNull() ?: return
                repository.onRawStepSensorReading(value.toLong())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
    }

    val detectorListener = remember(repository, sensorManager, counterListener) {
        object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                repository.onLiveStepDetected()
                runCatching { sensorManager?.flush(counterListener) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
    }

    DisposableEffect(active, sensorManager) {
        if (!active || sensorManager == null) {
            onDispose { }
        } else {
            val counterSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            val detectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

            if (counterSensor != null) {
                sensorManager.registerListener(
                    counterListener,
                    counterSensor,
                    SensorManager.SENSOR_DELAY_FASTEST,
                    0 // zero-latency delivery while user is watching screen
                )
                runCatching { sensorManager.flush(counterListener) }
            }

            if (detectorSensor != null) {
                sensorManager.registerListener(
                    detectorListener,
                    detectorSensor,
                    SensorManager.SENSOR_DELAY_FASTEST,
                    0
                )
            }

            onDispose {
                sensorManager.unregisterListener(counterListener)
                sensorManager.unregisterListener(detectorListener)
                repository.clearLivePendingSteps()
            }
        }
    }

    // Periodically flush the hardware step counter FIFO while screen is open
    // (critical on MediaTek/Snapdragon sensor hubs that otherwise buffer 5-15s)
    LaunchedEffect(active, sensorManager) {
        if (!active || sensorManager == null) return@LaunchedEffect
        val hasCounter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        if (!hasCounter) return@LaunchedEffect
        while (true) {
            delay(1_200L)
            runCatching { sensorManager.flush(counterListener) }
        }
    }
}
