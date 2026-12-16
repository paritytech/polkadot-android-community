package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

private const val STRETCH_PER_UNIT = 0.00025
private const val LIGHT = -2.2f
private const val EPS = 1e-3f

private val LOOK = glassLook(isDark = true, isSmall = false, GLASS_REFRACTION, GLASS_DISPERSION, shadow = 1f, highlights = 1f)
private val FILL = floatArrayOf(0f, 0f, 0f)

class GlassFigureTest {
    @Test
    fun `figure has a number for everything its kind declares`() {
        val declared = GlassKind.Figure.fields.maxOf { it.offset + it.size }

        assertEquals(declared, figureOf(parts = 1).slots.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `figure is refused when it has more parts than the shader takes`() {
        figureOf(parts = GLASS_PARTS_MOST + 1)
    }

    @Test
    fun `figure hands on how many parts it has`() {
        val figure = figureOf(parts = 2)

        figure.put(index = 1, box(x = 40f, y = -25f))
        figure.settle()

        assertEquals(2f, figure.slots[at("uFigure")], EPS)
    }

    @Test
    fun `part is where it was put at once when placed without easing`() {
        val figure = figureOf(parts = 2)

        figure.put(index = 1, box(x = 40f, y = -25f))
        figure.settle()

        assertEquals(40f, figure.slots[at("uPartA", part = 1)], EPS)
        assertEquals(-25f, figure.slots[at("uPartA", part = 1) + 1], EPS)
    }

    @Test
    fun `part is the size it was given at once when placed without easing`() {
        val figure = figureOf(parts = 2)

        figure.put(index = 1, box(x = 40f, y = -25f))
        figure.settle()

        assertEquals(30f, figure.slots[at("uPartB", part = 1)], EPS)
        assertEquals(10f, figure.slots[at("uPartB", part = 1) + 1], EPS)
    }

    @Test
    fun `part flows to what it was aimed at instead of jumping there`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, box(x = 0f, y = 0f))
        figure.aim(index = 0, box(x = 100f, y = 0f))
        figure.advance(seconds = 0.05)
        figure.settle()
        val onTheWay = figure.slots[at("uPartA")]
        figure.advance(seconds = 10.0)
        figure.settle()

        assertTrue(onTheWay > 0f && onTheWay < 100f)
        assertEquals(100f, figure.slots[at("uPartA")], EPS)
    }

    @Test
    fun `figure hands on how hard its look says its edge is`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, box(x = 0f, y = 0f))
        figure.settle(now = 0.0, isStill = false, LIGHT, LOOK.copy(hardness = 0.7f), FILL)

        assertEquals(0.7f, figure.slots[at("uTone") + 2], EPS)
    }

    @Test
    fun `parts swing about the middle when the figure is turned`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, box(x = 40f, y = 0f))
        figure.turn = (PI / 2).toFloat()
        figure.settle()

        assertEquals(0f, figure.slots[at("uPartA")], EPS)
        assertEquals(40f, figure.slots[at("uPartA") + 1], EPS)
    }

    @Test
    fun `parts turn with the figure when the figure is turned`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, box(x = 40f, y = 0f))
        figure.turn = (PI / 2).toFloat()
        figure.settle()

        assertEquals(0f, figure.slots[at("uPartA") + 2], EPS)
        assertEquals(1f, figure.slots[at("uPartA") + 3], EPS)
    }

    @Test
    fun `hollow part keeps a wall as thick as it was asked for`() {
        val figure = figureOf(parts = 1)
        val ring = GlassPart(
            x = 0f,
            y = 0f,
            turn = 0f,
            halfWidth = 50f,
            halfHeight = 50f,
            corner = 50f,
            hollow = 1f - 12f / 100f,
            cutTurn = 0f,
            cutAt = 100f,
            reach = 0f
        )

        figure.put(index = 0, ring)
        figure.settle()

        assertEquals(50f, figure.slots[at("uPartB") + 2], EPS)
        assertEquals(12f, figure.slots[at("uPartB") + 3], EPS)
    }

    @Test
    fun `arc is handed on as an arc when it sweeps half a turn each way`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, glassArc(x = 0f, y = 0f, radius = 50f, wall = 12f, sweep = PI.toFloat(), turn = 0f, reach = 0f))
        figure.settle()

        assertEquals(GLASS_PART_ARC, figure.slots[at("uPartB") + 2], EPS)
    }

    @Test
    fun `arc is closed exactly when it sweeps half a turn each way`() {
        val figure = figureOf(parts = 1)

        figure.put(index = 0, glassArc(x = 0f, y = 0f, radius = 50f, wall = 12f, sweep = PI.toFloat(), turn = 0f, reach = 0f))
        figure.settle()

        assertEquals(0f, figure.slots[at("uPartC")], 0f)
        assertEquals(-1f, figure.slots[at("uPartC") + 1], 0f)
    }

    @Test
    fun `bound takes in the farthest part and the swell`() {
        val figure = figureOf(parts = 2)

        figure.put(index = 0, box(x = 0f, y = 0f))
        figure.put(index = 1, box(x = 200f, y = 0f))
        figure.swell = 5f
        figure.settle()

        assertTrue(figure.slots[at("uFigure") + 1] >= 200f + 30f + 5f)
        assertEquals(5f, figure.slots[at("uFigure") + 2], EPS)
    }

    @Test
    fun `point is on the figure when it is on one of its parts`() {
        val figure = figureOf(parts = 2).apply {
            pose.centerX = 300f
            pose.centerY = 200f
            pose.unit = 2f
        }

        figure.put(index = 0, box(x = 0f, y = 0f))
        figure.put(index = 1, glassArc(x = 0f, y = 100f, radius = 40f, wall = 10f, sweep = 1f, turn = 0f, reach = 0f))
        figure.settle()

        assertEquals(
            listOf(true, false, true, true, false),
            listOf(
                figure.contains(x = 300f + 2f * 29f, y = 200f, slack = 0f),
                figure.contains(x = 300f + 2f * 35f, y = 200f, slack = 0f),
                figure.contains(x = 300f + 2f * 35f, y = 200f, slack = 6f),
                figure.contains(x = 300f, y = 200f + 2f * 60f, slack = 0f),
                figure.contains(x = 300f, y = 200f + 2f * 100f, slack = 0f)
            )
        )
    }

    private fun figureOf(parts: Int) = GlassFigure(parts, STRETCH_PER_UNIT)

    private fun box(x: Float, y: Float) = glassBox(x, y, halfWidth = 30f, halfHeight = 10f, corner = 4f, turn = 0f, reach = 0f)

    private fun GlassFigure.settle() = settle(now = 0.0, isStill = false, LIGHT, LOOK, FILL)

    private fun at(uniform: String, part: Int = 0): Int = GlassKind.Figure.fields.first { it.uniform == uniform }.offset + part * 4
}
