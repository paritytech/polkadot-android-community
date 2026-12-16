package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.QUEUE_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_DROP_TOUCH_SCALE
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_LENS_UNITS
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
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// The picture is this many units wide, measured from its middle.
private const val UNITS_ACROSS = 1300f

// The hourglass sits a little above the middle of the picture, to leave room for its shadow.
private const val LIFT = -40f
private const val BULB_RADIUS = 300f
private const val BULB_FROM_NECK = 310f
private const val NECK_MELT = 150f
private const val BREATH = 6f
private const val STRETCH_PER_UNIT = 0.0003

private const val FULL_POOL_RADIUS = 170f
private const val POOL_CLEARANCE = 30f
private const val POOL_TINT = 4
private const val LEAST = 0.01f
private const val YOU_RADIUS = 60f
private const val YOU_ABOVE = 16f
private const val YOU_BOB = 8f
private const val YOU_BOB_RATE = 0.8
private const val TILT_SLIDE = 26f
private const val DROPS_MOST = 4

private const val DRIP_RADIUS = 50f
private const val DRIP_EVERY_SECONDS = 1.9
private const val GATHER_SECONDS = 0.55f
private const val SQUEEZE_SECONDS = 0.5f
private const val FALL_SECONDS = 0.4f
private const val GROWS_PER_GATHER = 1.4f
private const val GATHERS_AT = 0.6f
private const val NECK_TOP = -25f
private const val NECK_BOTTOM = 45f
private const val NARROW = 0.22f
private const val LONG = 0.25f
private const val DRIPS_ABOVE = 0.04f
private const val SINKS_IN = 0.5f

private const val REACH_FROM = 0.45f
private const val REACH_OUT = 0.255f
private const val MELT = 240f
private const val LAND_SHOVE = 30.0
private const val LAND_STRETCH = 0.18
private const val PART_STRETCH = 0.1

private const val TOUCH_SLACK = 40f

private const val UPPER_BULB = 0
private const val LOWER_BULB = 1

internal class QueueColors(val backdrop: FloatArray, val glass: GlassLook, val line: FloatArray, val you: FloatArray)

// Two layers, innermost first: the drops of color, then the hourglass.
internal class QueueScene(isStill: Boolean) :
    GlassPictureScene<QueueColors>(isStill, QUEUE_ASPECT_RATIO, UNITS_ACROSS, LIFT) {
    private val glass = GlassFigure(partCount = 2, STRETCH_PER_UNIT)
    private val ahead = GlassLens(phase = 0.4, sway = 1.0)
    private val through = GlassLens(phase = 2.6, sway = 1.0)
    private val drip = GlassLens(phase = 0.0, sway = 0.0)
    private val you = glassYou()
    private val pools = listOf(ahead, through, drip)
    private val drops = ArrayList<GlassLens>(DROPS_MOST)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = DROPS_MOST, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(glass))
    )

    private val done = GlassEased(stiffness = 12.0, damping = 1.0)

    private var isShown = false
    private var drips = -1
    private var hasLanded = true

    override val isStarted: Boolean get() = isShown

    init {
        pools.forEach { it.pose.parent = glass.pose }
        you.pose.parent = glass.pose
        glass.put(UPPER_BULB, glassBox(x = 0f, y = -BULB_FROM_NECK, BULB_RADIUS, BULB_RADIUS, corner = BULB_RADIUS, turn = 0f, reach = 0f))
        glass.put(LOWER_BULB, glassBox(x = 0f, y = BULB_FROM_NECK, BULB_RADIUS, BULB_RADIUS, corner = BULB_RADIUS, turn = 0f, reach = NECK_MELT))
    }

    // The first value is shown at once; later ones are poured.
    fun show(progress: Float) {
        val amount = progress.coerceIn(0f, 1f).toDouble()

        if (isShown && !isStill) done.target = amount else done.snap(amount)
        isShown = true
    }

    override fun colorsFor(palette: GlassPalette) = QueueColors(
        backdrop = glassBackdrop(palette),
        glass = glassObjectLook(palette.isDark),
        line = palette.tint(POOL_TINT),
        you = palette.ink.toFloats()
    )

    override fun frame(colors: QueueColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        done.advance(step)
        glass.seat(BREATH)
        glass.settle(clock, isStill, light, colors.glass, colors.backdrop)
        placeDrops(colors, light, slide = -TILT_SLIDE * tiltX)
    }

    override fun poseAt(x: Float, y: Float): GlassPose? =
        you.pose.takeIf { you.contains(x, y, GLASS_DROP_TOUCH_SCALE) }
            ?: glass.pose.takeIf { glass.contains(x, y, TOUCH_SLACK) }

    private fun placeDrops(colors: QueueColors, light: Float, slide: Float) {
        val gone = done.value.toFloat().coerceIn(0f, 1f)
        val aheadRadius = FULL_POOL_RADIUS * sqrt(1f - gone)
        val throughRadius = FULL_POOL_RADIUS * sqrt(max(gone, LEAST))
        val aheadBottom = -(BULB_FROM_NECK - BULB_RADIUS) - POOL_CLEARANCE
        val aheadY = aheadBottom - aheadRadius
        val throughY = BULB_FROM_NECK + BULB_RADIUS - POOL_CLEARANCE - throughRadius
        val told = clock / DRIP_EVERY_SECONDS
        val count = floor(told).toInt()
        val time = if (isStill) GATHER_SECONDS + SQUEEZE_SECONDS / 2f else ((told - count) * DRIP_EVERY_SECONDS).toFloat()
        val squeezing = time - GATHER_SECONDS
        val falling = squeezing - SQUEEZE_SECONDS
        val lands = throughY - max(throughRadius - DRIP_RADIUS * SINKS_IN, 0f)
        var dripY = aheadBottom - DRIP_RADIUS * GATHERS_AT
        var size = 0f
        var pinch = 0f

        if (count != drips) {
            drips = count
            hasLanded = false
        }
        if (1f - gone > DRIPS_ABOVE) {
            when {
                squeezing < 0f -> {
                    val part = time / GATHER_SECONDS

                    dripY = lerp(dripY, NECK_TOP, smooth(part))
                    size = smooth(part * GROWS_PER_GATHER)
                }

                falling < 0f -> {
                    val part = squeezing / SQUEEZE_SECONDS

                    dripY = lerp(NECK_TOP, NECK_BOTTOM, smooth(part))
                    size = 1f
                    pinch = sin(PI.toFloat() * part)
                }

                falling < FALL_SECONDS -> {
                    dripY = lerp(NECK_BOTTOM, lands, (falling / FALL_SECONDS).let { it * it })
                    size = 1f
                }

                !hasLanded && !isStill -> {
                    hasLanded = true
                    through.pose.kick(clock, alongX = 0.0, alongY = 1.0, LAND_SHOVE, LAND_STRETCH)
                    ahead.pose.kick(clock, alongX = 0.0, alongY = -1.0, shove = 0.0, PART_STRETCH)
                }
            }
        }

        drops.clear()
        ahead.place(slide, aheadY, aheadRadius)
        ahead.reachTo(slide, aheadY, aheadRadius, dripY, size)
        through.place(slide, throughY, throughRadius)
        through.reachTo(slide, throughY, throughRadius, dripY, size)
        drip.pose.squash(alongX = 0f, alongY = 1f, along = 1f + LONG * pinch, across = 1f - NARROW * pinch)
        drip.place(x = 0f, dripY, DRIP_RADIUS * size)
        you.place(
            slide,
            aheadY - aheadRadius - YOU_ABOVE - YOU_RADIUS + YOU_BOB * sin(clock * YOU_BOB_RATE).toFloat(),
            YOU_RADIUS
        )
        pools.forEach { pool ->
            if (pool.radius >= GLASS_SMALLEST_PIXELS) {
                pool.settle(clock, isStill, light, inkLook, colors.line)
                drops += pool
            }
        }
        you.settle(clock, isStill, light, inkLook, colors.you)
        drops += you
    }

    private fun GlassLens.reachTo(x: Float, y: Float, radius: Float, dripY: Float, size: Float) {
        val girth = DRIP_RADIUS * size / max(radius, 1f)
        val awayX = -x / max(radius, 1f)
        val awayY = (dripY - y) / max(radius, 1f)
        val away = hypot(awayX, awayY)
        val near = 1f - ((away - 1f - girth) / REACH_FROM).coerceIn(0f, 1f)

        if (size > 0f && girth < 1f && away > 0f && near > 0f) {
            val out = min(away, 1f - girth + REACH_OUT * near * near) * GLASS_LENS_UNITS

            reachFor(awayX / away * out, awayY / away * out, girth * GLASS_LENS_UNITS, MELT * near)
        } else {
            reachFor(x = 0f, y = 0f, radius = 0f, reach = 0f)
        }
    }
}
