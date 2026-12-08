package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.BLOCKED_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_DROP_TOUCH_SCALE
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_SMALLEST_PIXELS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPictureScene
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBeadLook
import io.paritytech.polkadotapp.design.components.glass.engine.glassShellLook
import io.paritytech.polkadotapp.design.components.glass.engine.lerp
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.tint
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The picture is this many units wide, measured from its middle.
private const val UNITS_ACROSS = 2000f

private const val SHELL_RADIUS = 470f
private const val SHELL_Y = 10f
private const val SELF_RADIUS = 94f
private const val SELF_WANDER = 12f
private const val SELF_WANDER_RATE_X = 0.37
private const val SELF_WANDER_RATE_Y = 0.29
private const val BEAD_RADIUS = 105f
private const val INK_RADIUS = 0.66f
private const val DULL_RADIUS = 0.5f

private const val INSIDE = 3
private const val SEAT_DISTANCE = 268f
private const val SEAT_TURN_RATE = 0.05
private const val FIRST_SEAT_ANGLE = -1.2f
private const val TILT_SLIDE = 20f

// One visit, in seconds. Its stages add up to less than VISIT_SECONDS, which leaves a while with nobody.
private const val VISIT_SECONDS = 8.0
private const val FIRST_VISIT_AT = 0.9
private const val STILL_AT = 2.3f
private const val APPROACH_SECONDS = 2f
private const val PRESS_SECONDS = 1.3f
private const val PUSH_SECONDS = 0.65f
private const val SLIDE_SECONDS = 1.2f
private const val LEAVE_SECONDS = 2f

private const val FAR = 1300f
private const val SQUEEZE = 0.38f
private const val BULGE = 0.5f
private const val DENT = 44f
private const val SHELL_BULGE_OVER_RADII = 4f
private const val LEAN_IN_SECONDS = 0.25f
private const val EASE_OFF = 0.25f
private const val LET_GO_PER_SLIDE = 2.5f
private const val SLIDE_TURN = 0.95f
private const val LEAVE_TURN = 0.3f

private const val PUSH_SHOVE = 55.0
private const val PUSH_STRETCH = 0.08
private const val SECOND_PUSH = 0.6
private const val LET_GO_SHOVE = 30.0
private const val LET_GO_STRETCH = 0.04

private val VISIT_FROM_ANGLES = floatArrayOf(-0.6f, 3.5f, 1.3f)
private val INSIDE_TINTS = intArrayOf(3, 4, 2)

private enum class Call { Coming, Pushing, PushingAgain, Sliding, Leaving }

internal class BlockedColors(
    val backdrop: FloatArray,
    val shell: GlassLook,
    val bead: GlassLook,
    val self: FloatArray,
    val dull: FloatArray,
    val fills: List<FloatArray>
)

// Three layers, innermost first: the drops of color, the beads round them, then your bubble.
internal class BlockedScene(isStill: Boolean) :
    GlassPictureScene<BlockedColors>(isStill, BLOCKED_ASPECT_RATIO, UNITS_ACROSS, lift = 0f) {
    private val shell = glassShell()
    private val self = glassYou()
    private val inside = List(INSIDE) { GlassPerson(it) }
    private val visitor = GlassPerson(INSIDE)
    private val drops = ArrayList<GlassLens>(INSIDE + 2)
    private val beads = ArrayList<GlassLens>(INSIDE + 1)

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, capacity = INSIDE + 2, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Orbs, capacity = INSIDE + 1, isFilled = false, bodies = beads),
        GlassLayer(GlassKind.Orbs, capacity = 1, isFilled = false, bodies = listOf(shell))
    )

    private var visit = -1
    private var call = Call.Coming

    // This frame's push: which way the visitor lies, how far out, and how hard it leans.
    private var fromX = 1f
    private var fromY = 0f
    private var away = FAR
    private var press = 0f
    private var isThere = false

    init {
        self.pose.parent = shell.pose
        inside.forEach { it.bead.pose.parent = shell.pose }
    }

    override fun colorsFor(palette: GlassPalette) = BlockedColors(
        backdrop = glassBackdrop(palette),
        shell = glassShellLook(palette.isDark),
        bead = glassBeadLook(palette.isDark),
        self = palette.ink.toFloats(),
        dull = palette.mark.toFloats(),
        fills = INSIDE_TINTS.map(palette::tint)
    )

    override fun frame(colors: BlockedColors, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        val dent = DENT * press

        followVisit()
        // Your edge gives where it is pushed and nowhere else: the far side stays where it was.
        shell.pose.squash(
            fromX,
            fromY,
            along = 1f - dent / (2f * SHELL_RADIUS),
            across = 1f + dent / (SHELL_BULGE_OVER_RADII * SHELL_RADIUS)
        )
        shell.place(-fromX * dent / 2f, SHELL_Y - fromY * dent / 2f, SHELL_RADIUS)
        shell.settle(clock, isStill, light, colors.shell, colors.backdrop)

        drops.clear()
        beads.clear()
        self.place(
            SELF_WANDER * sin(clock * SELF_WANDER_RATE_X).toFloat() - TILT_SLIDE * tiltX,
            SHELL_Y + SELF_WANDER * cos(clock * SELF_WANDER_RATE_Y).toFloat() + TILT_SLIDE * tiltY,
            SELF_RADIUS
        )
        self.settle(clock, isStill, light, inkLook, colors.self)
        drops += self
        inside.forEachIndexed { index, person ->
            val angle = FIRST_SEAT_ANGLE + index * 2f * PI.toFloat() / INSIDE + (clock * SEAT_TURN_RATE).toFloat()

            person.show(
                SEAT_DISTANCE * cos(angle),
                SHELL_Y + SEAT_DISTANCE * sin(angle),
                INK_RADIUS,
                light,
                colors,
                colors.fills[index]
            )
        }
        if (isThere) {
            val squeeze = 1f - SQUEEZE * press

            visitor.bead.pose.squash(fromX, fromY, along = squeeze, across = 1f + (1f - squeeze) * BULGE)
            visitor.show(fromX * away, SHELL_Y + fromY * away, DULL_RADIUS, light, colors, colors.dull)
        }
    }

    override fun poseAt(x: Float, y: Float): GlassPose? =
        beads.lastOrNull { it.contains(x, y, GLASS_DROP_TOUCH_SCALE) }?.pose
            ?: self.pose.takeIf { self.contains(x, y, GLASS_DROP_TOUCH_SCALE) }
            ?: shell.pose.takeIf { shell.contains(x, y, scale = 1f) }

    private fun followVisit() {
        val told = (clock + FIRST_VISIT_AT) / VISIT_SECONDS
        val turn = floor(told).toInt()
        val time = if (isStill) STILL_AT else ((told - turn) * VISIT_SECONDS).toFloat()
        val pressed = time - APPROACH_SECONDS
        val sliding = pressed - PRESS_SECONDS
        val leaving = sliding - SLIDE_SECONDS
        val side = if (turn % 2 == 0) 1f else -1f
        val touching = SHELL_RADIUS + BEAD_RADIUS
        var angle = VISIT_FROM_ANGLES[turn % VISIT_FROM_ANGLES.size]
        val now: Call

        when {
            pressed < 0f -> {
                now = Call.Coming
                press = 0f
                away = lerp(FAR, touching, 1f - (1f - time / APPROACH_SECONDS).let { it * it })
            }

            sliding < 0f -> {
                now = if (pressed < PUSH_SECONDS) Call.Pushing else Call.PushingAgain
                // Two pushes, the second after easing off a little.
                press = smooth(pressed / LEAN_IN_SECONDS) * (1f - EASE_OFF + EASE_OFF * cos(2f * PI.toFloat() * pressed / PUSH_SECONDS))
                away = restingAgainstEdge()
            }

            leaving < 0f -> {
                val along = sliding / SLIDE_SECONDS

                now = Call.Sliding
                press = 1f - smooth(along * LET_GO_PER_SLIDE)
                angle += side * SLIDE_TURN * along * along
                away = restingAgainstEdge()
            }

            else -> {
                val along = (leaving / LEAVE_SECONDS).coerceAtMost(1f)

                now = Call.Leaving
                press = 0f
                angle += side * (SLIDE_TURN + LEAVE_TURN * along)
                away = lerp(touching, FAR, along * along)
            }
        }
        fromX = cos(angle)
        fromY = sin(angle)
        isThere = away < FAR
        if (!isStill && (turn != visit || now != call)) {
            visit = turn
            call = now
            reactTo(now)
        }
    }

    private fun reactTo(now: Call) {
        val inX = -fromX.toDouble()
        val inY = -fromY.toDouble()

        when (now) {
            Call.Pushing -> shell.pose.kick(clock, inX, inY, PUSH_SHOVE, PUSH_STRETCH)
            Call.PushingAgain -> shell.pose.kick(clock, inX, inY, PUSH_SHOVE * SECOND_PUSH, PUSH_STRETCH * SECOND_PUSH)
            Call.Sliding -> shell.pose.kick(clock, -inX, -inY, LET_GO_SHOVE, LET_GO_STRETCH)
            Call.Coming, Call.Leaving -> Unit
        }
    }

    private fun restingAgainstEdge(): Float = SHELL_RADIUS - DENT * press + BEAD_RADIUS * (1f - SQUEEZE * press)

    private fun GlassPerson.show(x: Float, y: Float, inkShare: Float, light: Float, colors: BlockedColors, fill: FloatArray) {
        bead.place(x, y, BEAD_RADIUS)
        if (bead.radius >= GLASS_SMALLEST_PIXELS) {
            bead.settle(clock, isStill, light, colors.bead, colors.backdrop)
            ink.place(x, y, BEAD_RADIUS * inkShare)
            ink.settle(clock, isStill, light, inkLook, fill)
            beads += bead
            drops += ink
        }
    }
}
