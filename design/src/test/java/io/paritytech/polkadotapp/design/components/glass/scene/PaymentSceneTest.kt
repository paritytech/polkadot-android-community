package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.PaymentMoment
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_PARTS_MOST
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WIDTH = 960f
private const val HEIGHT = 600f

// Where a figure keeps the middles of its parts and their half sizes, and which parts the chambers are.
private const val PART_PLACES = 28
private const val PART_SIZES = PART_PLACES + GLASS_PARTS_MOST * 4
private const val YOURS = 0
private const val THEIRS = 1

// A send has the money across well inside four seconds, so these frames only run out if it never crosses.
private const val CROSSING_FRAMES_MOST = 240

class PaymentSceneTest {
    @Test
    fun `money starts on your side and ends on theirs when the payment is sent`() {
        val scene = sceneAt(PaymentMoment.Sent)

        scene.run(seconds = 0.3f)
        val atFirst = scene.moneyX()
        scene.run(seconds = 4f)

        assertTrue(atFirst < WIDTH / 2f && scene.moneyX() > WIDTH / 2f)
    }

    @Test
    fun `money is not narrowed when it is still on your side`() {
        val scene = sceneAt(PaymentMoment.Sent)

        scene.run(seconds = 0.3f)

        assertEquals(1f, scene.moneyNarrowing(), 0.05f)
    }

    @Test
    fun `money is drawn out long and narrow when it is in the waist`() {
        val scene = sceneAt(PaymentMoment.Sent)

        scene.run(seconds = 0.3f)
        repeat(CROSSING_FRAMES_MOST) {
            if (scene.moneyX() < WIDTH / 2f) scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
        }

        assertTrue("The money never reached the waist", scene.moneyX() >= WIDTH / 2f)
        assertTrue(scene.moneyLengthening() < 0.95f && scene.moneyNarrowing() > 1.05f)
    }

    @Test
    fun `their chamber grows and yours shrinks when the money has gone through`() {
        val scene = sceneAt(PaymentMoment.Sent)

        scene.run(seconds = 0.3f)
        val yoursAtFirst = scene.chamberRadius(YOURS)
        val theirsAtFirst = scene.chamberRadius(THEIRS)
        scene.run(seconds = 4f)

        assertEquals(yoursAtFirst, theirsAtFirst, 0.01f)
        assertTrue(scene.chamberRadius(THEIRS) > scene.chamberRadius(YOURS))
    }

    @Test
    fun `money comes back to your side when the payment fails`() {
        val scene = sceneAt(PaymentMoment.Failed)

        scene.run(seconds = 1.35f)
        val farthest = scene.moneyX()
        scene.run(seconds = 4f)

        assertTrue(scene.moneyX() < farthest)
        assertTrue(scene.moneyX() < WIDTH * 0.4f)
    }

    @Test
    fun `chambers draw apart when the payment fails`() {
        val sent = sceneAt(PaymentMoment.Sent)
        val failed = sceneAt(PaymentMoment.Failed)

        sent.run(seconds = 4f)
        failed.run(seconds = 4f)

        assertTrue(failed.chamberX(THEIRS) - failed.chamberX(YOURS) > sent.chamberX(THEIRS) - sent.chamberX(YOURS))
    }

    @Test
    fun `money stays where it landed when the payment is confirmed later`() {
        val scene = sceneAt(PaymentMoment.Confirming)

        scene.run(seconds = 4f)
        scene.show(PaymentMoment.Confirmed)
        scene.run(seconds = 0.5f)

        assertTrue(scene.moneyX() > WIDTH / 2f)
    }

    @Test
    fun `money is sent again when the picture is tapped after it has come to rest`() {
        val scene = sceneAt(PaymentMoment.Sent)

        scene.run(seconds = 4f)
        scene.grab(scene.moneyX(), scene.moneyY())
        scene.release(velocityX = 0f, velocityY = 0f, density = TEST_DENSITY)
        scene.run(seconds = 1f)
        val afterTap = scene.moneyX()
        scene.run(seconds = 3f)

        assertTrue(afterTap < WIDTH / 2f && scene.moneyX() > WIDTH / 2f)
    }

    @Test
    fun `still picture shows the money already there when motion is off`() {
        val sent = PaymentScene(isStill = true).apply { show(PaymentMoment.Sent) }.onStage(WIDTH, HEIGHT)

        assertTrue(sent.moneyX() > WIDTH / 2f)
        assertTrue(sent.chamberRadius(THEIRS) > sent.chamberRadius(YOURS))
    }

    @Test
    fun `still picture shows the money back and the chambers apart when the payment has failed and motion is off`() {
        val sent = PaymentScene(isStill = true).apply { show(PaymentMoment.Sent) }.onStage(WIDTH, HEIGHT)
        val failed = PaymentScene(isStill = true).apply { show(PaymentMoment.Failed) }.onStage(WIDTH, HEIGHT)

        assertTrue(failed.moneyX() < WIDTH / 2f)
        assertTrue(failed.chamberX(THEIRS) - failed.chamberX(YOURS) > sent.chamberX(THEIRS) - sent.chamberX(YOURS))
    }

    @Test
    fun `scene hands the shader the same numbers when it is stepped through the moments twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the vessel is pulled about in each moment`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val scene = sceneAt(PaymentMoment.Sent)
        var digest = scene.digest()

        (PaymentMoment.entries + PaymentMoment.Sent).forEach { moment ->
            scene.show(moment)
            scene.grab(WIDTH * 0.25f, HEIGHT * 0.5f)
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

    private fun sceneAt(moment: PaymentMoment) =
        PaymentScene(isStill = false).apply { show(moment) }.onStage(WIDTH, HEIGHT)

    // The money is the last of the drops; a lens's place leads its numbers.
    private fun PaymentScene.moneyX(): Float = layers[0].bodies.last().slots[0]

    private fun PaymentScene.moneyY(): Float = layers[0].bodies.last().slots[1]

    // A lens's warp undoes its stretch: under 1 along the way it is drawn out, over 1 where it is narrowed.
    private fun PaymentScene.moneyLengthening(): Float = layers[0].bodies.last().slots[4]

    private fun PaymentScene.moneyNarrowing(): Float = layers[0].bodies.last().slots[7]

    private fun PaymentScene.vessel(): GlassFigure = layers[1].bodies.first() as GlassFigure

    private fun PaymentScene.chamberX(part: Int): Float = vessel().slots[PART_PLACES + part * 4]

    private fun PaymentScene.chamberRadius(part: Int): Float = vessel().slots[PART_SIZES + part * 4]
}
