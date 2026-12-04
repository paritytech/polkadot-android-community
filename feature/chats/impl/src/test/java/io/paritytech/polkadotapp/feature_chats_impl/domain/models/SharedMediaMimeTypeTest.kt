package io.paritytech.polkadotapp.feature_chats_impl.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedMediaMimeTypeTest {
    @Test
    fun `provider type wins over the declared type`() {
        assertEquals("video/mp4", resolve(providerType = "video/mp4", declaredType = "image/jpeg"))
    }

    @Test
    fun `generic binary provider type falls back to a concrete declared type`() {
        assertEquals("image/png", resolve(providerType = "application/octet-stream", declaredType = "image/png"))
    }

    @Test
    fun `wildcard declared type falls back to the extension`() {
        assertEquals("image/heic", resolve(providerType = null, declaredType = "image/*", extensionType = "image/heic"))
    }

    @Test
    fun `mixed batch wildcard alone resolves to nothing`() {
        assertNull(resolve(providerType = null, declaredType = "*/*"))
    }

    @Test
    fun `non media provider type is rejected even when the sender declared an image`() {
        assertNull(resolve(providerType = "application/pdf", declaredType = "image/jpeg"))
    }

    @Test
    fun `audio is not shareable`() {
        assertNull(resolve(providerType = "audio/mpeg", declaredType = null))
    }

    private fun resolve(providerType: String?, declaredType: String?, extensionType: String? = null): String? {
        return resolveShareableMimeType(providerType, declaredType, extensionType)
    }
}
