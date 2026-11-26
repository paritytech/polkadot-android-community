package io.paritytech.polkadotapp.tools_passkeys_webauthn

import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAuthnFido2RequestsTest {
    private val fido2Requests = WebAuthnFido2Requests(createWebAuthnJson())

    @Test
    fun `a FIDO2 registration credential decodes into its registration response`() {
        val credential = fido2Credential(
            """
            {"id":"Y3JlZA","response":{"authenticatorData":"AQID"},
            "clientExtensionResults":{"prf":{"results":{"first":"BAUG"}}}}
            """,
        )

        val response = fido2Requests.decodeRegistration(credential).getOrThrow()

        assertEquals("Y3JlZA", response.id)
        assertArrayEquals(byteArrayOf(1, 2, 3), response.response.authenticatorData)
        assertArrayEquals(byteArrayOf(4, 5, 6), response.clientExtensionResults.prf?.results?.first)
    }

    @Test
    fun `a FIDO2 registration credential without a response is malformed`() {
        val credential = fido2Credential("""{"id":"Y3JlZA","clientExtensionResults":{}}""")

        val error = fido2Requests.decodeRegistration(credential).exceptionOrNull()

        val isMalformed = error is MalformedWebAuthnResponseException
        assertTrue("Expected MalformedWebAuthnResponseException, got $error", isMalformed)
    }

    private fun fido2Credential(responseJson: String): PublicKeyCredential {
        return mockk<PublicKeyCredential> {
            every { toJson() } returns responseJson
        }
    }
}
