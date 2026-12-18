package com.example.womensafetyapp.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class ShakeDetector(
    context: Context,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var lastPeakTimeMs = 0L
    private var peakCount = 0
    private var lastTriggerTimeMs = 0L
    private var isListening = false

    fun isSensorAvailable(): Boolean = accelerometer != null

    fun start() {
        if (isListening || accelerometer == null) return
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
        peakCount = 0
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0] / SensorManager.GRAVITY_EARTH
        val y = event.values[1] / SensorManager.GRAVITY_EARTH
        val z = event.values[2] / SensorManager.GRAVITY_EARTH

        val gForce = sqrt(x * x + y * y + z * z)
        if (gForce > SHAKE_THRESHOLD_G) {
            val now = System.currentTimeMillis()
            if (now - lastTriggerTimeMs < COOLDOWN_MS) return

            if (now - lastPeakTimeMs > PEAK_RESET_WINDOW_MS) {
                peakCount = 0
            }
            lastPeakTimeMs = now
            peakCount++

            if (peakCount >= REQUIRED_PEAKS) {
                peakCount = 0
                lastTriggerTimeMs = now
                onShakeDetected()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val SHAKE_THRESHOLD_G = 2.6f
        private const val PEAK_RESET_WINDOW_MS = 900L
        private const val REQUIRED_PEAKS = 2
        private const val COOLDOWN_MS = 5_000L
    }
}
