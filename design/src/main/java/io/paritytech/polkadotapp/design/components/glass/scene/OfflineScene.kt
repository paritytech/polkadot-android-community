package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.OFFLINE_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_SMALLEST_PIXELS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPart
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPictureScene
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose
import io.paritytech.polkadotapp.design.components.glass.engine.glassArc
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import io.paritytech.polkadotapp.design.components.glass.engine.glassObjectLook
import io.paritytech.polkadotapp.design.components.glass.engine.lerp
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The picture is this many units wide, measured from its middle.
private const val UNITS_ACROSS = 1500f

private const val DOT_Y = 240f
private const val DOT_RADIUS = 125f
private const val YOU_RADIUS = 78f
private const val TUCKED_RADIUS = 60f

private const val ARCS = 2
private const val NEAREST_ARC_RADIUS = 285f
private const val ARC_APART = 275f
private const val ARC_WALL = 165f
private const val ARC_SWEEP = 0.95f
private const val SHORT_AT_FIRST = 0.84f
private const val FULL_WALL_BY = 0.35f
private const val GONE_BELOW = 0.03f
private const val SPOT_RADIUS = 0.42f
private const val SPOT_WANDER = 0.45f
private const val SPOT_WANDER_RATE = 0.6
private const val SPOT_WANDER_PHASE_STEP = 2.1
private const val FIRST_SPOT_PHASE = 2.2
private const val SPOT_PHASE_STEP = 1.9
private const val TILT_SLIDE = 0.25f

// One try, in seconds.
private const val TRY_SECONDS = 5.6
private const val FIRST_OUT_AT = 0.4f
private const val OUT_EVERY = 0.8f
private const val FIRST_GONE_AT = 3.4f
private const val GONE_EVERY = 0.7f

private const val OUT_STIFFNESS = 70.0
private const val OUT_DAMPING = 0.62
private const val BREATH = 5f

private const val STRETCH_PER_UNIT = 0.0003
private const val TOUCH_SLACK = 60f

private const val DOT = 0
private const val FIRST_ARC = 1
private val ARC_TINTS = intArrayOf(1, 2)

internal class OfflineColors(val backdrop: FloatArray, val mark: GlassLook, val you: FloatArray, val spots: List<FloatArray>)

// Two layers, innermost first: the drops of color, then the mark.
internal class OfflineScene(isStill: Boolean) :
    GlassPictureScene<OfflineColors>(isStill, OFFLINE_ASPECT_RATIO, UNITS_ACROSS, lift = 0f) {
    private val mark = GlassFigure(partCount = ARCS + 1, STRETCH_PER_UNIT)
    private val you = glassYou()
    private val spots = List(ARCS) { GlassLens(phase = FIRST_SPOT_PHASE + it * SPOT_PHASE_STEP, sway = 1.0) }
    private val out = List(ARCS) { GlassEased(OUT_STIFFNESS, OUT_DAMPING) }
    private val drops = ArrayList<GlassLens>(ARCS + 1)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = ARCS + 1, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(mark))
    )

    init {
        you.pose.parent = mark.pose
        spots.forEach { it.pose.parent = mark.pose }
        mark.put(DOT, glassBox(x = 0f, y = DOT_Y, DOT_RADIUS, DOT_RADIUS, corner = DOT_RADIUS, turn = 0f, reach = 0f))
        // The still frame is the nearest arc alone: reaching, and not getting far.
        if (isStill) out.first().snap(1.0)
    }

    override fun colorsFor(palette: GlassPalette) = OfflineColors(
        backdrop = glassBackdrop(palette),
        mark = glassObjectLook(palette.isDark),
        you = palette.ink.toFloats(),
        spots = ARC_TINTS.map(palette::tint)
    )

    override fun frame(colors: OfflineColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        val time = ((clock / TRY_SECONDS).let { it - floor(it) } * TRY_SECONDS).toFloat()

        for (index in 0 until ARCS) {
            if (step > 0.0) {
                val isOut = time > FIRST_OUT_AT + index * OUT_EVERY &&
                    time < FIRST_GONE_AT + (ARCS - 1 - index) * GONE_EVERY

                out[index].target = if (isOut) 1.0 else 0.0
                out[index].advance(step)
            }
            mark.put(FIRST_ARC + index, arc(index))
        }
        mark.seat(BREATH)
        mark.settle(clock, isStill, light, colors.mark, colors.backdrop)

        // The drops ride the mark, so it has to be settled before them.
        drops.clear()
        for (index in 0 until ARCS) ride(index, colors, light, lean = TILT_SLIDE * tiltX)
        you.place(x = 0f, y = DOT_Y, YOU_RADIUS)
        you.settle(clock, isStill, light, inkLook, colors.you)
        drops += you
    }

    override fun poseAt(x: Float, y: Float): GlassPose? = mark.pose.takeIf { mark.contains(x, y, TOUCH_SLACK) }

    // An arc that is not out at all is kept inside the dot, where it cannot be seen.
    private fun arc(index: Int): GlassPart {
        val amount = out[index].value.toFloat()

        return if (amount < GONE_BELOW) {
            glassArc(x = 0f, y = DOT_Y, radius = 0f, TUCKED_RADIUS * 2f, sweep = 0f, turn = 0f, 0f)
        } else {
            glassArc(x = 0f, y = DOT_Y, radiusOf(index, amount), wallOf(amount), ARC_SWEEP * amount, turn = 0f, reach = 0f)
        }
    }

    // A spot of color wanders along its arc while the arc is out.
    private fun ride(index: Int, colors: OfflineColors, light: Float, lean: Float) {
        val amount = out[index].value.toFloat()

        if (amount >= GONE_BELOW) {
            val radius = radiusOf(index, amount)
            val sweep = ARC_SWEEP * amount
            val along = (lean + SPOT_WANDER * sin(clock * SPOT_WANDER_RATE + index * SPOT_WANDER_PHASE_STEP).toFloat()) * sweep
            val spot = spots[index]

            spot.place(radius * sin(along), DOT_Y - radius * cos(along), wallOf(amount) * SPOT_RADIUS)
            if (spot.radius >= GLASS_SMALLEST_PIXELS) {
                spot.settle(clock, isStill, light, inkLook, colors.spots[index])
                drops += spot
            }
        }
    }

    private fun radiusOf(index: Int, amount: Float): Float =
        (NEAREST_ARC_RADIUS + index * ARC_APART) * lerp(SHORT_AT_FIRST, 1f, amount)

    private fun wallOf(amount: Float): Float = ARC_WALL * smooth(amount / FULL_WALL_BY)
}
