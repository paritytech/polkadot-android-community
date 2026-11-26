package io.paritytech.polkadotapp.tools_passkeys_webauthn

import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.PasswordCredential
import androidx.credentials.PublicKeyCredential
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAuthnCredentialManagerTest {
    private val manager = WebAuthnCredentialManager(mockk<CredentialManager>(), createWebAuthnJson())

    @Test
    fun `a passkey credential decodes into its authentication response`() {
        val credential = passkeyCredential(prfResponseJson(prfOutput = "AQID"))

        val response = manager.decodeAuthentication(credential).getOrThrow()

        assertEquals("Y3JlZA", response.id)
        assertArrayEquals(byteArrayOf(1, 2, 3), response.clientExtensionResults.prf?.results?.first)
    }

    @Test
    fun `a passkey response without an id is malformed`() {
        val credential = passkeyCredential("""{"clientExtensionResults":{}}""")

        assertMalformed(manager.decodeAuthentication(credential))
    }

    @Test
    fun `a PRF output that is not base64url is malformed`() {
        val credential = passkeyCredential(prfResponseJson(prfOutput = "*"))

        assertMalformed(manager.decodeAuthentication(credential))
    }

    @Test
    fun `a credential that is not a passkey is malformed`() {
        val credential = mockk<PasswordCredential> {
            every { type } returns PasswordCredential.TYPE_PASSWORD_CREDENTIAL
        }

        assertMalformed(manager.decodeAuthentication(credential))
    }

    private fun passkeyCredential(responseJson: String): Credential {
        return mockk<PublicKeyCredential> {
            every { authenticationResponseJson } returns responseJson
        }
    }

    private fun prfResponseJson(prfOutput: String): String {
        return """{"id":"Y3JlZA","clientExtensionResults":{"prf":{"results":{"first":"$prfOutput"}}}}"""
    }

    private fun assertMalformed(result: Result<*>) {
        val error = result.exceptionOrNull()
        val isMalformed = error is MalformedWebAuthnResponseException
        assertTrue("Expected MalformedWebAuthnResponseException, got $error", isMalformed)
    }
}
