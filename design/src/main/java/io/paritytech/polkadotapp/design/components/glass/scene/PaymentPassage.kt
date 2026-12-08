package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.engine.GlassSpring
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import kotlin.math.min

private const val WAIT_SECONDS = 0.7f
private const val PUSH_SECONDS = 0.9f
private const val WAIST_ALONG = 0.5f
private const val POP_STIFFNESS = 120.0
private const val POP_DAMPING = 0.45
private const val LANDED_BY_SECONDS = 0.5f
private const val SETTLE_SECONDS = 0.9f
private const val CLOSES_AT_PART = 0.35f
private const val REFUSED_AT_PART = 0.64f
private const val STRAIN_SECONDS = 0.5f
private const val SHUDDER_STIFFNESS = 600.0
private const val SHUDDER_DAMPING = 0.25
private const val BACK_STIFFNESS = 70.0
private const val BACK_DAMPING = 0.55

private const val LUNGE_A = -4f
private const val LUNGE_B = 11.1f
private const val LUNGE_C = -6.1f
private const val LUNGE_A_POWER = 2f
private const val LUNGE_B_POWER = 3f
private const val LUNGE_C_POWER = 4f

// `along` runs from 0, beside you, to 1, beside them. The scene sets `x` and `y`, in the picture's units
// from the middle of the vessel, and `pinch`, how far into the waist the money is, up to 1.
internal class PaymentPassage {
    var along = 0f
    var size = 1f
    var x = 0f
    var y = 0f
    var pinch = 0f
    var isThrough = false
    var isLanded = false
    var isClosed = false
    var isRefused = false
    var isBack = false

    private val spring = GlassSpring()
    private val shudder = GlassSpring()

    // `time` is in seconds from the start of the story. While it is negative the money goes from `leftAt`,
    // where the last telling had it, and comes up again beside you.
    fun tell(time: Float, leftAt: Float, isFailed: Boolean) {
        val part = (time - WAIT_SECONDS) / PUSH_SECONDS

        along = 0f
        size = 1f
        isThrough = false
        isLanded = false
        isClosed = false
        isRefused = false
        isBack = false
        when {
            time < -REPLAY_SECONDS / 2f -> {
                along = leftAt
                size = smooth((-REPLAY_SECONDS / 2f - time) / (REPLAY_SECONDS / 2f))
            }

            time < 0f -> size = smooth((time + REPLAY_SECONDS / 2f) / (REPLAY_SECONDS / 2f))
            part < 0f -> Unit
            isFailed -> turnBack(part)
            else -> send(part)
        }
    }

    // A lunge into the waist, then a spring that takes over at the lunge's speed and overshoots the far side.
    private fun send(part: Float) {
        if (part < 1f) {
            along = WAIST_ALONG * lunge(part)
        } else {
            val since = (part - 1f) * PUSH_SECONDS
            val speed = (WAIST_ALONG * lungeSpeed(part = 1f) / PUSH_SECONDS).toDouble()

            spring.solve(POP_STIFFNESS, POP_DAMPING, since.toDouble())
            along = spring.position(WAIST_ALONG.toDouble(), speed, target = 1.0).toFloat()
            isThrough = true
            isLanded = along >= 1f || since > LANDED_BY_SECONDS
        }
    }

    // The lunge stops at the wall, where the money shudders for STRAIN_SECONDS. Then it springs back, from
    // wherever the shudder has left it.
    private fun turnBack(part: Float) {
        val refused = (part - REFUSED_AT_PART) * PUSH_SECONDS
        val back = refused - STRAIN_SECONDS

        isClosed = part >= CLOSES_AT_PART
        if (refused < 0f) {
            along = WAIST_ALONG * lunge(part)
        } else {
            val wall = (WAIST_ALONG * lunge(REFUSED_AT_PART)).toDouble()
            val speed = (WAIST_ALONG * lungeSpeed(REFUSED_AT_PART) / PUSH_SECONDS).toDouble()

            shudder.solve(SHUDDER_STIFFNESS, SHUDDER_DAMPING, min(refused, STRAIN_SECONDS).toDouble())

            val strained = shudder.position(wall, speed, target = wall)

            isRefused = true
            if (back < 0f) {
                along = strained.toFloat()
            } else {
                spring.solve(BACK_STIFFNESS, BACK_DAMPING, back.toDouble())
                along = spring.position(strained, shudder.velocity(wall, speed, target = wall), target = 0.0).toFloat()
                isBack = along <= 0f || back > LANDED_BY_SECONDS
            }
        }
    }

    companion object {
        const val REPLAY_SECONDS = 0.6f

        // How long the story takes to come to rest.
        fun seconds(isFailed: Boolean): Double = if (isFailed) {
            (WAIT_SECONDS + PUSH_SECONDS * REFUSED_AT_PART + STRAIN_SECONDS + SETTLE_SECONDS).toDouble()
        } else {
            (WAIT_SECONDS + PUSH_SECONDS + SETTLE_SECONDS).toDouble()
        }
    }
}

// Back a little first, then forward and slowing: 0 at the start, 1 at the end and still moving there.
private fun lunge(part: Float): Float = part * part * (LUNGE_A + part * (LUNGE_B + part * LUNGE_C))

private fun lungeSpeed(part: Float): Float =
    part * (LUNGE_A_POWER * LUNGE_A + part * (LUNGE_B_POWER * LUNGE_B + part * LUNGE_C_POWER * LUNGE_C))
