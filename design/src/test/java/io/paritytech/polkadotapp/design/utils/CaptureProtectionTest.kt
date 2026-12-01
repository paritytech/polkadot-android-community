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
    fun `keeps the secure flag when another protected screen is still shown`() {
        window.retainCaptureProtection()
        window.retainCaptureProtection()
        window.releaseCaptureProtection()

        verifySecureFlagCleared(count = 0)
    }

    @Test
    fun `adds and clears the secure flag when overlays are hidden on the same window`() {
        releaseCaptureProtectionInsideOverlayHiding()

        verifySecureFlagAdded(count = 1)
        verifySecureFlagCleared(count = 1)
    }

    @Test
    fun `shows overlays again when a protected screen on the same window was removed first`() {
        releaseCaptureProtectionInsideOverlayHiding()

        verifyOverlaysShown(count = 1)
    }

    @Test
    fun `adds and clears the secure flag when a sensitive screen hides from capture`() {
        window.retainSensitiveProtections(hideFromCapture = true)
        window.releaseSensitiveProtections(hideFromCapture = true)

        verifySecureFlagAdded(count = 1)
        verifySecureFlagCleared(count = 1)
    }

    @Test
    fun `leaves the secure flag alone when a sensitive screen does not hide from capture`() {
        window.retainSensitiveProtections(hideFromCapture = false)
        window.releaseSensitiveProtections(hideFromCapture = false)

        verifySecureFlagAdded(count = 0)
        verifySecureFlagCleared(count = 0)
    }

    private fun releaseCaptureProtectionInsideOverlayHiding() {
        window.retainOverlayHiding()
        window.retainCaptureProtection()
        window.releaseCaptureProtection()
        window.releaseOverlayHiding()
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
