package io.paritytech.polkadotapp.feature_chats_impl.share

import android.net.Uri
import io.paritytech.polkadotapp.test_shared.whenever
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

private const val OWN_AUTHORITY = "io.paritytech.polkadotapp.provider"
private val OWN_AUTHORITIES = setOf(OWN_AUTHORITY)

class ThirdPartyContentTest {
    @Test
    fun `content from another app is read`() {
        assertTrue(uri(scheme = "content", authority = "com.android.providers.media.documents").isThirdPartyContent(OWN_AUTHORITIES))
    }

    @Test
    fun `content from our own provider is rejected`() {
        assertFalse(uri(scheme = "content", authority = OWN_AUTHORITY).isThirdPartyContent(OWN_AUTHORITIES))
    }

    @Test
    fun `a file path is rejected`() {
        assertFalse(uri(scheme = "file", authority = null).isThirdPartyContent(OWN_AUTHORITIES))
    }

    @Test
    fun `content without an authority is rejected`() {
        assertFalse(uri(scheme = "content", authority = null).isThirdPartyContent(OWN_AUTHORITIES))
    }

    private fun uri(scheme: String, authority: String?): Uri {
        val uri: Uri = mock()
        whenever(uri.scheme).thenReturn(scheme)
        whenever(uri.authority).thenReturn(authority)

        return uri
    }
}
