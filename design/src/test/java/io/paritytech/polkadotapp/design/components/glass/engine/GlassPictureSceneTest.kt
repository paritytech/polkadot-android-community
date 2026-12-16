package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FRAME = 1f / 60f
private const val EPS = 1e-4f

private val PALETTE = GlassPalette(
    isDark = true,
    page = Color.Black,
    ink = Color.White,
    mark = Color.Gray,
    tints = persistentListOf(Color.Red)
)

class GlassPictureSceneTest {
    @Test
    fun `nothing is worked out before the scene has its colors and a size`() {
        val unpainted = Probe(isStill = false).apply { resize(width = 1000f, height = 400f) }
        val unsized = Probe(isStill = false).apply { paint(PALETTE) }

        unpainted.advance(FRAME, tiltX = 0f, tiltY = 0f)
        unsized.advance(FRAME, tiltX = 0f, tiltY = 0f)

        assertEquals(0, unpainted.frames)
        assertEquals(0, unsized.frames)
    }

    @Test
    fun `clock runs by the time between frames`() {
        val scene = Probe(isStill = false).onStage()

        repeat(30) { scene.advance(FRAME, tiltX = 0f, tiltY = 0f) }

        assertEquals(0.5, scene.time, 1e-6)
    }

    @Test
    fun `a long gap between frames counts as a short one`() {
        val scene = Probe(isStill = false).onStage()

        scene.advance(seconds = 3f, tiltX = 0f, tiltY = 0f)

        assertEquals(GLASS_MAX_STEP_SECONDS.toDouble(), scene.step, 1e-9)
    }

    @Test
    fun `clock stands at zero when the picture is held still`() {
        val scene = Probe(isStill = true).onStage()

        repeat(30) { scene.advance(FRAME, tiltX = 0f, tiltY = 0f) }

        assertEquals(0.0, scene.time, 0.0)
        assertEquals(31, scene.frames)
    }

    @Test
    fun `a scene that has nothing to show yet is not worked out and keeps its clock`() {
        val scene = Probe(isStill = false).onStage()
        val frames = scene.frames

        scene.hasStarted = false
        repeat(30) { scene.advance(FRAME, tiltX = 0f, tiltY = 0f) }
        scene.hasStarted = true
        scene.advance(seconds = 0f, tiltX = 0f, tiltY = 0f)

        assertEquals(frames + 1, scene.frames)
        assertEquals(0.0, scene.time, 0.0)
    }

    @Test
    fun `picture units count from the middle of the stage and fit its narrower way`() {
        val scene = Probe(isStill = false).onStage()

        // 500 units across a picture twice as wide as tall, on a stage 1000 by 400: the height decides.
        assertEquals(500f + 10f * 1.6f, scene.lens.pose.centerX, EPS)
        assertEquals(8f, scene.lens.radius, EPS)
    }

    @Test
    fun `whole picture sits lower by its lift`() {
        val scene = Probe(isStill = false).onStage()

        assertEquals(200f + (30f + 20f) * 1.6f, scene.lens.pose.centerY, EPS)
        assertEquals(200f + 30f * 1.6f, scene.figure.pose.centerY, EPS)
    }

    @Test
    fun `a finger takes hold only of what the scene puts under it`() {
        val scene = Probe(isStill = false).onStage()

        val missed = scene.grab(x = 0f, y = 0f)
        scene.isUnderFinger = true
        val caught = scene.grab(x = 0f, y = 0f)

        assertFalse(missed)
        assertTrue(caught)
    }
}

private fun Probe.onStage(): Probe = apply {
    resize(width = 1000f, height = 400f)
    paint(PALETTE)
    advance(seconds = 0f, tiltX = 0f, tiltY = 0f)
}

private class Probe(isStill: Boolean) : GlassPictureScene<Unit>(isStill, aspectRatio = 2f, unitsAcross = 500f, lift = 30f) {
    val lens = GlassLens(phase = 0.0, sway = 0.0)
    val figure = GlassFigure(partCount = 1, stretchPerUnit = 0.0)
    var frames = 0
    var step = 0.0
    var time = 0.0
    var hasStarted = true
    var isUnderFinger = false

    override val layers = emptyList<GlassLayer>()
    override val isStarted: Boolean get() = hasStarted

    override fun colorsFor(palette: GlassPalette) = Unit

    override fun frame(colors: Unit, step: Double, light: Float, tiltX: Float, tiltY: Float) {
        frames++
        this.step = step
        time = clock
        lens.place(x = 10f, y = 20f, radius = 5f)
        figure.seat(breath = 0f)
    }

    override fun poseAt(x: Float, y: Float): GlassPose? = lens.pose.takeIf { isUnderFinger }
}
