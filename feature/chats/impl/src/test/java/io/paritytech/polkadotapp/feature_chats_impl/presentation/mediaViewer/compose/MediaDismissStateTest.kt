package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDismissStateTest {
    // Dismiss threshold is half the fade distance: 100px.
    private val state = MediaDismissState(fadeDistancePx = 200f, aspectRatio = 1f, fitToMedia = false)
    private val minFlingVelocityPx = 300f

    @Test
    fun `slow release past the threshold dismisses`() = runTest {
        state.drag.snapTo(Offset(0f, 120f))

        assertTrue(state.shouldDismiss(Velocity.Zero, minFlingVelocityPx))
    }

    @Test
    fun `slow release before the threshold snaps back`() = runTest {
        state.drag.snapTo(Offset(0f, 50f))

        assertFalse(state.shouldDismiss(Velocity.Zero, minFlingVelocityPx))
    }

    @Test
    fun `short flick dismisses through its projected momentum`() = runTest {
        state.drag.snapTo(Offset(0f, 30f))

        assertTrue(state.shouldDismiss(Velocity(0f, 1500f), minFlingVelocityPx))
    }

    @Test
    fun `throwing the media back towards the centre snaps back even when far out`() = runTest {
        state.drag.snapTo(Offset(0f, 150f))

        assertFalse(state.shouldDismiss(Velocity(0f, -1500f), minFlingVelocityPx))
    }

    @Test
    fun `drifting back slower than a fling still dismisses when far out`() = runTest {
        state.drag.snapTo(Offset(0f, 150f))

        assertTrue(state.shouldDismiss(Velocity(0f, -100f), minFlingVelocityPx))
    }

    @Test
    fun `wide media is fitted to the viewport width and centred vertically`() {
        val fitted = fitAspectRatio(aspectRatio = 2f, viewport = Size(100f, 200f))

        assertEquals(Rect(left = 0f, top = 75f, right = 100f, bottom = 125f), fitted)
    }

    @Test
    fun `unknown aspect ratio fills the viewport`() {
        assertEquals(Rect(Offset.Zero, Size(100f, 200f)), fitAspectRatio(aspectRatio = null, viewport = Size(100f, 200f)))
    }
}
