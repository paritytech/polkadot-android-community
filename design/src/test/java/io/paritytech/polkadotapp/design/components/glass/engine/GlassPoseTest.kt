package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STRETCH_PER_UNIT = 0.0008
private const val DENSITY = 2.75f
private const val EPS = 1e-3f

class GlassPoseTest {
    @Test
    fun `glass is drawn on its center when nothing has moved it`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.settle(now = 0.0, isStill = false)

        assertEquals(100f, pose.shownX, EPS)
        assertEquals(60f, pose.shownY, EPS)
    }

    @Test
    fun `glass goes after the finger when pulled`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.grab(now = 0.0)
        pose.pull(x = 80f, y = 0f, DENSITY)
        pose.settle(now = 0.0, isStill = false)

        assertTrue(pose.shownX > 100f)
        assertEquals(60f, pose.shownY, EPS)
    }

    @Test
    fun `glass lengthens along the pull and narrows across it when pulled`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.grab(now = 0.0)
        pose.pull(x = 80f, y = 0f, DENSITY)
        pose.settle(now = 0.0, isStill = false)

        assertTrue(pose.screenX(1f, 0f) - pose.shownX > pose.unit)
        assertTrue(pose.screenY(0f, 1f) - pose.shownY < pose.unit)
    }

    @Test
    fun `glass is back on its center when it has been let go for a while`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.grab(now = 0.0)
        pose.pull(x = 80f, y = -40f, DENSITY)
        pose.release(now = 0.0, velocityX = 900f, velocityY = 0f, DENSITY)
        pose.settle(now = 10.0, isStill = false)

        assertEquals(100f, pose.shownX, EPS)
        assertEquals(60f, pose.shownY, EPS)
    }

    @Test
    fun `glass is no longer stretched when it has been let go for a while`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.grab(now = 0.0)
        pose.pull(x = 80f, y = -40f, DENSITY)
        pose.release(now = 0.0, velocityX = 900f, velocityY = 0f, DENSITY)
        pose.settle(now = 10.0, isStill = false)

        assertEquals(pose.unit, pose.screenX(1f, 0f) - pose.shownX, EPS)
    }

    @Test
    fun `glass stays put when kicked while the picture is held still`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.kick(now = 0.0, alongX = 1.0, alongY = 0.0, shove = 500.0, stretch = 0.3)
        pose.settle(now = 0.1, isStill = true)

        assertEquals(100f, pose.shownX, EPS)
    }

    @Test
    fun `glass moves along the kick and comes back`() {
        val pose = poseAt(x = 100f, y = 60f)

        pose.kick(now = 0.0, alongX = 1.0, alongY = 0.0, shove = 500.0, stretch = 0.0)
        pose.settle(now = 0.1, isStill = false)
        val kicked = pose.shownX
        pose.settle(now = 10.0, isStill = false)

        assertTrue(kicked > 100f)
        assertEquals(100f, pose.shownX, EPS)
    }

    @Test
    fun `glass is twice as long one way and half as wide the other when squashed so`() {
        val pose = poseAt(x = 0f, y = 0f)

        pose.squash(alongX = 1f, alongY = 0f, along = 2f, across = 0.5f)
        pose.settle(now = 0.0, isStill = false)

        assertEquals(2f * pose.unit, pose.screenX(1f, 0f), EPS)
        assertEquals(0.5f * pose.unit, pose.screenY(0f, 1f), EPS)
    }

    @Test
    fun `screen place maps back to the same units when the glass is stretched`() {
        val pose = poseAt(x = 40f, y = 90f)

        pose.squash(alongX = 0.6f, alongY = 0.8f, along = 1.4f, across = 0.8f)
        pose.settle(now = 0.0, isStill = false)
        val x = pose.screenX(12f, -7f)
        val y = pose.screenY(12f, -7f)

        assertEquals(12f, pose.unitsX(x, y), EPS)
        assertEquals(-7f, pose.unitsY(x, y), EPS)
    }

    @Test
    fun `glass riding another is carried along when that one is pulled`() {
        val host = poseAt(x = 100f, y = 100f)
        val rider = poseAt(x = 130f, y = 100f).apply { parent = host }

        host.grab(now = 0.0)
        host.pull(x = 60f, y = 0f, DENSITY)
        host.settle(now = 0.0, isStill = false)
        rider.settle(now = 0.0, isStill = false)

        assertTrue(rider.shownX - host.shownX > 30f)
    }

    private fun poseAt(x: Float, y: Float) = GlassPose(STRETCH_PER_UNIT).apply {
        centerX = x
        centerY = y
        unit = 0.5f
    }
}
