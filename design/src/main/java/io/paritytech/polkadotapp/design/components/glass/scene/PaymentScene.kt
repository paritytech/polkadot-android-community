package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.PAYMENT_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.PaymentMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_DROP_TOUCH_SCALE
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
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import io.paritytech.polkadotapp.design.components.glass.engine.glassObjectLook
import io.paritytech.polkadotapp.design.components.glass.engine.lerp
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import io.paritytech.polkadotapp.design.components.glass.scene.PaymentPassage.Companion.REPLAY_SECONDS
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

// The picture is this many units wide, measured from its middle.
private const val UNITS_ACROSS = 1600f

// The vessel sits a little above the middle of the picture, to leave room for its shadow.
private const val LIFT = -30f
private const val CHAMBER_RADIUS = 300f
private const val CHAMBER_FROM_WAIST = 335f
private const val WAIST_MELT = 185f
private const val WAIST_OPENS_BY = 35f
private const val BREATH = 5f
private const val BOB = 9f
private const val BOB_RATE = 0.6
private const val THEIRS_BOB_LATER = 2.2
private const val STRETCH_PER_UNIT = 0.0003

private const val RADIUS_GIVEN = 20f
private const val PARTED_BY = 32f

// DROP_X and DROP_Y are measured from the chamber's middle and away from the waist.
private const val DROP_RADIUS = 124f
private const val DROP_X = 94f
private const val DROP_Y = 50f
private const val DROP_BOB = 10f
private const val DROP_BOB_RATE = 0.5
private const val THEM_TINT = 2
private const val TILT_SLIDE = 22f

// KEPT_X and KEPT_Y are where the money rests, measured from the chamber's middle and toward the waist.
private const val MONEY_RADIUS = 86f
private const val MONEY_TINT = 4
private const val MONEY_DIM = 0.3f
private const val KEPT_X = 105f
private const val KEPT_Y = 55f
private const val MONEY_TO_DROP_X = 0.89
private const val MONEY_TO_DROP_Y = 0.46

private const val PINCH_REACH = 230f
private const val PINCH_LONGER = 0.18f
private const val PINCH_NARROWER = 0.1f

private const val REST_SECONDS = 0.4

// A still picture is told as if the story began long ago, so that its one frame is how the story ends.
private const val LONG_AGO_SECONDS = 60.0

private const val WAITING_PULSE = 0.05f
private const val WAITING_RATE = 3.5

private const val POP_SHOVE = 240.0
private const val POP_STRETCH = 0.7
private const val LET_GO_STRETCH = 0.5
private const val LAND_SHOVE = 420.0
private const val LAND_STRETCH = 1.1
private const val MONEY_SQUEEZE = 1.6
private const val REFUSE_SHOVE = 120.0
private const val BACK_SHOVE = 260.0
private const val BACK_STRETCH = 0.8
private const val PING = 1.6
private const val PING_SHOVE = 120.0
private const val PING_STRETCH = 0.5

private const val TOUCH_SLACK = 40f
private const val TAP_SLOP_DP = 10f

private const val VESSEL_REFRACTION = 130f
private const val VESSEL_DISPERSION = 6f

private const val CHAMBERS = 2
private const val YOURS = 0
private const val THEIRS = 1
private const val DROPS_MOST = 3

internal class PaymentColors(
    val backdrop: FloatArray,
    val glass: GlassLook,
    val you: FloatArray,
    val them: FloatArray,
    val money: FloatArray,
    val page: FloatArray
) {
    val dimmed = FloatArray(money.size)
}

// Two layers, innermost first: the drops of color, then the vessel.
internal class PaymentScene(isStill: Boolean) :
    GlassPictureScene<PaymentColors>(isStill, PAYMENT_ASPECT_RATIO, UNITS_ACROSS, LIFT) {
    private val glass = GlassFigure(CHAMBERS, STRETCH_PER_UNIT)
    private val you = glassYou()
    private val them = GlassLens(phase = 2.9, sway = 1.0)
    private val money = GlassLens(phase = 0.7, sway = 0.5)
    private val drops = ArrayList<GlassLens>(DROPS_MOST)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = DROPS_MOST, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(glass))
    )

    private val passage = PaymentPassage()
    private val given = GlassEased(stiffness = 110.0, damping = 0.4)
    private val parted = GlassEased(stiffness = 160.0, damping = 0.55)
    private val pending = GlassEased(stiffness = 20.0, damping = 1.0)
    private val swell = GlassEased(stiffness = 120.0, damping = 0.45)

    private var moment: PaymentMoment? = null
    private var began = 0.0
    private var leftAt = 0f
    private var wasThrough = false
    private var wasRefused = false
    private var hasLanded = false
    private var hasReturned = false
    private var isPinged = false
    private var isHolding = false
    private var travel = 0f
    private var apart = CHAMBER_FROM_WAIST
    private var yoursY = 0f
    private var theirsY = 0f

    override val isStarted: Boolean get() = moment != null

    init {
        listOf(you, them, money).forEach { it.pose.parent = glass.pose }
        swell.snap(1.0)
    }

    // The story is told from the start for the first moment, and again when it changes how it ends.
    fun show(next: PaymentMoment) {
        val last = moment

        if (next != last) {
            moment = next
            if (last == null) {
                began = if (isStill) clock - LONG_AGO_SECONDS else clock
            } else if ((next == PaymentMoment.Failed) != (last == PaymentMoment.Failed)) {
                replay()
            }
        }
    }

    override fun colorsFor(palette: GlassPalette) = PaymentColors(
        backdrop = glassBackdrop(palette),
        glass = glassObjectLook(palette.isDark, VESSEL_REFRACTION, VESSEL_DISPERSION, GLASS_OBJECT_LIGHT_SHADOW),
        you = palette.ink.toFloats(),
        them = palette.tint(THEM_TINT),
        money = palette.tint(MONEY_TINT),
        page = palette.page.toFloats()
    )

    override fun frame(colors: PaymentColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        passage.tell(time = (clock - began).toFloat(), leftAt, isFailed = moment == PaymentMoment.Failed)
        follow(step)
        place()
        buildVessel(colors, light)
        placeDrops(colors, light, slideX = -TILT_SLIDE * tiltX, slideY = TILT_SLIDE * tiltY)
    }

    override fun poseAt(x: Float, y: Float): GlassPose? = when {
        money in drops && money.contains(x, y, GLASS_DROP_TOUCH_SCALE) -> money.pose
        you.contains(x, y, scale = 1f) -> you.pose
        them.contains(x, y, scale = 1f) -> them.pose
        glass.contains(x, y, TOUCH_SLACK) -> glass.pose
        else -> null
    }

    override fun grab(x: Float, y: Float): Boolean {
        isHolding = super.grab(x, y)
        travel = 0f
        return isHolding
    }

    override fun pull(x: Float, y: Float, density: Float) {
        travel = max(travel, hypot(x, y) / density)
        super.pull(x, y, density)
    }

    override fun release(velocityX: Float, velocityY: Float, density: Float) {
        val isTap = isHolding && travel < TAP_SLOP_DP

        super.release(velocityX, velocityY, density)
        isHolding = false
        if (isTap && clock - began > PaymentPassage.seconds(moment == PaymentMoment.Failed) + REST_SECONDS) replay()
    }

    // The story begins REPLAY_SECONDS from now. Until then the money goes from wherever it is and comes up
    // again beside you.
    private fun replay() {
        leftAt = passage.along
        began = if (isStill) clock - LONG_AGO_SECONDS else clock + REPLAY_SECONDS
        hasLanded = false
        hasReturned = false
        isPinged = false
    }

    private fun follow(step: Double) {
        val lands = passage.isLanded && !hasLanded
        val returns = passage.isBack && !hasReturned

        hasLanded = hasLanded || passage.isLanded
        hasReturned = hasReturned || passage.isBack
        if (step > 0.0) {
            if (passage.isThrough && !wasThrough) {
                glass.pose.kick(clock, alongX = 1.0, alongY = 0.0, POP_SHOVE, POP_STRETCH)
                you.pose.kick(clock, -MONEY_TO_DROP_X, MONEY_TO_DROP_Y, shove = 0.0, LET_GO_STRETCH)
            }
            if (passage.isRefused && !wasRefused) {
                glass.pose.kick(clock, alongX = 1.0, alongY = 0.0, REFUSE_SHOVE, stretch = 0.0)
                money.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, -MONEY_SQUEEZE)
            }
            if (lands) {
                them.pose.kick(clock, MONEY_TO_DROP_X, -MONEY_TO_DROP_Y, LAND_SHOVE, LAND_STRETCH)
                money.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, -MONEY_SQUEEZE)
            }
            if (returns) {
                you.pose.kick(clock, -MONEY_TO_DROP_X, MONEY_TO_DROP_Y, BACK_SHOVE, BACK_STRETCH)
                money.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, -MONEY_SQUEEZE)
            }
            if (moment != PaymentMoment.Confirmed) {
                isPinged = false
            } else if (!isPinged && hasLanded) {
                isPinged = true
                swell.push(PING)
                them.pose.kick(clock, alongX = 0.0, alongY = -1.0, PING_SHOVE, PING_STRETCH)
            }
        }
        wasThrough = passage.isThrough
        wasRefused = passage.isRefused

        given.target = if (passage.isThrough) 1.0 else 0.0
        parted.target = if (passage.isClosed) 1.0 else 0.0
        pending.target = if (moment == PaymentMoment.Confirming && hasLanded) 1.0 else 0.0
        if (isStill) {
            given.snap(given.target)
            parted.snap(parted.target)
            pending.snap(pending.target)
        } else {
            given.advance(step)
            parted.advance(step)
            pending.advance(step)
            swell.advance(step)
        }
    }

    // The money runs level through the waist, curving up to where it rests on your side and down on theirs.
    private fun place() {
        val side = 2f * passage.along - 1f

        apart = CHAMBER_FROM_WAIST + PARTED_BY * parted.value.toFloat()
        yoursY = BOB * sin(clock * BOB_RATE).toFloat()
        theirsY = BOB * sin(clock * BOB_RATE + THEIRS_BOB_LATER).toFloat()
        passage.x = side * (apart - KEPT_X)
        passage.y = lerp(yoursY, theirsY, passage.along.coerceIn(0f, 1f)) + KEPT_Y * side * abs(side)
        passage.pinch = smooth(1f - abs(passage.x) / PINCH_REACH) * (1f - parted.value.toFloat()).coerceIn(0f, 1f)
    }

    // The waist is the two chambers melting into each other, and it opens by melting further.
    private fun buildVessel(colors: PaymentColors, light: Float) {
        val shift = RADIUS_GIVEN * given.value.toFloat()
        val yours = CHAMBER_RADIUS - shift
        val theirs = CHAMBER_RADIUS + shift
        val joined = (1f - parted.value.toFloat()).coerceIn(0f, 1f)
        val melt = (WAIST_MELT + WAIST_OPENS_BY * passage.pinch) * joined

        glass.put(YOURS, glassBox(x = -apart, y = yoursY, yours, yours, corner = yours, turn = 0f, reach = 0f))
        glass.put(THEIRS, glassBox(x = apart, y = theirsY, theirs, theirs, corner = theirs, turn = 0f, reach = melt))
        glass.seat(BREATH)
        glass.settle(clock, isStill, light, colors.glass, colors.backdrop)
    }

    private fun placeDrops(colors: PaymentColors, light: Float, slideX: Float, slideY: Float) {
        val bob = DROP_BOB * sin(clock * DROP_BOB_RATE).toFloat()
        val waiting = pending.value.toFloat().coerceIn(0f, 1f)
        val pulse = 1f + WAITING_PULSE * waiting * sin(clock * WAITING_RATE).toFloat()
        val size = passage.size * swell.value.toFloat().coerceAtLeast(0f) * pulse

        for (index in colors.dimmed.indices) {
            colors.dimmed[index] = lerp(colors.money[index], colors.page[index], MONEY_DIM * waiting)
        }
        you.place(-apart - DROP_X + slideX, yoursY + DROP_Y + slideY + bob, DROP_RADIUS)
        you.settle(clock, isStill, light, inkLook, colors.you)
        them.place(apart + DROP_X + slideX, theirsY - DROP_Y + slideY - bob, DROP_RADIUS)
        them.settle(clock, isStill, light, inkLook, colors.them)
        money.pose.squash(
            alongX = 1f,
            alongY = 0f,
            along = 1f + PINCH_LONGER * passage.pinch,
            across = 1f - PINCH_NARROWER * passage.pinch
        )
        money.place(passage.x, passage.y, MONEY_RADIUS * size)
        money.settle(clock, isStill, light, inkLook, colors.dimmed)
        drops.clear()
        drops += you
        drops += them
        if (money.radius >= GLASS_SMALLEST_PIXELS) drops += money
    }
}
