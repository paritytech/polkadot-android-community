package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.graphics.drawscope.DrawScope
import io.paritytech.polkadotapp.design.components.glass.DEVICE_LINK_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.DeviceLinkMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_DEVICE_HARDNESS
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_LENS_UNITS
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_REFRACTION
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
import io.paritytech.polkadotapp.design.components.glass.engine.glassDeviceLook
import io.paritytech.polkadotapp.design.components.glass.engine.glassLook
import io.paritytech.polkadotapp.design.components.glass.engine.lerp
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkGlass.Companion.BRIDGE_HALF_HEIGHT
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkGlass.Companion.PARTS
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.ALONE
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.BRIDGED
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.CROSSING
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.EVERYONE
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.IN_STEP
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.SEVERED
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.STRAINED
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.STREAMING
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkStory.WHOLE
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Picture units: this many across, measured from the middle with Y running down. The glass is tuned in the
// same units: a rim bends what is under it for 100 units inward.
private const val UNITS_ACROSS = 2500f

// The devices are solid things: they breathe and give less than a bubble.
private const val BREATH = 4.0
private const val BREATH_RATE = 0.9

private const val LEAN_WIND_UP = 5.5
private const val LEAN_SLOSH = 60f
private const val FIRST_SLIDE_STIFFNESS = 16.0
private const val SLIDE_STIFFNESS_STEP = 5.0

private const val NOD = 3.0
private const val NOD_AFTER_SECONDS = 0.3

private const val HALFWAY = 0.5
private const val JOINED = 0.92
private const val GULP_LEAST = 12f

private const val DROP_MELT = 240f
private const val MELT_OVER_RADII = 1.6f
private const val DROP_FIT = 0.74f
private const val SQUEEZE_OVER = 150f
private const val WANDER = 32f
private const val WANDER_RATE_X = 0.31
private const val WANDER_RATE_Y = 0.27
private const val FIRST_TEMPER = 0.7
private const val TEMPER_STEP = 2.1
private const val TEMPER_SCALE_Y = 1.3
private const val FIRST_KEPT_PHASE = 1.3
private const val KEPT_PHASE_STEP = 1.9
private const val FIRST_COPY_PHASE = 4.1
private const val COPY_PHASE_STEP = 2.3
private const val PULSE = 0.09
private const val PULSE_RATE = 5.2
private const val SET_OFF_AFTER = 0.38
private const val FOLLOWER_SHOVE = 0.3

private const val CODE_GONE = 0.01

private const val STRETCH_PER_UNIT = 0.00013
private const val TOUCH_SLACK = 60f
private const val SMALL_BELOW = 0.2f
private const val LIGHT_SHADOW = 2f
private const val READY = 0.85
private const val LANDED = 0.9
private const val GONE = 0.03
private const val LAND_SHOVE = 520.0
private const val LAND_STRETCH = 0.28
private const val COPY_SQUEEZE = 1.4
private const val LET_GO_STRETCH = 0.9
private const val KNOCK_SHOVE = -430.0
private const val KNOCK_EVERY_SECONDS = 2.6
private const val SNAP_SHOVE = 900.0
private const val SNAP_STIFFNESS = 220.0
private const val BRIDGE_STIFFNESS = 46.0

private const val TILT_SLIDE = 14f

private const val DROP_NUMBERS = 5
private const val NUMBER_HOME_Y = 1
private const val NUMBER_FAR_X = 2
private const val NUMBER_FAR_Y = 3
private const val NUMBER_RADIUS = 4
private const val YOU = 0

// One row a drop, you first: x and y from the phone's middle, x and y of its copy at rest from the middle of
// the other device's screen, radius.
private val DROPS = floatArrayOf(
    10f, -80f, -150f, 10f, 118f,
    -125f, -315f, 215f, -205f, 68f,
    80f, 210f, 330f, 120f, 72f,
    -140f, 300f, -400f, 150f, 64f,
    125f, -330f, -360f, -200f, 62f
)

// Your people in pink, yellow, turquoise and green.
private val PEOPLE_TINTS = intArrayOf(0, 1, 2, 4)

private class CarriedDrop(index: Int) {
    val homeX = DROPS[index * DROP_NUMBERS]
    val homeY = DROPS[index * DROP_NUMBERS + NUMBER_HOME_Y]
    val farX = DROPS[index * DROP_NUMBERS + NUMBER_FAR_X]
    val farY = DROPS[index * DROP_NUMBERS + NUMBER_FAR_Y]
    val radius = DROPS[index * DROP_NUMBERS + NUMBER_RADIUS]
    val temper = FIRST_TEMPER + index * TEMPER_STEP
    val kept = GlassLens(phase = FIRST_KEPT_PHASE + index * KEPT_PHASE_STEP, sway = 1.0)
    val copy = GlassLens(phase = FIRST_COPY_PHASE + index * COPY_PHASE_STEP, sway = 0.6)
    val across = GlassEased(stiffness = 11.0, damping = 0.78)
    val size = GlassEased(stiffness = 30.0, damping = 1.0)
    val slide = GlassEased(stiffness = FIRST_SLIDE_STIFFNESS + index * SLIDE_STIFFNESS_STEP, damping = 0.32)
    var hasSetOff = false
    var hasLanded = false
}

internal class DeviceLinkColors(
    val backdrop: FloatArray,
    val large: GlassLook,
    val small: GlassLook,
    val fills: List<FloatArray>
)

// Two layers, innermost first: the drops, then the glass.
internal class DeviceLinkScene(isStill: Boolean) :
    GlassPictureScene<DeviceLinkColors>(isStill, DEVICE_LINK_ASPECT_RATIO, UNITS_ACROSS, lift = 0f) {
    private val figure = GlassFigure(PARTS, STRETCH_PER_UNIT)
    private val carried = List(EVERYONE) { CarriedDrop(it) }
    private val drops = ArrayList<GlassLens>(EVERYONE * 2)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = EVERYONE * 2, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(figure))
    )

    private val lean = GlassEased(stiffness = 30.0, damping = 0.55)
    private val bridge = GlassEased(BRIDGE_STIFFNESS, damping = 0.62)
    private val girth = GlassEased(stiffness = 40.0, damping = 0.8)
    private val apart = GlassEased(stiffness = 30.0, damping = 0.8)
    private val code = GlassEased(stiffness = 40.0, damping = 1.0)
    private val pulse = GlassEased(stiffness = 20.0, damping = 1.0)
    private val shove = GlassEased(stiffness = 70.0, damping = 0.32)
    private val tug = GlassEased(stiffness = 55.0, damping = 0.4)
    private val gulp = GlassEased(stiffness = 90.0, damping = 0.45)
    private val eased = listOf(lean, bridge, girth, apart, code, pulse, shove, tug, gulp)
    private val glass = DeviceLinkGlass(lean, bridge, girth, apart, shove, tug, gulp)

    private var moment: DeviceLinkMoment? = null
    private var beat = ALONE
    private var storyAt = 0
    private var beatSince = 0.0
    private var nextKnock = KNOCK_EVERY_SECONDS
    private var nodAt = Double.MAX_VALUE
    private var passing = 0f

    init {
        carried.forEach {
            it.kept.pose.parent = figure.pose
            it.copy.pose.parent = figure.pose
        }
    }

    // The first moment shown starts from the beat that would have come before it. A still picture rests at
    // each moment's own beat, or with the two linked when it is asked for the whole story.
    fun show(next: DeviceLinkMoment) {
        if (next != moment) {
            val heading = when (next) {
                DeviceLinkMoment.Inviting -> WHOLE.first().beat
                DeviceLinkMoment.Asking -> ALONE
                DeviceLinkMoment.Verifying -> BRIDGED
                DeviceLinkMoment.Registering -> CROSSING
                DeviceLinkMoment.Syncing -> IN_STEP
                DeviceLinkMoment.Parting -> STRAINED
                DeviceLinkMoment.Removing -> SEVERED
            }

            if (isStill) {
                snapTo(if (next == DeviceLinkMoment.Inviting) STREAMING else heading)
            } else if (moment == null) {
                snapTo(
                    when (next) {
                        DeviceLinkMoment.Registering -> BRIDGED
                        DeviceLinkMoment.Syncing -> CROSSING
                        DeviceLinkMoment.Parting, DeviceLinkMoment.Removing -> STRAINED
                        else -> ALONE
                    }
                )
            }
            moment = next
            storyAt = 0
            beatSince = clock
            nextKnock = clock + KNOCK_EVERY_SECONDS / 2.0
            nodAt = Double.MAX_VALUE
            bridge.stiffness = BRIDGE_STIFFNESS
            beat = heading
            if (next == DeviceLinkMoment.Removing && !isStill) {
                bridge.stiffness = SNAP_STIFFNESS
                shove.push(SNAP_SHOVE)
            }
        }
    }

    override fun colorsFor(palette: GlassPalette) = DeviceLinkColors(
        backdrop = glassBackdrop(palette),
        large = glassDeviceLook(palette.isDark, LIGHT_SHADOW),
        small = glassLook(
            palette.isDark,
            isSmall = true,
            GLASS_REFRACTION,
            dispersion = 8f,
            shadow = 1.6f,
            highlights = 1.6f
        ).copy(hardness = GLASS_DEVICE_HARDNESS),
        fills = List(EVERYONE) { index ->
            if (index == YOU) palette.ink.toFloats() else palette.tint(PEOPLE_TINTS[index - 1])
        }
    )

    override fun frame(colors: DeviceLinkColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        if (step > 0.0) follow(step)

        glass.build(figure, clock)
        figure.pose.centerX = middleX
        figure.pose.centerY = middleY
        figure.pose.unit = unit
        figure.swell = if (isStill) 0f else (BREATH * sin(clock * BREATH_RATE)).toFloat()
        figure.settle(clock, isStill, light, if (unit < SMALL_BELOW) colors.small else colors.large, colors.backdrop)
        placeDrops(colors, light, tiltX, tiltY)
    }

    override fun poseAt(x: Float, y: Float): GlassPose? = figure.pose.takeIf { figure.contains(x, y, TOUCH_SLACK) }

    override fun drawBeneath(scope: DrawScope, palette: GlassPalette) {
        val strength = code.value.coerceIn(0.0, 1.0).toFloat()

        if (strength > CODE_GONE) {
            scope.drawDeviceLinkCode(palette.ink, figure.pose, glass.monitorX, glass.screenY, unit, strength)
        }
    }

    private fun snapTo(at: DeviceLinkBeat) {
        lean.snap(at.lean)
        bridge.snap(at.bridge)
        girth.snap(at.girth)
        apart.snap(at.apart)
        code.snap(if (at.isCodeShown && at.shared == 0) 1.0 else 0.0)
        pulse.snap(at.pulse)
        shove.snap(0.0)
        tug.snap(at.bridge)
        gulp.snap(0.0)
        carried.forEachIndexed { index, drop ->
            val isOver = index < at.shared

            drop.across.snap(if (isOver) 1.0 else 0.0)
            drop.size.snap(if (isOver) 1.0 else 0.0)
            drop.slide.snap(at.lean)
            drop.hasSetOff = isOver
            drop.hasLanded = isOver
        }
    }

    private fun follow(step: Double) {
        if (moment == DeviceLinkMoment.Inviting && clock - beatSince > WHOLE[storyAt].seconds) {
            storyAt = (storyAt + 1) % WHOLE.size
            beatSince = clock
            beat = WHOLE[storyAt].beat
        }
        if (moment == DeviceLinkMoment.Asking && clock >= nextKnock) {
            nextKnock = clock + KNOCK_EVERY_SECONDS
            nodAt = clock + NOD_AFTER_SECONDS
            shove.push(KNOCK_SHOVE)
        }
        if (clock >= nodAt) {
            nodAt = Double.MAX_VALUE
            lean.push(NOD)
        }
        if (beat.lean > lean.target) lean.push(-LEAN_WIND_UP)

        lean.target = beat.lean
        bridge.target = beat.bridge
        girth.target = beat.girth
        apart.target = beat.apart
        pulse.target = beat.pulse
        tug.target = if (beat.bridge > HALFWAY && bridge.value > JOINED) 1.0 else 0.0
        gulp.target = passing.toDouble()
        code.target = if (beat.isCodeShown && carried[YOU].across.value < HALFWAY) 1.0 else 0.0
        eased.forEach { it.advance(step) }
        carried.forEachIndexed { index, drop -> advanceCopy(index, drop, step) }
    }

    // A copy sets off once the bridge is ready and the one ahead of it is well on the way. One that is no
    // longer shared shrinks where it stands, and only then is put back at the start.
    private fun advanceCopy(index: Int, drop: CarriedDrop, step: Double) {
        if (index < beat.shared) {
            val isClear = index == 0 || carried[index - 1].across.value > SET_OFF_AFTER

            drop.size.target = 1.0
            if (bridge.value > READY && isClear) {
                drop.across.target = 1.0
                if (!drop.hasSetOff) {
                    drop.hasSetOff = true
                    drop.kept.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, LET_GO_STRETCH)
                }
            }
        } else {
            drop.size.target = 0.0
            if (drop.size.value < GONE) {
                drop.across.snap(0.0)
                drop.hasSetOff = false
                drop.hasLanded = false
            }
        }
        drop.across.advance(step)
        drop.size.advance(step)
        drop.slide.target = lean.value
        drop.slide.advance(step)
        if (!drop.hasLanded && drop.across.value > LANDED) {
            val weight = if (index == YOU) 1.0 else FOLLOWER_SHOVE

            drop.hasLanded = true
            shove.push(LAND_SHOVE * weight)
            figure.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, LAND_STRETCH * weight)
            drop.copy.pose.kick(clock, alongX = 1.0, alongY = 0.0, shove = 0.0, -COPY_SQUEEZE)
        }
    }

    private fun placeDrops(colors: DeviceLinkColors, light: Float, tiltX: Float, tiltY: Float) {
        val angle = glass.angle()
        val phoneEdge = glass.phoneEdge()
        val screenEdge = glass.screenEdge
        val bridgeY = glass.bridgeY()
        val throb = 1f + (PULSE * pulse.value * sin(clock * PULSE_RATE)).toFloat()
        val fit = glass.arm * DROP_FIT
        var room = 0f

        drops.clear()
        carried.forEachIndexed { index, drop ->
            val color = colors.fills[index]
            val driftX = WANDER * sin(clock * WANDER_RATE_X + drop.temper).toFloat() - TILT_SLIDE * tiltX
            val driftY = WANDER * cos(clock * WANDER_RATE_Y + drop.temper * TEMPER_SCALE_Y).toFloat() +
                TILT_SLIDE * tiltY
            val slid = drop.homeX + LEAN_SLOSH * (drop.slide.value - lean.value).toFloat()
            val homeX = glass.phoneX() + cos(angle) * slid - sin(angle) * drop.homeY + driftX
            val homeY = glass.phoneY() + sin(angle) * slid + cos(angle) * drop.homeY + driftY
            val size = drop.size.value.toFloat().coerceIn(0f, 1f)

            drop.kept.place(homeX, homeY, drop.radius * throb)
            if (size * drop.radius * unit >= GLASS_SMALLEST_PIXELS) {
                val farX = glass.monitorX + drop.farX + driftX
                val farY = glass.screenY + drop.farY + driftY
                // Not clamped: its spring carries the copy a little past where it will rest.
                val x = lerp(homeX, farX, drop.across.value.toFloat())
                val y = when {
                    x < phoneEdge -> lerp(homeY, bridgeY, smooth((x - homeX) / (phoneEdge - homeX)))
                    x > screenEdge -> lerp(bridgeY, farY, smooth((x - screenEdge) / (farX - screenEdge)))
                    else -> bridgeY
                }
                val inBridge = smooth(
                    min((x - phoneEdge + SQUEEZE_OVER) / SQUEEZE_OVER, (screenEdge + SQUEEZE_OVER - x) / SQUEEZE_OVER)
                )
                val narrow = lerp(1f, (fit / drop.radius).coerceAtMost(1f), inBridge)

                room = max(room, inBridge * size * max(drop.radius - BRIDGE_HALF_HEIGHT, GULP_LEAST))
                val near = 1f -
                    ((hypot(x - homeX, y - homeY) - drop.radius) / (drop.radius * MELT_OVER_RADII)).coerceIn(0f, 1f)

                drop.copy.pose.squash(alongX = 1f, alongY = 0f, along = 1f / narrow, across = narrow)
                drop.copy.place(x, y, drop.radius * size * throb)
                // The kept drop bulges toward its copy, in the lens's own units: GLASS_LENS_UNITS to its radius.
                drop.kept.reachFor(
                    x = (x - homeX) / drop.radius * GLASS_LENS_UNITS,
                    y = (y - homeY) / drop.radius * GLASS_LENS_UNITS,
                    radius = GLASS_LENS_UNITS * size,
                    reach = DROP_MELT * near
                )
                drop.kept.settle(clock, isStill, light, inkLook, color)
                drop.copy.settle(clock, isStill, light, inkLook, color)
                drops += drop.kept
                drops += drop.copy
            } else {
                drop.kept.reachFor(x = 0f, y = 0f, radius = 0f, reach = 0f)
                drop.kept.settle(clock, isStill, light, inkLook, color)
                drops += drop.kept
            }
        }
        passing = room
    }
}
