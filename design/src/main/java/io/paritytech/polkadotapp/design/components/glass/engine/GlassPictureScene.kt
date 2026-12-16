package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.min
import kotlin.math.sin

private const val BREATH_RATE = 0.9

// What every picture's scene does the same way, so that a scene is left with its own motion: it measures
// itself in picture units, `unitsAcross` of them to the width a picture of `aspectRatio` has, counted from
// the middle with Y running down and the whole picture sitting `lift` units below it; it keeps the clock,
// which stands at zero when `isStill`; and it lets a finger hold one pose at a time.
//
// It is a base class rather than a helper because the order is the point: nothing is drawn before the
// scene has its colors and a size, and the clock moves before the frame is worked out.
internal abstract class GlassPictureScene<Colors : Any>(
    protected val isStill: Boolean,
    private val aspectRatio: Float,
    private val unitsAcross: Float,
    private val lift: Float
) : GlassScene {
    protected var unit = 0f
        private set
    protected var middleX = 0f
        private set
    protected var middleY = 0f
        private set
    protected var clock = 0.0
        private set

    protected val inkLook = glassInkLook()

    private var colors: Colors? = null
    private var held: GlassPose? = null

    // False while there is nothing to show yet, which holds the clock back too.
    protected open val isStarted: Boolean get() = true

    protected abstract fun colorsFor(palette: GlassPalette): Colors

    // `step` is the seconds gone by since the last frame, none when still, and `light` the angle of the key
    // light.
    protected abstract fun frame(colors: Colors, step: Double, light: Float, tiltX: Float, tiltY: Float)

    // The pose under a finger, if it is on something that can be pulled.
    protected open fun poseAt(x: Float, y: Float): GlassPose? = null

    final override fun resize(width: Float, height: Float) {
        unit = min(width, height * aspectRatio) / unitsAcross
        middleX = width / 2f
        middleY = height / 2f
    }

    final override fun paint(palette: GlassPalette) {
        colors = colorsFor(palette)
    }

    final override fun advance(seconds: Float, tiltX: Float, tiltY: Float) {
        val colors = colors

        if (colors != null && isStarted && unit > 0f) {
            val step = if (isStill) 0.0 else seconds.coerceIn(0f, GLASS_MAX_STEP_SECONDS).toDouble()

            clock += step
            frame(colors, step, glassLight(clock, tiltX), tiltX, tiltY)
        }
    }

    override fun grab(x: Float, y: Float): Boolean {
        val pose = poseAt(x, y)

        pose?.grab(clock)
        held = pose
        return pose != null
    }

    override fun pull(x: Float, y: Float, density: Float) {
        held?.pull(x, y, density)
    }

    override fun release(velocityX: Float, velocityY: Float, density: Float) {
        held?.release(clock, velocityX, velocityY, density)
        held = null
    }

    override fun drawBeneath(scope: DrawScope, palette: GlassPalette) = Unit

    protected fun GlassLens.place(x: Float, y: Float, radius: Float) {
        pose.centerX = middleX + x * unit
        pose.centerY = middleY + (lift + y) * unit
        this.radius = radius * unit
    }

    // Puts a figure in the middle of the picture, slowly breathing in and out by `breath` units.
    protected fun GlassFigure.seat(breath: Float) {
        swell = breath * sin(clock * BREATH_RATE).toFloat()
        pose.centerX = middleX
        pose.centerY = middleY + lift * unit
        pose.unit = unit
    }
}
