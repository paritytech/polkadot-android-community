package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STIFFNESS = 90.0
private const val FRAME = 1.0 / 60.0
private const val EPS = 1e-9

class GlassEaseTest {
    @Test
    fun `value rests on its target when enough time has passed`() {
        val eased = GlassEased(STIFFNESS, damping = 0.7).apply { target = 3.0 }

        repeat(600) { eased.advance(FRAME) }

        assertEquals(3.0, eased.value, 1e-6)
    }

    @Test
    fun `value is the same when the time passes in one step or in many`() {
        val stepped = GlassEased(STIFFNESS, damping = 0.4).apply { target = 1.0 }
        val leapt = GlassEased(STIFFNESS, damping = 0.4).apply { target = 1.0 }

        repeat(30) { stepped.advance(FRAME) }
        leapt.advance(30 * FRAME)

        assertEquals(leapt.value, stepped.value, EPS)
    }

    @Test
    fun `value passes its target when damping is under one`() {
        val eased = GlassEased(STIFFNESS, damping = 0.3).apply { target = 1.0 }
        var highest = 0.0

        repeat(120) {
            eased.advance(FRAME)
            highest = maxOf(highest, eased.value)
        }

        assertTrue(highest > 1.0)
    }

    @Test
    fun `value never passes its target when damping is over one`() {
        val eased = GlassEased(STIFFNESS, damping = 1.5).apply { target = 1.0 }
        var highest = 0.0

        repeat(600) {
            eased.advance(FRAME)
            highest = maxOf(highest, eased.value)
        }

        assertTrue(highest <= 1.0)
    }

    @Test
    fun `value is on its target at once when snapped`() {
        val eased = GlassEased(STIFFNESS, damping = 0.7).apply { target = 5.0 }

        eased.advance(FRAME)
        eased.snap(2.0)
        eased.advance(FRAME)

        assertEquals(2.0, eased.value, EPS)
    }

    @Test
    fun `value leaves its target and comes back when pushed`() {
        val eased = GlassEased(STIFFNESS, damping = 0.7)

        eased.push(by = 4.0)
        eased.advance(FRAME)
        val pushed = eased.value
        repeat(600) { eased.advance(FRAME) }

        assertTrue(pushed > 0.0)
        assertEquals(0.0, eased.value, 1e-6)
    }

    @Test
    fun `each number in a row follows its own target`() {
        val ease = GlassEase(size = 2, STIFFNESS, damping = 0.7)

        ease.targets[0] = -1.0
        ease.targets[1] = 4.0
        repeat(600) { ease.advance(FRAME) }

        assertEquals(-1.0, ease.values[0], 1e-6)
        assertEquals(4.0, ease.values[1], 1e-6)
    }
}
