package io.paritytech.polkadotapp.design.utils

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

private const val WIDE = 2f

class FitAspectRatioTest {
    @Test
    fun `width decides the size when the room is taller than the ratio`() {
        val size = largestOfRatio(WIDE, Constraints(maxWidth = 400, maxHeight = 900))

        assertEquals(IntSize(400, 200), size)
    }

    @Test
    fun `height decides the size when the room is wider than the ratio`() {
        val size = largestOfRatio(WIDE, Constraints(maxWidth = 400, maxHeight = 90))

        assertEquals(IntSize(180, 90), size)
    }

    @Test
    fun `size is nothing when there is no height to be had`() {
        val size = largestOfRatio(WIDE, Constraints(maxWidth = 400, maxHeight = 0))

        assertEquals(IntSize.Zero, size)
    }

    @Test
    fun `size follows the side that has an end when the other has none`() {
        val size = largestOfRatio(WIDE, Constraints(maxWidth = 400))

        assertEquals(IntSize(400, 200), size)
    }

    @Test
    fun `size is nothing when neither side has an end`() {
        val size = largestOfRatio(WIDE, Constraints())

        assertEquals(IntSize.Zero, size)
    }
}
