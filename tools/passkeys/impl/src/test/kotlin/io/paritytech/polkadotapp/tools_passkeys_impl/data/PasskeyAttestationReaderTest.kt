package io.paritytech.polkadotapp.tools_passkeys_impl.data

import io.paritytech.polkadotapp.tools_passkeys_impl.GPM_AAGUID
import io.paritytech.polkadotapp.tools_passkeys_impl.attestationObjectResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.authenticatorDataResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAttestationResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val GPM_AAGUID_HEX = "ea9b8d664d011d213ce4b6b48cb575d4"

class PasskeyAttestationReaderTest {
    private val reader = PasskeyAttestationReader(createAttestationCbor())

    @Test
    fun `the AAGUID is read from authenticatorData`() {
        val aaguid = reader.aaguidHex(authenticatorDataResponse(GPM_AAGUID)).getOrThrow()

        assertEquals(GPM_AAGUID_HEX, aaguid)
    }

    @Test
    fun `the AAGUID is read from the attestation object`() {
        val aaguid = reader.aaguidHex(attestationObjectResponse(GPM_AAGUID)).getOrThrow()

        assertEquals(GPM_AAGUID_HEX, aaguid)
    }

    @Test
    fun `a response without authenticator data has no AAGUID`() {
        val response = PasskeyAttestationResponse(authenticatorData = null, attestationObject = null)

        assertNull(reader.aaguidHex(response).getOrThrow())
    }

    @Test
    fun `authenticator data too short for an AAGUID has none`() {
        val response = PasskeyAttestationResponse(authenticatorData = ByteArray(37), attestationObject = null)

        assertNull(reader.aaguidHex(response).getOrThrow())
    }

    @Test
    fun `an unreadable attestation object is malformed`() {
        val response = PasskeyAttestationResponse(authenticatorData = null, attestationObject = ByteArray(8))

        val error = reader.aaguidHex(response).exceptionOrNull()

        val isMalformed = error is MalformedPasskeyResponseException
        assertTrue("Expected MalformedPasskeyResponseException, got $error", isMalformed)
    }
}
