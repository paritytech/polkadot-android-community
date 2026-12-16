package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.PASSKEY_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_SMALLEST_PIXELS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassEase
import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPictureScene
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBeadLook
import io.paritytech.polkadotapp.design.components.glass.engine.glassObjectLook
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.COOL
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.NARROWEST_FACE
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.PARTS
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.SPOTS
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.SPOT_NUMBERS
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.TUG_AT_SECONDS
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.TUG_EVERY_SECONDS
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.WARM
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeySketch.Companion.YOU
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// Picture units: this many across, measured from the middle with Y running down.
private const val UNITS_ACROSS = 1900f

private const val MELTED_AFTER_SECONDS = 1.3
private const val TUG_SHOVE = 70.0
private const val TUG_STRETCH = 0.07

private const val BEADS = 12
private const val BEAD_COLUMNS = 4
private const val BEAD_SPACING = 400f
private const val BEAD_RADIUS = 150f
private const val FIRST_BEAD_PHASE = 2.3
private const val BEAD_PHASE_STEP = 1.7
private const val PIP_RADIUS = 0.36f
private const val FIRST_PIP_PHASE = 0.9
private const val PIP_PHASE_STEP = 2.9
private const val BEAD_FIRST_SECONDS = 0.35
private const val BEAD_EVERY_SECONDS = 0.05
private const val BEAD_WAVE_EVERY_SECONDS = 4.2
private const val BEAD_WAVE_STEP_SECONDS = 0.11
private const val BEAD_WAVE = 0.1f
private const val BEAD_WAVE_WIDTH = 0.02f

private const val FIRST_INK_PHASE = 1.3
private const val INK_PHASE_STEP = 2.1
private const val WARM_TINT = 0
private const val COOL_TINT = 1
private const val THIRD_TINT = 4

private const val STRETCH_PER_UNIT = 0.00025
private const val TOUCH_SLACK = 70f
private const val TOUCH_SCALE = 1.4f
private const val SETTLE_SHOVE = 240.0
private const val SETTLE_STRETCH = 0.22
private const val SNAP_SHOVE = 300.0
private const val SNAP_STRETCH = 0.4

private const val TILT_SLIDE = 16f

private class Bead(index: Int) {
    val homeX = (index % BEAD_COLUMNS - (BEAD_COLUMNS - 1) / 2f) * BEAD_SPACING
    val homeY = (index / BEAD_COLUMNS - (BEADS / BEAD_COLUMNS - 1) / 2f) * BEAD_SPACING
    val lens = GlassLens(phase = FIRST_BEAD_PHASE + index * BEAD_PHASE_STEP, sway = 0.6)
    val pip = GlassLens(phase = FIRST_PIP_PHASE + index * PIP_PHASE_STEP, sway = 0.6)
    val x = GlassEased(stiffness = 46.0, damping = 0.68)
    val y = GlassEased(stiffness = 46.0, damping = 0.68)
    val size = GlassEased(stiffness = 46.0, damping = 0.7)

    init {
        pip.pose.parent = lens.pose
    }

    fun rest(isOut: Boolean) {
        x.snap(if (isOut) homeX.toDouble() else 0.0)
        y.snap(if (isOut) homeY.toDouble() else 0.0)
        size.snap(if (isOut) 1.0 else 0.0)
    }
}

internal class PasskeyColors(
    val backdrop: FloatArray,
    val glass: GlassLook,
    val bead: GlassLook,
    val you: FloatArray,
    val warm: FloatArray,
    val cool: FloatArray,
    val third: FloatArray
)

// Three layers, innermost first: the drops and the pips of the beads, the figure, then the beads.
internal class PasskeyScene(isStill: Boolean) :
    GlassPictureScene<PasskeyColors>(isStill, PASSKEY_ASPECT_RATIO, UNITS_ACROSS, lift = 0f) {
    private val figure = GlassFigure(PARTS, STRETCH_PER_UNIT)
    private val inks = List(SPOTS) { GlassLens(phase = FIRST_INK_PHASE + it * INK_PHASE_STEP, sway = 1.0) }
    private val beads = List(BEADS) { Bead(it) }
    private val shownInks = ArrayList<GlassLens>(SPOTS + BEADS)
    private val shownFigures = ArrayList<GlassFigure>(1)
    private val shownBeads = ArrayList<GlassLens>(BEADS)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = SPOTS + BEADS, isFilled = true, bodies = shownInks),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = shownFigures),
        GlassLayer(GlassKind.Orbs, capacity = BEADS, isFilled = false, bodies = shownBeads)
    )

    private val sketch = PasskeySketch()
    private val spots = GlassEase(SPOTS * SPOT_NUMBERS, stiffness = 34.0, damping = 0.8)
    private val turn = GlassEased(stiffness = 34.0, damping = 0.75)
    private val face = GlassEased(stiffness = 90.0, damping = 1.0)

    private var moment: PasskeyMoment? = null
    private var since = 0.0
    private var tugs = 0

    override val isStarted: Boolean get() = moment != null

    init {
        inks.forEach { it.pose.parent = figure.pose }
    }

    // The first moment, and every moment of a still picture, is snapped to. Later ones are flowed into.
    fun show(next: PasskeyMoment) {
        if (next != moment) {
            val isFirst = moment == null

            moment = next
            since = clock
            tugs = 0
            if (isFirst || isStill) {
                sketch.draw(next, seconds = if (isStill) MELTED_AFTER_SECONDS * 2.0 else 0.0, clock)
                sketch.parts.forEachIndexed { index, part -> figure.put(index, part) }
                sketch.spots.forEachIndexed { index, value -> spots.targets[index] = value.toDouble() }
                spots.snap()
                turn.snap(sketch.turn.toDouble())
                face.snap(sketch.face.toDouble())
                beads.forEach { it.rest(isOut = isStill && next == PasskeyMoment.Beads) }
                if (!isStill && next != PasskeyMoment.Beads) {
                    figure.pose.kick(clock, alongX = 0.0, alongY = 1.0, SETTLE_SHOVE, SETTLE_STRETCH)
                }
            } else if (next == PasskeyMoment.Snapped) {
                figure.pose.kick(clock, alongX = 0.8, alongY = -0.6, SNAP_SHOVE, SNAP_STRETCH)
            }
        }
    }

    override fun colorsFor(palette: GlassPalette) = PasskeyColors(
        backdrop = glassBackdrop(palette),
        glass = glassObjectLook(palette.isDark),
        bead = glassBeadLook(palette.isDark),
        you = palette.ink.toFloats(),
        warm = palette.tint(WARM_TINT),
        cool = palette.tint(COOL_TINT),
        third = palette.tint(THIRD_TINT)
    )

    override fun frame(colors: PasskeyColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        val now = moment

        if (now != null && step > 0.0) follow(now, step)

        val isMelted = now == PasskeyMoment.Beads && (isStill || clock - since > MELTED_AFTER_SECONDS)

        figure.turn = turn.value.toFloat()
        figure.pose.centerX = middleX
        figure.pose.centerY = middleY
        figure.pose.unit = unit
        figure.settle(clock, isStill, light, colors.glass, colors.backdrop)
        shownFigures.clear()
        if (!isMelted) shownFigures += figure
        placeDrops(colors, light, tiltX, tiltY)
        placeBeads(colors, light)
    }

    override fun poseAt(x: Float, y: Float): GlassPose? =
        shownBeads.lastOrNull { it.contains(x, y, TOUCH_SCALE) }?.pose
            ?: figure.pose.takeIf { shownFigures.isNotEmpty() && figure.contains(x, y, TOUCH_SLACK) }

    private fun follow(now: PasskeyMoment, step: Double) {
        val seconds = clock - since

        sketch.draw(now, seconds, clock)
        sketch.parts.forEachIndexed { index, part -> figure.aim(index, part) }
        sketch.spots.forEachIndexed { index, value -> spots.targets[index] = value.toDouble() }
        turn.target = sketch.turn.toDouble()
        face.target = sketch.face.toDouble()
        figure.advance(step)
        spots.advance(step)
        turn.advance(step)
        face.advance(step)

        if (now == PasskeyMoment.Locked && seconds > tugs * TUG_EVERY_SECONDS + TUG_AT_SECONDS) {
            tugs++
            figure.pose.kick(clock, alongX = 0.0, alongY = -1.0, TUG_SHOVE, TUG_STRETCH)
        }
        beads.forEachIndexed { index, bead ->
            val isOut = now == PasskeyMoment.Beads && seconds > BEAD_FIRST_SECONDS + index * BEAD_EVERY_SECONDS

            bead.x.target = if (isOut) bead.homeX.toDouble() else 0.0
            bead.y.target = if (isOut) bead.homeY.toDouble() else 0.0
            bead.size.target = if (isOut) 1.0 else 0.0
            bead.x.advance(step)
            bead.y.advance(step)
            bead.size.advance(step)
        }
    }

    private fun placeDrops(colors: PasskeyColors, light: Float, tiltX: Float, tiltY: Float) {
        val angle = figure.turn

        shownInks.clear()
        inks.forEachIndexed { index, drop ->
            val x = spots.values[index * SPOT_NUMBERS].toFloat() - if (index == YOU) 0f else TILT_SLIDE * tiltX
            val y = spots.values[index * SPOT_NUMBERS + 1].toFloat() + if (index == YOU) 0f else TILT_SLIDE * tiltY
            val radius = spots.values[index * SPOT_NUMBERS + 2].toFloat() * unit

            if (radius >= GLASS_SMALLEST_PIXELS) {
                val fill = when (index) {
                    YOU -> colors.you
                    WARM -> colors.warm
                    COOL -> colors.cool
                    else -> colors.third
                }

                // Seen through the ring of a key that is turning, you are as narrow as the ring is.
                if (index == YOU) {
                    drop.pose.squash(cos(angle), sin(angle), along = 1f, across = face.value.toFloat().coerceIn(NARROWEST_FACE, 1f))
                }
                drop.pose.centerX = middleX + (cos(angle) * x - sin(angle) * y) * unit
                drop.pose.centerY = middleY + (sin(angle) * x + cos(angle) * y) * unit
                drop.radius = radius
                drop.settle(clock, isStill, light, inkLook, fill)
                shownInks += drop
            }
        }
    }

    // Adds each bead's pip to the drops, so it runs after placeDrops has cleared them.
    private fun placeBeads(colors: PasskeyColors, light: Float) {
        val wave = (clock - since).mod(BEAD_WAVE_EVERY_SECONDS)

        shownBeads.clear()
        beads.forEachIndexed { index, bead ->
            val into = (wave - index * BEAD_WAVE_STEP_SECONDS).toFloat()
            val swell = if (isStill) 1f else 1f + BEAD_WAVE * exp(-into * into / BEAD_WAVE_WIDTH)
            val radius = BEAD_RADIUS * bead.size.value.toFloat().coerceAtLeast(0f) * swell * unit

            if (radius >= GLASS_SMALLEST_PIXELS) {
                bead.lens.pose.centerX = middleX + bead.x.value.toFloat() * unit
                bead.lens.pose.centerY = middleY + bead.y.value.toFloat() * unit
                bead.lens.radius = radius
                bead.lens.settle(clock, isStill, light, colors.bead, colors.backdrop)
                bead.pip.pose.centerX = bead.lens.pose.centerX
                bead.pip.pose.centerY = bead.lens.pose.centerY
                bead.pip.radius = radius * PIP_RADIUS
                bead.pip.settle(clock, isStill, light, inkLook, colors.you)
                shownBeads += bead.lens
                shownInks += bead.pip
            }
        }
    }
}
