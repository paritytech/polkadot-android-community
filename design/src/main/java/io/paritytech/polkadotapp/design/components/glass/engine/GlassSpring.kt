package io.paritytech.polkadotapp.design.components.glass.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private const val CRITICAL_BAND = 1e-9

// A damped spring's exact move over one stretch of time, ported from Glassen's `geom::Spring`. It is solved
// rather than stepped, so the same elapsed time lands in the same place at any frame rate and after any
// pause. `damping` is the damping ratio: below one the spring overshoots.
//
// What this package ports from Glassen is used under its MIT license, which ships with the app in
// `assets/licenses/glassen.txt`.
internal class GlassSpring {
    private var positionFromOffset = 1.0
    private var positionFromVelocity = 0.0
    private var velocityFromOffset = 0.0
    private var velocityFromVelocity = 1.0

    fun solve(stiffness: Double, damping: Double, seconds: Double) {
        if (seconds <= 0.0) {
            positionFromOffset = 1.0
            positionFromVelocity = 0.0
            velocityFromOffset = 0.0
            velocityFromVelocity = 1.0
        } else {
            val omega = sqrt(stiffness)
            val p: Double
            val v: Double
            val w: Double

            if (damping < 1.0) {
                val decay = damping * omega
                val frequency = omega * sqrt(1.0 - damping * damping)
                val envelope = exp(-decay * seconds)

                v = envelope * sin(frequency * seconds) / frequency
                p = envelope * cos(frequency * seconds) + decay * v
                w = envelope * cos(frequency * seconds) - decay * v
            } else if (abs(damping - 1.0) < CRITICAL_BAND) {
                val envelope = exp(-omega * seconds)

                p = envelope * (1.0 + omega * seconds)
                v = envelope * seconds
                w = envelope * (1.0 - omega * seconds)
            } else {
                val root = sqrt(damping * damping - 1.0)
                val a = -omega * (damping - root)
                val b = -omega * (damping + root)
                val ea = exp(a * seconds)
                val eb = exp(b * seconds)

                p = (a * eb - b * ea) / (a - b)
                v = (ea - eb) / (a - b)
                w = (a * ea - b * eb) / (a - b)
            }
            positionFromOffset = p
            positionFromVelocity = v
            velocityFromOffset = -stiffness * v
            velocityFromVelocity = w
        }
    }

    fun position(position: Double, velocity: Double, target: Double): Double =
        target + positionFromOffset * (position - target) + positionFromVelocity * velocity

    fun velocity(position: Double, velocity: Double, target: Double): Double =
        velocityFromOffset * (position - target) + velocityFromVelocity * velocity
}
