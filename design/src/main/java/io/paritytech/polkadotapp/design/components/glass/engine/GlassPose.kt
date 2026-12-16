package io.paritytech.polkadotapp.design.components.glass.engine

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

private const val STIFFNESS = 61.68502750680849
private const val DAMPING = 0.6
private const val PULL_LIMIT_DP = 100.0
private const val FLING_LIMIT_DP = 500.0
private const val RUBBER = 0.55
private const val PULL_FOLLOW = 0.7
private const val FOLLOW_PER_STRETCH = 1.5
private const val MAX_STRETCH = 0.32
private const val PULL_GIVE = 0.5
private const val MIN_AXIS = 0.5
private const val MAX_AXIS = 2.0
private const val MIN_DETERMINANT = 0.1f

private val REST = doubleArrayOf(0.0, 0.0, 1.0, 0.0, 1.0)

// Where a piece of glass is and how it is stretched, ported from the elastic half of Glassen's `Orb`. The
// five numbers are an offset in the glass's own units and a symmetric stretch (a b / b d). Letting go hands
// them to a spring that is read at the time of each frame rather than stepped. A pose with a parent rides
// that pose's stretch, the way a bubble inside a bubble would.
//
// `stretchPerUnit` is how much a pull of one unit draws the glass out: 0.0008 suits a lens 300 units in
// radius, and something larger in units needs proportionally less. Under a finger the glass gives half of
// that, and at most half of what Glassen's does: a picture that is dragged about should keep its form.
internal class GlassPose(private val stretchPerUnit: Double) {
    var centerX = 0f
    var centerY = 0f

    // Pixels to one of the glass's own units.
    var unit = 1f
    var parent: GlassPose? = null

    var shownX = 0f
        private set
    var shownY = 0f
        private set

    private val pose = REST.copyOf()
    private val velocity = DoubleArray(REST.size)
    private val grabbed = REST.copyOf()
    private val shown = REST.copyOf()
    private val spring = GlassSpring()
    private var released = 0.0
    private var isHeld = false

    private var a = 1f
    private var b = 0f
    private var c = 0f
    private var d = 1f

    private var isSquashed = false
    private var squashA = 1f
    private var squashB = 0f
    private var squashD = 1f

    // The inverse of the stretch, row by row: what turns a place on screen into the glass's own units.
    private var inverseA = 1f
    private var inverseB = 0f
    private var inverseC = 0f
    private var inverseD = 1f

    fun grab(now: Double) {
        poseAt(now, pose)
        pose.copyInto(grabbed)
        velocity.fill(0.0)
        isHeld = true
    }

    // How far the finger has traveled since the grab, in pixels.
    fun pull(x: Float, y: Float, density: Float) {
        if (isHeld) {
            val perDp = density / unit
            val dx = rubber(x / density.toDouble(), PULL_LIMIT_DP) * perDp
            val dy = rubber(y / density.toDouble(), PULL_LIMIT_DP) * perDp
            val length = hypot(dx, dy)
            val alongX = if (length > 0.0) dx / length else 1.0
            val alongY = if (length > 0.0) dy / length else 0.0
            val stretch = min(length * stretchPerUnit * PULL_GIVE, MAX_STRETCH)
            val follow = (1.0 + FOLLOW_PER_STRETCH * stretch) * PULL_FOLLOW

            pose[0] = grabbed[0] + follow * dx
            pose[1] = grabbed[1] + follow * dy
            pose[2] = grabbed[2] + stretch * (2.0 * alongX * alongX - 0.5)
            pose[3] = grabbed[3] + stretch * 2.0 * alongX * alongY
            pose[4] = grabbed[4] + stretch * (2.0 * alongY * alongY - 0.5)

            // Catching stretched glass again and again must not flatten it into a line.
            val mean = (pose[2] + pose[4]) * 0.5
            val skew = (pose[2] - pose[4]) * 0.5
            val spread = hypot(skew, pose[3])
            val low = (mean - spread).coerceIn(MIN_AXIS, MAX_AXIS)
            val high = (mean + spread).coerceIn(MIN_AXIS, MAX_AXIS)
            val gain = if (spread > 0.0) (high - low) / (2.0 * spread) else 0.0

            pose[2] = (low + high) * 0.5 + skew * gain
            pose[3] *= gain
            pose[4] = (low + high) * 0.5 - skew * gain
        }
    }

    // The finger's speed as it lifted, in pixels a second.
    fun release(now: Double, velocityX: Float, velocityY: Float, density: Float) {
        if (isHeld) {
            val perDp = density / unit
            val stretch = (pose[2] + pose[4]) * 0.5 + hypot((pose[2] - pose[4]) * 0.5, pose[3])

            velocity.fill(0.0)
            velocity[0] = rubber(velocityX / density.toDouble(), FLING_LIMIT_DP) * stretch * perDp
            velocity[1] = rubber(velocityY / density.toDouble(), FLING_LIMIT_DP) * stretch * perDp
            released = now
            isHeld = false
        }
    }

    // Draws the glass out to `along` times its size in the given direction and `across` times the other
    // way, at once and for as long as it is asked for.
    fun squash(alongX: Float, alongY: Float, along: Float, across: Float) {
        isSquashed = along != 1f || across != 1f
        squashA = across + (along - across) * alongX * alongX
        squashB = (along - across) * alongX * alongY
        squashD = across + (along - across) * alongY * alongY
    }

    // A bump the glass springs back from: `shove` moves it along the given direction, in units a second,
    // and `stretch` draws it out along the same line.
    fun kick(now: Double, alongX: Double, alongY: Double, shove: Double, stretch: Double) {
        if (!isHeld) {
            spring.solve(STIFFNESS, DAMPING, max(now - released, 0.0))
            for (index in REST.indices) {
                val position = spring.position(pose[index], velocity[index], REST[index])

                velocity[index] = spring.velocity(pose[index], velocity[index], REST[index])
                pose[index] = position
            }
            velocity[0] += shove * alongX
            velocity[1] += shove * alongY
            velocity[2] += stretch * (2.0 * alongX * alongX - 0.5)
            velocity[3] += stretch * 2.0 * alongX * alongY
            velocity[4] += stretch * (2.0 * alongY * alongY - 0.5)
            released = now
        }
    }

    // A parent has to be settled before whatever rides it.
    fun settle(now: Double, isStill: Boolean) {
        if (isStill && !isHeld) REST.copyInto(shown) else poseAt(now, shown)

        val host = parent
        val pullA = shown[2].toFloat()
        val pullB = shown[3].toFloat()
        val pullD = shown[4].toFloat()
        val ownA = if (isSquashed) pullA * squashA + pullB * squashB else pullA
        val ownB = if (isSquashed) pullA * squashB + pullB * squashD else pullB
        val ownC = if (isSquashed) pullB * squashA + pullD * squashB else pullB
        val ownD = if (isSquashed) pullB * squashB + pullD * squashD else pullD

        if (host == null) {
            a = ownA
            b = ownB
            c = ownC
            d = ownD
            shownX = centerX
            shownY = centerY
        } else {
            a = host.a * ownA + host.b * ownC
            b = host.a * ownB + host.b * ownD
            c = host.c * ownA + host.d * ownC
            d = host.c * ownB + host.d * ownD
            shownX = host.shownX + host.a * (centerX - host.centerX) + host.b * (centerY - host.centerY)
            shownY = host.shownY + host.c * (centerX - host.centerX) + host.d * (centerY - host.centerY)
        }
        shownX += shown[0].toFloat() * unit
        shownY += shown[1].toFloat() * unit

        val determinant = max(a * d - b * c, MIN_DETERMINANT)

        inverseA = d / determinant
        inverseB = -b / determinant
        inverseC = -c / determinant
        inverseD = a / determinant
    }

    fun write(slots: FloatArray, place: Int, warp: Int, light: Float) {
        slots[place] = shownX
        slots[place + 1] = shownY
        slots[place + 2] = unit
        slots[place + 3] = light
        slots[warp] = inverseA
        slots[warp + 1] = inverseB
        slots[warp + 2] = inverseC
        slots[warp + 3] = inverseD
    }

    // A place on screen in the glass's own units, from its middle and with the stretch undone.
    fun unitsX(x: Float, y: Float): Float = inverseA * ((x - shownX) / unit) + inverseB * ((y - shownY) / unit)

    fun unitsY(x: Float, y: Float): Float = inverseC * ((x - shownX) / unit) + inverseD * ((y - shownY) / unit)

    fun screenX(x: Float, y: Float): Float = shownX + (a * x + b * y) * unit

    fun screenY(x: Float, y: Float): Float = shownY + (c * x + d * y) * unit

    private fun poseAt(now: Double, out: DoubleArray) {
        if (isHeld) {
            pose.copyInto(out)
        } else {
            spring.solve(STIFFNESS, DAMPING, max(now - released, 0.0))
            for (index in REST.indices) {
                out[index] = spring.position(pose[index], velocity[index], REST[index])
            }
        }
    }
}

// A pull that gets harder the further it goes and never passes `limit`.
private fun rubber(value: Double, limit: Double): Double =
    sign(value) * limit * (1.0 - 1.0 / (1.0 + abs(value) / limit * RUBBER))
