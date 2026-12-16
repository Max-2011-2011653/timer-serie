package it.timerserie

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

object Vib {
    private var v: Vibrator? = null

    private fun go(ctx: Context, pattern: LongArray) {
        try {
            if (v == null) v = ctx.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (e: Exception) {
        }
    }

    fun tick(c: Context) = go(c, longArrayOf(0, 50))
    fun start(c: Context) = go(c, longArrayOf(0, 250, 100, 250))
    fun rest(c: Context) = go(c, longArrayOf(0, 120, 120, 120))
    fun low(c: Context) = go(c, longArrayOf(0, 40, 110, 40, 110, 40))
    fun end(c: Context) = go(c, longArrayOf(0, 250, 100, 250, 100, 250))

    fun stop() {
        try {
            v?.cancel()
        } catch (e: Exception) {
        }
    }
}
