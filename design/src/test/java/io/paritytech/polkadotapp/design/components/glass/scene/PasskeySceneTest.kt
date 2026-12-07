package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import org.junit.Assert.assertEquals
import org.junit.Test

private const val STAGE = 550f
private const val BEADS = 12

class PasskeySceneTest {
    @Test
    fun `one figure and no beads when the moment is anything but beads`() {
        PasskeyMoment.entries.filter { it != PasskeyMoment.Beads }.forEach { moment ->
            val scene = sceneAt(moment)

            scene.run(seconds = 3f)

            assertEquals(moment.name, 1, scene.figureCount())
            assertEquals(moment.name, 0, scene.beadCount())
        }
    }

    @Test
    fun `key melts away into twelve beads when passkeys are not supported`() {
        val scene = sceneAt(PasskeyMoment.Key)

        scene.run(seconds = 1f)
        scene.show(PasskeyMoment.Beads)
        scene.run(seconds = 4f)

        assertEquals(0, scene.figureCount())
        assertEquals(BEADS, scene.beadCount())
    }

    @Test
    fun `beads are gathered back into the key when the moment moves on`() {
        val scene = sceneAt(PasskeyMoment.Beads)

        scene.run(seconds = 4f)
        scene.show(PasskeyMoment.Key)
        scene.run(seconds = 4f)

        assertEquals(1, scene.figureCount())
        assertEquals(0, scene.beadCount())
    }

    @Test
    fun `still picture shows the beads already out when motion is off`() {
        val scene = PasskeyScene(isStill = true).apply { show(PasskeyMoment.Beads) }.onStage(STAGE, STAGE)

        assertEquals(0, scene.figureCount())
        assertEquals(BEADS, scene.beadCount())
    }

    @Test
    fun `still picture shows a moment it comes to just as it shows one it starts on`() {
        PasskeyMoment.entries.forEach { moment ->
            val startedThere = PasskeyScene(isStill = true).apply { show(moment) }.onStage(STAGE, STAGE)
            val cameTo = PasskeyScene(isStill = true).apply { show(PasskeyMoment.Beads) }.onStage(STAGE, STAGE)

            cameTo.show(moment)
            cameTo.advance(seconds = 0f, tiltX = 0f, tiltY = 0f)

            assertEquals(moment.name, startedThere.digest(), cameTo.digest())
        }
    }

    @Test
    fun `scene hands the shader the same numbers when it is stepped through the moments twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the figure is pulled about in each moment`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = sceneAt(PasskeyMoment.Key)
        var digest = scene.digest()

        (PasskeyMoment.entries + PasskeyMoment.Key).forEach { moment ->
            scene.show(moment)
            scene.grab(STAGE * 0.5f, STAGE * 0.5f)
            repeat(240) { frame ->
                if (frame < 30) scene.pull(x = frame * 5f, y = frame * -3f, density = TEST_DENSITY)
                if (frame == 30) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
                scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
                digest = scene.digest(digest)
                if (assertEachFrame) scene.assertDrawable()
            }
        }
        return digest
    }

    private fun sceneAt(moment: PasskeyMoment) =
        PasskeyScene(isStill = false).apply { show(moment) }.onStage(STAGE, STAGE)

    private fun PasskeyScene.figureCount(): Int = layers[1].bodies.size

    private fun PasskeyScene.beadCount(): Int = layers[2].bodies.size
}
