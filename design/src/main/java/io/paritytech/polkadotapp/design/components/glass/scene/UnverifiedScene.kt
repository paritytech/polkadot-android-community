package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.UNVERIFIED_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.UnverifiedMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_OBJECT_LIGHT_SHADOW
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_SMALLEST_PIXELS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPictureScene
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose
import io.paritytech.polkadotapp.design.components.glass.engine.glassArc
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import io.paritytech.polkadotapp.design.components.glass.engine.glassDeviceLook
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The picture is this many units wide, measured from its middle.
private const val UNITS_ACROSS = 1800f

private const val PHONE_HALF_WIDTH = 235f
private const val PHONE_HALF_HEIGHT = 400f
private const val PHONE_CORNER = 56f
private const val YOU_Y = -120f
private const val YOU_RADIUS = 105f
private const val PERSON_RADIUS = 64f
private const val TUCKED_RADIUS = 60f
private const val PEOPLE = 2
private const val FIRST_PERSON_PHASE = 2.9
private const val PERSON_PHASE_STEP = 1.7
private val PEOPLE_X = floatArrayOf(-80f, 84f)
private val PEOPLE_Y = floatArrayOf(130f, 215f)
private val PEOPLE_TINTS = intArrayOf(0, 3)

private const val SEAL_RADIUS = 640f
private const val SEAL_WALL = 160f

// How far round the seal gets when it stops short and when it closes, as half the angle it covers.
private const val SEAL_SHORT = 2.7
private const val SEAL_CLOSED = PI

private const val GONE_BELOW = 0.03f
private const val SPOT_RADIUS = 0.42f
private const val SPOTS = 2
private const val FIRST_SPOT_PHASE = 0.4
private const val SPOT_PHASE_STEP = 2.3
private val SPOT_ALONG = floatArrayOf(0.93f, 0.45f)
private val SPOT_TINTS = intArrayOf(4, 1)

// One try, in seconds.
private const val TRY_SECONDS = 7.0
private const val BEAD_AT = 0.3f
private const val WIND_FROM = 0.7f
private const val WIND_FOR = 2.3f
private val STRAIN_AT = floatArrayOf(3.3f, 3.85f)
private const val LET_GO_AT = 4.5f
private const val GONE_AT = 5.1f

private const val STRAIN = 1.5

// When the check failed instead.
private const val SET_AT = 3.05f
private const val SET_PULSE = 1.4
private const val CRACK_AT = 3.9f
private const val THIN_FROM = 4.2f
private const val FALL_APART = 300f
private const val FALL_DROP = 520f
private const val FALL_SPIN = 0.3f
private const val STILL_FALLEN_FOR = 0.3f
private const val CRACK_SHOVE = 70.0
private const val CRACK_STRETCH = 0.05

private const val WIND_STIFFNESS = 60.0
private const val WIND_DAMPING = 0.85
private const val THICK_STIFFNESS = 80.0
private const val THICK_DAMPING = 0.8
private const val LET_GO_SHOVE = 45.0
private const val LET_GO_STRETCH = 0.03
private const val BREATH = 5f

private const val STRETCH_PER_UNIT = 0.00025
private const val TOUCH_SLACK = 60f

private const val HALF_PI = (PI / 2.0).toFloat()
private const val NOT_CRACKED = -1f

private const val PARTS = 3
private const val PHONE = 0
private const val SEAL = 1
private const val OTHER_HALF = 2
private const val DROPS_MOST = 1 + PEOPLE + SPOTS

internal class UnverifiedColors(
    val backdrop: FloatArray,
    val mark: GlassLook,
    val you: FloatArray,
    val people: List<FloatArray>,
    val spots: List<FloatArray>
)

// Two layers, innermost first: the drops of color, then the phone and its seal.
internal class UnverifiedScene(isStill: Boolean) :
    GlassPictureScene<UnverifiedColors>(isStill, UNVERIFIED_ASPECT_RATIO, UNITS_ACROSS, lift = 0f) {
    private val mark = GlassFigure(PARTS, STRETCH_PER_UNIT)
    private val you = glassYou()
    private val people = List(PEOPLE) { GlassLens(phase = FIRST_PERSON_PHASE + it * PERSON_PHASE_STEP, sway = 1.0) }
    private val spots = List(SPOTS) { GlassLens(phase = FIRST_SPOT_PHASE + it * SPOT_PHASE_STEP, sway = 1.0) }
    private val wound = GlassEased(WIND_STIFFNESS, WIND_DAMPING)
    private val thick = GlassEased(THICK_STIFFNESS, THICK_DAMPING)
    private val drops = ArrayList<GlassLens>(DROPS_MOST)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = DROPS_MOST, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(mark))
    )

    private var started = 0.0
    private var moment: UnverifiedMoment? = null

    // The clock as the last frame left it. `clock - step` is not always that to the last bit.
    private var clockBefore = 0.0

    init {
        you.pose.parent = mark.pose
        people.forEach { it.pose.parent = mark.pose }
        spots.forEach { it.pose.parent = mark.pose }
        mark.put(
            PHONE,
            glassBox(x = 0f, y = 0f, PHONE_HALF_WIDTH, PHONE_HALF_HEIGHT, PHONE_CORNER, turn = 0f, reach = 0f)
        )
    }

    fun show(next: UnverifiedMoment) {
        if (next != moment) {
            moment = next
            started = clock
            // The still frame is the seal as far round as it gets: stopped short, or broken.
            wound.snap(if (isStill) next.farthest() else 0.0)
            thick.snap(if (isStill) 1.0 else 0.0)
        }
    }

    override fun colorsFor(palette: GlassPalette) = UnverifiedColors(
        backdrop = glassBackdrop(palette),
        mark = glassDeviceLook(palette.isDark, GLASS_OBJECT_LIGHT_SHADOW),
        you = palette.ink.toFloats(),
        people = PEOPLE_TINTS.map(palette::tint),
        spots = SPOT_TINTS.map(palette::tint)
    )

    override fun frame(colors: UnverifiedColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        val before = timeInTry(clockBefore)

        if (step > 0.0) play(before, timeInTry(clock), step)

        drops.clear()
        buildSeal(colors, light)
        mark.seat(BREATH)
        mark.settle(clock, isStill, light, colors.mark, colors.backdrop)
        placeDrops(colors, light)
        clockBefore = clock
    }

    override fun poseAt(x: Float, y: Float): GlassPose? = mark.pose.takeIf { mark.contains(x, y, TOUCH_SLACK) }

    private fun timeInTry(at: Double): Float =
        (((at - started) / TRY_SECONDS).let { it - floor(it) } * TRY_SECONDS).toFloat()

    // Each thing that happens in a try happens once, on the step that passes its time.
    private fun play(before: Float, time: Float, step: Double) {
        if (moment == UnverifiedMoment.Failed) {
            thick.target = if (time > BEAD_AT && time < THIN_FROM) 1.0 else 0.0
            wound.target = SEAL_CLOSED * smooth((time - WIND_FROM) / WIND_FOR)
            if (before < SET_AT && time >= SET_AT) thick.push(SET_PULSE)
            if (before < CRACK_AT && time >= CRACK_AT) {
                mark.pose.kick(clock, alongX = 1.0, alongY = 0.0, CRACK_SHOVE, CRACK_STRETCH)
            }
        } else {
            thick.target = if (time > BEAD_AT && time < GONE_AT) 1.0 else 0.0
            wound.target = if (time < LET_GO_AT) SEAL_SHORT * smooth((time - WIND_FROM) / WIND_FOR) else 0.0
            if (STRAIN_AT.any { before < it && time >= it }) wound.push(STRAIN)
            if (before < LET_GO_AT && time >= LET_GO_AT) {
                mark.pose.kick(clock, alongX = 1.0, alongY = 0.0, LET_GO_SHOVE, LET_GO_STRETCH)
            }
        }
        wound.advance(step)
        thick.advance(step)
    }

    private fun secondsSinceCrack(): Float = when {
        moment != UnverifiedMoment.Failed -> NOT_CRACKED
        isStill -> STILL_FALLEN_FOR
        timeInTry(clock) >= CRACK_AT -> timeInTry(clock) - CRACK_AT
        else -> NOT_CRACKED
    }

    private fun buildSeal(colors: UnverifiedColors, light: Float) {
        val amount = thick.value.toFloat()
        val wall = SEAL_WALL * amount
        val cracked = secondsSinceCrack()

        when {
            amount < GONE_BELOW -> {
                mark.put(SEAL, tucked())
                mark.put(OTHER_HALF, tucked())
            }

            cracked < 0f -> {
                val sweep = wound.value.toFloat().coerceIn(0f, SEAL_CLOSED.toFloat())

                // Turned by as much as it sweeps, it runs from straight up round to twice that.
                mark.put(SEAL, glassArc(x = 0f, y = 0f, SEAL_RADIUS, wall, sweep, turn = sweep, reach = 0f))
                mark.put(OTHER_HALF, tucked())
                for (index in spots.indices) {
                    placeSpot(index, x = 0f, y = 0f, round = 2f * sweep * SPOT_ALONG[index], wall, colors, light)
                }
            }

            else -> {
                val drop = FALL_DROP * cracked * cracked

                for (index in spots.indices) {
                    // By now the leading color is in the left half and the other in the right.
                    val side = if (index == 0) -1f else 1f
                    val x = side * FALL_APART * cracked
                    val spin = side * FALL_SPIN * cracked
                    val round = 2f * SEAL_CLOSED.toFloat() * SPOT_ALONG[index] + spin

                    mark.put(
                        if (index == 0) OTHER_HALF else SEAL,
                        glassArc(x, drop, SEAL_RADIUS, wall, sweep = HALF_PI, turn = side * HALF_PI + spin, reach = 0f)
                    )
                    placeSpot(index, x, drop, round, wall, colors, light)
                }
            }
        }
    }

    // A part that is not needed is kept inside the phone, where it cannot be seen.
    private fun tucked() =
        glassArc(x = 0f, y = 0f, radius = 0f, TUCKED_RADIUS * 2f, sweep = 0f, turn = 0f, reach = 0f)

    // `round` is in radians clockwise from straight up, on a ring about (`x`, `y`).
    private fun placeSpot(index: Int, x: Float, y: Float, round: Float, wall: Float, colors: UnverifiedColors, light: Float) {
        val spot = spots[index]

        spot.place(x + SEAL_RADIUS * sin(round), y - SEAL_RADIUS * cos(round), wall * SPOT_RADIUS)
        if (spot.radius >= GLASS_SMALLEST_PIXELS) {
            spot.settle(clock, isStill, light, inkLook, colors.spots[index])
            drops += spot
        }
    }

    private fun placeDrops(colors: UnverifiedColors, light: Float) {
        you.place(x = 0f, y = YOU_Y, YOU_RADIUS)
        you.settle(clock, isStill, light, inkLook, colors.you)
        drops += you
        for (index in people.indices) {
            val person = people[index]

            person.place(PEOPLE_X[index], PEOPLE_Y[index], PERSON_RADIUS)
            person.settle(clock, isStill, light, inkLook, colors.people[index])
            drops += person
        }
    }

    private fun UnverifiedMoment.farthest(): Double = when (this) {
        UnverifiedMoment.Unsupported -> SEAL_SHORT
        UnverifiedMoment.Failed -> SEAL_CLOSED
    }
}
