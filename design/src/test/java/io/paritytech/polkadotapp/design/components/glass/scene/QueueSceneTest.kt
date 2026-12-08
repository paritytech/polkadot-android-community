package io.paritytech.polkadotapp.design.components.glass.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WIDTH = 520f
private const val HEIGHT = 650f

class QueueSceneTest {
    @Test
    fun `lower pool is larger and the upper one smaller when more of the line has gone through`() {
        val early = sceneAt(progress = 0.2f)
        val late = sceneAt(progress = 0.8f)

        assertTrue(late.poolSize(index = 1) > early.poolSize(index = 1))
        assertTrue(late.poolSize(index = 0) < early.poolSize(index = 0))
    }

    @Test
    fun `only you and the lower pool are left when it is your turn`() {
        val scene = sceneAt(progress = 1f)

        scene.run(seconds = 5f)

        assertEquals(2, scene.layers.first().bodies.size)
    }

    @Test
    fun `pools pour to the new size when the line moves on`() {
        val scene = sceneAt(progress = 0.2f)
        val before = scene.poolSize(index = 1)

        scene.show(progress = 0.6f)
        scene.run(seconds = 0.1f)
        val during = scene.poolSize(index = 1)
        scene.run(seconds = 6f)
        val after = scene.poolSize(index = 1)

        assertTrue(during > before)
        assertTrue(after > during)
    }

    @Test
    fun `scene hands the shader the same numbers when it is run twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the hourglass is pulled about as the line moves`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = sceneAt(progress = 0f)
        var digest = scene.digest()

        listOf(0f, 0.01f, 0.5f, 0.97f, 1f, 0.3f).forEach { progress ->
            scene.show(progress)
            scene.grab(WIDTH * 0.5f, HEIGHT * 0.3f)
            repeat(300) { frame ->
                if (frame < 30) scene.pull(x = frame * 5f, y = frame * -3f, density = TEST_DENSITY)
                if (frame == 30) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
                scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
                digest = scene.digest(digest)
                if (assertEachFrame) scene.assertDrawable()
            }
        }
        return digest
    }

    private fun sceneAt(progress: Float) = QueueScene(isStill = false).apply { show(progress) }.onStage(WIDTH, HEIGHT)

    // The pools lead the drops: the upper one, then the lower. A lens's third number is its size on screen.
    private fun QueueScene.poolSize(index: Int): Float = layers.first().bodies[index].slots[2]
}
