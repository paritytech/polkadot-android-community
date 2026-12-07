package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.DeviceLinkMoment
import org.junit.Assert.assertEquals
import org.junit.Test

private const val WIDTH = 990f
private const val HEIGHT = 660f
private const val HELD = 5
private const val STORY_SECONDS = 12.5f

class DeviceLinkSceneTest {
    @Test
    fun `phone holds you and four people when nothing is linked yet`() {
        val scene = sceneAt(DeviceLinkMoment.Inviting)

        scene.run(seconds = 1f)

        assertEquals(HELD, scene.dropCount())
    }

    @Test
    fun `everything is copied across and then let go when the story goes once round`() {
        val scene = sceneAt(DeviceLinkMoment.Inviting)

        scene.run(seconds = 9.5f)
        val linked = scene.dropCount()
        scene.run(seconds = STORY_SECONDS - 9.5f + 1f)

        assertEquals(listOf(HELD * 2, HELD), listOf(linked, scene.dropCount()))
    }

    @Test
    fun `only your copy goes across when the device is being registered`() {
        val scene = sceneAt(DeviceLinkMoment.Verifying)

        scene.run(seconds = 2f)
        val verifying = scene.dropCount()
        scene.show(DeviceLinkMoment.Registering)
        scene.run(seconds = 4f)

        assertEquals(listOf(HELD, HELD + 1), listOf(verifying, scene.dropCount()))
    }

    @Test
    fun `copies are gone when the device has been removed`() {
        val scene = sceneAt(DeviceLinkMoment.Parting)

        scene.run(seconds = 1f)
        val linked = scene.dropCount()
        scene.show(DeviceLinkMoment.Removing)
        scene.run(seconds = 3f)

        assertEquals(listOf(HELD * 2, HELD), listOf(linked, scene.dropCount()))
    }

    @Test
    fun `still picture shows the devices linked when motion is off`() {
        val scene = stillAt(DeviceLinkMoment.Inviting)

        scene.run(seconds = 2f)

        assertEquals(HELD * 2, scene.dropCount())
    }

    @Test
    fun `still picture shows a moment it comes to just as it shows one it starts on`() {
        DeviceLinkMoment.entries.forEach { moment ->
            val startedThere = stillAt(moment)
            val cameTo = stillAt(DeviceLinkMoment.Inviting)

            cameTo.show(moment)
            cameTo.advance(seconds = 0f, tiltX = 0f, tiltY = 0f)

            assertEquals(moment.name, startedThere.digest(), cameTo.digest())
        }
    }

    @Test
    fun `still picture shows nobody on the other device until it is being let in`() {
        val copies = listOf(DeviceLinkMoment.Asking, DeviceLinkMoment.Verifying, DeviceLinkMoment.Registering)
            .map { moment -> stillAt(moment).dropCount() - HELD }

        assertEquals(listOf(0, 0, 1), copies)
    }

    @Test
    fun `every frame can be drawn when the story is pulled about and stepped through`() {
        val scene = sceneAt(DeviceLinkMoment.Asking)

        DeviceLinkMoment.entries.forEach { moment ->
            scene.show(moment)
            scene.grab(WIDTH * 0.7f, HEIGHT * 0.45f)
            repeat(240) { frame ->
                if (frame < 30) scene.pull(x = frame * 5f, y = frame * -3f, density = TEST_DENSITY)
                if (frame == 30) scene.release(velocityX = 700f, velocityY = -300f, density = TEST_DENSITY)
                scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
                scene.assertDrawable()
            }
        }
    }

    private fun sceneAt(moment: DeviceLinkMoment) =
        DeviceLinkScene(isStill = false).apply { show(moment) }.onStage(WIDTH, HEIGHT)

    private fun stillAt(moment: DeviceLinkMoment) =
        DeviceLinkScene(isStill = true).apply { show(moment) }.onStage(WIDTH, HEIGHT)

    // Innermost layer: what the phone holds, and any copies of it.
    private fun DeviceLinkScene.dropCount(): Int = layers.first().bodies.size
}
