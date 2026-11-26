package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestationResponse
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasskeyResponsesTest {
    private val responses = PasskeyResponses(createAttestationCbor())
    private val prfOutput = ByteArray(32) { 9 }

    @Test
    fun `registration reads the AAGUID from authenticatorData`() {
        val response = registrationResponse(authenticatorDataResponse(GPM_AAGUID), prfOutput)

        val output = responses.registrationOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `registration reads the AAGUID from the attestation object`() {
        val response = registrationResponse(attestationObjectResponse(GPM_AAGUID), prfOutput)

        val output = responses.registrationOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
    }

    @Test
    fun `registration with an unreadable attestation object is unavailable`() {
        val unreadable = WebAuthnAttestationResponse(authenticatorData = null, attestationObject = ByteArray(8))
        val response = registrationResponse(unreadable, prfOutput)

        assertUnavailable(responses.registrationOutput(response))
    }

    @Test
    fun `registration without a PRF output is unavailable`() {
        val response = registrationResponse(authenticatorDataResponse(GPM_AAGUID), prfOutput = null)

        assertUnavailable(responses.registrationOutput(response))
    }

    @Test
    fun `registration by another passkey provider is unavailable`() {
        val response = registrationResponse(authenticatorDataResponse(OTHER_AAGUID), prfOutput)

        assertUnavailable(responses.registrationOutput(response))
    }

    @Test
    fun `assertion without a PRF output is unavailable`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput = null)

        assertUnavailable(responses.assertionOutput(response))
    }

    @Test
    fun `assertion with a PRF output of the wrong size is unavailable`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput = ByteArray(16))

        assertUnavailable(responses.assertionOutput(response))
    }

    @Test
    fun `assertion without a credential id is unavailable`() {
        val response = authenticationResponse(id = "", prfOutput)

        assertUnavailable(responses.assertionOutput(response))
    }

    @Test
    fun `assertion returns the responding passkey and its PRF output`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput)

        val output = responses.assertionOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    private fun assertUnavailable(result: Result<*>) {
        val error = result.exceptionOrNull()
        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
    }
}
