package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.UnverifiedMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_PARTS_MOST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan2

private const val STAGE = 600f
private const val HELD = 3
private const val FIGURE_NUMBERS = 28
private const val PHONE_UNITS = 300f
private const val THREE_QUARTERS = 1.5 * PI
private const val ALL_BUT_CLOSED = 1.95 * PI

class UnverifiedSceneTest {
    @Test
    fun `seal winds more than three quarters round and stops short of closing when a try plays through`() {
        val scene = sceneAt(UnverifiedMoment.Unsupported, isStill = false)
        var farthest = 0.0

        repeat(260) {
            scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
            farthest = maxOf(farthest, scene.leadRound())
        }

        assertTrue("Got $farthest round", farthest > THREE_QUARTERS)
        assertTrue("Got $farthest round", farthest < ALL_BUT_CLOSED)
    }

    @Test
    fun `only what the phone holds is left when the seal has let go`() {
        val scene = sceneAt(UnverifiedMoment.Unsupported, isStill = false)

        scene.run(seconds = 2f)
        val during = scene.layers.first().bodies.size
        scene.run(seconds = 4f)

        assertEquals(HELD + 2, during)
        assertEquals(HELD, scene.layers.first().bodies.size)
    }

    @Test
    fun `still picture shows the seal stopped short when motion is off`() {
        val scene = sceneAt(UnverifiedMoment.Unsupported, isStill = true)

        scene.run(seconds = 3f)

        assertTrue(scene.leadRound() > THREE_QUARTERS)
        assertTrue(scene.leadRound() < ALL_BUT_CLOSED)
    }

    @Test
    fun `seal closes and then breaks in two when the check has failed`() {
        val scene = sceneAt(UnverifiedMoment.Failed, isStill = false)

        scene.run(seconds = 3.6f)
        val closed = scene.pieces()
        scene.run(seconds = 0.5f)
        val broken = scene.pieces()
        scene.run(seconds = 1.6f)

        assertEquals(listOf(1, 2, 0), listOf(closed, broken, scene.pieces()))
    }

    @Test
    fun `still picture shows the seal already broken when the check has failed and motion is off`() {
        val scene = sceneAt(UnverifiedMoment.Failed, isStill = true)

        scene.run(seconds = 3f)

        assertEquals(2, scene.pieces())
    }

    @Test
    fun `try starts over when the moment changes`() {
        val scene = sceneAt(UnverifiedMoment.Unsupported, isStill = false)

        scene.run(seconds = 2f)
        scene.show(UnverifiedMoment.Failed)
        scene.run(seconds = 0.1f)

        assertEquals(0, scene.pieces())
    }

    @Test
    fun `scene hands the shader the same numbers when it is run twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the phone is pulled about and tilted`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = sceneAt(UnverifiedMoment.Unsupported, isStill = false)
        var digest = scene.digest()

        repeat(1200) { frame ->
            val since = frame % 300

            if (frame == 500) scene.show(UnverifiedMoment.Failed)
            if (since == 0) scene.grab(STAGE * 0.5f, STAGE * 0.5f)
            if (since in 1..30) scene.pull(x = since * 5f, y = since * -3f, density = TEST_DENSITY)
            if (since == 31) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
            scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
            digest = scene.digest(digest)
            if (assertEachFrame) scene.assertDrawable()
        }
        return digest
    }

    private fun sceneAt(moment: UnverifiedMoment, isStill: Boolean) =
        UnverifiedScene(isStill).apply { show(moment) }.onStage(STAGE, STAGE)

    // How many pieces of seal are out: the figure's parts after the phone that reach farther than the
    // phone does. A part that is tucked away is a single unit across. A part's reach is the first of its
    // sizes, which follow the figure's own numbers and every part's place.
    private fun UnverifiedScene.pieces(): Int {
        val numbers = layers.last().bodies.first().slots
        val sizes = FIGURE_NUMBERS + GLASS_PARTS_MOST * 4

        return (1..2).count { part -> numbers[sizes + part * 4] > PHONE_UNITS }
    }

    // How far round from straight up the seal's leading drop is, clockwise, in radians; nothing while the
    // seal is away. The seal's drops are drawn first, and a lens's first two numbers are where it is.
    private fun UnverifiedScene.leadRound(): Double {
        val drops = layers.first().bodies

        return if (drops.size > HELD) {
            val lead = drops.first().slots
            val round = atan2((lead[0] - STAGE / 2f).toDouble(), (STAGE / 2f - lead[1]).toDouble())

            if (round < 0) round + 2 * PI else round
        } else {
            0.0
        }
    }
}
