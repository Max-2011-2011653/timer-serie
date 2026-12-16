package it.timerserie

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/** Frequenza cardiaca dal sensore dell'orologio. */
object Hr {
    var value by mutableIntStateOf(0)
    var lastAt = 0L

    private var sm: SensorManager? = null
    private var registered = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val v = e.values[0]
            if (v > 30f && v < 230f) {
                value = v.roundToInt()
                lastAt = System.currentTimeMillis()
            }
        }

        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    fun start(ctx: Context) {
        if (registered) return
        try {
            val m = ctx.getSystemService(SensorManager::class.java) ?: return
            val s = m.getDefaultSensor(Sensor.TYPE_HEART_RATE) ?: return
            registered = m.registerListener(listener, s, SensorManager.SENSOR_DELAY_UI)
            sm = m
        } catch (e: Exception) {
        }
    }

    fun stop() {
        try {
            sm?.unregisterListener(listener)
        } catch (e: Exception) {
        }
        registered = false
    }

    fun live(): Boolean = value > 0 && System.currentTimeMillis() - lastAt < 15000
}
