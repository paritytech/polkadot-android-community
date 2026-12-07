package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.PI
import kotlin.math.sin

internal const val GLASS_PARTS_MOST = 8

// A stalled frame is stepped as no more than this, and a lens under half a pixel in radius is not drawn.
internal const val GLASS_MAX_STEP_SECONDS = 0.05f
internal const val GLASS_SMALLEST_PIXELS = 0.5f

private const val LIGHT_ANGLE = -PI / 4.0
private const val LIGHT_TILT = 1.1
private const val LIGHT_WANDER = 0.35
private const val LIGHT_WANDER_RATE = 0.21

private const val FIELD_SIZE = 4
private const val PART_FIELD_SIZE = GLASS_PARTS_MOST * FIELD_SIZE

internal class GlassField(val uniform: String, val offset: Int, val size: Int)

internal enum class GlassKind(val fields: List<GlassField>) {
    // Round lenses, as many as the layer's capacity.
    Orbs(
        fields("uPlace", "uWarp", "uBody", "uLobeA", "uLobeB", "uLobeC", "uLobeD", "uGuest", "uOptics", "uHalo", "uFace", "uTone")
    ),

    // One object built from parts, so a layer of this kind holds a single body.
    Figure(
        fields("uPlace", "uWarp", "uFigure", "uOptics", "uHalo", "uFace", "uTone").let { whole ->
            whole + partFields(startAt = whole.size * FIELD_SIZE, "uPartA", "uPartB", "uPartC")
        }
    )
}

internal interface GlassBody {
    // This frame's numbers for the shader, laid out as the fields of the body's kind say.
    val slots: FloatArray

    fun drawFlat(scope: DrawScope, outline: Color, strokeWidth: Float, isFilled: Boolean)
}

// One sheet of glass, which bends everything the layers beneath it have drawn. The shader is built for
// `capacity` bodies and any beyond that are not drawn. `isFilled` marks drops of color rather than clear
// glass, which only the flat fallback needs to know.
internal class GlassLayer(
    val kind: GlassKind,
    val capacity: Int,
    val isFilled: Boolean,
    val bodies: List<GlassBody>
)

internal data class GlassPalette(
    val isDark: Boolean,
    val page: Color,
    val ink: Color,
    val mark: Color,
    val tints: ImmutableList<Color>
)

internal fun Color.toFloats(): FloatArray = floatArrayOf(red, green, blue)

// A picture asks for its tints by number and takes what the palette has.
internal fun GlassPalette.tint(index: Int): FloatArray = tints[index % tints.size].toFloats()

// Sizes and places are in the stage's pixels.
internal interface GlassScene {
    // Innermost first. The lists are read every frame, so they may change between calls to advance.
    val layers: List<GlassLayer>

    fun resize(width: Float, height: Float)

    fun paint(palette: GlassPalette)

    // Tilt is the lean of the phone, -1..1 on each axis.
    fun advance(seconds: Float, tiltX: Float, tiltY: Float)

    // True when the point is on something that can be pulled, which is then held until release.
    fun grab(x: Float, y: Float): Boolean

    fun pull(x: Float, y: Float, density: Float)

    fun release(velocityX: Float, velocityY: Float, density: Float)

    // Plain paint under all the glass, where the lenses bend it like everything else.
    fun drawBeneath(scope: DrawScope, palette: GlassPalette)
}

// The angle of the key light: from the upper left, leaning with the phone and wandering a little on its own.
internal fun glassLight(clock: Double, tiltX: Float): Float =
    (LIGHT_ANGLE + tiltX * LIGHT_TILT + LIGHT_WANDER * sin(clock * LIGHT_WANDER_RATE)).toFloat()

private fun fields(vararg uniforms: String): List<GlassField> =
    uniforms.mapIndexed { index, uniform -> GlassField(uniform, offset = index * FIELD_SIZE, size = FIELD_SIZE) }

private fun partFields(startAt: Int, vararg uniforms: String): List<GlassField> =
    uniforms.mapIndexed { index, uniform -> GlassField(uniform, offset = startAt + index * PART_FIELD_SIZE, size = PART_FIELD_SIZE) }
