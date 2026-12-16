package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.glass.GlassSwitchOption
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

private const val OUTSET = 8f * TEST_DENSITY
private const val PLACES = 3
private const val PLACE_WIDTH = 110f * TEST_DENSITY
private const val BAR_HEIGHT = 64f * TEST_DENSITY
private const val LENS_INSET = 4f * TEST_DENSITY
private const val WIDTH = PLACES * PLACE_WIDTH + 2f * OUTSET
private const val HEIGHT = BAR_HEIGHT + 2f * OUTSET

class GlassSwitchSceneTest {
    @Test
    fun `lens stands in the middle of the place the position says when it is anywhere along the bar`() {
        val switch = Switch(isStill = false)
        val positions = listOf(0f, 0.4f, 1f, 1.5f, 2f)
        val middles = positions.map { OUTSET + (it + 0.5f) * PLACE_WIDTH }

        val stood = positions.map { at ->
            switch.at = at
            switch.scene.run(seconds = 1f)
            switch.lensX()
        }

        assertArrayEquals(middles.toFloatArray(), stood.toFloatArray(), 0.01f)
    }

    @Test
    fun `lens fills its place but for a margin when it is at rest`() {
        val switch = Switch(isStill = false)

        switch.at = 1f
        switch.scene.run(seconds = 1f)

        assertEquals(PLACE_WIDTH / 2f - LENS_INSET, switch.scene.lensHalfWidth, 0.01f)
        assertEquals(BAR_HEIGHT / 2f - LENS_INSET, switch.scene.lensHalfHeight, 0.01f)
    }

    @Test
    fun `only the place under the lens has its color when the lens has come to rest`() {
        val switch = Switch(isStill = false)

        switch.at = 2f
        switch.scene.run(seconds = 1f)

        assertEquals(listOf(0f, 0f, 1f), switch.scene.chosen.toList())
    }

    @Test
    fun `no place has a color when the lens is half way between two`() {
        val switch = Switch(isStill = false)

        switch.at = 0.5f
        switch.scene.run(seconds = 1f)

        assertEquals(listOf(0f, 0f, 0f), switch.scene.chosen.toList())
    }

    @Test
    fun `lens is drawn out along the bar while it moves`() {
        val switch = Switch(isStill = false)
        val rest = switch.scene.lensHalfWidth
        var longest = rest
        var thinnest = switch.scene.lensHalfHeight

        repeat(12) { frame ->
            switch.at = (frame + 1) / 6f
            switch.scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
            longest = maxOf(longest, switch.scene.lensHalfWidth)
            thinnest = minOf(thinnest, switch.scene.lensHalfHeight)
        }

        assertTrue(longest > rest * 1.04f && longest < rest * 1.11f)
        assertTrue(thinnest < BAR_HEIGHT / 2f - LENS_INSET)
    }

    @Test
    fun `lens is its own size again once it rests`() {
        val switch = Switch(isStill = false)
        val rest = switch.scene.lensHalfWidth

        repeat(12) { frame ->
            switch.at = (frame + 1) / 6f
            switch.scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
        }
        switch.scene.run(seconds = 2f)

        assertEquals(rest, switch.scene.lensHalfWidth, 0.01f)
    }

    @Test
    fun `switch follows the position when motion is off`() {
        val switch = Switch(isStill = true)

        switch.at = 2f
        switch.scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
        switch.scene.run(seconds = 2f)

        assertEquals(OUTSET + 2.5f * PLACE_WIDTH, switch.lensX(), 0.01f)
        assertEquals(listOf(0f, 0f, 1f), switch.scene.chosen.toList())
    }

    @Test
    fun `switch gets there at once and keeps its size when motion is off`() {
        val switch = Switch(isStill = true)
        val rest = switch.scene.lensHalfWidth

        switch.at = 2f
        switch.scene.advance(TEST_FRAME, tiltX = 0f, tiltY = 0f)
        val settled = switch.scene.digest()
        switch.scene.run(seconds = 2f)

        assertEquals(settled, switch.scene.digest())
        assertEquals(rest, switch.scene.lensHalfWidth, 0f)
    }

    @Test
    fun `first place is on the right when the switch is mirrored`() {
        val switch = Switch(isStill = false, isMirrored = true)

        switch.at = 0f
        switch.scene.run(seconds = 1f)

        assertEquals(OUTSET + 2.5f * PLACE_WIDTH, switch.lensX(), 0.01f)
    }

    @Test
    fun `switch asks for frames while its lens is on the way and for none once it rests`() {
        val switch = Switch(isStill = false)
        switch.scene.run(seconds = 1f)
        val atRest = switch.scene.isMoving

        switch.at = 2f
        val onTheWay = switch.scene.isMoving
        switch.scene.run(seconds = 1f)

        assertEquals(listOf(false, true, false), listOf(atRest, onTheWay, switch.scene.isMoving))
    }

    @Test
    fun `scene hands the shader the same numbers when it is run twice`() {
        assertEquals(play(assertEachFrame = false), play(assertEachFrame = false))
    }

    @Test
    fun `every frame can be drawn when the lens is dragged back and forth and the phone tilted`() {
        play(assertEachFrame = true)
    }

    private fun play(assertEachFrame: Boolean): Long {
        val switch = Switch(isStill = false)
        var digest = switch.scene.digest()

        repeat(900) { frame ->
            switch.at = 1f + sin(frame * 0.05f) * 1.2f
            switch.scene.advance(TEST_FRAME, tiltX = 0.3f, tiltY = -0.2f)
            digest = switch.scene.digest(digest)
            if (assertEachFrame) {
                switch.scene.assertDrawable()
                assertTrue("A place's color cannot be drawn", switch.scene.chosen.all { it in 0f..1f })
            }
        }
        return digest
    }
}

private class Switch(isStill: Boolean, isMirrored: Boolean = false) {
    var at = 0f

    val scene = GlassSwitchScene(isStill, isMirrored, PLACES, dp = TEST_DENSITY, OUTSET) { at }
        .apply { show(TEST_OPTIONS, icons = emptyList(), names = emptyList(), card = Color.DarkGray) }
        .onStage(WIDTH, HEIGHT)

    fun lensX(): Float = scene.layers[0].bodies[0].slots[0]
}

private val BLANK = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .build()

private val TEST_OPTIONS = listOf(
    GlassSwitchOption(BLANK, label = "Fastest", color = Color(0xFFF59E0B), colorOnLight = Color(0xFFCF5408)),
    GlassSwitchOption(BLANK, label = "Balanced", color = Color(0xFF7EEC6A), colorOnLight = Color(0xFF10AA49)),
    GlassSwitchOption(BLANK, label = "Most Private", color = Color(0xFF8640FF), colorOnLight = Color(0xFF461F8A))
)
