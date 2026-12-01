package io.paritytech.polkadotapp.design.utils

import android.view.WindowManager
import org.junit.Test
import org.mockito.Mockito.times
import org.mockito.Mockito.verify

class CaptureProtectionTest {
    private val window = WindowWithTags().window

    @Test
    fun `adds the secure flag when the first protected screen is added`() {
        window.retainCaptureProtection()

        verifySecureFlagAdded(count = 1)
    }

    @Test
    fun `clears the secure flag when the last protected screen is removed`() {
        window.retainCaptureProtection()
        window.releaseCaptureProtection()

        verifySecureFlagCleared(count = 1)
    }

    @Test
    fun `adds and clears the secure flag when overlays are hidden on the same window`() {
        window.retainOverlayHiding()
        window.retainCaptureProtection()
        window.releaseCaptureProtection()
        window.releaseOverlayHiding()

        verifySecureFlagAdded(count = 1)
        verifySecureFlagCleared(count = 1)
        verifyOverlaysShown(count = 1)
    }

    private fun verifySecureFlagAdded(count: Int) {
        verify(window, times(count)).addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun verifySecureFlagCleared(count: Int) {
        verify(window, times(count)).clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun verifyOverlaysShown(count: Int) {
        verify(window, times(count)).setHideOverlayWindows(false)
    }
}
