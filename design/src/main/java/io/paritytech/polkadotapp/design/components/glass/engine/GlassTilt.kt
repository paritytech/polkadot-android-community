package io.paritytech.polkadotapp.design.components.glass.engine

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlin.math.exp
import kotlin.math.sin

private const val FULL_TILT = 0.30f * SensorManager.GRAVITY_EARTH
private const val WARMUP_SAMPLES = 15
private const val RECENTER_PER_SAMPLE = 0.0013f
private const val SMOOTHING_SECONDS = 0.14f
private const val DRIFT = 0.10f
private const val DRIFT_RATE_X = 0.23f
private const val DRIFT_RATE_Y = 0.17f
private const val DRIFT_SHARE_Y = 0.7f
private const val DRIFT_LEAD_Y = 1.3f

// How far the phone is tipped from the way it was being held, each axis close to -1..1.
//
// The neutral pose is whatever the first readings were and then follows the hand slowly, so a picture is
// centered for someone lying down as much as for someone at a desk. A slow drift is added on top, which
// keeps the light alive on a phone that is lying still.
internal class GlassTilt {
    var x = 0f
        private set
    var y = 0f
        private set

    private var targetX = 0f
    private var targetY = 0f
    private var neutralX = 0f
    private var neutralY = 0f
    private var samples = 0
    private var clock = 0f

    fun onGravity(gravityX: Float, gravityY: Float) {
        samples++

        val follow = if (samples <= WARMUP_SAMPLES) 1f / samples else RECENTER_PER_SAMPLE
        neutralX += (gravityX - neutralX) * follow
        neutralY += (gravityY - neutralY) * follow

        targetX = ((gravityX - neutralX) / FULL_TILT).coerceIn(-1f, 1f)
        targetY = ((gravityY - neutralY) / FULL_TILT).coerceIn(-1f, 1f)
    }

    fun advance(seconds: Float) {
        clock += seconds

        val blend = 1f - exp(-seconds / SMOOTHING_SECONDS)
        x += (targetX + DRIFT * sin(clock * DRIFT_RATE_X) - x) * blend
        y += (targetY + DRIFT * DRIFT_SHARE_Y * sin(clock * DRIFT_RATE_Y + DRIFT_LEAD_Y) - y) * blend
    }
}

@Composable
internal fun rememberGlassTilt(isEnabled: Boolean): GlassTilt {
    val context = LocalContext.current
    val tilt = remember { GlassTilt() }

    LifecycleStartEffect(context, isEnabled) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = tilt.onGravity(event.values[0], event.values[1])

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (isEnabled && sensor != null) {
            manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onStopOrDispose { manager?.unregisterListener(listener) }
    }

    return tilt
}
