package io.paritytech.polkadotapp.design.components.glass.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

private const val WIDTH = 1000f
private const val HEIGHT = 770f
private const val INSIDE = 3
private const val VISIT_SECONDS = 8f
private const val UNIT_RADIUS = 300f

class BlockedSceneTest {
    @Test
    fun `visitor never gets inside your bubble when it calls again and again`() {
        val scene = BlockedScene(isStill = false).onStage(WIDTH, HEIGHT)
        val (_, _, shell) = scene.slots()
        val yours = shell.first()
        val edge = yours[2] * UNIT_RADIUS
        var nearest = Float.MAX_VALUE

        repeat((VISIT_SECONDS * 3 / TEST_FRAME).toInt()) {
            scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
            scene.visitor()?.let { bead -> nearest = minOf(nearest, hypot(bead[0] - yours[0], bead[1] - yours[1])) }
        }

        assertTrue(nearest > edge)
    }

    @Test
    fun `visitor comes and is gone again when one visit has passed`() {
        val scene = BlockedScene(isStill = false).onStage(WIDTH, HEIGHT)

        scene.run(seconds = 2f)
        val during = scene.beadCount()
        scene.run(seconds = 4.6f)

        assertEquals(listOf(INSIDE + 1, INSIDE), listOf(during, scene.beadCount()))
    }

    @Test
    fun `still picture shows the visitor held at your edge when motion is off`() {
        val scene = BlockedScene(isStill = true).onStage(WIDTH, HEIGHT)

        assertEquals(INSIDE + 1, scene.beadCount())
    }

    @Test
    fun `scene hands the shader the same numbers when it is run twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when your bubble is pulled about during a visit`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = BlockedScene(isStill = false).onStage(WIDTH, HEIGHT)
        var digest = scene.digest()

        repeat(3) {
            scene.grab(WIDTH * 0.5f, HEIGHT * 0.5f)
            repeat(480) { frame ->
                if (frame < 30) scene.pull(x = frame * 5f, y = frame * -3f, density = TEST_DENSITY)
                if (frame == 30) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
                scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
                digest = scene.digest(digest)
                if (assertEachFrame) scene.assertDrawable()
            }
        }
        return digest
    }

    private fun BlockedScene.beadCount(): Int = layers[1].bodies.size

    // The visitor's bead is drawn after the people inside. A lens's place leads its numbers.
    private fun BlockedScene.visitor(): FloatArray? = layers[1].bodies.getOrNull(INSIDE)?.slots
}
