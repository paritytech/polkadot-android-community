package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val PART_NUMBERS = 10

// Where each of a part's numbers sits after its x, which comes first.
private const val NUMBER_Y = 1
private const val NUMBER_TURN = 2
private const val NUMBER_HALF_WIDTH = 3
private const val NUMBER_HALF_HEIGHT = 4
private const val NUMBER_CORNER = 5
private const val NUMBER_HOLLOW = 6
private const val NUMBER_CUT_TURN = 7
private const val NUMBER_CUT_AT = 8
private const val NUMBER_REACH = 9

private const val STIFFNESS = 90.0
private const val DAMPING = 0.72
private const val SMALLEST_HALF = 1f
private const val SOLID_SLACK = 1f
private const val MELT_BULGE = 0.25f
private const val DEGREES_PER_RADIAN = 57.29578f
private const val UP_DEGREES = -90f
private const val HALF_TURN = 3.1415927f
private const val CLOSED_FROM = HALF_TURN - 0.001f
private const val WIDEST_FLAT_DEGREES = 179.5f

private val ARC_ENDS = intArrayOf(-1, 1)

// One lens whose outline is `partCount` parts melted together. Its parts follow whatever `aim` last told them
// to be on a spring, so handing it a different set of parts makes the glass flow from one object into the
// other. A part that is not needed for a while is best tucked inside another rather than shrunk to nothing.
internal class GlassFigure(private val partCount: Int, stretchPerUnit: Double) : GlassBody {
    val pose = GlassPose(stretchPerUnit)
    override val slots = FloatArray(SLOTS)

    // Radians about the figure's middle, clockwise on screen.
    var turn = 0f

    // Lets the outline out all round by this many units, or draws it in when negative.
    var swell = 0f

    private val ease = GlassEase(partCount * PART_NUMBERS, STIFFNESS, DAMPING)

    // Only the flat fallback needs these, and a unit test has no graphics to make them with.
    private val outline by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val piece by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val scrap by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val placing by lazy(LazyThreadSafetyMode.NONE) { Matrix() }

    init {
        require(partCount in 1..GLASS_PARTS_MOST) { "A glass figure has 1 to $GLASS_PARTS_MOST parts" }
    }

    fun aim(index: Int, part: GlassPart) {
        val at = index * PART_NUMBERS

        ease.targets[at] = part.x.toDouble()
        ease.targets[at + NUMBER_Y] = part.y.toDouble()
        ease.targets[at + NUMBER_TURN] = part.turn.toDouble()
        ease.targets[at + NUMBER_HALF_WIDTH] = part.halfWidth.toDouble()
        ease.targets[at + NUMBER_HALF_HEIGHT] = part.halfHeight.toDouble()
        ease.targets[at + NUMBER_CORNER] = part.corner.toDouble()
        ease.targets[at + NUMBER_HOLLOW] = part.hollow.toDouble()
        ease.targets[at + NUMBER_CUT_TURN] = part.cutTurn.toDouble()
        ease.targets[at + NUMBER_CUT_AT] = part.cutAt.toDouble()
        ease.targets[at + NUMBER_REACH] = part.reach.toDouble()
    }

    // The part as it is from this frame on, with no easing: for parts a scene moves itself.
    fun put(index: Int, part: GlassPart) {
        val at = index * PART_NUMBERS

        aim(index, part)
        ease.targets.copyInto(ease.values, at, at, at + PART_NUMBERS)
    }

    fun advance(seconds: Double) = ease.advance(seconds)

    // `slack` is how many units off the figure still counts, for a finger. Holes count as glass.
    fun contains(x: Float, y: Float, slack: Float): Boolean {
        val px = pose.unitsX(x, y)
        val py = pose.unitsY(x, y)

        return (0 until partCount).any { index ->
            val at = PART_A + index * FIELD
            val size = PART_B + index * FIELD
            val offsetX = px - slots[at]
            val offsetY = py - slots[at + 1]
            val across = abs(slots[at + 2] * offsetX + slots[at + 3] * offsetY)
            val down = slots[at + 2] * offsetY - slots[at + 3] * offsetX

            if (slots[size + 2] < 0f) {
                arcDistance(index, across, -down) <= slack
            } else {
                val pastX = across - slots[size] + slots[size + 2]
                val pastY = abs(down) - slots[size + 1] + slots[size + 2]

                hypot(max(pastX, 0f), max(pastY, 0f)) + min(max(pastX, pastY), 0f) - slots[size + 2] <= slack
            }
        }
    }

    // Set the pose's place and unit first. `light` is the angle of the key light and `fill` the color that
    // stands in for empty pixels under the figure.
    fun settle(now: Double, isStill: Boolean, light: Float, look: GlassLook, fill: FloatArray) {
        val cosine = cos(turn)
        val sine = sin(turn)
        var bound = 0f

        pose.settle(now, isStill)
        pose.write(slots, PLACE, WARP, light)
        for (index in 0 until partCount) {
            val at = index * PART_NUMBERS
            val x = number(at)
            val y = number(at + NUMBER_Y)
            val angle = number(at + NUMBER_TURN) + turn
            val halfWidth = max(number(at + NUMBER_HALF_WIDTH), SMALLEST_HALF)
            val halfHeight = max(number(at + NUMBER_HALF_HEIGHT), SMALLEST_HALF)
            val thin = min(halfWidth, halfHeight)
            val hollow = number(at + NUMBER_HOLLOW).coerceIn(0f, 1f)
            val reach = max(number(at + NUMBER_REACH), 0f)
            val placedX = cosine * x - sine * y
            val placedY = sine * x + cosine * y
            val far: Float

            put(PART_A + index * FIELD, placedX, placedY, cos(angle), sin(angle))
            if (number(at + NUMBER_CORNER) < 0f) {
                val sweep = number(at + NUMBER_CUT_TURN).coerceIn(0f, HALF_TURN)

                put(PART_B + index * FIELD, halfWidth, halfHeight, GLASS_PART_ARC, 0f)
                if (sweep >= CLOSED_FROM) {
                    // Exactly closed, so that rounding cannot leave an end showing on the join.
                    put(PART_C + index * FIELD, 0f, -1f, 0f, reach)
                } else {
                    put(PART_C + index * FIELD, sin(sweep), cos(sweep), 0f, reach)
                }
                far = halfWidth + halfHeight
            } else {
                put(
                    PART_B + index * FIELD,
                    halfWidth,
                    halfHeight,
                    number(at + NUMBER_CORNER).coerceIn(0f, thin),
                    if (hollow > 0f) (1f - hollow) * 2f * thin else 2f * thin + SOLID_SLACK
                )
                put(
                    PART_C + index * FIELD,
                    cos(number(at + NUMBER_CUT_TURN)),
                    sin(number(at + NUMBER_CUT_TURN)),
                    number(at + NUMBER_CUT_AT),
                    reach
                )
                far = hypot(halfWidth, halfHeight)
            }
            bound = max(bound, hypot(placedX, placedY) + far + reach * MELT_BULGE)
        }
        put(FIGURE, partCount.toFloat(), bound + max(swell, 0f), swell, 0f)
        put(OPTICS, look.bend, look.fringe, look.shadow, look.shine)
        put(HALO, look.haloAmount, look.haloWidth, look.haloOffset, look.haloGray)
        put(FACE, fill[0], fill[1], fill[2], look.rimGlow)
        put(TONE, look.faceLift, look.faceShade, look.hardness, look.edgeLight)
    }

    // The parts as one flat outline, without the melting or the stretch of a pull.
    override fun drawFlat(scope: DrawScope, outline: Color, strokeWidth: Float, isFilled: Boolean) {
        this.outline.rewind()
        for (index in 0 until partCount) {
            trace(index)
            this.outline.op(this.outline, piece, PathOperation.Union)
        }
        if (isFilled) {
            scope.drawPath(this.outline, Color(slots[FACE], slots[FACE + 1], slots[FACE + 2]))
        } else {
            scope.drawPath(this.outline, outline, style = Stroke(strokeWidth))
        }
    }

    private fun arcDistance(index: Int, across: Float, up: Float): Float {
        val radius = slots[PART_B + index * FIELD]
        val sine = slots[PART_C + index * FIELD]
        val cosine = slots[PART_C + index * FIELD + 1]
        val fromLine = if (cosine * across > sine * up) {
            hypot(across - sine * radius, up - cosine * radius)
        } else {
            abs(hypot(across, up) - radius)
        }

        return fromLine - slots[PART_B + index * FIELD + 1]
    }

    private fun trace(index: Int) {
        val at = PART_A + index * FIELD
        val size = PART_B + index * FIELD
        val line = PART_C + index * FIELD
        val halfWidth = slots[size]
        val halfHeight = slots[size + 1]
        val corner = slots[size + 2]
        val wall = slots[size + 3]
        val far = hypot(halfWidth, halfHeight)

        piece.rewind()
        if (corner < 0f) {
            traceArc(radius = halfWidth, thick = halfHeight, sine = slots[line], cosine = slots[line + 1])
        } else {
            traceBox(halfWidth, halfHeight, corner, wall)
            if (slots[line + 2] < far) {
                // Everything on the kept side of the cut: a box far larger than the part, turned to face it.
                scrap.rewind()
                scrap.addRect(Rect(-2f * far, -2f * far, slots[line + 2], 2f * far))
                placing.reset()
                placing.rotateZ(DEGREES_PER_RADIAN * atan2(slots[line + 1], slots[line]))
                scrap.transform(placing)
                piece.op(piece, scrap, PathOperation.Intersect)
            }
        }
        placing.reset()
        placing.translate(pose.shownX, pose.shownY)
        placing.scale(pose.unit, pose.unit)
        placing.translate(slots[at], slots[at + 1])
        placing.rotateZ(DEGREES_PER_RADIAN * atan2(slots[at + 3], slots[at + 2]))
        piece.transform(placing)
    }

    private fun traceBox(halfWidth: Float, halfHeight: Float, corner: Float, wall: Float) {
        piece.addRoundRect(RoundRect(-halfWidth, -halfHeight, halfWidth, halfHeight, CornerRadius(corner)))
        if (wall < min(halfWidth, halfHeight)) {
            scrap.rewind()
            scrap.addRoundRect(
                RoundRect(
                    left = -halfWidth + wall,
                    top = -halfHeight + wall,
                    right = halfWidth - wall,
                    bottom = halfHeight - wall,
                    cornerRadius = CornerRadius(max(corner - wall, 0f))
                )
            )
            piece.op(piece, scrap, PathOperation.Difference)
        }
    }

    // The band between its outer and inner edge, then a disc over each end.
    private fun traceArc(radius: Float, thick: Float, sine: Float, cosine: Float) {
        // A path's arc counts its sweep within one turn, so a whole turn would draw nothing.
        val sweep = min(DEGREES_PER_RADIAN * atan2(sine, cosine), WIDEST_FLAT_DEGREES)
        val outer = radius + thick
        val inner = max(radius - thick, 0f)

        piece.arcTo(Rect(Offset.Zero, outer), UP_DEGREES - sweep, 2f * sweep, forceMoveTo = true)
        if (inner > 0f) {
            piece.arcTo(Rect(Offset.Zero, inner), UP_DEGREES + sweep, -2f * sweep, forceMoveTo = false)
        } else {
            piece.lineTo(0f, 0f)
        }
        piece.close()
        for (side in ARC_ENDS) {
            scrap.rewind()
            scrap.addOval(Rect(Offset(side * sine * radius, -cosine * radius), thick))
            piece.op(piece, scrap, PathOperation.Union)
        }
    }

    private fun number(at: Int): Float = ease.values[at].toFloat()

    private fun put(at: Int, x: Float, y: Float, z: Float, w: Float) {
        slots[at] = x
        slots[at + 1] = y
        slots[at + 2] = z
        slots[at + 3] = w
    }

    // Where each of the fields of `GlassKind.Figure` starts. The last three hold four numbers a part.
    private companion object {
        const val FIELD = 4
        const val PLACE = 0
        const val WARP = 4
        const val FIGURE = 8
        const val OPTICS = 12
        const val HALO = 16
        const val FACE = 20
        const val TONE = 24
        const val PART_A = 28
        const val PART_B = PART_A + GLASS_PARTS_MOST * FIELD
        const val PART_C = PART_B + GLASS_PARTS_MOST * FIELD
        const val SLOTS = PART_C + GLASS_PARTS_MOST * FIELD
    }
}
