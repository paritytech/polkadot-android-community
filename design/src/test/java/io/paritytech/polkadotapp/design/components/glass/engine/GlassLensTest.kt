package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val UNIT_RADIUS = 300f
private const val RADIUS = 60f
private const val LIGHT = -2.2f
private const val EPS = 1e-3f

private val LOOK = glassLook(isDark = true, isSmall = false, GLASS_REFRACTION, GLASS_DISPERSION, shadow = 1f, highlights = 1f)
private val FILL = floatArrayOf(0.2f, 0.4f, 0.6f)

class GlassLensTest {
    @Test
    fun `lens has a number for everything its kind declares`() {
        val declared = GlassKind.Orbs.fields.maxOf { it.offset + it.size }

        assertEquals(declared, lensAt(x = 0f, y = 0f).slots.size)
    }

    @Test
    fun `lens is placed on its center when settled`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 0.0, isStill = true)

        assertEquals(120f, lens.slots[at("uPlace")], EPS)
        assertEquals(80f, lens.slots[at("uPlace") + 1], EPS)
    }

    @Test
    fun `lens is sized by its radius and lit from the angle it was given when settled`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 0.0, isStill = true)

        assertEquals(RADIUS / UNIT_RADIUS, lens.slots[at("uPlace") + 2], EPS)
        assertEquals(LIGHT, lens.slots[at("uPlace") + 3], EPS)
    }

    @Test
    fun `lens is at its full size when the picture is held still`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 4.2, isStill = true)

        assertEquals(UNIT_RADIUS, lens.slots[at("uBody")], EPS)
    }

    @Test
    fun `lens is a plain circle when the picture is held still`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 4.2, isStill = true)

        listOf("uLobeA", "uLobeB", "uLobeC", "uLobeD").forEach { lobe ->
            assertEquals(0f, lens.slots[at(lobe)], EPS)
            assertEquals(0f, lens.slots[at(lobe) + 1], EPS)
        }
    }

    @Test
    fun `lens draws in and its outline drifts when left alone for a while`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 2.0, isStill = false)

        assertTrue(lens.slots[at("uBody")] < UNIT_RADIUS)
        assertTrue(lens.slots[at("uLobeA")] > 0f)
    }

    @Test
    fun `lenses set off from each other are not at the same point of their breath`() {
        val first = lensAt(x = 0f, y = 0f)
        val second = GlassLens(phase = 1.3, sway = 1.0).apply { radius = RADIUS }

        first.settle(now = 2.0, isStill = false)
        second.settle(now = 2.0, isStill = false)

        assertNotEquals(first.slots[at("uBody")], second.slots[at("uBody")], EPS)
    }

    @Test
    fun `lens carries the bend and the halo of the look it was settled with`() {
        val lens = lensAt(x = 0f, y = 0f)

        lens.settle(now = 0.0, isStill = true)

        assertEquals(LOOK.bend, lens.slots[at("uOptics")], EPS)
        assertEquals(LOOK.haloWidth, lens.slots[at("uHalo") + 1], EPS)
    }

    @Test
    fun `lens carries the fill and the face shade it was settled with`() {
        val lens = lensAt(x = 0f, y = 0f)

        lens.settle(now = 0.0, isStill = true)

        assertEquals(FILL[2], lens.slots[at("uFace") + 2], EPS)
        assertEquals(LOOK.faceShade, lens.slots[at("uTone") + 1], EPS)
    }

    @Test
    fun `lens takes in another circle only while there is reach`() {
        val lens = lensAt(x = 0f, y = 0f)

        lens.reachFor(x = 400f, y = 0f, radius = 90f, reach = 50f)
        val joined = lens.slots[at("uGuest") + 2]
        lens.reachFor(x = 400f, y = 0f, radius = 90f, reach = 0f)

        assertEquals(90f, joined, EPS)
        assertEquals(0f, lens.slots[at("uGuest") + 2], EPS)
    }

    @Test
    fun `point is on the lens when it is within the radius`() {
        val lens = lensAt(x = 120f, y = 80f)

        lens.settle(now = 0.0, isStill = true)

        assertEquals(
            listOf(true, false, true),
            listOf(
                lens.contains(x = 120f + RADIUS - 1f, y = 80f, scale = 1f),
                lens.contains(x = 120f + RADIUS + 1f, y = 80f, scale = 1f),
                lens.contains(x = 120f + RADIUS + 1f, y = 80f, scale = 1.5f)
            )
        )
    }

    private fun lensAt(x: Float, y: Float) = GlassLens(phase = 0.0, sway = 1.0).apply {
        radius = RADIUS
        pose.centerX = x
        pose.centerY = y
    }

    private fun GlassLens.settle(now: Double, isStill: Boolean) = settle(now, isStill, LIGHT, LOOK, FILL)

    private fun at(uniform: String): Int = GlassKind.Orbs.fields.first { it.uniform == uniform }.offset
}
