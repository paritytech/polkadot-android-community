package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.paritytech.polkadotapp.design.components.glass.CONTACT_BUBBLES_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_DROP_TOUCH_SCALE
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_LENS_UNITS
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_MAX_STEP_SECONDS
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_SMALLEST_PIXELS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose
import io.paritytech.polkadotapp.design.components.glass.engine.GlassScene
import io.paritytech.polkadotapp.design.components.glass.engine.glassBackdrop
import io.paritytech.polkadotapp.design.components.glass.engine.glassBeadLook
import io.paritytech.polkadotapp.design.components.glass.engine.glassInkLook
import io.paritytech.polkadotapp.design.components.glass.engine.glassLight
import io.paritytech.polkadotapp.design.components.glass.engine.glassShellLook
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import io.paritytech.polkadotapp.design.components.glass.scene.ContactBubblesCrowd.Companion.BUBBLE_RADIUS
import io.paritytech.polkadotapp.design.components.glass.scene.ContactBubblesCrowd.Companion.POOL
import io.paritytech.polkadotapp.design.components.glass.scene.ContactBubblesCrowd.Companion.READY
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val SHELL_RADIUS_PER_WIDTH = 0.28f
private const val SHELL_RADII_ABOVE_BOTTOM = 1.3f

// In radii of the big bubble.
private const val SELF_RADIUS = 0.2
private const val SELF_WANDER = 0.025
private const val REACH_FROM = 0.45
private const val REACH_OUT = 0.255

private const val SELF_WANDER_RATE_X = 0.23
private const val SELF_WANDER_RATE_Y = 0.19
private const val SELF_WANDER_PHASE_Y = 2.0

// As parts of a bead's radius.
private const val INK_RADIUS = 0.66
private const val INK_SLACK = 0.1
private const val PLUS_REACH = 0.36f
private const val PLUS_WEIGHT = 0.12f

private const val MARK_FAINTEST = 0.01

// Room for the most lenses each layer ever holds: you, your six and one on the way out, then the whole pool.
private const val INKS_MOST = 8
private const val BEADS_MOST = 16

// In the big bubble's own units, where it is 300 in radius.
private const val MELT = 240.0

private class ContactBubblesPaint(
    val backdrop: FloatArray,
    val shell: GlassLook,
    val bead: GlassLook,
    val ink: GlassLook,
    val self: FloatArray,
    val tints: List<FloatArray>
)

// Three layers, innermost first: the drops, the beads around them, then you.
internal class ContactBubblesScene(private val isStill: Boolean) : GlassScene {
    private val you = glassShell()
    private val self = glassYou()
    private val crowd = ContactBubblesCrowd(you, isStill)
    private val drops = ArrayList<GlassLens>(POOL)
    private val beads = ArrayList<GlassLens>(POOL)
    private val marked = ArrayList<GlassLens>(POOL)
    private val markStrengths = FloatArray(POOL)

    // Made on first use, so that a scene can be run where there is nothing to draw on.
    private val plus by lazy(LazyThreadSafetyMode.NONE) { Path() }

    override val layers = listOf(
        GlassLayer(GlassKind.Orbs, INKS_MOST, isFilled = true, bodies = drops),
        GlassLayer(GlassKind.Orbs, BEADS_MOST, isFilled = false, bodies = beads),
        GlassLayer(GlassKind.Orbs, capacity = 1, isFilled = false, bodies = listOf(you))
    )

    private var paint: ContactBubblesPaint? = null
    private var held: GlassPose? = null
    private var radius = 0f
    private var middleX = 0f
    private var middleY = 0f
    private var clock = 0.0

    init {
        self.pose.parent = you.pose
    }

    override fun resize(width: Float, height: Float) {
        radius = min(width, height * CONTACT_BUBBLES_ASPECT_RATIO) * SHELL_RADIUS_PER_WIDTH
        middleX = width / 2f
        middleY = height - radius * SHELL_RADII_ABOVE_BOTTOM
    }

    override fun paint(palette: GlassPalette) {
        paint = ContactBubblesPaint(
            backdrop = glassBackdrop(palette),
            shell = glassShellLook(palette.isDark),
            bead = glassBeadLook(palette.isDark),
            ink = glassInkLook(),
            self = palette.ink.toFloats(),
            tints = palette.tints.map { it.toFloats() }
        )
    }

    override fun advance(seconds: Float, tiltX: Float, tiltY: Float) {
        val colors = paint

        if (colors != null && radius > 0f) {
            val step = if (isStill) 0.0 else seconds.coerceIn(0f, GLASS_MAX_STEP_SECONDS).toDouble()

            clock += step
            if (step > 0.0) crowd.advance(clock, step, tiltX, tiltY)
            show(
                step = step,
                colors = colors,
                light = glassLight(clock, tiltX)
            )
        }
    }

    override fun grab(x: Float, y: Float): Boolean {
        val bubble = crowd.pool
            .firstOrNull { it.stage == ContactBubbleStage.Inside && it.lens.contains(x, y, GLASS_DROP_TOUCH_SCALE) }
            ?: crowd.pool.firstOrNull {
                it.stage == ContactBubbleStage.Milling && it.size.value > READY &&
                    it.lens.contains(x, y, GLASS_DROP_TOUCH_SCALE)
            }
        val lens = bubble?.lens
            ?: self.takeIf { it.contains(x, y, GLASS_DROP_TOUCH_SCALE) }
            ?: you.takeIf { it.contains(x, y, scale = 1f) }

        lens?.pose?.grab(clock)
        held = lens?.pose
        crowd.held = bubble
        return lens != null
    }

    fun isOnPlus(x: Float, y: Float): Boolean = crowd.pool.any {
        it.stage == ContactBubbleStage.Milling && it.size.value > READY &&
            it.lens.contains(x, y, GLASS_DROP_TOUCH_SCALE)
    }

    override fun pull(x: Float, y: Float, density: Float) {
        held?.pull(x, y, density)
    }

    override fun release(velocityX: Float, velocityY: Float, density: Float) {
        held?.release(clock, velocityX, velocityY, density)
        held = null
        crowd.held = null
    }

    // One path for both strokes, so that a fading plus does not show its crossing twice as strong.
    override fun drawBeneath(scope: DrawScope, palette: GlassPalette) {
        marked.forEachIndexed { index, lens ->
            val x = lens.pose.shownX
            val y = lens.pose.shownY
            val reach = lens.radius * PLUS_REACH

            plus.rewind()
            plus.moveTo(x - reach, y)
            plus.lineTo(x + reach, y)
            plus.moveTo(x, y - reach)
            plus.lineTo(x, y + reach)
            scope.drawPath(
                path = plus,
                color = palette.mark,
                alpha = markStrengths[index],
                style = Stroke(width = lens.radius * PLUS_WEIGHT, cap = StrokeCap.Round)
            )
        }
    }

    private fun show(step: Double, colors: ContactBubblesPaint, light: Float) {
        you.place(middleX, middleY, radius)
        you.settle(clock, isStill, light, colors.shell, colors.backdrop)

        drops.clear()
        beads.clear()
        marked.clear()
        self.place(
            x = middleX + (radius * SELF_WANDER * sin(clock * SELF_WANDER_RATE_X)).toFloat(),
            y = middleY + (radius * SELF_WANDER * sin(clock * SELF_WANDER_RATE_Y + SELF_WANDER_PHASE_Y)).toFloat(),
            radius = radius * SELF_RADIUS.toFloat()
        )
        self.settle(clock, isStill, light, colors.ink, colors.self)
        drops += self
        for (bubble in crowd.pool) {
            val size = (radius * BUBBLE_RADIUS * bubble.size.value).toFloat()

            if (bubble.stage != ContactBubbleStage.Spare && size >= GLASS_SMALLEST_PIXELS) {
                val x = middleX + (bubble.x * radius).toFloat()
                val y = middleY + (bubble.y * radius).toFloat()
                val drop = (size * INK_RADIUS * bubble.fill.value).toFloat()

                bubble.lens.place(x, y, size)
                bubble.lens.settle(clock, isStill, light, colors.bead, colors.backdrop)
                beads += bubble.lens
                if (bubble.stage != ContactBubbleStage.Fading && bubble.fill.value < 1.0 - MARK_FAINTEST) {
                    markStrengths[marked.size] = (1.0 - bubble.fill.value).coerceIn(0.0, 1.0).toFloat()
                    marked += bubble.lens
                }
                bubble.trail(x, y, step, slack = (size * INK_SLACK).toFloat())
                if (drop >= GLASS_SMALLEST_PIXELS) {
                    bubble.ink.radius = drop
                    bubble.ink.settle(clock, isStill, light, colors.ink, colors.tints[bubble.tint % colors.tints.size])
                    drops += bubble.ink
                }
            }
        }
        reachOut()
    }

    // The bump toward whoever is arriving starts as a circle inside your outline, where it changes nothing,
    // and moves out to meet them, so it never appears as glass of its own out where they still are.
    private fun reachOut() {
        val guest = crowd.arriving
        val away = if (guest == null) 0.0 else hypot(guest.x, guest.y)

        if (guest == null || away <= 0.0 || (guest.stage != ContactBubbleStage.Crossing && away < 1.0 - BUBBLE_RADIUS)) {
            crowd.arriving = null
            you.reachFor(x = 0f, y = 0f, radius = 0f, reach = 0f)
        } else {
            val gap = away - 1.0 - BUBBLE_RADIUS
            val near = if (guest.stage == ContactBubbleStage.Crossing) 1.0 - (gap / REACH_FROM).coerceIn(0.0, 1.0) else 1.0
            val out = min(away, 1.0 - BUBBLE_RADIUS + REACH_OUT * near * near) * GLASS_LENS_UNITS.toDouble()

            you.reachFor(
                x = (guest.x / away * out).toFloat(),
                y = (guest.y / away * out).toFloat(),
                radius = (BUBBLE_RADIUS * GLASS_LENS_UNITS.toDouble()).toFloat(),
                reach = (MELT * near).toFloat()
            )
        }
    }

    // In pixels.
    private fun GlassLens.place(x: Float, y: Float, radius: Float) {
        pose.centerX = x
        pose.centerY = y
        this.radius = radius
    }
}
