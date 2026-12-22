package com.lenspro.camera.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2

class HorizonSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravitySensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _rollDegrees = MutableStateFlow(0f)
    val rollDegrees: StateFlow<Float> = _rollDegrees.asStateFlow()

    private var smoothedAngle = 0f
    private var registered = false

    fun start() {
        if (registered || gravitySensor == null) return
        sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_UI)
        registered = true
    }

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        // Angle relative to vertical portrait holding
        val raw = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
        val delta = raw - smoothedAngle
        val wrappedDelta = when {
            delta > 180f -> delta - 360f
            delta < -180f -> delta + 360f
            else -> delta
        }
        smoothedAngle += wrappedDelta * 0.16f
        // Snap nearest upright axis to -90..+90 for level bar
        val normalized = when {
            smoothedAngle > 45f && smoothedAngle <= 135f -> smoothedAngle - 90f
            smoothedAngle < -45f && smoothedAngle >= -135f -> smoothedAngle + 90f
            smoothedAngle > 135f -> smoothedAngle - 180f
            smoothedAngle < -135f -> smoothedAngle + 180f
            else -> smoothedAngle
        }
        _rollDegrees.value = normalized
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
