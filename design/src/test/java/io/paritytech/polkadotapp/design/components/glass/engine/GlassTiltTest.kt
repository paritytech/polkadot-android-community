package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private const val FRAME = 1f / 60f
private const val DRIFT = 0.1f
private const val EPS = 1e-3f

class GlassTiltTest {
    @Test
    fun `picture is level however the phone was being held at first`() {
        val tilt = GlassTilt()

        repeat(30) { tilt.onGravity(gravityX = 4f, gravityY = 7f) }
        repeat(60) { tilt.advance(FRAME) }

        assertTrue(abs(tilt.x) <= DRIFT + EPS)
        assertTrue(abs(tilt.y) <= DRIFT + EPS)
    }

    @Test
    fun `tilt goes the way the phone is tipped`() {
        val tilt = GlassTilt()

        repeat(30) { tilt.onGravity(gravityX = 0f, gravityY = 0f) }
        tilt.onGravity(gravityX = 2f, gravityY = -2f)
        repeat(60) { tilt.advance(FRAME) }

        assertTrue(tilt.x > 0.5f)
        assertTrue(tilt.y < -0.5f)
    }

    @Test
    fun `tilt is full and no more when the phone is tipped right over`() {
        val tilt = GlassTilt()

        repeat(30) { tilt.onGravity(gravityX = 0f, gravityY = 0f) }
        tilt.onGravity(gravityX = 9.8f, gravityY = 0f)
        repeat(120) { tilt.advance(FRAME) }

        assertEquals(1f, tilt.x, DRIFT + EPS)
    }

    @Test
    fun `tilt eases toward the phone instead of jumping`() {
        val tilt = GlassTilt()

        repeat(30) { tilt.onGravity(gravityX = 0f, gravityY = 0f) }
        tilt.onGravity(gravityX = 2f, gravityY = 0f)
        tilt.advance(FRAME)
        val first = tilt.x
        repeat(60) { tilt.advance(FRAME) }

        assertTrue(first > 0f && first < tilt.x)
    }
}
