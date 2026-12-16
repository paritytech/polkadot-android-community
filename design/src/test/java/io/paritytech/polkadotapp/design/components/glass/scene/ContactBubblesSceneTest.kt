package io.paritytech.polkadotapp.design.components.glass.scene

import org.junit.Assert.assertEquals
import org.junit.Test

private const val STAGE = 1080f
private const val FRAMES = 2700
private const val PULL_FRAMES = 40
private const val UNIT_RADIUS = 300f

class ContactBubblesSceneTest {
    @Test
    fun `scene hands the shader the same numbers when it is run through the same script twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the scene is pulled about and tilted`() {
        play(assertEachFrame = true)
    }

    @Test
    fun `still scene shows you with four people inside and five outside when motion is off`() {
        val (drops, beads, shell) = ContactBubblesScene(isStill = true).onStage(STAGE, STAGE).slots()

        assertEquals(listOf(5, 9, 1), listOf(drops.size, beads.size, shell.size))
    }

    @Test
    fun `tap is on a plus over someone not added yet and not in the middle of your bubble`() {
        val scene = ContactBubblesScene(isStill = true).onStage(STAGE, STAGE)
        val (_, beads, shell) = scene.slots()
        val highest = beads.minBy { it[1] }

        assertEquals(
            listOf(true, false),
            listOf(scene.isOnPlus(highest[0], highest[1]), scene.isOnPlus(shell[0][0], shell[0][1]))
        )
    }

    // The scene has no randomness, so the same steps and touches have to give the same frames.
    private fun play(assertEachFrame: Boolean): Long {
        val scene = ContactBubblesScene(isStill = false).onStage(STAGE, STAGE)
        var digest = scene.digest()

        for (frame in 1..FRAMES) {
            touch(scene, frame)
            scene.advance(TEST_FRAME, tiltX = tiltAt(frame), tiltY = -tiltAt(frame) / 2f)
            digest = scene.digest(digest)
            if (assertEachFrame) scene.assertDrawable()
        }
        return digest
    }

    // Four pulls, one on each kind of thing a finger can catch: you, someone inside, someone outside, and
    // your own drop. Where they are is read from the numbers the shader gets: x, y, then pixels per unit.
    private fun touch(scene: ContactBubblesScene, frame: Int) {
        val (_, beads, shell) = scene.slots()
        val you = shell.first()

        when (frame) {
            200 -> scene.grab(you[0] + you[2] * UNIT_RADIUS * 0.7f, you[1])
            700 -> beads.maxBy { it[1] }.let { scene.grab(it[0], it[1]) }
            1000 -> beads.minBy { it[1] }.let { scene.grab(it[0], it[1]) }
            1300 -> scene.grab(you[0], you[1])
        }
        for (start in intArrayOf(200, 700, 1000, 1300)) {
            val since = frame - start

            if (since in 1..PULL_FRAMES) scene.pull(x = since * 6f, y = since * -4f, density = TEST_DENSITY)
            if (since == PULL_FRAMES + 1) scene.release(velocityX = 900f, velocityY = -400f, density = TEST_DENSITY)
        }
    }

    private fun tiltAt(frame: Int): Float = if (frame in 1500..1800) 0.6f else 0f
}
