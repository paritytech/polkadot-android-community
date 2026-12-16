package io.paritytech.polkadotapp.design.components.glass.engine

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LongState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import timber.log.Timber
import kotlin.math.min

private const val SOURCE = "uSource"
private const val COUNT = "uCount"
private const val STAGE = "uStage"
private const val STAGE_FEATHER = 0.09f
private const val STAGE_SIZE = 4

private val UNIFORM = Regex("""uniform\s+\w+\s+(\w+)""")

internal fun glassShaderSource(kind: GlassKind, capacity: Int): String {
    val outline = when (kind) {
        GlassKind.Orbs -> GLASS_ORBS_SHADER
        GlassKind.Figure -> GLASS_FIGURE_SHADER
    }

    return "const int LENSES = $capacity;\n$GLASS_OPTICS_SHADER\n$outline"
}

internal fun glassUniforms(source: String): Set<String> = UNIFORM.findAll(source).map { it.groupValues[1] }.toSet()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun newGlassPass(kind: GlassKind, capacity: Int): GlassPass? = runCatching {
    val source = glassShaderSource(kind, capacity)

    GlassPass(RuntimeShader(source), glassUniforms(source), kind, capacity)
}
    .onFailure { Timber.e(it, "Glass shader did not compile") }
    .getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassPass(
    private val shader: RuntimeShader,
    private val declared: Set<String>,
    private val kind: GlassKind,
    private val capacity: Int
) {
    // The platform wants exactly as many numbers as the shader's arrays hold.
    private val packed = kind.fields.map { FloatArray(it.size * capacity) }
    private val count = FloatArray(1)
    private val stage = FloatArray(STAGE_SIZE)

    // The platform copies the shader's values when the effect is made, so each frame needs a new effect.
    fun effect(bodies: List<GlassBody>, width: Float, height: Float, density: Float): RenderEffect {
        val shown = min(bodies.size, capacity)

        for (index in 0 until shown) {
            kind.fields.forEachIndexed { at, field ->
                bodies[index].slots.copyInto(packed[at], index * field.size, field.offset, field.offset + field.size)
            }
        }
        count[0] = shown.toFloat()
        stage[0] = width
        stage[1] = height
        stage[2] = min(width, height) * STAGE_FEATHER
        stage[3] = density
        set(COUNT, count)
        set(STAGE, stage)
        kind.fields.forEachIndexed { at, field -> set(field.uniform, packed[at]) }

        return RenderEffect.createRuntimeShaderEffect(shader, SOURCE)
    }

    // Naming a uniform the source does not declare aborts the process on Android 16 instead of throwing,
    // so a name is checked against the source before it reaches the platform.
    private fun set(name: String, values: FloatArray) {
        if (name in declared) shader.setFloatUniform(name, values)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun Modifier.glassPass(pass: GlassPass, frame: LongState, bodies: () -> List<GlassBody>): Modifier = graphicsLayer {
    frame.longValue
    renderEffect = pass.effect(bodies(), size.width, size.height, density).asComposeRenderEffect()
}
