package io.paritytech.polkadotapp.design.components.glass.scene

import org.junit.Assert.assertEquals
import org.junit.Test

private const val WIDTH = 650f
private const val HEIGHT = 500f

class OfflineSceneTest {
    @Test
    fun `arcs come out nearest first and go farthest first when a try plays through`() {
        val scene = OfflineScene(isStill = false).onStage(WIDTH, HEIGHT)

        val shown = listOf(0.3f, 0.9f, 1.3f, 1.4f, 0.9f).map { seconds ->
            scene.run(seconds)
            scene.arcsOut()
        }

        assertEquals(listOf(0, 1, 2, 1, 0), shown)
    }

    @Test
    fun `arcs reach out again when a try has come to nothing`() {
        val scene = OfflineScene(isStill = false).onStage(WIDTH, HEIGHT)

        scene.run(seconds = 5.4f)
        val between = scene.arcsOut()
        scene.run(seconds = 2.6f)

        assertEquals(0, between)
        assertEquals(2, scene.arcsOut())
    }

    @Test
    fun `still picture shows the nearest arc alone when motion is off`() {
        val scene = OfflineScene(isStill = true).onStage(WIDTH, HEIGHT)

        scene.run(seconds = 3f)

        assertEquals(1, scene.arcsOut())
    }

    @Test
    fun `scene hands the shader the same numbers when it is run twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the mark is pulled about and tilted`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = OfflineScene(isStill = false).onStage(WIDTH, HEIGHT)
        var digest = scene.digest()

        repeat(900) { frame ->
            val since = frame % 300

            if (since == 0) scene.grab(WIDTH * 0.5f, HEIGHT * 0.7f)
            if (since in 1..30) scene.pull(x = since * 5f, y = since * -3f, density = TEST_DENSITY)
            if (since == 31) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
            scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
            digest = scene.digest(digest)
            if (assertEachFrame) scene.assertDrawable()
        }
        return digest
    }

    // Each arc that is out has a drop of color riding in it, drawn with your own drop.
    private fun OfflineScene.arcsOut(): Int = layers.first().bodies.size - 1
}
