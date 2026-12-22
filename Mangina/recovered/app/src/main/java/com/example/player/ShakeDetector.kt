package com.example.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Zero-permission accelerometer shake detector used exclusively when the Sleep Timer is active,
 * allowing the user to gently shake the phone in the dark to extend the sleep timer by +5 minutes.
 */
class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var isListening = false
    private var lastTriggerMs = 0L

    fun start() {
        if (isListening || accelerometer == null) return
        runCatching {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            isListening = true
        }
    }

    fun stop() {
        if (!isListening) return
        runCatching {
            sensorManager?.unregisterListener(this)
        }
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val gx = values[0] / SensorManager.GRAVITY_EARTH
        val gy = values[1] / SensorManager.GRAVITY_EARTH
        val gz = values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gx * gx + gy * gy + gz * gz)
        val now = System.currentTimeMillis()
        if (gForce > 2.35f && now - lastTriggerMs > 3_500L) {
            lastTriggerMs = now
            onShake()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}