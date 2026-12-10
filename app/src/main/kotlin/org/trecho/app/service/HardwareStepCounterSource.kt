package org.trecho.app.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import org.trecho.app.domain.StepSource

class HardwareStepCounterSource(context: Context) : StepSource, SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private var callback: ((Long) -> Unit)? = null

    override val isAvailable: Boolean get() = stepSensor != null

    override fun start(onRawCounter: (Long) -> Unit) {
        val sensor = stepSensor ?: return
        callback = onRawCounter
        sensorManager?.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL,
            5_000_000 // batch up to 5s to keep battery impact tiny
        )
    }

    override fun stop() {
        sensorManager?.unregisterListener(this)
        callback = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val value = event?.values?.firstOrNull() ?: return
        callback?.invoke(value.toLong())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
