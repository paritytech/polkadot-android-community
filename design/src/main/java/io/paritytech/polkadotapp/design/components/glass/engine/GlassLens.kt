package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

// A lens at rest is this many of its own units in radius.
internal const val GLASS_LENS_UNITS = 300f

// How much wider than it looks a drop of color is to a finger.
internal const val GLASS_DROP_TOUCH_SCALE = 1.5f

private const val UNIT_RADIUS = 300.0
private const val MELT_REACH = 2000.0
private const val STRETCH_PER_UNIT = 0.0008
private const val MIN_UNIT = 1e-4f

private const val BREATH_STIFFNESS = 4.38649
private const val BREATH_DAMPING = 0.837758
private const val BREATH = 0.03
private const val BREATH_HOLD_SECONDS = 1.5
private const val BREATH_CYCLE_SECONDS = 12.0
private const val LOBE_TRAVEL = 40.0
private const val LOBE_CYCLE_SECONDS = 5.0

private val BREATH_DAMPING_RATIO = BREATH_DAMPING / (2.0 * sqrt(BREATH_STIFFNESS))
private val BREATH_STARTS = doubleArrayOf(0.0, 3.0, 6.0, 9.0)
private val LOBE_DIRECTIONS = floatArrayOf(1f, 1f, -1f, -1f, 1f, -1f, -1f, 1f)
private val EASE_IN_OUT = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

// One round lens, ported from Glassen's `Orb`: a circle that a finger can pull out of round, and the numbers
// the shader reads for it. In its own units it is 300 in radius around the origin.
//
// Left alone it still breathes: its radius dips every few seconds and four circles melted into its outline
// drift in and out, as far as Glassen has them go when `sway` is 1. `phase` sets it off from other lenses.
internal class GlassLens(private val phase: Double, private val sway: Double) : GlassBody {
    val pose = GlassPose(STRETCH_PER_UNIT)
    override val slots = FloatArray(SLOTS)

    var radius = 0f

    private val spring = GlassSpring()

    // Melts one more circle into the outline, which is how a lens grows a bump toward another and takes it
    // in. The circle is in the lens's own units, and so is `reach`: how far apart the two outlines still
    // join. No reach is no circle.
    fun reachFor(x: Float, y: Float, radius: Float, reach: Float) {
        if (reach > 0f) put(GUEST, x, y, radius, reach) else put(GUEST, 0f, 0f, 0f, 0f)
    }

    // `scale` widens the lens for a finger.
    fun contains(x: Float, y: Float, scale: Float): Boolean = hypot(pose.unitsX(x, y), pose.unitsY(x, y)) <= UNIT_RADIUS * scale

    // A lens has to be settled before the lenses that ride it. `light` is the angle of the key light and
    // `fill` the color that stands in for empty pixels under the lens.
    fun settle(now: Double, isStill: Boolean, light: Float, look: GlassLook, fill: FloatArray) {
        val time = if (isStill) 0.0 else max(now + phase, 0.0)
        val breath = if (isStill) 1f else breathAt(time).toFloat()

        pose.unit = (radius / UNIT_RADIUS).toFloat().coerceAtLeast(MIN_UNIT)
        pose.settle(now, isStill)

        val bodyRadius = (UNIT_RADIUS * breath).toFloat()

        pose.write(slots, PLACE, WARP, light)
        put(BODY, bodyRadius, (MELT_REACH * breath).toFloat(), 0f, 0f)
        for (lobe in 0 until LOBES) {
            val travel = lobeAt(time, start = lobe + 1.0) * breath * sway.toFloat()

            put(
                LOBE + lobe * FIELD,
                LOBE_DIRECTIONS[lobe * 2] * travel,
                LOBE_DIRECTIONS[lobe * 2 + 1] * travel,
                bodyRadius,
                0f
            )
        }
        put(OPTICS, look.bend, look.fringe, look.shadow, look.shine)
        put(HALO, look.haloAmount, look.haloWidth, look.haloOffset, look.haloGray)
        put(FACE, fill[0], fill[1], fill[2], look.rimGlow)
        put(TONE, look.faceLift, look.faceShade, look.hardness, look.edgeLight)
    }

    override fun drawFlat(scope: DrawScope, outline: Color, strokeWidth: Float, isFilled: Boolean) {
        val center = Offset(pose.shownX, pose.shownY)

        if (isFilled) {
            scope.drawCircle(Color(slots[FACE], slots[FACE + 1], slots[FACE + 2]), radius, center)
        } else {
            scope.drawCircle(outline, radius, center, style = Stroke(strokeWidth))
        }
    }

    // Every three seconds the radius dips and comes back, each time as a pair of soft springs.
    private fun breathAt(time: Double): Double {
        var scale = 1.0

        for (start in BREATH_STARTS) {
            if (time >= start) {
                val elapsed = (time - start).mod(BREATH_CYCLE_SECONDS)

                spring.solve(BREATH_STIFFNESS, BREATH_DAMPING_RATIO, elapsed)
                scale += spring.position(0.0, 0.0, -BREATH)
                if (elapsed >= BREATH_HOLD_SECONDS) {
                    spring.solve(BREATH_STIFFNESS, BREATH_DAMPING_RATIO, elapsed - BREATH_HOLD_SECONDS)
                    scale += spring.position(0.0, 0.0, BREATH)
                }
            }
        }
        return scale
    }

    private fun put(at: Int, x: Float, y: Float, z: Float, w: Float) {
        slots[at] = x
        slots[at + 1] = y
        slots[at + 2] = z
        slots[at + 3] = w
    }

    // Where each of the fields of `GlassKind.Orbs` starts.
    private companion object {
        const val FIELD = 4
        const val PLACE = 0
        const val WARP = 4
        const val BODY = 8
        const val LOBE = 12
        const val LOBES = 4
        const val GUEST = 28
        const val OPTICS = 32
        const val HALO = 36
        const val FACE = 40
        const val TONE = 44
        const val SLOTS = 48
    }
}

private fun lobeAt(time: Double, start: Double): Float = if (time < start) {
    0f
} else {
    val turn = (time - start).mod(LOBE_CYCLE_SECONDS) / (LOBE_CYCLE_SECONDS / 2.0)

    (LOBE_TRAVEL * EASE_IN_OUT.transform((if (turn <= 1.0) turn else 2.0 - turn).toFloat())).toFloat()
}
