package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPart
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// The key lies along X before the whole figure is turned, its shaft in two halves that meet where it
// breaks. Every measure is taken times KEY_SIZE, so that resizing the key keeps its parts in proportion.
private const val KEY_SIZE = 1.15f
private const val BOW_X = -430f * KEY_SIZE
private const val BOW_RADIUS = 330f * KEY_SIZE
private const val BOW_WALL = 150f * KEY_SIZE
private const val SHAFT_HALF = 95f * KEY_SIZE
private const val NEAR_X = 75f * KEY_SIZE
private const val NEAR_HALF = 225f * KEY_SIZE
private const val FAR_X = 480f * KEY_SIZE
private const val FAR_HALF = 280f * KEY_SIZE
private const val BREAK_X = 250f * KEY_SIZE
private const val BREAK_SLANT = 0.4f
private const val TOOTH_A_X = 660f * KEY_SIZE
private const val TOOTH_A_Y = 165f * KEY_SIZE
private const val TOOTH_A_HALF_WIDTH = 70f * KEY_SIZE
private const val TOOTH_A_HALF_HEIGHT = 130f * KEY_SIZE
private const val TOOTH_B_X = 400f * KEY_SIZE
private const val TOOTH_B_Y = 130f * KEY_SIZE
private const val TOOTH_B_HALF_WIDTH = 65f * KEY_SIZE
private const val TOOTH_B_HALF_HEIGHT = 95f * KEY_SIZE
private const val TOOTH_CORNER = 50f * KEY_SIZE
private const val TOOTH_EDGE_ON = 55f * KEY_SIZE
private const val KEY_TURN = -0.62f
private const val KEY_MELT = 90f * KEY_SIZE
private const val SHAFT_MELT = 60f * KEY_SIZE
private const val TOOTH_MELT = 36f * KEY_SIZE
private const val REJOIN_MELT = 80f * KEY_SIZE
private const val SPARE = 50f
private const val FAR_SPARE_ALONG = 90f

private const val KEY_BOB = 12f
private const val KEY_BOB_RATE = 1.1
private const val KEY_ROCK = 0.02f
private const val KEY_ROCK_RATE = 0.7

private const val APART_NEAR_X = -125f
private const val APART_NEAR_Y = 20f
private const val APART_NEAR_TURN = -0.12f
private const val APART_FAR_X = 115f
private const val APART_FAR_Y = -35f
private const val APART_FAR_TURN = 0.2f
private const val APART_BOB = 8f
private const val APART_BOB_RATE = 0.8
private const val APART_FAR_LATER = 2.0

private const val SNAP_THROW = 150f
private const val SNAP_THROW_FADE = 3.2f
private const val SNAP_GAP = 62f
private const val SNAP_LEAN_IN = 44f
private const val SNAP_LEAN_RATE = 2.6f
private const val SNAP_LEAN_LATER = 1.2f
private const val SNAP_LEAN_TURN = 0.06f
private const val SNAP_NEAR_Y = 6f
private const val SNAP_NEAR_TURN = -0.06f
private const val SNAP_FAR_Y = -10f
private const val SNAP_FAR_TURN = 0.1f

// The padlock's arch is the top of a long ring, cut off at SHACKLE_FEET, above where the ring turns back in.
private const val SHACKLE_Y = -110f
private const val SHACKLE_HALF_WIDTH = 310f
private const val SHACKLE_HALF_HEIGHT = 520f
private const val SHACKLE_WALL = 165f
private const val SHACKLE_FEET = 200f
private const val BODY_Y = 290f
private const val BODY_HALF_WIDTH = 440f
private const val BODY_HALF_HEIGHT = 350f
private const val BODY_CORNER = 140f
private const val BODY_MELT = 50f
private const val BODY_SPARE_Y = 100f
private const val BODY_LOW_SPARE_Y = 160f
private const val SPARE_CUT_CLEAR = 4f
private const val HINGE_X = 228f
private const val HINGE_Y = -40f
private const val OPEN_TURN = 0.38f
private const val OPEN_LIFT = 50f
private const val OPEN_SWING = 0.07f
private const val OPEN_SWING_RATE = 2.1f
private const val TUG_LIFT = 60f
private const val TUG_WIDTH = 0.012f

private const val TURN_RATE = 1.75
private const val SPIN_UP_SECONDS = 0.4

private const val PUDDLE = 250f
private const val PUDDLE_MELT = 220f
private const val PUDDLE_SECONDS = 0.45
private const val GONE_SIZE = 1f

private const val BOW = 0
private const val NEAR = 1
private const val FAR = 2
private const val TOOTH_A = 3
private const val TOOTH_B = 4
private const val SPARE_A = 5
private const val SPARE_B = 6
private const val SPARE_C = 7

private const val YOU_RADIUS = 118f * KEY_SIZE
private const val YOU_DRIFT_RING = 22f * KEY_SIZE
private const val YOU_DRIFT_BODY = 30f
private const val YOU_DRIFT_RATE_X = 0.47
private const val YOU_DRIFT_RATE_Y = 0.59
private const val YOU_DRIFT_LATER_X = 0.6

// Behind the key each color wanders about its `at` on the shaft, as far as its `along` either way and
// LOOSE_ACROSS to either side, which keeps it passing behind the glass and out of the ring's hole, where
// you are. A broken key leaves each less room, short of the break, and all but the first join the far
// piece. Each goes at its own `pace`, one of them backward.
private class Loose(
    val at: Float,
    val along: Float,
    val atBroken: Float,
    val alongBroken: Float,
    val pace: Double,
    val isOnNear: Boolean
)

private val LOOSE = listOf(
    Loose(at = 60f, along = 230f, atBroken = 10f, alongBroken = 170f, pace = 1.0, isOnNear = true),
    Loose(at = 615f, along = 180f, atBroken = 700f, alongBroken = 90f, pace = -0.83, isOnNear = false),
    Loose(at = 345f, along = 110f, atBroken = 520f, alongBroken = 90f, pace = 0.67, isOnNear = false)
)
private const val COLOR_RADIUS = 66f * KEY_SIZE
private const val LOOSE_ACROSS = 225f
private const val LOOSE_MAIN = 0.72f
private const val LOOSE_LESSER = 0.28f
private const val LOOSE_PHASE_STEP = 2.3
private const val LOOSE_ALONG_RATE = 0.29
private const val LOOSE_ALONG_LESSER_RATE = 0.67
private const val LOOSE_ALONG_LESSER_LATER = 1.9
private const val LOOSE_ACROSS_RATE = 0.47
private const val LOOSE_ACROSS_LATER = 0.8
private const val LOOSE_ACROSS_LESSER_RATE = 1.03

private const val ARCH_WARM_X = -165f
private const val ARCH_WARM_UP = 370f
private const val BODY_COLORS_BELOW = 200f

// Once the key has melted the colors go on wandering behind the beads, for the beads to bend: each about
// a place of its own, as far as its reach either way, at rates that never fall into step.
private class Melted(
    val x: Float,
    val y: Float,
    val reachX: Float,
    val reachY: Float,
    val rateX: Double,
    val rateY: Double,
    val laterX: Double,
    val laterY: Double,
    val radius: Float
)

private val MELTED = listOf(
    Melted(x = -330f, y = -200f, reachX = 270f, reachY = 190f, rateX = 0.31, rateY = 0.23, laterX = 0.0, laterY = 0.0, radius = 105f),
    Melted(x = 330f, y = 200f, reachX = 270f, reachY = 190f, rateX = 0.27, rateY = 0.19, laterX = 2.0, laterY = 1.0, radius = 110f),
    Melted(x = 0f, y = 0f, reachX = 300f, reachY = 210f, rateX = 0.21, rateY = 0.29, laterX = 4.0, laterY = 2.5, radius = 100f)
)

private const val HALF_PI = (PI / 2.0).toFloat()

private val HOME = Shift(x = 0f, y = 0f, turn = 0f)

// How far one piece of the key has moved, and turned about the point where the key breaks.
private class Shift(val x: Float, val y: Float, val turn: Float) {
    fun x(atX: Float, atY: Float): Float = BREAK_X + cos(turn) * (atX - BREAK_X) - sin(turn) * atY + x

    fun y(atX: Float, atY: Float): Float = sin(turn) * (atX - BREAK_X) + cos(turn) * atY + y
}

// The figure has the same eight parts in every moment, so that each has something to flow from: a part a
// moment has no use for is tucked inside another.
internal class PasskeySketch {
    val parts = Array(PARTS) { spare(x = 0f, y = 0f) }

    val spots = FloatArray(SPOTS * SPOT_NUMBERS)
    var turn = 0f

    // How face on the ring is, which is how round the drop inside it looks.
    var face = 1f

    // `seconds` runs from the start of the moment. `clock` has run since the picture first showed, which
    // keeps the idle drift from starting over with every moment.
    fun draw(now: PasskeyMoment, seconds: Double, clock: Double) {
        val time = seconds.toFloat()

        when (now) {
            PasskeyMoment.Key -> {
                val bob = Shift(
                    x = 0f,
                    y = KEY_BOB * sin(clock * KEY_BOB_RATE).toFloat(),
                    turn = KEY_ROCK * sin(clock * KEY_ROCK_RATE).toFloat()
                )

                key(clock, face = 1f, near = bob, far = bob, isBroken = false, rejoin = 0f)
            }

            PasskeyMoment.Turning -> {
                val angle = TURN_RATE * (seconds - SPIN_UP_SECONDS * (1.0 - exp(-seconds / SPIN_UP_SECONDS)))

                key(clock, face = cos(angle).toFloat(), near = HOME, far = HOME, isBroken = false, rejoin = 0f)
            }

            PasskeyMoment.Apart -> key(
                clock,
                face = 1f,
                near = Shift(
                    x = APART_NEAR_X * KEY_SIZE,
                    y = APART_NEAR_Y * KEY_SIZE + APART_BOB * sin(clock * APART_BOB_RATE).toFloat(),
                    turn = APART_NEAR_TURN
                ),
                far = Shift(
                    x = APART_FAR_X * KEY_SIZE,
                    y = APART_FAR_Y * KEY_SIZE + APART_BOB * sin(clock * APART_BOB_RATE + APART_FAR_LATER).toFloat(),
                    turn = APART_FAR_TURN
                ),
                isBroken = true,
                rejoin = 0f
            )

            PasskeyMoment.Snapped -> {
                // Thrown apart, then leaning in again and again, close enough to begin to join.
                val lean = max(sin(time * SNAP_LEAN_RATE - SNAP_LEAN_LATER), 0f).let { it * it }
                val gap = (SNAP_THROW * exp(-time * SNAP_THROW_FADE) + SNAP_GAP - SNAP_LEAN_IN * lean) * KEY_SIZE

                key(
                    clock,
                    face = 1f,
                    near = Shift(x = -gap, y = SNAP_NEAR_Y, turn = SNAP_NEAR_TURN),
                    far = Shift(x = gap, y = SNAP_FAR_Y, turn = SNAP_FAR_TURN - SNAP_LEAN_TURN * lean),
                    isBroken = true,
                    rejoin = lean
                )
            }

            PasskeyMoment.Unlocked -> padlock(
                clock,
                swing = OPEN_TURN + OPEN_SWING * sin(time * OPEN_SWING_RATE),
                lift = OPEN_LIFT
            )

            PasskeyMoment.Locked -> {
                val into = (seconds - floor(seconds / TUG_EVERY_SECONDS) * TUG_EVERY_SECONDS - TUG_AT_SECONDS).toFloat()

                padlock(clock, swing = 0f, lift = TUG_LIFT * exp(-into * into / TUG_WIDTH))
            }

            PasskeyMoment.Beads -> puddle(clock, if (seconds < PUDDLE_SECONDS) PUDDLE else GONE_SIZE)
        }
    }

    private fun key(clock: Double, face: Float, near: Shift, far: Shift, isBroken: Boolean, rejoin: Float) {
        val flat = abs(face)
        val edge = sqrt(1f - flat * flat)
        val bowHalf = BOW_RADIUS * flat + SHAFT_HALF * edge

        turn = KEY_TURN
        this.face = max(flat, NARROWEST_FACE)
        parts[BOW] = GlassPart(
            x = near.x(BOW_X, 0f),
            y = near.y(BOW_X, 0f),
            turn = near.turn,
            halfWidth = BOW_RADIUS,
            halfHeight = bowHalf,
            corner = bowHalf,
            hollow = (1f - BOW_WALL / (2f * bowHalf)).coerceAtLeast(0f),
            cutTurn = HALF_PI,
            cutAt = BOW_RADIUS * 2f,
            reach = 0f
        )
        parts[NEAR] = GlassPart(
            x = near.x(NEAR_X, 0f),
            y = near.y(NEAR_X, 0f),
            turn = near.turn,
            halfWidth = NEAR_HALF,
            halfHeight = SHAFT_HALF,
            corner = SHAFT_HALF,
            hollow = 0f,
            cutTurn = BREAK_SLANT,
            cutAt = if (isBroken) (BREAK_X - NEAR_X) * cos(BREAK_SLANT) else hypot(NEAR_HALF, SHAFT_HALF),
            reach = KEY_MELT
        )
        parts[FAR] = GlassPart(
            x = far.x(FAR_X, 0f),
            y = far.y(FAR_X, 0f),
            turn = far.turn,
            halfWidth = FAR_HALF,
            halfHeight = SHAFT_HALF,
            corner = SHAFT_HALF,
            hollow = 0f,
            cutTurn = PI.toFloat() + BREAK_SLANT,
            cutAt = if (isBroken) (FAR_X - BREAK_X) * cos(BREAK_SLANT) else hypot(FAR_HALF, SHAFT_HALF),
            reach = if (isBroken) REJOIN_MELT * rejoin else SHAFT_MELT
        )
        parts[TOOTH_A] = glassBox(
            x = far.x(TOOTH_A_X, TOOTH_A_Y * face),
            y = far.y(TOOTH_A_X, TOOTH_A_Y * face),
            halfWidth = TOOTH_A_HALF_WIDTH,
            halfHeight = TOOTH_A_HALF_HEIGHT * flat + TOOTH_EDGE_ON * edge,
            corner = TOOTH_CORNER,
            turn = far.turn,
            reach = TOOTH_MELT
        )
        parts[TOOTH_B] = glassBox(
            x = far.x(TOOTH_B_X, TOOTH_B_Y * face),
            y = far.y(TOOTH_B_X, TOOTH_B_Y * face),
            halfWidth = TOOTH_B_HALF_WIDTH,
            halfHeight = TOOTH_B_HALF_HEIGHT * flat + TOOTH_EDGE_ON * edge,
            corner = TOOTH_CORNER,
            turn = far.turn,
            reach = TOOTH_MELT
        )
        parts[SPARE_A] = spare(near.x(NEAR_X, 0f), near.y(NEAR_X, 0f))
        parts[SPARE_B] = spare(far.x(FAR_X - FAR_SPARE_ALONG, 0f), far.y(FAR_X - FAR_SPARE_ALONG, 0f))
        parts[SPARE_C] = spare(far.x(FAR_X + FAR_SPARE_ALONG, 0f), far.y(FAR_X + FAR_SPARE_ALONG, 0f))

        // Across the ring you keep to what can be seen of it as it turns.
        val youX = BOW_X + YOU_DRIFT_RING * sin(clock * YOU_DRIFT_RATE_X + YOU_DRIFT_LATER_X).toFloat()
        val youY = YOU_DRIFT_RING * cos(clock * YOU_DRIFT_RATE_Y).toFloat() * face

        spot(YOU, near.x(youX, youY), near.y(youX, youY), YOU_RADIUS)
        LOOSE.forEachIndexed { color, row ->
            loose(
                clock,
                index = WARM + color,
                at = if (isBroken) row.atBroken else row.at,
                along = if (isBroken) row.alongBroken else row.along,
                row.pace,
                piece = if (row.isOnNear) near else far
            )
        }
    }

    // Two rounds on each axis that never fall into step, so that the wander does not repeat itself.
    private fun loose(clock: Double, index: Int, at: Float, along: Float, pace: Double, piece: Shift) {
        val time = clock * pace + index * LOOSE_PHASE_STEP
        val x = at + along * (LOOSE_MAIN * sin(time * LOOSE_ALONG_RATE) +
            LOOSE_LESSER * sin(time * LOOSE_ALONG_LESSER_RATE + LOOSE_ALONG_LESSER_LATER)).toFloat()
        val y = LOOSE_ACROSS * (LOOSE_MAIN * sin(time * LOOSE_ACROSS_RATE + LOOSE_ACROSS_LATER) +
            LOOSE_LESSER * sin(time * LOOSE_ACROSS_LESSER_RATE)).toFloat()

        spot(index, piece.x(x, y), piece.y(x, y), COLOR_RADIUS)
    }

    private fun padlock(clock: Double, swing: Float, lift: Float) {
        val fromHingeY = SHACKLE_Y - lift - HINGE_Y

        turn = 0f
        face = 1f
        // The arch swings open about the foot that stays in the body.
        parts[BOW] = GlassPart(
            x = HINGE_X + cos(swing) * -HINGE_X - sin(swing) * fromHingeY,
            y = HINGE_Y + sin(swing) * -HINGE_X + cos(swing) * fromHingeY,
            turn = swing,
            halfWidth = SHACKLE_HALF_WIDTH,
            halfHeight = SHACKLE_HALF_HEIGHT,
            corner = SHACKLE_HALF_WIDTH,
            hollow = 1f - SHACKLE_WALL / (2f * SHACKLE_HALF_WIDTH),
            cutTurn = HALF_PI,
            cutAt = SHACKLE_FEET,
            reach = 0f
        )
        parts[NEAR] = GlassPart(
            x = 0f,
            y = BODY_Y,
            turn = 0f,
            halfWidth = BODY_HALF_WIDTH,
            halfHeight = BODY_HALF_HEIGHT,
            corner = BODY_CORNER,
            hollow = 0f,
            cutTurn = BREAK_SLANT,
            cutAt = hypot(BODY_HALF_WIDTH, BODY_HALF_HEIGHT),
            reach = BODY_MELT
        )
        parts[FAR] = GlassPart(
            x = 0f,
            y = BODY_Y,
            turn = 0f,
            halfWidth = SPARE * 2f,
            halfHeight = SPARE * 2f,
            corner = SPARE * 2f,
            hollow = 0f,
            cutTurn = PI.toFloat() + BREAK_SLANT,
            cutAt = SPARE * SPARE_CUT_CLEAR,
            reach = 0f
        )
        parts[TOOTH_A] = spare(x = 170f, y = BODY_Y + BODY_SPARE_Y)
        parts[TOOTH_B] = spare(x = -170f, y = BODY_Y + BODY_SPARE_Y)
        parts[SPARE_A] = spare(x = -170f, y = BODY_Y - BODY_SPARE_Y)
        parts[SPARE_B] = spare(x = 170f, y = BODY_Y - BODY_SPARE_Y)
        parts[SPARE_C] = spare(x = 0f, y = BODY_Y + BODY_LOW_SPARE_Y)

        val warmFromHingeX = ARCH_WARM_X - HINGE_X
        val warmFromHingeY = fromHingeY - ARCH_WARM_UP

        spot(
            YOU,
            x = YOU_DRIFT_BODY * sin(clock * YOU_DRIFT_RATE_X + YOU_DRIFT_LATER_X).toFloat(),
            y = BODY_Y + YOU_DRIFT_BODY * cos(clock * YOU_DRIFT_RATE_Y).toFloat(),
            radius = 135f
        )
        spot(
            WARM,
            x = HINGE_X + cos(swing) * warmFromHingeX - sin(swing) * warmFromHingeY,
            y = HINGE_Y + sin(swing) * warmFromHingeX + cos(swing) * warmFromHingeY,
            radius = 85f
        )
        spot(COOL, x = 285f, y = BODY_Y + BODY_COLORS_BELOW, radius = 100f)
        spot(THIRD, x = -285f, y = BODY_Y + BODY_COLORS_BELOW, radius = 95f)
    }

    private fun puddle(clock: Double, size: Float) {
        turn = 0f
        face = 1f
        for (index in 0 until PARTS) {
            parts[index] = GlassPart(
                x = 0f,
                y = 0f,
                turn = 0f,
                halfWidth = size,
                halfHeight = size,
                corner = size,
                hollow = 0f,
                cutTurn = when (index) {
                    BOW -> HALF_PI
                    FAR -> PI.toFloat() + BREAK_SLANT
                    NEAR -> BREAK_SLANT
                    else -> 0f
                },
                cutAt = size * 2f,
                reach = if (size > GONE_SIZE) PUDDLE_MELT else 0f
            )
        }
        spot(YOU, x = 0f, y = 0f, radius = 0f)
        MELTED.forEachIndexed { color, row ->
            spot(
                WARM + color,
                x = row.x + row.reachX * sin(clock * row.rateX + row.laterX).toFloat(),
                y = row.y + row.reachY * cos(clock * row.rateY + row.laterY).toFloat(),
                row.radius
            )
        }
    }

    private fun spare(x: Float, y: Float) = glassBox(x, y, SPARE, SPARE, corner = SPARE, turn = 0f, reach = 0f)

    private fun spot(index: Int, x: Float, y: Float, radius: Float) {
        spots[index * SPOT_NUMBERS] = x
        spots[index * SPOT_NUMBERS + 1] = y
        spots[index * SPOT_NUMBERS + 2] = radius
    }

    companion object {
        const val PARTS = 8

        // Three numbers a spot: x, y, radius. You come first and the colors after.
        const val SPOTS = 4
        const val SPOT_NUMBERS = 3
        const val YOU = 0
        const val WARM = 1
        const val COOL = 2
        const val THIRD = 3

        // The ring is never shown thinner than this, edge on.
        const val NARROWEST_FACE = 0.2f

        const val TUG_EVERY_SECONDS = 2.4
        const val TUG_AT_SECONDS = 0.2
    }
}
